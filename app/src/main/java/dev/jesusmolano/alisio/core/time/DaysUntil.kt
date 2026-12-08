package dev.jesusmolano.alisio.core.time

import dev.jesusmolano.alisio.core.text.normalize
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit

/**
 * Respuesta a «días hasta 25 dic»: la fecha resuelta y los días que faltan desde hoy. [days] es 0 si
 * la fecha es hoy y negativo solo si se escribió un año ya pasado («días hasta 1/1/2020»).
 */
data class DaysUntil(val date: LocalDate, val days: Long)

// Frases que piden la cuenta. Sin una de ellas no hay respuesta: «lunes» o «25 dic» solos son
// búsquedas normales (o, con E5, un evento de agenda).
private val PREFIX =
    Regex(
        """^(?:cuantos dias (?:faltan |quedan )?(?:hasta|para)|dias (?:hasta|para)|faltan cuantos dias para|""" +
            """how many days (?:until|till|to|left until)|days (?:until|till|to|left until))\s+(.+)$"""
    )

// Artículos que pueden ir delante de la fecha: «días hasta el viernes», «days until the 25th».
private val ARTICLE = Regex("""^(?:el|la|the)\s+""")

/**
 * Lee «días hasta 25 dic», «cuántos días faltan para navidad» o «days until friday» y cuenta los
 * días desde [today]. Sin año, toma la siguiente vez que llega esa fecha (hoy cuenta como 0), así
 * que en diciembre «días hasta 6 ene» ya es el año que viene. Devuelve `null` si no es esa pregunta
 * o la fecha no existe («31 feb»).
 */
fun daysUntil(input: String, today: LocalDate): DaysUntil? {
    val text = normalize(input).replace(Regex("""[¿?¡!]"""), "").replace(Regex("""\s+"""), " ").trim()
    val target = PREFIX.matchEntire(text)?.groupValues?.get(1)?.replace(ARTICLE, "") ?: return null
    val date = parseTargetDay(target, today) ?: return null
    return DaysUntil(date, ChronoUnit.DAYS.between(today, date))
}

// TODO: unificar con `parseDay` de `core/agenda/DateWords.kt` (entrega E5) cuando llegue al árbol
// principal. Hasta entonces este lector es privado para no chocar con él: el plan pide un único
// lector de fechas y «días hasta» debe acabar usando el de la agenda.
private fun parseTargetDay(text: String, today: LocalDate): LocalDate? {
    RELATIVE_DAYS[text]?.let { return today.plusDays(it) }
    WEEKDAYS[text]?.let { day ->
        // El mismo día de la semana que hoy es el de la semana que viene: «hoy» ya cubre el 0.
        val ahead = (day.value - today.dayOfWeek.value + 7) % 7
        return today.plusDays(if (ahead == 0) 7L else ahead.toLong())
    }
    HOLIDAYS[text]?.let { return nextOccurrence(it, today) }
    return parseCalendarDate(text, today)
}

private val RELATIVE_DAYS =
    mapOf(
        "hoy" to 0L,
        "today" to 0L,
        "manana" to 1L,
        "tomorrow" to 1L,
        "pasado manana" to 2L,
        "the day after tomorrow" to 2L,
        "day after tomorrow" to 2L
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

// Fiestas de fecha fija, lista corta y cerrada. Las móviles (Semana Santa) quedan fuera.
private val HOLIDAYS =
    mapOf(
        "navidad" to MonthDay.of(12, 25),
        "christmas" to MonthDay.of(12, 25),
        "christmas day" to MonthDay.of(12, 25),
        "nochebuena" to MonthDay.of(12, 24),
        "christmas eve" to MonthDay.of(12, 24),
        "nochevieja" to MonthDay.of(12, 31),
        "new year's eve" to MonthDay.of(12, 31),
        "ano nuevo" to MonthDay.of(1, 1),
        "new year" to MonthDay.of(1, 1),
        "new year's day" to MonthDay.of(1, 1),
        "reyes" to MonthDay.of(1, 6)
    )

private val MONTHS: Map<String, Int> =
    buildMap {
        listOf(
            listOf("enero", "ene", "january", "jan"),
            listOf("febrero", "feb", "february"),
            listOf("marzo", "mar", "march"),
            listOf("abril", "abr", "april", "apr"),
            listOf("mayo", "may"),
            listOf("junio", "jun", "june"),
            listOf("julio", "jul", "july"),
            listOf("agosto", "ago", "august", "aug"),
            listOf("septiembre", "setiembre", "sep", "sept", "september"),
            listOf("octubre", "oct", "october"),
            listOf("noviembre", "nov", "november"),
            listOf("diciembre", "dic", "december", "dec")
        ).forEachIndexed { index, names -> names.forEach { put(it, index + 1) } }
    }

private const val ORDINAL = """(?:st|nd|rd|th|º|ª)?"""

// «25 dic», «25 de diciembre», «25 de dic de 2027», «25th december 2027».
private val DAY_MONTH = Regex("""^(\d{1,2})$ORDINAL\s+(?:de\s+)?([a-z]+)\.?(?:,?\s+(?:de\s+)?(\d{4}))?$""")

// «dec 25», «december 25th», «dec 25, 2027».
private val MONTH_DAY = Regex("""^([a-z]+)\.?\s+(\d{1,2})$ORDINAL(?:,?\s+(\d{4}))?$""")

// «25/12», «25-12-2027», «25.12.27».
private val NUMERIC = Regex("""^(\d{1,2})[/.-](\d{1,2})(?:[/.-](\d{2}|\d{4}))?$""")

private fun parseCalendarDate(text: String, today: LocalDate): LocalDate? {
    DAY_MONTH.matchEntire(text)?.let { match ->
        val month = MONTHS[match.groupValues[2]] ?: return null
        return resolve(match.groupValues[1].toInt(), month, match.groupValues[3], today)
    }
    MONTH_DAY.matchEntire(text)?.let { match ->
        val month = MONTHS[match.groupValues[1]] ?: return null
        return resolve(match.groupValues[2].toInt(), month, match.groupValues[3], today)
    }
    NUMERIC.matchEntire(text)?.let { match ->
        val first = match.groupValues[1].toInt()
        val second = match.groupValues[2].toInt()
        val year = match.groupValues[3]
        // Primero el orden español (día/mes); si no existe, el estadounidense: «12/25» es 25 dic.
        return resolve(first, second, year, today) ?: resolve(second, first, year, today)
    }
    return null
}

/** Fecha con año escrito (dos cifras = 20xx) o, sin él, la próxima vez que llega ese día. */
private fun resolve(day: Int, month: Int, year: String, today: LocalDate): LocalDate? = try {
    when (year.length) {
        0 -> nextOccurrence(MonthDay.of(month, day), today)
        2 -> LocalDate.of(2000 + year.toInt(), month, day)
        else -> LocalDate.of(year.toInt(), month, day)
    }
} catch (_: DateTimeException) {
    null
}

/** Este año si aún no ha pasado (hoy incluido) y si no el siguiente; el 29 feb salta al bisiesto. */
private fun nextOccurrence(monthDay: MonthDay, today: LocalDate): LocalDate {
    var year = today.year
    while (true) {
        if (monthDay.isValidYear(year)) {
            val date = monthDay.atYear(year)
            if (!date.isBefore(today)) return date
        }
        year++
    }
}
