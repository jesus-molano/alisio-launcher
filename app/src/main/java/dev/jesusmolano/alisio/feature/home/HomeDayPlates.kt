package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.day.DayBrief
import dev.jesusmolano.alisio.core.day.dayBriefPrompt
import dev.jesusmolano.alisio.core.day.validDayLine
import dev.jesusmolano.alisio.core.day.wantsDayLine
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.now.DayLater
import dev.jesusmolano.alisio.core.now.DayPhase
import dev.jesusmolano.alisio.core.now.ROUTE_LATE_MILLIS
import dev.jesusmolano.alisio.core.now.dayLater
import dev.jesusmolano.alisio.core.now.dayPhase
import dev.jesusmolano.alisio.core.now.routeEvent
import dev.jesusmolano.alisio.core.now.routeKey
import dev.jesusmolano.alisio.core.scene.ActiveScene
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.scene.nightNow
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.bluetooth.BluetoothAudio
import dev.jesusmolano.alisio.data.day.DayBriefRepository
import dev.jesusmolano.alisio.data.glance.GlanceRepository
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.HomeViewModel.NightPlate
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** La hora de [clock] en la zona del sistema. */
internal fun zonedNow(clock: Clock): ZonedDateTime = Instant.ofEpochMilli(clock.now()).atZone(ZoneId.systemDefault())

/** Lo leído del calendario al volver para las placas de Ahora que no son la sugerencia. */
internal class NowAhead(val later: DayLater?, val route: CalendarEvent?)

/**
 * Las placas de Ahora que no son la sugerencia (Tu día, Tu día de tarde o de noche, la ruta y la
 * noche), para [HomeViewModel]. Su `init` empieza a escuchar el interruptor de Tu día al crearse, en
 * [scope]. Las lecturas las pide
 * `HomeViewModel.refreshNow`, que escribe el resultado en `dayBriefFlow`, `dayLaterFlow`, `routeFlow` y `nightFlow`.
 *
 * @param scene la escena que manda: la placa de la noche solo sale en la escena Noche.
 * @param homeVisible si el Inicio está a la vista: AICore no atiende fuera.
 */
internal class HomeDayPlates(
    private val dayBriefs: DayBriefRepository,
    private val glanceSource: GlanceRepository,
    private val bluetoothAudio: BluetoothAudio,
    private val gemini: GeminiNano,
    private val settings: AlisioSettings,
    private val clock: Clock,
    private val scene: StateFlow<ActiveScene?>,
    private val homeVisible: () -> Boolean,
    private val scope: CoroutineScope
) {
    private var dayLineJob: Job? = null

    /**
     * Pide a Gemini Nano la frase de Tu día ([dayBriefPrompt]) y la guarda validada ([validDayLine])
     * para la próxima vuelta (decisión D1: al volver, con su interruptor, en primer plano). Espera un
     * momento a saber si el modelo está, porque `onResume` lo mira justo después de `refreshNow`. Cede
     * ante la barra ([GeminiTask.DAY_BRIEF] es `yields`) y respeta la cuota de `GeminiNano.generate`;
     * ni la cuota ni ceder gastan intento, el resto sí (`MAX_DAY_LINE_TRIES` en `core/day`).
     */
    fun writeDayLine(brief: DayBrief) {
        if (!wantsDayLine(brief) || dayLineJob?.isActive == true) return
        dayLineJob =
            scope.launch {
                val status =
                    withTimeoutOrNull(NANO_STATUS_WAIT_MILLIS) {
                        gemini.status.first { it.availability != NanoAvailability.UNKNOWN }
                    }
                if (status?.availability != NanoAvailability.AVAILABLE || !homeVisible()) return@launch
                val zone = ZoneId.systemDefault()
                val prompt = dayBriefPrompt(brief.facts, brief.date, zone, Locale.getDefault().language)
                when (val result = gemini.generate(prompt, specOf(GeminiTask.DAY_BRIEF))) {
                    is NanoResult.Ok ->
                        dayBriefs.saveLine(
                            brief,
                            validDayLine(result.text, brief.facts, brief.date, zone),
                            counted = true
                        )

                    is NanoResult.Failed ->
                        dayBriefs.saveLine(brief, null, counted = result.reason != NanoFailure.QUOTA)

                    NanoResult.Yielded -> Unit
                }
            }
    }

    // Una frase de Tu día a medias se cancela sin gastar intento: se pedirá en otra vuelta.
    fun cancelDayLine() {
        dayLineJob?.cancel()
    }

    internal val dayBriefFlow = MutableStateFlow<DayBrief?>(null)

    /** Ver [HomeViewModel.dayBrief]. */
    val dayBrief: StateFlow<DayBrief?> = dayBriefFlow.asStateFlow()

    init {
        // Apagar Tu día la quita al momento y borra lo guardado (lleva títulos del calendario).
        // Encenderlo es un toque del dueño: si hoy toca placa, sale ya, sin esperar a otra vuelta.
        scope.launch {
            settings.prefs.filterNotNull().map {
                it.dayBrief
            }.distinctUntilChanged().withIndex().collect { (index, on) ->
                if (!on) {
                    dayBriefFlow.value = null
                    // Al arrancar apagado no hay nada que borrar: se borró al apagarlo.
                    if (index > 0) dayBriefs.clear()
                } else if (index > 0) {
                    dayBriefFlow.value = dayBriefs.forHome()
                }
            }
        }
    }

    /** Ver [HomeViewModel.dismissDayBrief]. */
    fun dismissDayBrief(): () -> Unit {
        val shown = dayBriefFlow.value ?: return {}
        dayBriefFlow.value = null
        scope.launch { dayBriefs.dismiss(zonedNow(clock).toLocalDate()) }
        return {
            dayBriefFlow.value = shown
            scope.launch { dayBriefs.undismiss() }
        }
    }

    // Lo cerrado con la X: solo en memoria, porque vale para esta franja o esta repetición del evento.
    private val dismissedLater = MutableStateFlow<Set<String>>(emptySet())
    private val dismissedRoutes = MutableStateFlow<Set<String>>(emptySet())

    internal val dayLaterFlow = MutableStateFlow<DayLater?>(null)
    internal val routeFlow = MutableStateFlow<CalendarEvent?>(null)

    /** Ver [HomeViewModel.dayLater]. */
    val dayLater: StateFlow<DayLater?> = dayLaterFlow.asStateFlow()

    /** Ver [HomeViewModel.route]. */
    val route: StateFlow<CalendarEvent?> = routeFlow.asStateFlow()

    /**
     * Lee el calendario una vez, solo si hace falta: Tu día por la tarde o por la noche con su opción,
     * o la ruta con su opción y el coche elegido conectado. Sin ninguna de las dos, no pregunta nada.
     */
    suspend fun readAhead(prefs: Prefs): NowAhead {
        val zoned = zonedNow(clock)
        val nowMillis = zoned.toInstant().toEpochMilli()
        val phase = dayPhase(zoned)
        val wantsDay = prefs.dayPhasesOn() && (phase == DayPhase.AFTERNOON || phase == DayPhase.EVENING)
        val car = prefs.carDevice
        val wantsRoute = prefs.nowEnabled && prefs.nowRoute && car != null &&
            bluetoothAudio.all.value.any { it.address == car }
        if (!wantsDay && !wantsRoute) return NowAhead(null, null)
        // Hasta el final de mañana: la noche cuenta lo de mañana y la ruta mira tres horas.
        val until = zoned.toLocalDate().plusDays(2).atStartOfDay(zoned.zone).toInstant().toEpochMilli()
        val events = glanceSource.queryInstances(nowMillis - ROUTE_LATE_MILLIS, until)
        val later =
            if (wantsDay && phase != null) {
                val alarm = withContext(Dispatchers.IO) { glanceSource.nextClockAlarm()?.at }
                dayLater(phase, events, alarm, nowMillis, zoned.zone)?.takeIf { it.key !in dismissedLater.value }
            } else {
                null
            }
        val route = if (wantsRoute) routeEvent(events, nowMillis, dismissedRoutes.value) else null
        return NowAhead(later, route)
    }

    /** Ver [HomeViewModel.dismissDayLater]. */
    fun dismissDayLater(): () -> Unit {
        val shown = dayLaterFlow.value ?: return {}
        dayLaterFlow.value = null
        dismissedLater.update { it + shown.key }
        return {
            dismissedLater.update { it - shown.key }
            dayLaterFlow.value = shown
        }
    }

    /** Ver [HomeViewModel.dismissRoute]. */
    fun dismissRoute(): () -> Unit {
        val shown = routeFlow.value ?: return {}
        val key = routeKey(shown)
        routeFlow.value = null
        dismissedRoutes.update { it + key }
        return {
            dismissedRoutes.update { it - key }
            routeFlow.value = shown
        }
    }

    // Las noches cuya placa se cerró con la X, por el trigger de la escena: solo en memoria, como las
    // demás placas, porque vale para esta noche.
    private val dismissedNights = MutableStateFlow<Set<String>>(emptySet())
    internal val nightFlow = MutableStateFlow<NightPlate?>(null)

    /** Ver [HomeViewModel.night]. */
    val night: StateFlow<NightPlate?> = nightFlow.asStateFlow()

    /**
     * Lee la alarma y la batería una vez, solo en la escena Noche y con alguna de sus dos opciones: sin
     * ellas no pregunta nada. Sin sondeo: la batería no se sigue con el Inicio a la vista.
     */
    suspend fun readNight(prefs: Prefs): NightPlate? {
        val scene = this.scene.value
        val wanted = prefs.nightAlarm || prefs.nightCharge
        if (scene?.kind != SceneKind.NIGHT || !wanted || scene.trigger in dismissedNights.value) return null
        val alarm = if (prefs.nightAlarm) withContext(Dispatchers.IO) { glanceSource.nextClockAlarm() } else null
        val battery = if (prefs.nightCharge) glanceSource.batteryNow() else null
        val read =
            nightNow(
                prefs.nightAlarm,
                alarm?.at,
                prefs.nightCharge,
                battery?.percent,
                battery?.charging == true,
                clock.now()
            ) ?: return null
        return NightPlate(read, alarm?.takeIf { read.alarmAt != null }, scene.trigger)
    }

    /** Ver [HomeViewModel.dismissNight]. */
    fun dismissNight(): () -> Unit {
        val shown = nightFlow.value ?: return {}
        nightFlow.value = null
        dismissedNights.update { it + shown.trigger }
        return {
            dismissedNights.update { it - shown.trigger }
            nightFlow.value = shown
        }
    }
}
