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

private enum class VerbKind { Event, Reminder, Alarm }

/** Palabras con las que empieza una orden. [namesEvent]: la propia palabra forma parte del título. */
private class Verb(val words: List<String>, val kind: VerbKind, val namesEvent: Boolean = false)

// Las frases largas van antes que las cortas que contienen: «crear evento» antes que «evento».
private val VERBS =
    listOf(
        Verb(listOf("crear", "evento"), VerbKind.Event),
        Verb(listOf("nuevo", "evento"), VerbKind.Event),
        Verb(listOf("create", "event"), VerbKind.Event),
        Verb(listOf("new", "event"), VerbKind.Event),
        Verb(listOf("add", "event"), VerbKind.Event),
        Verb(listOf("evento"), VerbKind.Event),
        Verb(listOf("event"), VerbKind.Event),
        Verb(listOf("cita"), VerbKind.Event, namesEvent = true),
        Verb(listOf("appointment"), VerbKind.Event, namesEvent = true),
        Verb(listOf("meeting"), VerbKind.Event, namesEvent = true),
        Verb(listOf("remind", "me"), VerbKind.Reminder),
        Verb(listOf("reminder"), VerbKind.Reminder),
        Verb(listOf("recuerdame"), VerbKind.Reminder),
        Verb(listOf("recordar"), VerbKind.Reminder),
        Verb(listOf("recordatorio"), VerbKind.Reminder),
        Verb(listOf("alarma"), VerbKind.Alarm),
        Verb(listOf("alarm"), VerbKind.Alarm),
        Verb(listOf("despertador"), VerbKind.Alarm)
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
    return when (verb?.kind) {
        null -> {
            if (day == null || time == null || title == null) return null
            AgendaCommand.Event(day.date, time.time.localTime, title, time.time.strong)
        }

        VerbKind.Event -> {
            val name = title ?: return null
            when {
                time != null -> AgendaCommand.Event(
                    day?.date ?: nextOccurrence(time.time, now),
                    time.time.localTime,
                    name,
                    true
                )

                day != null -> AgendaCommand.Event(day.date, null, name, true)

                else -> null
            }
        }

        VerbKind.Alarm -> {
            // Quien escribe «alarma» quiere el reloj, nunca un evento: si el día no es la próxima vez
            // que llega esa hora, el reloj no puede cumplirlo y la barra no ofrece nada.
            val clock = time ?: return null
            if (day != null && day.date != nextOccurrence(clock.time, now)) return null
            // Sin etiqueta ni día («alarma 7:30») es de parseClockCommand. Con día («alarma mañana
            // 7:30») parseClockCommand no la lee, así que la agenda la da con la etiqueta vacía.
            if (title == null && day == null) return null
            AgendaCommand.Alarm(clock.time.hour, clock.time.minute, title.orEmpty(), day?.date)
        }

        VerbKind.Reminder -> {
            val label = title ?: return null
            if (time == null) {
                // Un recordatorio con día y sin hora solo puede ser un evento de todo el día.
                return day?.let { AgendaCommand.Event(it.date, null, label, true) }
            }
            val next = nextOccurrence(time.time, now)
            if (day == null || day.date == next) {
                AgendaCommand.Alarm(time.time.hour, time.time.minute, label, day?.date)
            } else {
                AgendaCommand.Event(day.date, time.time.localTime, label, true)
            }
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
