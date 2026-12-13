package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.scene.ActiveScene
import dev.jesusmolano.alisio.core.scene.NIGHT_DOCK_MAX
import dev.jesusmolano.alisio.core.scene.SceneInput
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.scene.activeScene
import dev.jesusmolano.alisio.core.scene.carDockKeys
import dev.jesusmolano.alisio.core.scene.isFlashlightApp
import dev.jesusmolano.alisio.core.scene.sceneDockKeys
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.bluetooth.BluetoothAudio
import dev.jesusmolano.alisio.data.home.SlotConfig
import dev.jesusmolano.alisio.data.home.dockAppKeys
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.data.system.PhoneControls
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Google Maps: con la música, el dock del coche cuando no se ha elegido nada.
private const val MAPS_PACKAGE = "com.google.android.apps.maps"

/**
 * La escena que manda en el Inicio (Coche, Noche, Auriculares) y «No molestar» de noche, para
 * [HomeViewModel]. Crearla solo crea estado; lo que escucha las preferencias empieza con [start], que
 * el ViewModel llama en su sitio del constructor.
 */
internal class HomeSceneState(
    private val settings: AlisioSettings,
    private val bluetoothAudio: BluetoothAudio,
    private val clock: Clock,
    private val phoneControls: PhoneControls,
    private val scope: CoroutineScope
) {
    // La escena que manda ([HomeViewModel.scene]). La regla de música la lee al construirse el ViewModel.
    internal val current = MutableStateFlow<ActiveScene?>(null)

    // Los triggers de las escenas de las que se ha salido. Solo en memoria: «hasta la próxima vez» es
    // hasta otra conexión u otra noche, y guardarlo en Prefs lo llevaría a la copia de la configuración.
    private val dismissedScenes = MutableStateFlow<Set<String>>(emptySet())

    // Si la escena ya se ha decidido con las preferencias leídas: antes, `current` vale null sin querer
    // decir «fuera de la Noche», y «No molestar» no debe apagarse por eso al arrancar de madrugada.
    // Va antes de [start], que llama a refreshScene en el acto.
    private val sceneDecided = MutableStateFlow(false)

    // Con `Dispatchers.Main.immediate` cada `collect` empieza ya aquí, dentro del constructor del
    // ViewModel: por eso este se llama desde un `init` en su posición de siempre.
    fun start() {
        // Encender o apagar una escena es un toque del dueño: se aplica en el acto. Solo las opciones
        // de escenas: el resto de Prefs cambia también sin tocar nada (la última música que sonó).
        scope.launch {
            settings.prefs.map { it?.sceneOptions() }.distinctUntilChanged().collect { refreshScene() }
        }
        // «No molestar» de noche: solo al entrar o salir de la escena (que solo cambia al volver al
        // Inicio o con un toque) o al tocar su interruptor; nunca en segundo plano. Quién lo encendió
        // se guarda, porque el proceso puede morir durante la noche (PhoneControls.sceneDnd).
        scope.launch {
            combine(
                sceneDecided,
                current.map { it?.kind == SceneKind.NIGHT },
                settings.prefs.map { it?.nightDnd == true }
            ) { decided, night, on -> if (decided) night && on else null }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { wanted ->
                    val ours = settings.prefs.value?.nightDndOurs == true
                    val now = withContext(Dispatchers.IO) { phoneControls.sceneDnd(wanted, ours) }
                    if (now != ours) settings.setNightDndOurs(now)
                }
        }
    }

    /** Ver [HomeViewModel.refreshScene]. */
    fun refreshScene() {
        val prefs = settings.prefs.value ?: return
        val now = Instant.ofEpochMilli(clock.now()).atZone(ZoneId.systemDefault())
        val input =
            SceneInput(
                audio = bluetoothAudio.all.value,
                carAddress = prefs.carDevice,
                carOn = prefs.sceneCar,
                nightOn = prefs.sceneNight,
                headphonesOn = prefs.sceneHeadphones,
                date = now.toLocalDate(),
                minuteOfDay = now.hour * 60 + now.minute,
                nightFrom = prefs.nightFrom,
                nightUntil = prefs.nightUntil
            )
        current.value = activeScene(input, dismissedScenes.value)
        sceneDecided.value = true
    }

    /** Ver [HomeViewModel.dismissScene]. */
    fun dismissScene(): (() -> Unit)? {
        val shown = current.value ?: return null
        dismissedScenes.update { it + shown.trigger }
        refreshScene()
        return {
            dismissedScenes.update { it - shown.trigger }
            refreshScene()
        }
    }
}

/** El cálculo de [HomeViewModel.carDock] con sus entradas ya leídas. */
internal fun carDockApps(apps: List<AppEntry>?, chosen: List<String>, musicNow: AppEntry?): List<AppEntry> {
    val visible = apps.orEmpty().filterNot { it.hidden }
    val byKey = visible.associateBy { it.key.toString() }
    val maps = visible.firstOrNull { it.component.packageName == MAPS_PACKAGE }
    return carDockKeys(chosen, byKey.keys, maps?.key?.toString(), musicNow?.key?.toString()).mapNotNull(byKey::get)
}

/** El cálculo de [HomeViewModel.nightSuggestions]; [clock] es el paquete del reloj del sistema. */
internal fun nightSuggestionApps(apps: List<AppEntry>?, musicNow: AppEntry?, clock: String?): List<AppEntry> {
    val visible = apps.orEmpty().filterNot { it.hidden }
    return listOfNotNull(
        visible.firstOrNull { it.component.packageName == clock },
        musicNow?.takeIf { music -> visible.any { it.key == music.key } },
        visible.firstOrNull { isFlashlightApp(it.component.packageName, it.label) }
    ).distinctBy { it.key }
}

/** El cálculo de [HomeViewModel.nightDock] con sus entradas ya leídas. */
internal fun nightDockApps(apps: List<AppEntry>?, chosen: List<String>, suggested: List<AppEntry>): List<AppEntry> {
    val byKey = apps.orEmpty().filterNot { it.hidden }.associateBy { it.key.toString() }
    return sceneDockKeys(
        chosen,
        byKey.keys,
        suggested.map {
            it.key.toString()
        },
        NIGHT_DOCK_MAX
    ).mapNotNull(byKey::get)
}

/**
 * Las claves del dock que se ve: con la escena Coche, el del coche además del guardado; de noche, el
 * de la noche si está encendido ([nightOn]). `null` hasta leer el guardado.
 */
internal fun visibleKeys(
    slots: List<SlotConfig>?,
    scene: ActiveScene?,
    car: List<AppEntry>,
    night: List<AppEntry>,
    nightOn: Boolean
): Set<String>? = slots?.let {
    val sceneKeys =
        when {
            scene?.kind == SceneKind.CAR -> car
            scene?.kind == SceneKind.NIGHT && nightOn -> night
            else -> emptyList()
        }.map { app -> app.key.toString() }
    it.dockAppKeys() + sceneKeys
}

/** Las opciones de Prefs que deciden la escena: si cambia alguna, la escena se vuelve a decidir. */
private fun Prefs.sceneOptions(): List<Any?> =
    listOf(sceneCar, carDevice, sceneNight, nightFrom, nightUntil, sceneHeadphones)
