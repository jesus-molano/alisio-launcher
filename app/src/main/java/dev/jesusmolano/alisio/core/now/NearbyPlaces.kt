package dev.jesusmolano.alisio.core.now

import dev.jesusmolano.alisio.core.json.JsonException
import dev.jesusmolano.alisio.core.json.number
import dev.jesusmolano.alisio.core.json.obj
import dev.jesusmolano.alisio.core.json.parseJson
import dev.jesusmolano.alisio.core.json.text
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Un sitio de OpenStreetMap leído de Overpass. [id] es `tipo/número` (`node/123`), único en OSM. */
data class NearbyPlace(
    val id: String,
    val name: String,
    val amenity: String,
    val latitude: Double,
    val longitude: Double
)

/** Las franjas en las que Ahora busca dónde comer cerca. */
enum class MealTime(val amenities: Set<String>) {
    LUNCH(setOf("restaurant", "fast_food", "cafe")),

    // De cena no se proponen cafeterías: muchas cierran por la tarde.
    DINNER(setOf("restaurant", "fast_food"))
}

/** Horario español de comida (13:00–16:00) y de cena (20:00–23:00), fin excluido. */
private const val LUNCH_FROM_HOUR = 13
private const val LUNCH_TO_HOUR = 16
private const val DINNER_FROM_HOUR = 20
private const val DINNER_TO_HOUR = 23

/** La franja de comida en la que cae [now], o `null` fuera de ellas: entonces no se busca ningún sitio. */
fun mealTimeAt(now: Long, zone: ZoneId): MealTime? {
    val hour = Instant.ofEpochMilli(now).atZone(zone).hour
    return when (hour) {
        in LUNCH_FROM_HOUR until LUNCH_TO_HOUR -> MealTime.LUNCH
        in DINNER_FROM_HOUR until DINNER_TO_HOUR -> MealTime.DINNER
        else -> null
    }
}

/** Radio medio de la Tierra (IUGG), en metros. */
private const val EARTH_RADIUS_METERS = 6_371_008.8
private const val DEGREES_TO_RADIANS = Math.PI / 180

/**
 * Distancia en metros sobre la esfera (haversine). A escala de barrio el error frente al elipsoide
 * es menor del 0,5 %, de sobra para «a 120 m».
 */
fun distanceMeters(fromLatitude: Double, fromLongitude: Double, toLatitude: Double, toLongitude: Double): Double {
    val dLat = (toLatitude - fromLatitude) * DEGREES_TO_RADIANS
    val dLon = (toLongitude - fromLongitude) * DEGREES_TO_RADIANS
    val a = sin(dLat / 2).let { it * it } +
        cos(fromLatitude * DEGREES_TO_RADIANS) * cos(toLatitude * DEGREES_TO_RADIANS) * sin(dLon / 2).let { it * it }
    // `min` evita que el redondeo deje `a` un pelo por encima de 1 en puntos opuestos y `asin` dé NaN.
    return 2 * EARTH_RADIUS_METERS * asin(min(1.0, sqrt(a)))
}

/** Un sitio con la distancia desde donde está el teléfono. */
data class PlaceAt(val place: NearbyPlace, val meters: Double)

/** Hasta dónde se considera «cerca»: unos cuatro minutos andando. */
const val NEARBY_MAX_METERS = 300.0

/**
 * El sitio más cercano de los tipos de [meal] a menos de [maxMeters]. La distancia se mide desde la
 * ubicación del teléfono, que no sale de él: a Overpass solo se manda el centro de la celda
 * ([overpassQuery]). En empate de distancia gana el [NearbyPlace.id], para que el resultado no baile.
 */
fun nearestPlace(
    places: List<NearbyPlace>,
    latitude: Double,
    longitude: Double,
    meal: MealTime,
    maxMeters: Double = NEARBY_MAX_METERS
): PlaceAt? = nearestPlace(places, latitude, longitude, meal.amenities, maxMeters)

/** Como la de [MealTime], con los tipos de sitio a mano: la gasolinera no es una comida. */
fun nearestPlace(
    places: List<NearbyPlace>,
    latitude: Double,
    longitude: Double,
    amenities: Set<String>,
    maxMeters: Double
): PlaceAt? = places
    .asSequence()
    .filter { it.amenity in amenities }
    .map { PlaceAt(it, distanceMeters(latitude, longitude, it.latitude, it.longitude)) }
    .filter { it.meters <= maxMeters }
    .minWithOrNull(compareBy<PlaceAt> { it.meters }.thenBy { it.place.id })

private const val ROUND_NEAR_METERS = 10
private const val ROUND_FAR_METERS = 100
private const val FAR_FROM_METERS = 1000

/**
 * La distancia para el motivo: de 10 en 10 m hasta 1 km y de 100 en 100 m después. Nunca 0: «a 0 m»
 * no dice nada y el sitio no está dentro del teléfono.
 */
fun roundedMeters(meters: Double): Int {
    val step = if (meters < FAR_FROM_METERS) ROUND_NEAR_METERS else ROUND_FAR_METERS
    return maxOf(ROUND_NEAR_METERS, (meters / step).roundToInt() * step)
}

/**
 * Radio de búsqueda en Overpass para sitios hasta [maxMeters] del teléfono: eso más media diagonal de
 * la celda, porque se pregunta desde su centro y el teléfono puede estar en una esquina. Redondeado
 * hacia arriba a 10 m.
 */
fun overpassRadiusMeters(maxMeters: Double): Int {
    val radius = maxMeters + PLACE_CELL_METERS * sqrt(2.0) / 2
    return (ceil(radius / RADIUS_STEP_METERS) * RADIUS_STEP_METERS).toInt()
}

private const val RADIUS_STEP_METERS = 10.0

// Por debajo del tiempo de lectura HTTP de `NearbySource`: si Overpass no acaba a tiempo, responde él
// con su aviso antes de que el teléfono corte la conexión.
private const val OVERPASS_TIMEOUT_SECONDS = 5

/**
 * La consulta de Overpass QL para los sitios alrededor del centro de [cell]. Se manda el centro de la
 * celda y no la ubicación: el servidor sabe el barrio y no el portal. El radio cubre [maxMeters]
 * desde cualquier punto de la celda ([overpassRadiusMeters]). `out center` da a las vías y relaciones
 * (un restaurante dibujado como edificio) un punto central con el que medir. Por defecto pide los
 * tipos de la comida, que incluyen los de la cena: una sola respuesta guardada vale para las dos.
 */
fun overpassQuery(
    cell: PlaceCell,
    amenities: Set<String> = MealTime.LUNCH.amenities,
    maxMeters: Double = NEARBY_MAX_METERS
): String {
    val radius = overpassRadiusMeters(maxMeters)
    val around = "around:$radius,${format(cell.centerLatitude)},${format(cell.centerLongitude)}"
    val kinds = amenities.sorted().joinToString("|")
    return "[out:json][timeout:$OVERPASS_TIMEOUT_SECONDS];" +
        "nwr[\"amenity\"~\"^($kinds)$\"][\"name\"]($around);" +
        "out center tags;"
}

// Punto como separador decimal sea cual sea el idioma; cinco decimales son ~1 m, de sobra para un centro.
private fun format(value: Double): String = String.format(Locale.ROOT, "%.5f", value)

/**
 * Lee la respuesta JSON de Overpass. Descarta lo que no sirve para la placa: sin nombre, sin
 * `amenity` o sin coordenadas (un nodo trae `lat`/`lon`; una vía o relación, `center`).
 *
 * Devuelve `null` si la respuesta no dice nada fiable: un texto que no es JSON (una página de error con
 * 200), sin `elements`, o con `remark` (Overpass responde 200 con `elements` vacío y un `remark` cuando
 * la consulta pasa de su `timeout`). Así quien la guarda no da la celda por consultada sin sitios.
 */
fun parseOverpass(json: String): List<NearbyPlace>? {
    val root = try {
        parseJson(json) as? Map<*, *>
    } catch (_: JsonException) {
        null
    } ?: return null
    if (root["remark"] != null) return null
    val elements = root["elements"] as? List<*> ?: return null
    return elements
        .mapNotNull { item ->
            val element = item as? Map<*, *> ?: return@mapNotNull null
            val type = element.text("type") ?: return@mapNotNull null
            // El lector de JSON da los números como Double; el id de OSM cabe entero en él (< 2^53).
            val number = element.number("id")?.toLong() ?: return@mapNotNull null
            val tags = element.obj("tags") ?: return@mapNotNull null
            val name = tags.text("name")?.trim()?.ifEmpty { null } ?: return@mapNotNull null
            val amenity = tags.text("amenity") ?: return@mapNotNull null
            val point = if (element.number("lat") != null) element else element.obj("center")
            val latitude = point?.number("lat") ?: return@mapNotNull null
            val longitude = point.number("lon") ?: return@mapNotNull null
            NearbyPlace("$type/$number", name, amenity, latitude, longitude)
        }
        // Overpass puede repetir un elemento si casa con varias partes de la consulta.
        .distinctBy { it.id }
}
