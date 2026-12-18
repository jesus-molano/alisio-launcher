package dev.jesusmolano.alisio.data.pause

import dev.jesusmolano.alisio.core.pause.PAUSE_BYPASS_MILLIS
import dev.jesusmolano.alisio.core.pause.shouldPause
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.data.usage.AppToday
import dev.jesusmolano.alisio.data.usage.UsageAccess
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Petición activa de pausa consciente antes de abrir [app]. */
data class PauseRequest(
    val id: Long,
    val app: AppEntry,
    val today: AppToday?,
    val onContinue: () -> Unit,
    val onCancel: () -> Unit
)

/**
 * Coordina la pausa breve opcional al abrir apps concretas sin alterar la lógica de bloqueo biométrico.
 */
class AppPause(
    private val prefs: StateFlow<Prefs?>,
    private val usageAccess: UsageAccess,
    private val clock: Clock,
    private val scope: CoroutineScope
) {
    private val bypassUntil = ConcurrentHashMap<String, Long>()
    private val _request = MutableStateFlow<PauseRequest?>(null)
    val request: StateFlow<PauseRequest?> = _request.asStateFlow()
    private var usageJob: Job? = null
    private var nextId = 1L

    /**
     * Ejecuta [launch] enseguida o muestra la pantalla de pausa si [app] la tiene activada.
     * Devuelve `true` cuando la petición queda abierta para no mostrar un fallo falso al llamador.
     */
    fun guard(app: AppEntry, launch: () -> Boolean): Boolean {
        val key = app.key.toString()
        val paused = prefs.value?.pausedApps.orEmpty()
        if (!shouldPause(key, paused, bypassUntil[key], clock.now())) {
            return launch()
        }
        usageJob?.cancel()
        val requestId = nextId++
        val initial =
            PauseRequest(
                id = requestId,
                app = app,
                today = null,
                onContinue = {
                    bypassUntil[key] = clock.now() + PAUSE_BYPASS_MILLIS
                    _request.value = null
                    launch()
                },
                onCancel = {
                    usageJob?.cancel()
                    _request.value = null
                }
            )
        _request.value = initial
        usageJob =
            scope.launch {
                val stats = usageAccess.todayVisits(app.component.packageName)
                val current = _request.value
                if (stats != null && current != null && current.id == requestId) {
                    _request.value = current.copy(today = stats)
                }
            }
        return true
    }

    /** Cierra una pausa abierta al salir del Inicio o al pulsar atrás. */
    fun dismiss() {
        usageJob?.cancel()
        _request.value = null
    }
}
