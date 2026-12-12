package dev.jesusmolano.alisio.data.day

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.jesusmolano.alisio.core.day.DayBrief
import dev.jesusmolano.alisio.core.day.dayBriefFromJson
import dev.jesusmolano.alisio.core.day.dayBriefParts
import dev.jesusmolano.alisio.core.day.dayBriefToJson
import dev.jesusmolano.alisio.core.day.dayBriefVisible
import dev.jesusmolano.alisio.core.day.dayFacts
import dev.jesusmolano.alisio.core.day.shouldBuildDayBrief
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.glance.GlanceRepository
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

// Archivo propio y no Prefs: la placa lleva títulos del calendario, que no deben viajar en la copia
// de la configuración, y DEVICE_KEYS solo sabe conservar interruptores (AlisioSettings.load).
private val Context.dayBriefStore by preferencesDataStore("day_brief")

private const val TAG = "DayBriefRepository"

// Lo que se espera al tiempo caducado al construir la placa; quien llama pone además su propio tope.
private const val WEATHER_WAIT_MILLIS = 1_200L

/** Lo guardado de Tu día: la placa de hoy, si ya se construyó, y el último día en que se cerró. */
class StoredDayBrief(val brief: DayBrief?, val dismissedOn: LocalDate?)

/**
 * La placa de Tu día, en disco: se construye una vez al día y se conserva aunque el proceso muera,
 * para que no cambie a lo largo de la mañana ni vuelva tras cerrarla. Apagar Tu día la borra
 * ([clear]). `allowBackup` está apagado: no sale del teléfono. Nada corre en segundo plano: solo
 * [forHome], al volver al Inicio, y [saveLine] con la frase de Gemini pedida en esa vuelta.
 */
class DayBriefRepository(context: Context, private val glance: GlanceRepository, private val clock: Clock) {
    private val store = context.applicationContext.dayBriefStore

    /**
     * La placa que toca enseñar al volver al Inicio, o `null` (antes de las 6:00, cerrada hoy,
     * pasada la mañana o sin nada que contar). La primera vuelta del día la construye con el
     * calendario de hoy, el tiempo y la alarma, y la guarda; las demás leen la guardada.
     */
    suspend fun forHome(): DayBrief? {
        val now = Instant.ofEpochMilli(clock.now()).atZone(ZoneId.systemDefault())
        val stored = load()
        val saved = stored.brief?.takeIf { it.date == now.toLocalDate() }
        val calendar = glance.canReadCalendar()
        // Hecha sin permiso de calendario (solo tiempo y alarma) y concedido después: se rehace con él
        // en esta vuelta, con su hora de creación, para que dure lo mismo.
        val rebuild = saved != null && !saved.facts.calendarRead && calendar
        val brief =
            if (shouldBuildDayBrief(now, stored.brief?.date) || rebuild) {
                build(now, saved?.createdAt ?: now.toInstant().toEpochMilli(), calendar).also { save(it) }
            } else {
                saved
            }
        return brief?.takeIf { dayBriefVisible(now, it, stored.dismissedOn) && dayBriefParts(it.facts) != null }
    }

    private suspend fun build(now: ZonedDateTime, createdAt: Long, calendar: Boolean): DayBrief {
        val today = now.toLocalDate()
        val zone = now.zone
        // Desde el principio del día local: los eventos de todo el día van en UTC y, en zonas al oeste,
        // empiezan antes de ahora. Los de hora ya empezados los quita dayFacts.
        val events =
            glance.queryInstances(
                today.atStartOfDay(zone).toInstant().toEpochMilli(),
                today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            )
        val weather = glance.todayWeather(WEATHER_WAIT_MILLIS)
        val alarm = glance.nextClockAlarm()?.at
        return DayBrief(
            today,
            createdAt,
            dayFacts(events, now.toInstant().toEpochMilli(), zone, weather, alarm, calendarRead = calendar)
        )
    }

    suspend fun load(): StoredDayBrief {
        val stored = store.data.catch { emit(emptyPreferences()) }.first()
        return StoredDayBrief(
            brief = stored[BRIEF]?.let(::dayBriefFromJson),
            dismissedOn = stored[DISMISSED_ON]?.let(LocalDate::ofEpochDay)
        )
    }

    private suspend fun save(brief: DayBrief) = write { it[BRIEF] = dayBriefToJson(brief) }

    /**
     * Guarda lo que salió de pedir a Nano la frase de [asked]: la frase validada, o `null` con un
     * intento más gastado ([counted]). Se lee al volver al Inicio, nunca sustituye la placa a la vista.
     * Si entretanto la placa se rehízo (otro día, o el calendario concedido), no se toca: la frase
     * contaría hechos que ya no son los suyos.
     */
    suspend fun saveLine(asked: DayBrief, line: String?, counted: Boolean) = write { prefs ->
        val stored = prefs[BRIEF]?.let(::dayBriefFromJson) ?: return@write
        if (stored.date != asked.date || stored.createdAt != asked.createdAt || stored.facts != asked.facts) {
            return@write
        }
        val updated =
            when {
                line != null -> stored.copy(line = line)
                counted -> stored.copy(lineTries = stored.lineTries + 1)
                else -> return@write
            }
        prefs[BRIEF] = dayBriefToJson(updated)
    }

    /** «Ocultar hasta mañana». */
    suspend fun dismiss(day: LocalDate) = write { it[DISMISSED_ON] = day.toEpochDay() }

    /** Deshace [dismiss]: la placa vuelve hoy. */
    suspend fun undismiss() = write { it.remove(DISMISSED_ON) }

    /** Tu día apagado: no queda nada del calendario en disco. */
    suspend fun clear() = write { it.clear() }

    private suspend fun write(change: (MutablePreferences) -> Unit) {
        try {
            store.edit(change)
        } catch (e: IOException) {
            // Sin disco la placa se rehará en la próxima vuelta: no hay nada más que hacer.
            Log.w(TAG, "No se ha podido guardar Tu día", e)
        }
    }

    private companion object {
        val BRIEF = stringPreferencesKey("brief")
        val DISMISSED_ON = longPreferencesKey("dismissed_on")
    }
}
