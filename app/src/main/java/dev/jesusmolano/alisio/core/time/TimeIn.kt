package dev.jesusmolano.alisio.core.time

import dev.jesusmolano.alisio.core.text.normalize
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Hora en otra ciudad: [city] con el nombre en el idioma en que se escribió y la hora allí. */
data class TimeIn(val city: String, val time: ZonedDateTime)

// «hora en tokio», «qué hora es en Nueva York», «time in tokyo», «what time is it in new york».
private val PREFIX =
    Regex(
        """^(?:que hora es en|que hora en|hora en|la hora en|what time is it in|what's the time in|""" +
            """whats the time in|time in|the time in)\s+(.+)$"""
    )

// Ciudad escrita (normalizada) → nombre para pintar y zona. Mapa fijo y sin red (§7 del plan): si
// la ciudad no está, no hay respuesta y la consulta sigue siendo una búsqueda normal.
private val CITIES: Map<String, Pair<String, String>> =
    buildMap {
        fun add(zone: String, vararg names: Pair<String, String>) =
            names.forEach { (typed, shown) -> put(typed, shown to zone) }
        add("Asia/Tokyo", "tokio" to "Tokio", "tokyo" to "Tokyo")
        add("America/New_York", "nueva york" to "Nueva York", "new york" to "New York", "nyc" to "NYC")
        add("America/Los_Angeles", "los angeles" to "Los Ángeles", "san francisco" to "San Francisco")
        add("America/Chicago", "chicago" to "Chicago")
        add(
            "America/Mexico_City",
            "ciudad de mexico" to "Ciudad de México",
            "mexico city" to "Mexico City",
            "cdmx" to "CDMX"
        )
        add("America/Bogota", "bogota" to "Bogotá")
        add("America/Lima", "lima" to "Lima")
        add("America/Santiago", "santiago de chile" to "Santiago de Chile")
        add("America/Argentina/Buenos_Aires", "buenos aires" to "Buenos Aires")
        add("America/Sao_Paulo", "sao paulo" to "São Paulo")
        add("America/Toronto", "toronto" to "Toronto")
        add("Europe/Madrid", "madrid" to "Madrid", "barcelona" to "Barcelona")
        add("Atlantic/Canary", "canarias" to "Canarias", "las palmas" to "Las Palmas", "tenerife" to "Tenerife")
        add("Europe/London", "londres" to "Londres", "london" to "London")
        add("Europe/Lisbon", "lisboa" to "Lisboa", "lisbon" to "Lisbon")
        add("Europe/Paris", "paris" to "París")
        add("Europe/Berlin", "berlin" to "Berlín")
        add("Europe/Rome", "roma" to "Roma", "rome" to "Rome")
        add("Europe/Amsterdam", "amsterdam" to "Ámsterdam")
        add("Europe/Moscow", "moscu" to "Moscú", "moscow" to "Moscow")
        add("Europe/Istanbul", "estambul" to "Estambul", "istanbul" to "Istanbul")
        add("Asia/Dubai", "dubai" to "Dubái")
        add(
            "Asia/Kolkata",
            "delhi" to "Delhi",
            "nueva delhi" to "Nueva Delhi",
            "new delhi" to "New Delhi",
            "bombay" to "Bombay",
            "mumbai" to "Mumbai"
        )
        add("Asia/Bangkok", "bangkok" to "Bangkok")
        add("Asia/Singapore", "singapur" to "Singapur", "singapore" to "Singapore")
        add("Asia/Hong_Kong", "hong kong" to "Hong Kong")
        add("Asia/Shanghai", "pekin" to "Pekín", "beijing" to "Beijing", "shanghai" to "Shanghái")
        add("Asia/Seoul", "seul" to "Seúl", "seoul" to "Seoul")
        add("Australia/Sydney", "sidney" to "Sídney", "sydney" to "Sydney")
        add("Pacific/Auckland", "auckland" to "Auckland")
    }

/**
 * Lee «hora en tokio» o «time in new york», con o sin tildes, y devuelve la hora de [now] en esa
 * ciudad. La zona de java.time aplica sola el horario de verano. `null` si no es esa pregunta o la
 * ciudad no está en el mapa.
 */
fun timeIn(input: String, now: Instant): TimeIn? {
    val text = normalize(input).replace(Regex("""[¿?¡!]"""), "").replace(Regex("""\s+"""), " ").trim()
    val city = PREFIX.matchEntire(text)?.groupValues?.get(1) ?: return null
    val (shown, zone) = CITIES[city] ?: return null
    return TimeIn(shown, now.atZone(ZoneId.of(zone)))
}
