package dev.jesusmolano.alisio.core.time

import dev.jesusmolano.alisio.core.agenda.parseDay
import dev.jesusmolano.alisio.core.text.normalize
import java.time.DateTimeException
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

/**
 * Lee «días hasta 25 dic», «cuántos días faltan para navidad» o «days until friday» y cuenta los
 * días desde [today]. Sin año, toma la siguiente vez que llega esa fecha (hoy cuenta como 0), así
 * que en diciembre «días hasta 6 ene» ya es el año que viene. Devuelve `null` si no es esa pregunta
 * o la fecha no existe («31 feb»).
 */
fun daysUntil(input: String, today: LocalDate): DaysUntil? {
    val text = normalize(input).replace(Regex("""[¿?¡!]"""), "").replace(Regex("""\s+"""), " ").trim()
    val target = PREFIX.matchEntire(text)?.groupValues?.get(1) ?: return null
    val date = parseTargetDay(target, today) ?: return null
    return DaysUntil(date, ChronoUnit.DAYS.between(today, date))
}

/**
 * La fecha de la pregunta. Los días, meses y semanas los lee el mismo lector que la agenda
 * (`parseDay`), para que «mañana», «12 de enero» o «el viernes» sean lo mismo en las dos. Aquí solo
 * quedan las fiestas y las fechas en cifras con guion o punto («25-12», «25.12») y el orden
 * estadounidense («12/25»): la agenda no las acepta porque allí «9.30» es una hora.
 */
private fun parseTargetDay(text: String, today: LocalDate): LocalDate? {
    HOLIDAYS[text.replace(ARTICLE, "")]?.let { return nextOccurrence(it, today) }
    NUMERIC.matchEntire(text)?.let { match ->
        val first = match.groupValues[1].toInt()
        val second = match.groupValues[2].toInt()
        val year = match.groupValues[3]
        // Primero el orden español (día/mes); si no existe, el estadounidense: «12/25» es 25 dic.
        return resolve(first, second, year, today) ?: resolve(second, first, year, today)
    }
    return parseDay(text, today)
}

// Artículo delante de una fiesta: «días hasta la nochebuena». Delante de una fecha lo quita parseDay.
private val ARTICLE = Regex("""^(?:el|la|the)\s+""")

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

// «25/12», «25-12-2027», «25.12.27».
private val NUMERIC = Regex("""^(\d{1,2})[/.-](\d{1,2})(?:[/.-](\d{2}|\d{4}))?$""")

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
