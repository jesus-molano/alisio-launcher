package dev.jesusmolano.alisio.core.day

import dev.jesusmolano.alisio.core.ai.plainText
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.glance.WeatherKind
import dev.jesusmolano.alisio.core.glance.WeatherReading
import dev.jesusmolano.alisio.core.json.JsonException
import dev.jesusmolano.alisio.core.json.list
import dev.jesusmolano.alisio.core.json.number
import dev.jesusmolano.alisio.core.json.parseJson
import dev.jesusmolano.alisio.core.json.text
import dev.jesusmolano.alisio.core.json.toJson
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** La placa de Tu día sale a partir de esta hora: antes es de noche y no hay día que contar. */
const val DAY_BRIEF_FROM_HOUR = 6

// Como mucho estos eventos se guardan: la placa solo nombra el primero y cuenta los demás.
private const val MAX_EVENTS = 5

// La placa dura la mañana: hasta mediodía o, si se creó tarde, al menos este rato.
private val MORNING_END: LocalTime = LocalTime.NOON
private const val MIN_VISIBLE_MILLIS = 2 * 60 * 60_000L

// La alarma se nombra si suena en este plazo (la de mañana temprano, vista la tarde de antes).
private const val ALARM_WINDOW_MILLIS = 24 * 60 * 60_000L

/** Un evento de hoy tal como lo cuenta Tu día. Los de todo el día no tienen hora: [begin] no se lee. */
data class DayEvent(val title: String, val begin: Long, val allDay: Boolean)

/** El tiempo de hoy, en grados enteros. */
data class DayWeather(val kind: WeatherKind, val max: Int, val min: Int)

/**
 * Los hechos de Tu día: lo único que la placa (o, más adelante, Gemini) puede decir.
 *
 * @param events los de hoy, primero los de todo el día y luego por hora, como mucho [MAX_EVENTS].
 * @param timedCount cuántos eventos con hora quedan hoy, contados antes de recortar [events].
 * @param calendarRead si se leyó el calendario: sin permiso no se puede decir «nada en el calendario».
 */
data class DayFacts(
    val events: List<DayEvent>,
    val timedCount: Int,
    val weather: DayWeather?,
    val alarmAt: Long?,
    val calendarRead: Boolean
)

/**
 * La placa de un día, ya construida: se guarda y no se rehace aunque cambie el calendario, para que
 * no cambie a lo largo de la mañana.
 *
 * @param createdAt cuándo se construyó: de ahí sale hasta cuándo se ve ([dayBriefUntil]).
 * @param line la frase de Gemini Nano ya validada ([validDayLine]); `null` mientras sale la plantilla.
 * @param lineTries cuántas veces se ha pedido la frase hoy sin conseguirla: tope en [MAX_DAY_LINE_TRIES].
 */
data class DayBrief(
    val date: LocalDate,
    val createdAt: Long,
    val facts: DayFacts,
    val line: String? = null,
    val lineTries: Int = 0
)

/**
 * Lo que dice la plantilla, sin textos: `core` no lee recursos y `feature/home/DayBrief.kt` lo
 * escribe con `strings` y `plurals`.
 *
 * @param first el primer evento con hora; `null` sin ninguno.
 * @param allDay el título del primer evento de todo el día.
 * @param emptyCalendar el calendario se leyó y hoy no queda nada en él.
 */
data class DayBriefParts(
    val timedCount: Int,
    val first: DayEvent?,
    val allDay: String?,
    val weather: DayWeather?,
    val alarmAt: Long?,
    val emptyCalendar: Boolean
)

/**
 * Si toca construir la placa al volver al Inicio: la primera vuelta del día desde las 6:00. Se
 * compara la fecha local, no 24 horas: así un día con cambio de hora (23 o 25 h) cuenta como uno.
 */
fun shouldBuildDayBrief(now: ZonedDateTime, lastBuilt: LocalDate?): Boolean =
    now.hour >= DAY_BRIEF_FROM_HOUR && lastBuilt != now.toLocalDate()

/** Hasta cuándo se ve la placa: el mediodía de su día o, si se creó tarde, dos horas después. */
fun dayBriefUntil(brief: DayBrief, zone: ZoneId): Long {
    val noon = brief.date.atTime(MORNING_END).atZone(zone).toInstant().toEpochMilli()
    return maxOf(noon, brief.createdAt + MIN_VISIBLE_MILLIS)
}

/**
 * Si la placa se ve ahora: es la de hoy, no se ha cerrado hoy y no ha pasado su plazo. La de ayer
 * no se ve aunque su plazo de dos horas pase de medianoche.
 */
fun dayBriefVisible(now: ZonedDateTime, brief: DayBrief?, dismissedOn: LocalDate?): Boolean {
    if (brief == null) return false
    val today = now.toLocalDate()
    if (brief.date != today || dismissedOn == today) return false
    return now.toInstant().toEpochMilli() < dayBriefUntil(brief, now.zone)
}

/**
 * Los hechos de hoy con lo leído: quita los eventos rechazados, los que ya han empezado y los de
 * otro día, y deja el tiempo solo si la lectura es de hoy (la de ayer daría la máxima de ayer).
 *
 * @param events los del calendario desde [now] hasta medianoche; vacía sin permiso.
 * @param weather la última lectura guardada, solo si la pieza del tiempo está encendida.
 * @param alarmAt la próxima alarma del reloj, si la hay.
 */
fun dayFacts(
    events: List<CalendarEvent>,
    now: Long,
    zone: ZoneId,
    weather: WeatherReading?,
    alarmAt: Long?,
    calendarRead: Boolean
): DayFacts {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val midnight = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val timed =
        events.filter { !it.allDay && !it.declined && it.begin >= now && it.begin < midnight }
            .sortedBy { it.begin }
    // Los de todo el día van en UTC (de medianoche a medianoche): cuentan si cubren hoy.
    val allDay =
        events.filter { event ->
            event.allDay &&
                !event.declined &&
                utcDate(event.begin) <= today &&
                today < maxOf(utcDate(event.end), utcDate(event.begin).plusDays(1))
        }
    val kept =
        (
            allDay.map { DayEvent(it.title.trim(), it.begin, allDay = true) } +
                timed.map { DayEvent(it.title.trim(), it.begin, allDay = false) }
            )
            .take(MAX_EVENTS)
    val todayWeather =
        weather?.takeIf { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() == today }?.let { reading ->
            val max = reading.max ?: return@let null
            val min = reading.min ?: return@let null
            DayWeather(reading.kind, max.roundToInt(), min.roundToInt())
        }
    return DayFacts(
        events = kept,
        timedCount = timed.size,
        weather = todayWeather,
        alarmAt = alarmAt?.takeIf { it > now && it - now <= ALARM_WINDOW_MILLIS },
        calendarRead = calendarRead
    )
}

private fun utcDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate()

/**
 * Las partes de la plantilla, o `null` si no hay nada que contar (ni eventos, ni tiempo, ni alarma):
 * entonces no sale la placa. «Nada en el calendario» solo acompaña a otra cosa.
 */
fun dayBriefParts(facts: DayFacts): DayBriefParts? {
    val first = facts.events.firstOrNull { !it.allDay }
    val allDay = facts.events.firstOrNull { it.allDay }
    if (first == null && allDay == null && facts.weather == null && facts.alarmAt == null) return null
    return DayBriefParts(
        timedCount = facts.timedCount,
        first = first,
        allDay = allDay?.title,
        weather = facts.weather,
        alarmAt = facts.alarmAt,
        emptyCalendar = facts.calendarRead && first == null && allDay == null
    )
}

/**
 * Veces que se pide a Nano la frase de un día sin conseguirla (fallo o frase rechazada). Cada vuelta
 * al Inicio es como mucho una petición; así un día con AICore ocupado no gasta batería en cada vuelta.
 */
const val MAX_DAY_LINE_TRIES = 2

// La frase cabe en los tres renglones de la placa; más larga, Nano se ha ido del encargo.
private const val DAY_LINE_MAX_CHARS = 160
private const val DAY_LINE_MAX_WORDS = 25

// Los títulos van cortos al prompt: la frase no los copia enteros y el contexto de Nano es pequeño.
private const val PROMPT_TITLE_CHARS = 40

private val PromptTime: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val PromptDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val LineTime = Regex("""(\d{1,2})[:.](\d{2})""")
private val Digits = Regex("""\d+""")

/**
 * Si al volver al Inicio toca pedir a Nano la frase de [brief]: aún no la tiene, no se ha agotado
 * [MAX_DAY_LINE_TRIES] y hay algo que contar (sin plantilla tampoco hay placa).
 */
fun wantsDayLine(brief: DayBrief): Boolean =
    brief.line == null && brief.lineTries < MAX_DAY_LINE_TRIES && dayBriefParts(brief.facts) != null

/**
 * Los hechos tal como van al prompt, uno por renglón; el primero es la fecha. [validDayLine] lee de
 * aquí las horas y cifras permitidas, sin ese primero: lo que Nano no ha visto no puede decirlo. Las horas van en 24 h; sin permiso de
 * calendario no se nombran los eventos, para que no diga «nada en el calendario» sin haberlo leído.
 */
private fun dayFactLines(facts: DayFacts, date: LocalDate, zone: ZoneId): List<String> = buildList {
    add("- Today: ${date.format(PromptDay)}")
    if (facts.calendarRead) {
        val events =
            facts.events.joinToString("; ") { event ->
                // Un salto o un «;» en el título partiría la lista de hechos.
                val title = event.title.replace(Regex("""[\s;]+"""), " ").trim().take(PROMPT_TITLE_CHARS)
                    .ifEmpty { "(untitled)" }
                if (event.allDay) "all day: $title" else "${promptTime(event.begin, zone)} $title"
            }
        add("- Events: ${events.ifEmpty { "none" }}")
        if (facts.timedCount > 0) add("- Events with a time still to come today: ${facts.timedCount}")
    }
    facts.weather?.let {
        val kind = it.kind.name.lowercase(Locale.ROOT).replace('_', ' ')
        add("- Weather: $kind, max ${it.max}, min ${it.min} (degrees)")
    }
    facts.alarmAt?.let { at ->
        val day = if (Instant.ofEpochMilli(at).atZone(zone).toLocalDate() == date) "today" else "tomorrow"
        add("- Next alarm: $day ${promptTime(at, zone)}")
    }
}

private fun promptTime(at: Long, zone: ZoneId): String = Instant.ofEpochMilli(at).atZone(zone).format(PromptTime)

/**
 * El prompt de la frase de Tu día (docs/PLAN.md §8, G4m): una frase corta en [language] que solo usa
 * [facts]. Va con temperatura baja ([dev.jesusmolano.alisio.core.ai.GeminiTask.DAY_BRIEF]); lo que
 * devuelve se comprueba con [validDayLine] antes de enseñarlo.
 */
fun dayBriefPrompt(facts: DayFacts, date: LocalDate, zone: ZoneId, language: String): String = buildString {
    append("Write one short sentence (max $DAY_LINE_MAX_WORDS words) in the language with code '")
    append(language)
    append("' that tells the phone's owner what their day looks like. Use only the facts below; add ")
    append("nothing else. Write times exactly as given. No greeting, no question, no emoji, no markdown.\n")
    append("Facts:\n")
    append(dayFactLines(facts, date, zone).joinToString("\n"))
}

/**
 * La frase de Nano lista para la placa, o `null` si no vale y debe quedarse la plantilla: vacía, de
 * más de un renglón útil o de 160 caracteres, con una pregunta, o con una hora o una cifra que no está
 * en los hechos del prompt ([dayFactLines]). Las horas se comparan sin el cero de delante («7:00» vale
 * por «07:00»). Nano a veces repite el formato de los hechos: se quitan la viñeta y las comillas.
 */
fun validDayLine(text: String, facts: DayFacts, date: LocalDate, zone: ZoneId): String? {
    val line =
        plainText(text).lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
            ?.removePrefix("• ")?.trim()?.trim('"', '«', '»', '“', '”')?.trim()
    if (line.isNullOrEmpty() || line.length > DAY_LINE_MAX_CHARS || '?' in line || '¿' in line) return null
    // Sin el renglón de la fecha: el día del mes («Today: Saturday 12 December») dejaría pasar unos
    // «12 grados» inventados justo ese día. La frase no necesita repetir la fecha.
    val known = dayFactLines(facts, date, zone).drop(1).joinToString("\n")
    val times = LineTime.findAll(known).map(::timeKey).toSet()
    if (LineTime.findAll(line).any { timeKey(it) !in times }) return null
    val numbers = Digits.findAll(known).map { numberKey(it.value) }.toSet()
    if (Digits.findAll(line).any { numberKey(it.value) !in numbers }) return null
    return line
}

private fun timeKey(match: MatchResult): String = "${numberKey(match.groupValues[1])}:${match.groupValues[2]}"

private fun numberKey(digits: String): String = digits.trimStart('0').ifEmpty { "0" }

/** La placa en texto, para guardarla en disco (`DayBriefRepository`). */
fun dayBriefToJson(brief: DayBrief): String = toJson(
    mapOf(
        "date" to brief.date.toString(),
        "createdAt" to brief.createdAt,
        "line" to brief.line,
        "lineTries" to brief.lineTries,
        "timedCount" to brief.facts.timedCount,
        "calendarRead" to brief.facts.calendarRead,
        "alarmAt" to brief.facts.alarmAt,
        "weather" to
            brief.facts.weather?.let {
                mapOf("kind" to it.kind.name, "max" to it.max, "min" to it.min)
            },
        "events" to
            brief.facts.events.map {
                mapOf("title" to it.title, "begin" to it.begin, "allDay" to it.allDay)
            }
    )
)

/**
 * La placa guardada con [dayBriefToJson], o `null` si el texto no se entiende (una versión vieja o
 * un archivo roto): entonces se construye otra.
 */
fun dayBriefFromJson(text: String): DayBrief? = try {
    val root = parseJson(text) as? Map<*, *>
    root?.let { map ->
        val date = LocalDate.parse(map.text("date") ?: return null)
        val weather =
            (map["weather"] as? Map<*, *>)?.let { w ->
                DayWeather(
                    kind = WeatherKind.valueOf(w.text("kind") ?: return null),
                    max = w.number("max")?.toInt() ?: return null,
                    min = w.number("min")?.toInt() ?: return null
                )
            }
        val events =
            map.list("events").orEmpty().map { item ->
                val event = item as? Map<*, *> ?: return null
                DayEvent(
                    title = event.text("title") ?: return null,
                    begin = event.number("begin")?.toLong() ?: return null,
                    allDay = event["allDay"] == true
                )
            }
        DayBrief(
            date = date,
            createdAt = map.number("createdAt")?.toLong() ?: return null,
            facts =
                DayFacts(
                    events = events,
                    timedCount = map.number("timedCount")?.toInt() ?: 0,
                    weather = weather,
                    alarmAt = map.number("alarmAt")?.toLong(),
                    calendarRead = map["calendarRead"] == true
                ),
            line = map.text("line")?.takeIf { it.isNotBlank() },
            lineTries = map.number("lineTries")?.toInt() ?: 0
        )
    }
} catch (e: JsonException) {
    null
} catch (e: IllegalArgumentException) {
    // Una fecha o un tipo de tiempo que ya no existe.
    null
} catch (e: java.time.DateTimeException) {
    null
}
