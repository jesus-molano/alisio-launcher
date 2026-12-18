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
import dev.jesusmolano.alisio.core.zones.ZoneKind
import dev.jesusmolano.alisio.core.zones.ZoneOrder
import dev.jesusmolano.alisio.core.zones.ZonePlan
import dev.jesusmolano.alisio.core.zones.ZoneResolver
import dev.jesusmolano.alisio.core.zones.ZoneStack
import dev.jesusmolano.alisio.core.zones.buildZones
import dev.jesusmolano.alisio.core.zones.checkGroups
import dev.jesusmolano.alisio.core.zones.finishPlan
import dev.jesusmolano.alisio.core.zones.kindIslands
import dev.jesusmolano.alisio.core.zones.kindPlan
import dev.jesusmolano.alisio.core.zones.moveTargets
import dev.jesusmolano.alisio.core.zones.orderZoneApps
import dev.jesusmolano.alisio.core.zones.parseConfirmed
import dev.jesusmolano.alisio.core.zones.parseKinds
import dev.jesusmolano.alisio.core.zones.sortApps
import dev.jesusmolano.alisio.core.zones.sortCandidates
import dev.jesusmolano.alisio.core.zones.sortIslands
import dev.jesusmolano.alisio.core.zones.sortKey
import dev.jesusmolano.alisio.core.zones.zoneBatches
import dev.jesusmolano.alisio.core.zones.zoneCheckPrompt
import dev.jesusmolano.alisio.core.zones.zoneKindPrompt
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.ai.NanoStatus
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppsRepository
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.apps.SystemApps
import dev.jesusmolano.alisio.data.history.LaunchHistory
import dev.jesusmolano.alisio.data.home.HomeConfigRepository
import dev.jesusmolano.alisio.data.home.SlotConfig
import dev.jesusmolano.alisio.data.lock.AppLock
import dev.jesusmolano.alisio.data.pause.AppPause
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.usage.UsageAccess
import dev.jesusmolano.alisio.data.zones.ZonesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Una isla lista para pintar: sus claves ya son apps instaladas. [name] en pilas, islas propias y
 * fijas renombradas; sin él, el de serie (`zoneName`).
 */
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

    /** Las islas de destino de «Ordenar con Gemini», con sus apps más usadas (`sortIslands`). */
    fun islandsForSort(devName: String): List<SortIsland> =
        sortIslands(custom, devName, buildZones(input.byUsage(), resolver), hidden)

    /** El nombre propio de una isla fija renombrada; `null` si lleva el de serie. */
    fun fixedName(id: ZoneId): String? = input.fixedNames[id]

    /** [apps] en el orden [order], con la frecencia de esta apertura: la vista previa de Ajustes → Zonas. */
    fun ordered(apps: List<AppEntry>, order: ZoneOrder): List<AppEntry> {
        val byKey = apps.associateBy { it.key.toString() }
        return orderZoneApps(apps.map { it.toZoneApp() }, order, input.frecency).mapNotNull { byKey[it.key] }
    }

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

/** Las preferencias de Zonas que cambian el reparto de las islas. */
private data class ZoneOptions(val order: ZoneOrder, val names: Map<ZoneId, String>, val emptyDev: Boolean)

/** Lo guardado: las islas propias, las asignaciones a mano y las opciones. */
private data class Stored(val custom: List<CustomZone>, val assignments: Map<String, ZoneId>, val options: ZoneOptions)

// Una propuesta completa vale un día si no cambian las apps ni las islas (`sortKey`).
private const val SORT_CACHE_MILLIS = 24 * 60 * 60_000L

// «Deshacer el último orden» sigue en Ajustes media hora: después, deshacer pisaría lo movido a mano.
private const val SORT_UNDO_MILLIS = 30 * 60_000L

/** En qué está «Ordenar con Gemini». */
sealed interface ZoneSort {
    data object Idle : ZoneSort

    /**
     * Nano lee el lote [batch] de [total]: con [checking], el grupo [batch] de [total] en la segunda
     * mirada (`zoneCheckPrompt`).
     */
    data class Working(val batch: Int, val total: Int, val checking: Boolean = false) : ZoneSort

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
    ) : ZoneSort {
        /**
         * Lo que el dueño va decidiendo. Vive con la propuesta, que se guarda al cerrar la hoja: deslizar
         * la hoja hacia abajo sin querer no borra las islas ya aceptadas. Fuera del constructor, para que
         * no cuente en `equals`.
         */
        val edits = ReviewEdits(plan.moves.keys.filterTo(HashSet()) { candidates[it]?.manual == false })
    }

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

/**
 * Lo que va saliendo de una pasada: el propósito de cada app, lote a lote.
 *
 * @param names el nombre de la isla de cada propósito, en el idioma del sistema.
 */
private class SortRun(
    val key: String,
    val candidates: Map<String, SortCandidate>,
    val islands: List<SortIsland>,
    val names: Map<ZoneKind, String>,
    val newIslands: Boolean,
    val includeManual: Boolean
) {
    val kinds = HashMap<String, ZoneKind>()

    // Las apps que la segunda mirada confirma en su grupo: solo esas se mueven. Si la pasada se para a
    // medias, las de los grupos sin revisar tampoco están aquí y se quedan donde están.
    val confirmed = HashSet<String>()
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
    private val appLock: AppLock,
    private val appPause: AppPause,
    private val clock: Clock,
    private val gemini: GeminiNano,
    private val settings: AlisioSettings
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

    // Solo lo de Zonas que cambia el reparto: el resto de preferencias no recalcula las islas.
    private val options =
        settings.prefs
            .map { prefs -> prefs?.let { ZoneOptions(it.zonesOrder, it.zoneNames, it.zonesEmptyDev) } }
            .distinctUntilChanged()

    private val stored =
        combine(zones.custom, zones.assignments, options) { custom, assignments, options ->
            if (custom == null || assignments == null || options == null) null else Stored(custom, assignments, options)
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
            val (custom, assignments, options) = stored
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
                    frecency = frecency,
                    order = options.order,
                    fixedNames = options.names,
                    emptyDev = options.emptyDev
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
    fun launch(app: AppEntry): Boolean = appPause.guard(app) {
        appLock.open(app) {
            val launched = appsRepository.launch(app)
            if (launched) history.record(LaunchHistory.TYPE_APP, app.key.toString())
            launched
        }
    }

    fun openAppInfo(app: AppEntry): Boolean = appsRepository.openDetails(app)

    /** Lleva [app] a la isla [target]; a una isla del dock que no es la suya no hace nada. */
    fun move(app: AppEntry, target: ZoneId) {
        val default = state.value?.defaultZone(app) ?: return
        zones.move(app.key.toString(), target, default)
    }

    fun createZone(name: String) = zones.create(name)

    fun renameZone(id: Long, name: String) = zones.rename(id, name)

    /** Renombra Diario, Dev, Sistema o Resto; en blanco vuelve el nombre de serie. */
    fun renameFixedZone(id: ZoneId, name: String) = settings.setZoneName(id, name)

    /** Sube una isla propia un puesto. */
    fun raiseZone(id: Long) = zones.raise(id)

    /** Baja una isla propia un puesto. */
    fun lowerZone(id: Long) = zones.lower(id)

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
     * Pide a Nano el propósito de cada app de Resto (y, con [includeManual], de las puestas a mano), lote
     * a lote y en serie, y también el de las apps de las islas propias, para saber de qué va cada una.
     * Con eso cada app va a la isla de su propósito o, con [newIslands], a una isla nueva con su nombre
     * (`kindIslands`, `kindPlan`). Solo con un toque y con Zonas o sus ajustes a la vista: AICore
     * rechaza el segundo plano. Con la cuota agotada para y enseña lo que ya tiene. Quien llama comprueba
     * antes el interruptor y que el modelo esté.
     *
     * @param devName el nombre de Dev en la interfaz.
     * @param names el nombre de la isla de cada propósito, en el idioma del sistema (`zoneKindNames`).
     */
    fun startSort(devName: String, includeManual: Boolean, newIslands: Boolean, names: Map<ZoneKind, String>) {
        if (sortJob?.isActive == true) return
        val current = state.value ?: return
        val candidates = current.candidatesForSort(includeManual)
        if (candidates.isEmpty()) {
            sortFlow.value = ZoneSort.Empty
            return
        }
        val islands = current.islandsForSort(devName)
        // Los nombres cuentan: con otro idioma las islas nuevas se llamarían de otra forma.
        val key = sortKey(candidates, islands, includeManual, newIslands) + "|" + names.hashCode()
        val now = clock.now()
        cached?.let { (at, review) ->
            if (review.key == key && now - at < SORT_CACHE_MILLIS) {
                sortFlow.value = review
                return
            }
        }
        val batches = zoneBatches(sortApps(candidates, islands))
        val run = SortRun(key, candidates.associateBy { it.app.key }, islands, names, newIslands, includeManual)
        partial = run
        sortFlow.value = ZoneSort.Working(1, batches.size)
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
                    sortFlow.value = ZoneSort.Working(index + 1, batches.size)
                    stopped = ask(zoneKindPrompt(batch)) { text -> run.kinds.putAll(parseKinds(text, batch)) }
                    if (stopped != null) break
                }
                if (stopped == null) {
                    // La segunda mirada: cada grupo que movería apps, con las islas ya decididas.
                    val targets = kindIslands(islands, run.kinds, names)
                    val groups = checkGroups(candidates, run.kinds, targets, newIslands).entries.toList()
                    for ((index, group) in groups.withIndex()) {
                        sortFlow.value = ZoneSort.Working(index + 1, groups.size, checking = true)
                        stopped =
                            ask(zoneCheckPrompt(group.key, group.value)) { text ->
                                run.confirmed += parseConfirmed(text, group.value)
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
        // Solo se mueve lo confirmado en la segunda mirada; el resto sigue diciendo de qué va su isla.
        val targets = kindIslands(run.islands, run.kinds, run.names)
        val kept = run.kinds.filterKeys { it in run.confirmed }
        val moves = kindPlan(run.candidates.values.toList(), kept, targets, run.names, run.newIslands)
        val plan = finishPlan(moves)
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
                    container.appLock,
                    container.appPause,
                    container.clock,
                    container.gemini,
                    container.settings
                )
            }
        }
    }
}
