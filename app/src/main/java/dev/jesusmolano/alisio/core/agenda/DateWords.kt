package dev.jesusmolano.alisio.core.agenda

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Fecha encontrada y el tramo de palabras `[start, end)` que ocupa. */
internal data class DayMatch(val date: LocalDate, val start: Int, val end: Int)

// Las frases largas van antes que las cortas que contienen: «pasado mañana» antes que «mañana».
private val RELATIVE_DAYS =
    listOf(
        listOf("pasado", "manana") to 2L,
        listOf("the", "day", "after", "tomorrow") to 2L,
        listOf("day", "after", "tomorrow") to 2L,
        listOf("esta", "manana") to 0L,
        listOf("esta", "noche") to 0L,
        listOf("hoy") to 0L,
        listOf("today") to 0L,
        listOf("tonight") to 0L,
        listOf("manana") to 1L,
        listOf("tomorrow") to 1L
    )

private val WEEKDAYS =
    mapOf(
        "lunes" to DayOfWeek.MONDAY,
        "martes" to DayOfWeek.TUESDAY,
        "miercoles" to DayOfWeek.WEDNESDAY,
        "jueves" to DayOfWeek.THURSDAY,
        "viernes" to DayOfWeek.FRIDAY,
        "sabado" to DayOfWeek.SATURDAY,
        "domingo" to DayOfWeek.SUNDAY,
        "monday" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY
    )

private val MONTHS: Map<String, Int> =
    buildMap {
        val spanish =
            listOf(
                "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre",
                "noviembre", "diciembre"
            )
        val english =
            listOf(
                "january", "february", "march", "april", "may", "june", "july", "august", "september", "october",
                "november", "december"
            )
        val short = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
        val shortEnglish = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
        for (month in 1..12) {
            put(spanish[month - 1], month)
            put(english[month - 1], month)
            put(short[month - 1], month)
            put(shortEnglish[month - 1], month)
        }
        put("setiembre", 9)
        put("sept", 9)
    }

// Palabras que pueden ir delante de una fecha sin cambiarla: «el lunes», «el próximo martes»,
// «on the 12th», «el día 5». Siempre se lee la siguiente fecha, así que «este» y «próximo» valen igual.
private val DAY_PREFIXES = setOf("el", "este", "proximo", "next", "this", "on", "the", "dia")
private const val MAX_PREFIXES = 3

// Palabras de enlace entre el día y el mes o el año: «12 de enero de 2027», «12th of january».
private val DATE_LINKS = setOf("de", "of")

private val DAY_NUMBER = Regex("""^(\d{1,2})(st|nd|rd|th)?$""")
private val YEAR = Regex("""^\d{4}$""")
private val SLASH_DATE = Regex("""^(\d{1,2})/(\d{1,2})(?:/(\d{4}|\d{2}))?$""")

// Un 29 de febrero sin año puede tardar hasta 8 años en volver.
private const val YEARS_AHEAD = 8
private const val MONTHS_AHEAD = 12L

/**
 * Lee un texto que entero es una fecha y devuelve el día al que se refiere, contando desde [today].
 * Entiende español e inglés, con o sin tildes: «mañana», «manana», «pasado mañana», «miércoles»,
 * «el 12», «12 de enero», «jan 12th», «12/1». Siempre elige la próxima fecha que encaja, nunca una
 * pasada, salvo que el año venga escrito. Devuelve `null` si sobra algo o la fecha no existe.
 */
fun parseDay(text: String, today: LocalDate): LocalDate? {
    val words = agendaWords(text)
    val match = matchDayAt(words, 0, today) ?: return null
    return match.date.takeIf { match.end == words.size }
}

/** Busca la primera fecha dentro de [words] (ya pasadas por [cleanWord]) desde [from]. */
internal fun findDay(words: List<String>, today: LocalDate, from: Int = 0): DayMatch? =
    (from until words.size).firstNotNullOfOrNull { matchDayAt(words, it, today) }

internal fun matchDayAt(words: List<String>, at: Int, today: LocalDate): DayMatch? {
    relativeDayAt(words, at, today)?.let { return it }
    var index = at
    while (index - at < MAX_PREFIXES && words.getOrNull(index) in DAY_PREFIXES) index++
    val word = words.getOrNull(index) ?: return null
    WEEKDAYS[word]?.let { return DayMatch(nextWeekday(today, it), at, index + 1) }
    calendarDateAt(words, index, today)?.let { (date, end) -> return DayMatch(date, at, end) }
    val number = DAY_NUMBER.matchEntire(word) ?: return null
    // Un número suelto es una hora o una cantidad: como día del mes necesita «el», «the» o «12th».
    if (index == at && number.groupValues[2].isEmpty()) return null
    val date = dayOfMonth(number.groupValues[1].toInt(), today) ?: return null
    return DayMatch(date, at, index + 1)
}

private fun relativeDayAt(words: List<String>, at: Int, today: LocalDate): DayMatch? {
    val (phrase, offset) = RELATIVE_DAYS.firstOrNull { words.startsWith(it.first, at) } ?: return null
    // En «9 de la mañana» o «por la mañana», «mañana» es la franja de la hora, no el día siguiente.
    if (phrase == listOf("manana") && words.getOrNull(at - 1) == "la") return null
    return DayMatch(today.plusDays(offset), at, at + phrase.size)
}

/** El próximo [day] después de hoy: si hoy es lunes, «lunes» es dentro de una semana. */
private fun nextWeekday(today: LocalDate, day: DayOfWeek): LocalDate {
    val ahead = (day.value - today.dayOfWeek.value + 7) % 7
    return today.plusDays(if (ahead == 0) 7L else ahead.toLong())
}

/** «12 de enero», «12 enero 2027», «jan 12th», «january 12, 2027» o «12/1/27», y dónde acaba. */
private fun calendarDateAt(words: List<String>, at: Int, today: LocalDate): Pair<LocalDate, Int>? {
    val word = words[at]
    SLASH_DATE.matchEntire(word)?.let { slash ->
        val year = slash.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
        val date = dateInYear(slash.groupValues[1].toInt(), slash.groupValues[2].toInt(), year, today)
        return date?.let { it to at + 1 }
    }
    MONTHS[word]?.let { month ->
        val number = words.getOrNull(at + 1)?.let(DAY_NUMBER::matchEntire) ?: return null
        val (year, end) = yearAt(words, at + 2)
        val date = dateInYear(number.groupValues[1].toInt(), month, year, today) ?: return null
        return date to end
    }
    val number = DAY_NUMBER.matchEntire(word) ?: return null
    var index = at + 1
    if (words.getOrNull(index) in DATE_LINKS) index++
    val month = MONTHS[words.getOrNull(index)] ?: return null
    val (year, end) = yearAt(words, index + 1)
    val date = dateInYear(number.groupValues[1].toInt(), month, year, today) ?: return null
    return date to end
}

/** Año opcional tras el mes («2027» o «de 2027») y dónde acaba; sin año, acaba en [at]. */
private fun yearAt(words: List<String>, at: Int): Pair<Int?, Int> {
    val linked = words.getOrNull(at) in DATE_LINKS
    val index = if (linked) at + 1 else at
    val year = words.getOrNull(index)?.takeIf(YEAR::matches)?.toInt() ?: return null to at
    return year to index + 1
}

/** Con año, esa fecha aunque ya haya pasado; sin año, la próxima vez que llega desde [today]. */
private fun dateInYear(day: Int, month: Int, year: Int?, today: LocalDate): LocalDate? {
    if (year != null) return dateOrNull(year, month, day)
    return (today.year..today.year + YEARS_AHEAD).firstNotNullOfOrNull { candidate ->
        dateOrNull(candidate, month, day)?.takeIf { !it.isBefore(today) }
    }
}

/** «El 12»: este mes, o el primero que viene que tenga ese día y no haya pasado. */
private fun dayOfMonth(day: Int, today: LocalDate): LocalDate? {
    if (day !in 1..31) return null
    val start = YearMonth.from(today)
    return (0..MONTHS_AHEAD).firstNotNullOfOrNull { ahead ->
        val month = start.plusMonths(ahead)
        if (day > month.lengthOfMonth()) return@firstNotNullOfOrNull null
        month.atDay(day).takeIf { !it.isBefore(today) }
    }
}

// LocalDate.of lanza DateTimeException con fechas que no existen, como el 31 de febrero.
private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? =
    runCatching { LocalDate.of(year, month, day) }.getOrNull()
