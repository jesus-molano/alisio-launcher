package dev.jesusmolano.alisio.core.agenda

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Lo que la barra entiende como algo para la agenda. */
sealed interface AgendaCommand {
    /**
     * Evento del calendario. Sin [time] es de todo el día. [strong] dice si quien escribe lo pidió
     * claramente (con un verbo o con una hora marcada); si es débil, la barra no debe dejarlo como
     * Enter cuando hay otros resultados.
     */
    data class Event(val date: LocalDate, val time: LocalTime?, val title: String, val strong: Boolean) :
        AgendaCommand

    /**
     * Alarma con etiqueta, en formato de 24 horas. [date] es el día que se escribió, si se escribió;
     * siempre coincide con la próxima vez que llega esa hora, porque el reloj no acepta una fecha.
     * [label] está vacía si no se escribió ninguna («alarma mañana 7:30»).
     */
    data class Alarm(val hour: Int, val minute: Int, val label: String, val date: LocalDate? = null) :
        AgendaCommand
}

/**
 * Qué pide una orden para la agenda. Lo comparten [parseAgenda] y quien lea órdenes por otra vía
 * (Gemini Nano), para que las dos sigan la misma regla en [agendaFor].
 */
internal enum class AgendaKind { Event, Reminder, Alarm }

/** Palabras con las que empieza una orden. [namesEvent]: la propia palabra forma parte del título. */
private class Verb(val words: List<String>, val kind: AgendaKind, val namesEvent: Boolean = false)

// Las frases largas van antes que las cortas que contienen: «crear evento» antes que «evento».
private val VERBS =
    listOf(
        Verb(listOf("crear", "evento"), AgendaKind.Event),
        Verb(listOf("nuevo", "evento"), AgendaKind.Event),
        Verb(listOf("create", "event"), AgendaKind.Event),
        Verb(listOf("new", "event"), AgendaKind.Event),
        Verb(listOf("add", "event"), AgendaKind.Event),
        Verb(listOf("evento"), AgendaKind.Event),
        Verb(listOf("event"), AgendaKind.Event),
        Verb(listOf("cita"), AgendaKind.Event, namesEvent = true),
        Verb(listOf("appointment"), AgendaKind.Event, namesEvent = true),
        Verb(listOf("meeting"), AgendaKind.Event, namesEvent = true),
        Verb(listOf("remind", "me"), AgendaKind.Reminder),
        Verb(listOf("reminder"), AgendaKind.Reminder),
        Verb(listOf("recuerdame"), AgendaKind.Reminder),
        Verb(listOf("recordar"), AgendaKind.Reminder),
        Verb(listOf("recordatorio"), AgendaKind.Reminder),
        Verb(listOf("alarma"), AgendaKind.Alarm),
        Verb(listOf("alarm"), AgendaKind.Alarm),
        Verb(listOf("despertador"), AgendaKind.Alarm)
    )

// Respuestas en línea que van antes en la cadena de la barra. Con una fecha detrás («días hasta 25
// dic») parecerían un evento llamado «días hasta»; la agenda no debe quitárselas.
private val INLINE_ANSWERS =
    listOf(
        listOf("dias", "hasta"),
        listOf("days", "until"),
        listOf("days", "till"),
        listOf("hora", "en"),
        listOf("time", "in")
    )

// Enlaces que sobran al quitar la fecha y la hora: «remind me to buy bread», «recordar que…»,
// «dentista el», «cena y».
private val TITLE_LEADS = setOf("to", "que", "de", "para", "about", "of")
private val TITLE_TAILS = setOf("a", "at", "on", "el", "de", "para", "y", "and", "the", "to", "en", "in")

/**
 * Lee «mañana 9 dentista», «dentista el lunes a las 9:30», «remind me bread at 6pm» o «alarma 7:30
 * gimnasio» en español o inglés, con o sin tildes. Sin verbo hace falta fecha, hora y un título con
 * letras, para no robar búsquedas como «12 café» o «la casa de papel 3». Un recordatorio para otro
 * día que no es la próxima vez que llega esa hora pasa a evento, porque el reloj no admite fecha; una
 * alarma para ese día no da nada.
 * [now] lo inyecta quien llama, en la zona del sistema.
 */
fun parseAgenda(input: String, now: ZonedDateTime): AgendaCommand? {
    val original = splitWords(input).filter { cleanWord(it).isNotEmpty() }
    val words = original.map(::cleanWord)
    if (words.isEmpty() || INLINE_ANSWERS.any { words.startsWith(it, 0) }) return null
    val verb = VERBS.firstOrNull { words.startsWith(it.words, 0) }
    val start = verb?.words?.size ?: 0
    val today = now.toLocalDate()
    // La fecha se busca antes que la hora: así un número suelto nunca tapa «el 12» o «12 de enero»,
    // y DateWords ya deja «de la mañana» para la hora.
    val day = findDay(words, today, start)
    val masked = words.mapIndexed { index, word -> if (day != null && index in day.start until day.end) "" else word }
    val time = findTimeOfDay(masked, start)
    // «cita», «appointment» y «meeting» también nombran el evento: «cita médico» se queda entera.
    val titleStart = if (verb?.namesEvent == true) 0 else start
    val title =
        title(
            original.indices
                .filter { it >= titleStart }
                .filterNot { day != null && it in day.start until day.end }
                .filterNot { time != null && it in time.start until time.end }
                .map { original[it] }
        )
    val kind = verb?.kind
    if (kind == null) {
        if (day == null || time == null || title == null) return null
        return AgendaCommand.Event(day.date, time.time.localTime, title, time.time.strong)
    }
    // Sin etiqueta ni día («alarma 7:30») es de parseClockCommand, y la barra no debe dar dos filas
    // para lo mismo. Con día («alarma mañana 7:30») parseClockCommand no la lee, así que la agenda la
    // da con la etiqueta vacía.
    if (kind == AgendaKind.Alarm && title == null && day == null) return null
    return agendaFor(kind, day?.date, time?.time, title, now)
}

/**
 * Convierte una orden ya leída (qué pide, día, hora y título) en lo que el teléfono puede hacer, con
 * las reglas del reloj: un recordatorio para un día que no es la próxima vez que llega esa hora pasa a
 * evento, y una alarma para ese día no da nada. Devuelve `null` si falta lo imprescindible (título en
 * un evento o recordatorio, hora en una alarma).
 */
internal fun agendaFor(
    kind: AgendaKind,
    day: LocalDate?,
    time: TimeOfDay?,
    title: String?,
    now: ZonedDateTime
): AgendaCommand? = when (kind) {
    AgendaKind.Event -> {
        val name = title ?: return null
        when {
            time != null -> AgendaCommand.Event(day ?: nextOccurrence(time, now), time.localTime, name, true)
            day != null -> AgendaCommand.Event(day, null, name, true)
            else -> null
        }
    }

    AgendaKind.Alarm -> {
        // Quien pide una alarma quiere el reloj, nunca un evento: si el día no es la próxima vez
        // que llega esa hora, el reloj no puede cumplirlo y no se ofrece nada.
        val clock = time ?: return null
        if (day != null && day != nextOccurrence(clock, now)) return null
        AgendaCommand.Alarm(clock.hour, clock.minute, title.orEmpty(), day)
    }

    AgendaKind.Reminder -> {
        val label = title ?: return null
        when {
            // Un recordatorio con día y sin hora solo puede ser un evento de todo el día.
            time == null -> day?.let { AgendaCommand.Event(it, null, label, true) }

            day == null || day == nextOccurrence(
                time,
                now
            ) -> AgendaCommand.Alarm(time.hour, time.minute, label, day)

            else -> AgendaCommand.Event(day, time.localTime, label, true)
        }
    }
}

/**
 * Si la fila de la agenda se queda Enter. Un evento débil (la hora es un número suelto) cede ante
 * cualquier resultado: «mañana 9 dentista» no debe quitarle Enter a una app que se llame así.
 */
fun agendaTakesEnter(strong: Boolean, hasResults: Boolean): Boolean = strong || !hasResults

/** Día en que suena una alarma a esa hora: hoy si aún no ha llegado, si no, mañana. */
private fun nextOccurrence(time: TimeOfDay, now: ZonedDateTime): LocalDate {
    val today = now.toLocalDate()
    return if (time.localTime.isAfter(now.toLocalTime())) today else today.plusDays(1)
}

/** Día en que sonará la alarma: el reloj la pone siempre en la próxima vez que llega esa hora. */
fun AgendaCommand.Alarm.ringsOn(now: ZonedDateTime): LocalDate =
    nextOccurrence(TimeOfDay(hour, minute, strong = true), now)

/** Une las palabras que quedan, sin enlaces sueltos en los bordes, y pone la primera en mayúscula. */
private fun title(words: List<String>): String? {
    val clean = words.map(::trimEdges)
    var first = 0
    var last = clean.size
    while (first < last && cleanWord(clean[first]) in TITLE_LEADS) first++
    while (last > first && cleanWord(clean[last - 1]) in TITLE_TAILS) last--
    val text = clean.subList(first, last).filter { it.isNotEmpty() }.joinToString(" ")
    return if (text.any(Char::isLetter)) capitalized(text) else null
}

private fun capitalized(text: String): String = text.replaceFirstChar { it.titlecase(Locale.ROOT) }

/** Cómo se dice el día de un evento si está cerca: hoy, mañana o pasado mañana. */
enum class RelativeDay { Today, Tomorrow, DayAfterTomorrow }

/** Día relativo a [today], o `null` si es otro día o ya pasó. */
fun relativeDay(date: LocalDate, today: LocalDate): RelativeDay? = when (ChronoUnit.DAYS.between(today, date)) {
    0L -> RelativeDay.Today
    1L -> RelativeDay.Tomorrow
    2L -> RelativeDay.DayAfterTomorrow
    else -> null
}

/**
 * Inicio del evento en [zone]. Se calcula con ZonedDateTime y no sumando milisegundos, para que un
 * evento tras el cambio de hora siga a su hora local.
 */
fun AgendaCommand.Event.begin(zone: ZoneId): ZonedDateTime = date.atTime(time ?: LocalTime.MIDNIGHT).atZone(zone)

/** Fin del evento: una hora después, o el día siguiente a las 0 si es de todo el día. */
fun AgendaCommand.Event.end(zone: ZoneId): ZonedDateTime =
    if (time == null) date.plusDays(1).atStartOfDay(zone) else begin(zone).plusHours(1)

/** Si el evento ya empezó (o, si es de todo el día, si ese día ya pasó). */
fun AgendaCommand.Event.isPast(now: ZonedDateTime): Boolean =
    if (time == null) date.isBefore(now.toLocalDate()) else begin(now.zone).isBefore(now)
