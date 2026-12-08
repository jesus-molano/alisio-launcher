package dev.jesusmolano.alisio.core.agenda

import java.time.LocalTime

/**
 * Hora del día en formato de 24 horas. [strong] dice si quien escribe marcó que era una hora («9:30»,
 * «18h», «6pm», «a las 9», «de la tarde»). Un número suelto («9») es débil: también puede ser una
 * temporada, un piso o una cantidad, y la barra no debe darlo por hecho.
 */
data class TimeOfDay(val hour: Int, val minute: Int, val strong: Boolean) {
    val localTime: LocalTime get() = LocalTime.of(hour, minute)
}

/** Hora encontrada y el tramo de palabras `[start, end)` que ocupa. */
internal data class TimeMatch(val time: TimeOfDay, val start: Int, val end: Int)

// «9», «9:30», «9.30», «9h30», «18h», «9:30h», «6pm», «6p.m.».
private val CLOCK = Regex("""^(\d{1,2})(?:[:.h](\d{2}))?(h)?(am|pm|a\.m\.|p\.m\.)?$""")
private val MERIDIEM = setOf("am", "pm", "a.m.", "p.m.")
private val TWO_DIGITS = Regex("""^\d{2}$""")

// Las más largas primero, para que «a las» no se lea como «a».
private val PREAMBLES =
    listOf(
        listOf("a", "las"),
        listOf("a", "la"),
        listOf("para", "las"),
        listOf("para", "la"),
        listOf("sobre", "las"),
        listOf("hacia", "las"),
        listOf("at"),
        listOf("a")
    )

private val NAMED = mapOf("mediodia" to 12, "noon" to 12, "medianoche" to 0, "midnight" to 0)

private enum class Period { Morning, Afternoon, Night, Dawn }

private val PERIOD_WORDS =
    mapOf(
        "manana" to Period.Morning,
        "morning" to Period.Morning,
        "tarde" to Period.Afternoon,
        "afternoon" to Period.Afternoon,
        "noche" to Period.Night,
        "evening" to Period.Night,
        "night" to Period.Night,
        "madrugada" to Period.Dawn
    )
private val PERIOD_LEADS = listOf(listOf("de", "la"), listOf("por", "la"), listOf("in", "the"), listOf("at"))

/**
 * Lee un texto que entero es una hora: «9», «a las 18», «6 de la tarde», «12 am», «mediodía». Devuelve
 * `null` si sobra algo o la hora no existe («24:00», «7:60», «13 pm»).
 */
fun parseTimeOfDay(text: String): TimeOfDay? {
    val words = agendaWords(text)
    val match = matchTimeAt(words, 0) ?: return null
    return match.time.takeIf { match.end == words.size }
}

/**
 * Busca la hora dentro de [words] (ya pasadas por [cleanWord]) desde [from]. Prefiere la primera hora
 * fuerte a la primera débil: en «el 12 a las 17» la hora es «a las 17», no el 12. Las palabras vacías
 * hacen de muro, así se tapan las que ya leyó la fecha.
 */
internal fun findTimeOfDay(words: List<String>, from: Int = 0): TimeMatch? {
    val found = (from until words.size).mapNotNull { matchTimeAt(words, it) }
    return found.firstOrNull { it.time.strong } ?: found.firstOrNull()
}

internal fun matchTimeAt(words: List<String>, at: Int): TimeMatch? {
    val preamble = PREAMBLES.firstOrNull { words.startsWith(it, at) }
    val index = at + (preamble?.size ?: 0)
    val word = words.getOrNull(index) ?: return null
    NAMED[word]?.let { return TimeMatch(TimeOfDay(it, 0, strong = true), at, index + 1) }
    // «a» sola es demasiado común delante de un número («de 3 a 5»): solo vale ante «mediodía».
    if (preamble == listOf("a")) return null
    val clock = CLOCK.matchEntire(word) ?: return null
    val hour = clock.groupValues[1].toInt()
    var minuteText = clock.groupValues[2]
    var end = index + 1
    // «7 h» y «7 h 30» con espacios: la «h» suelta marca la hora y, si no había minutos, las dos
    // cifras que la siguen lo son. Sin esto la «h» acabaría en la etiqueta de la alarma.
    var spacedH = false
    if (clock.groupValues[3].isEmpty() && clock.groupValues[4].isEmpty() && words.getOrNull(end) == "h") {
        spacedH = true
        end++
        val next = words.getOrNull(end)
        if (minuteText.isEmpty() && next != null && TWO_DIGITS.matches(next)) {
            minuteText = next
            end++
        }
    }
    val minute = minuteText.ifEmpty { "0" }.toInt()
    if (minute > 59) return null
    var meridiem = clock.groupValues[4]
    if (meridiem.isEmpty() && words.getOrNull(end) in MERIDIEM) {
        meridiem = words[end]
        end++
    }
    // La franja solo se lee sin am/pm: «9 pm de la noche» ya está dicho.
    val period = if (meridiem.isEmpty()) periodAt(words, end) else null
    if (period != null) end = period.second
    val resolved =
        when {
            meridiem.isNotEmpty() -> withMeridiem(hour, meridiem.startsWith('p'))
            period != null -> withPeriod(hour, period.first)
            hour <= 23 -> hour
            else -> null
        } ?: return null
    val strong =
        preamble != null || minuteText.isNotEmpty() || clock.groupValues[3].isNotEmpty() || spacedH ||
            meridiem.isNotEmpty() || period != null
    return TimeMatch(TimeOfDay(resolved, minute, strong), at, end)
}

/** Franja tras la hora («de la tarde», «in the morning», «at night») y dónde acaba. */
private fun periodAt(words: List<String>, at: Int): Pair<Period, Int>? {
    val lead = PERIOD_LEADS.firstOrNull { words.startsWith(it, at) } ?: return null
    val word = words.getOrNull(at + lead.size) ?: return null
    val period = PERIOD_WORDS[word] ?: return null
    // «at night» sí; «at morning» o «at tarde» no son frases de verdad.
    if (lead == listOf("at") && period != Period.Night) return null
    return period to at + lead.size + 1
}

// Las 12 am son las 0 y las 12 pm, las 12, igual que en parseClockCommand.
private fun withMeridiem(hour: Int, pm: Boolean): Int? = if (hour in 1..12) hour % 12 + if (pm) 12 else 0 else null

/**
 * Convierte la hora de 12 con su franja. «12 de la noche» son las 0 y «2 de la noche», las 2 (ya es
 * madrugada). Una hora de 24 solo encaja con tarde o noche («18 de la tarde»).
 */
private fun withPeriod(hour: Int, period: Period): Int? = when {
    hour > 23 || hour == 0 -> null

    hour > 12 -> hour.takeIf { period == Period.Afternoon || period == Period.Night }

    else ->
        when (period) {
            Period.Morning -> hour

            Period.Afternoon -> if (hour == 12) 12 else hour + 12

            Period.Night -> if (hour == 12) {
                0
            } else if (hour <= 5) {
                hour
            } else {
                hour + 12
            }

            Period.Dawn -> if (hour == 12) 0 else hour.takeIf { it <= 6 }
        }
}
