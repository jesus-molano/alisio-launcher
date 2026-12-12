package dev.jesusmolano.alisio.feature.zones

import android.graphics.Bitmap
import android.os.Process
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.jesusmolano.alisio.AppContainer
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.search.frecency
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.core.zones.CustomZone
import dev.jesusmolano.alisio.core.zones.SortCandidate
import dev.jesusmolano.alisio.core.zones.SortIsland
import dev.jesusmolano.alisio.core.zones.ZoneApp
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.core.zones.ZoneInput
import dev.jesusmolano.alisio.core.zones.ZonePlan
import dev.jesusmolano.alisio.core.zones.ZoneResolver
import dev.jesusmolano.alisio.core.zones.ZoneStack
import dev.jesusmolano.alisio.core.zones.ZoneTarget
import dev.jesusmolano.alisio.core.zones.buildZones
import dev.jesusmolano.alisio.core.zones.finishPlan
import dev.jesusmolano.alisio.core.zones.groupBatches
import dev.jesusmolano.alisio.core.zones.groupPool
import dev.jesusmolano.alisio.core.zones.moveTargets
import dev.jesusmolano.alisio.core.zones.parsePlacement
import dev.jesusmolano.alisio.core.zones.parseZoneGroups
import dev.jesusmolano.alisio.core.zones.sortCandidates
import dev.jesusmolano.alisio.core.zones.sortIslands
import dev.jesusmolano.alisio.core.zones.sortKey
import dev.jesusmolano.alisio.core.zones.zoneBatches
import dev.jesusmolano.alisio.core.zones.zoneGroupPrompt
import dev.jesusmolano.alisio.core.zones.zonePlacePrompt
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.ai.NanoStatus
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppsRepository
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.apps.SystemApps
import dev.jesusmolano.alisio.data.history.LaunchHistory
import dev.jesusmolano.alisio.data.home.HomeConfigRepository
import dev.jesusmolano.alisio.data.home.SlotConfig
import dev.jesusmolano.alisio.data.pause.LaunchPause
import dev.jesusmolano.alisio.data.usage.UsageAccess
import dev.jesusmolano.alisio.data.zones.ZonesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Una isla lista para pintar: sus claves ya son apps instaladas. [name] solo en pilas e islas propias. */
class ZoneView(val id: ZoneId, val name: String?, val apps: List<AppEntry>)

/**
 * Las islas y en cuál está cada app.
 *
 * @param hidden claves de las apps ocultas, que no están en ninguna isla; «Ordenar con Gemini» las
 *   vuelve a filtrar antes de hablar con Nano.
 */
class ZonesState(
    val zones: List<ZoneView>,
    val custom: List<CustomZone>,
    private val input: ZoneInput,
    private val resolver: ZoneResolver,
    private val hidden: Set<String> = emptySet()
) {
    /** Las apps que «Ordenar con Gemini» manda a Nano (`sortCandidates`). */
    fun candidatesForSort(includeManual: Boolean): List<SortCandidate> =
        sortCandidates(input, resolver, includeManual, hidden)

    /** Las islas de destino de «Ordenar con Gemini», con sus apps más usadas de ejemplo (`sortIslands`). */
    fun islandsForSort(devName: String): List<SortIsland> =
        sortIslands(custom, devName, buildZones(input, resolver), hidden)

    fun zoneOf(app: AppEntry): ZoneId = resolver.zoneOf(app.toZoneApp())

    /** La isla que le toca a la app sin asignación: llevarla ahí es olvidar la que tuviera. */
    fun defaultZone(app: AppEntry): ZoneId = resolver.defaultZone(app.toZoneApp())

    /** Las islas a las que se puede llevar [app], en el orden en que se ven. */
    fun targetsFor(app: AppEntry): List<ZoneView> {
        val ids = moveTargets(zones.map { it.id }, current = zoneOf(app), default = defaultZone(app)).toSet()
        return zones.filter { it.id in ids }
    }
}

private fun AppEntry.toZoneApp() = ZoneApp(key.toString(), label, component.packageName)

// Una propuesta completa vale un día si no cambian las apps ni las islas (`sortKey`).
private const val SORT_CACHE_MILLIS = 24 * 60 * 60_000L

// «Deshacer el último orden» sigue en Ajustes media hora: después, deshacer pisaría lo movido a mano.
private const val SORT_UNDO_MILLIS = 30 * 60_000L

/** Las dos fases de «Ordenar con Gemini»: colocar en las islas que hay y buscar islas nuevas. */
enum class SortPhase { PLACE, GROUP }

/** En qué está «Ordenar con Gemini». */
sealed interface ZoneSort {
    data object Idle : ZoneSort

    /** Nano lee el lote [batch] de [total] de la fase [phase]. */
    data class Working(val phase: SortPhase, val batch: Int, val total: Int) : ZoneSort

    /**
     * La propuesta para revisar.
     *
     * @param key la huella de lo mandado (`sortKey`).
     * @param candidates las apps mandadas, por clave: su nombre y su isla de ahora.
     * @param stopped por qué se paró antes de acabar (la cuota, sobre todo); `null` si acabó o se canceló.
     */
    data class Review(
        val key: String,
        val plan: ZonePlan,
        val candidates: Map<String, SortCandidate>,
        val islands: List<SortIsland>,
        val stopped: NanoFailure?
    ) : ZoneSort

    /**
     * Nano no ha visto una isla mejor para ninguna app.
     *
     * @param newIslands también ha buscado islas nuevas, sin encontrar ningún grupo: lo dice el motivo.
     * @param includeManual el alcance ya incluía las apps colocadas a mano; sin él, la hoja ofrece
     *   ordenarlas también.
     */
    data class NoChange(val newIslands: Boolean, val includeManual: Boolean) : ZoneSort

    /** No hay apps que mandar: Resto está vacía (o solo tiene apps colocadas a mano). */
    data object Empty : ZoneSort

    data class Failed(val reason: NanoFailure) : ZoneSort
}

/** Lo que va saliendo de una pasada: se rellena lote a lote, en las dos fases. */
private class SortRun(
    val key: String,
    val candidates: Map<String, SortCandidate>,
    val islands: List<SortIsland>,
    val newIslands: Boolean,
    val includeManual: Boolean
) {
    val moves = LinkedHashMap<String, ZoneTarget>()

    // Las apps a las que la fase 1 dio una isla: no pasan a buscar islas nuevas.
    val placed = HashSet<String>()
    var newNames: List<String> = emptyList()
}

/** El deshacer de un orden aplicado y hasta cuándo (milisegundos de `Clock`) se ofrece en Ajustes. */
class SortUndo(val until: Long, val undo: () -> Unit)

/**
 * Zonas (§5.7): reparte las apps en islas a partir del dock, de lo asignado a mano y de las apps del
 * sistema. También lo usan el Interior de app, para «Mover a otra isla», y la hoja de una isla.
 */
class ZonesViewModel(
    private val appsRepository: AppsRepository,
    homeConfig: HomeConfigRepository,
    private val zones: ZonesRepository,
    private val history: LaunchHistory,
    private val systemApps: SystemApps,
    private val pause: LaunchPause,
    private val clock: Clock,
    private val gemini: GeminiNano
) : ViewModel() {
    // Sube cada vez que Zonas se abre.
    private val opened = MutableStateFlow(0)

    // Se recalcula al abrir Zonas y no con cada apertura: las apps no deben recolocarse a la vista.
    private val frecencies =
        opened.map {
            val now = clock.now()
            history.openings.value.mapValues { frecency(it.value, now) }
        }

    // Las apps predeterminadas pueden cambiar en los ajustes del sistema sin que cambie la lista de
    // apps: se vuelven a resolver también en cada apertura.
    private val systemPackages =
        combine(appsRepository.apps, opened) { _, _ -> systemApps.packages() }.flowOn(Dispatchers.IO)

    private val stored =
        combine(zones.custom, zones.assignments) { custom, assignments ->
            if (custom == null || assignments == null) null else custom to assignments
        }

    /** `null` hasta tener las apps, el dock y lo guardado: pintar antes enseñaría todo en Resto un instante. */
    val state: StateFlow<ZonesState?> =
        combine(appsRepository.apps, homeConfig.dock, stored, systemPackages, frecencies) {
                apps,
                dock,
                stored,
                system,
                frecency
            ->
            if (apps == null || dock == null || stored == null) return@combine null
            val (custom, assignments) = stored
            val input =
                ZoneInput(
                    // Una app oculta no está en ninguna isla, tampoco en Diario: solo se llega a ella buscándola.
                    apps = apps.filterNot { it.hidden }.map { it.toZoneApp() },
                    dockApps = dock.filterIsInstance<SlotConfig.App>().map { it.appKey },
                    stacks =
                        dock.mapIndexedNotNull { slot, config ->
                            (config as? SlotConfig.Stack)?.let { ZoneStack(slot, it.name, it.appKeys) }
                        },
                    custom = custom,
                    assignments = assignments,
                    systemPackages = system,
                    frecency = frecency
                )
            val resolver = ZoneResolver(input)
            val byKey = apps.associateBy { it.key.toString() }
            val views = buildZones(input, resolver).map { zone ->
                ZoneView(zone.id, zone.name, zone.apps.mapNotNull { byKey[it.key] })
            }
            ZonesState(
                views,
                custom,
                input,
                resolver,
                apps.filter { it.hidden }.mapTo(HashSet()) { it.key.toString() }
            )
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Zonas se abre: el orden dentro de cada isla se calcula para este momento. */
    fun onOpened() {
        opened.value++
    }

    /** Abre la app y lo apunta en el historial. Devuelve `false` si no se ha podido abrir. */
    fun launch(app: AppEntry): Boolean = pause.open(app) {
        val launched = appsRepository.launch(app)
        if (launched) history.record(LaunchHistory.TYPE_APP, app.key.toString())
        launched
    }

    /** Lleva [app] a la isla [target]; a una isla del dock que no es la suya no hace nada. */
    fun move(app: AppEntry, target: ZoneId) {
        val default = state.value?.defaultZone(app) ?: return
        zones.move(app.key.toString(), target, default)
    }

    fun createZone(name: String) = zones.create(name)

    fun renameZone(id: Long, name: String) = zones.rename(id, name)

    fun deleteZone(id: Long) = zones.delete(id)

    private val sortFlow = MutableStateFlow<ZoneSort>(ZoneSort.Idle)
    private var sortJob: Job? = null

    // Lo propuesto en los lotes ya leídos de la pasada en curso: «Cancelar» lo conserva.
    private var partial: SortRun? = null

    // La última propuesta completa, hasta aplicarla o descartarla: volver a tocar con las mismas apps
    // e islas la enseña otra vez sin gastar batería ni cuota.
    private var cached: Pair<Long, ZoneSort.Review>? = null
    private val undoFlow = MutableStateFlow<SortUndo?>(null)

    /** En qué está «Ordenar con Gemini» (docs/PLAN.md §8, G4i); lo pinta `ZoneSortSheet`. */
    val sort: StateFlow<ZoneSort> = sortFlow.asStateFlow()

    /** El deshacer del último orden aplicado, para la fila de Ajustes → Zonas cuando la barra ya se fue. */
    val lastSortUndo: StateFlow<SortUndo?> = undoFlow.asStateFlow()

    /** Si Gemini Nano está en el teléfono: «Ordenar con Gemini» solo sale con el modelo listo. */
    val nanoStatus: StateFlow<NanoStatus> = gemini.status

    /** Mira otra vez si el modelo está, al abrir Zonas con la opción encendida. No baja nada. */
    fun refreshNano() = gemini.refresh()

    /**
     * Pide a Nano una isla para cada app de Resto (y, con [includeManual], para las puestas a mano), lote
     * a lote y en serie. Fase 1: colocar en las islas que ya hay. Fase 2, solo con [newIslands]: buscar
     * grupos de apps parecidas entre las que no ha colocado, que serán islas nuevas. Solo con un toque y
     * con Zonas o sus ajustes a la vista: AICore rechaza el segundo plano. Con la cuota agotada para y
     * enseña lo que ya tiene de las dos fases. Quien llama comprueba antes el interruptor y que el
     * modelo esté.
     *
     * @param devName el nombre de Dev en la interfaz, que es el que lee Nano.
     * @param language el idioma del sistema, en el que se piden las islas nuevas.
     */
    fun startSort(devName: String, includeManual: Boolean, newIslands: Boolean, language: String) {
        if (sortJob?.isActive == true) return
        val current = state.value ?: return
        val candidates = current.candidatesForSort(includeManual)
        if (candidates.isEmpty()) {
            sortFlow.value = ZoneSort.Empty
            return
        }
        val islands = current.islandsForSort(devName)
        val key = sortKey(candidates, islands, includeManual, newIslands)
        val now = clock.now()
        cached?.let { (at, review) ->
            if (review.key == key && now - at < SORT_CACHE_MILLIS) {
                sortFlow.value = review
                return
            }
        }
        val batches = zoneBatches(candidates)
        val run = SortRun(key, candidates.associateBy { it.app.key }, islands, newIslands, includeManual)
        partial = run
        sortFlow.value = ZoneSort.Working(SortPhase.PLACE, 1, batches.size)
        sortJob =
            viewModelScope.launch {
                val spec = specOf(GeminiTask.ZONES)

                // Un lote a Nano; devuelve por qué ha parado, o `null` si ha respondido.
                suspend fun ask(prompt: String, read: (String) -> Unit): NanoFailure? =
                    when (val result = gemini.generate(prompt, spec)) {
                        is NanoResult.Ok -> {
                            read(result.text)
                            null
                        }

                        is NanoResult.Failed -> result.reason

                        // La barra se ha abierto encima: se para como con BUSY y se queda lo ya leído.
                        NanoResult.Yielded -> NanoFailure.BUSY
                    }

                var stopped: NanoFailure? = null
                for ((index, batch) in batches.withIndex()) {
                    sortFlow.value = ZoneSort.Working(SortPhase.PLACE, index + 1, batches.size)
                    stopped =
                        ask(zonePlacePrompt(batch, islands)) { text ->
                            val read = parsePlacement(text, batch, islands)
                            run.moves.putAll(read.moves)
                            run.placed.addAll(read.placed)
                        }
                    if (stopped != null) break
                }
                if (stopped == null && newIslands) {
                    // Los lotes de la fase 2 dependen de lo colocado en la 1: se calculan al acabarla.
                    val groups = groupBatches(groupPool(candidates, run.placed, regroup = includeManual))
                    for ((index, batch) in groups.withIndex()) {
                        sortFlow.value = ZoneSort.Working(SortPhase.GROUP, index + 1, groups.size)
                        stopped =
                            ask(zoneGroupPrompt(batch, islands, run.newNames, language)) { text ->
                                val read = parseZoneGroups(text, batch, islands, run.newNames)
                                run.moves.putAll(read.moves)
                                run.newNames = read.newNames
                            }
                        if (stopped != null) break
                    }
                }
                partial = null
                finishSort(run, stopped, complete = stopped == null)
            }
    }

    /** «Cancelar» mientras piensa: para y enseña lo propuesto hasta ahí, si hay algo. */
    fun cancelSort() {
        val run = partial
        sortJob?.cancel()
        sortJob = null
        partial = null
        if (run == null) {
            sortFlow.value = ZoneSort.Idle
        } else {
            finishSort(run, stopped = null, complete = false)
        }
    }

    /**
     * Alisio deja de verse: un orden a medias para y se queda con lo leído, sin más peticiones. El plan
     * pide ordenar solo con Zonas o sus ajustes a la vista; no basta con que AICore rechace el segundo plano.
     */
    fun onStopped() {
        if (sortJob?.isActive == true) cancelSort()
    }

    /** Cierra la hoja sin decidir: una propuesta completa se queda en memoria para el próximo toque. */
    fun closeSort() {
        if (sortJob?.isActive == true) cancelSort() else sortFlow.value = ZoneSort.Idle
    }

    /** «Descartar»: olvida la propuesta; el próximo toque pregunta otra vez. */
    fun discardSort() {
        cached = null
        sortFlow.value = ZoneSort.Idle
    }

    /**
     * «Aplicar» con lo revisado. Devuelve el deshacer para la barra; el mismo queda en [lastSortUndo] un
     * rato, porque la barra caduca y Ajustes → Zonas ofrece «Deshacer el último orden».
     */
    fun applySort(plan: ZonePlan): () -> Unit {
        val undo = zones.applyPlan(plan)
        cached = null
        sortFlow.value = ZoneSort.Idle
        val entry = SortUndo(clock.now() + SORT_UNDO_MILLIS, undo)
        undoFlow.value = entry
        return {
            // Deshacer desde la barra o desde Ajustes es lo mismo: solo una vez. Si ya se deshizo, otra
            // vez pisaría lo movido a mano entre los dos toques.
            if (undoFlow.value === entry) {
                undoFlow.value = null
                undo()
            }
        }
    }

    /** «Deshacer el último orden» de Ajustes → Zonas. */
    fun undoLastSort() {
        val entry = undoFlow.value ?: return
        undoFlow.value = null
        if (clock.now() < entry.until) entry.undo()
    }

    private fun finishSort(run: SortRun, stopped: NanoFailure?, complete: Boolean) {
        val plan = finishPlan(run.moves)
        sortFlow.value =
            when {
                !plan.isEmpty -> {
                    val review = ZoneSort.Review(run.key, plan, run.candidates, run.islands, stopped)
                    if (complete) cached = clock.now() to review
                    review
                }

                stopped != null -> ZoneSort.Failed(stopped)

                complete -> ZoneSort.NoChange(run.newIslands, run.includeManual)

                else -> ZoneSort.Idle
            }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ZonesViewModel(
                    container.appsRepository,
                    container.homeConfig,
                    container.zones,
                    container.launchHistory,
                    container.systemApps,
                    container.launchPause,
                    container.clock,
                    container.gemini
                )
            }
        }
    }
}
