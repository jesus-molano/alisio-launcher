package dev.jesusmolano.alisio.core.now

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Qué sitio cercano propone Ahora. [id] es la clave de sus descartes en `suggestion_feedback`. */
enum class NearbyKind(val id: String) {
    /** Comer cerca, en las franjas de comida y cena ([mealTimeAt]). */
    FOOD("food"),

    /** Gasolinera cerca, con el coche conectado por Bluetooth. */
    FUEL("fuel")
}

/** El tipo de OpenStreetMap de una gasolinera. */
const val FUEL_AMENITY = "fuel"

/**
 * Hasta dónde vale una gasolinera: el radio de la consulta. En coche, 500 m son medio minuto; con
 * [NEARBY_MAX_METERS] casi nunca habría ninguna.
 */
const val FUEL_MAX_METERS = 500.0

/** Hasta dónde vale un sitio de [kind]: lo que mide la placa y lo que cubre la consulta a Overpass. */
fun nearbyMaxMeters(kind: NearbyKind): Double = if (kind == NearbyKind.FUEL) FUEL_MAX_METERS else NEARBY_MAX_METERS

/** Un sitio cercano ya elegido, con la distancia redondeada que dice el motivo ([roundedMeters]). */
data class NowSpot(val name: String, val latitude: Double, val longitude: Double, val meters: Int)

/**
 * Lo que la integración sabe del sitio cercano: qué toca proponer y, si se conoce, el más cercano.
 * Sin [spot] (sin red, sin ubicación precisa o sin sitios en el radio) la placa busca en el mapa.
 */
class NowNearby(val kind: NearbyKind, val spot: NowSpot?)

// La casa se reconoce por lo que se abre de noche: de 22:00 a 07:00.
private const val NIGHT_FROM_HOUR = 22
private const val NIGHT_TO_HOUR = 7

/** Noches distintas con aperturas en una celda para darla por casa: con menos, un hotel ya lo sería. */
const val HOME_MIN_NIGHTS = 3

/**
 * La celda de casa: donde más noches distintas se ha abierto algo en los últimos [PLACE_HABIT_DAYS]
 * días, con [HOME_MIN_NIGHTS] como mínimo. Sale de las mismas aperturas con celda de «Sueles abrirla
 * aquí»; sin esa regla encendida no hay celdas y no se conoce la casa. Lo de antes de las 07:00
 * cuenta como la noche anterior.
 */
fun homeCell(now: Long, zone: ZoneId, placed: Map<String, List<PlacedOpening>>): PlaceCell? {
    val first = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(PLACE_HABIT_DAYS.toLong())
    val nights = HashMap<PlaceCell, MutableSet<LocalDate>>()
    placed.values.asSequence().flatten().filter { it.at <= now }.forEach { opening ->
        val time = Instant.ofEpochMilli(opening.at).atZone(zone)
        val night =
            when {
                time.hour >= NIGHT_FROM_HOUR -> time.toLocalDate()
                time.hour < NIGHT_TO_HOUR -> time.toLocalDate().minusDays(1)
                else -> return@forEach
            }
        if (!night.isBefore(first)) nights.getOrPut(opening.cell) { HashSet() } += night
    }
    return nights
        .filterValues { it.size >= HOME_MIN_NIGHTS }
        // En empate, la celda: el resultado no debe bailar.
        .maxWithOrNull(
            compareBy<Map.Entry<PlaceCell, Set<LocalDate>>> { it.value.size }
                .thenByDescending { it.key.row }
                .thenByDescending { it.key.column }
        )?.key
}

/**
 * Qué sitio cercano toca proponer ahora, o `null` si nada. Con el coche conectado, una gasolinera a
 * cualquier hora. Si no, dónde comer o pedir comida en la franja de comida o de cena (en casa solo
 * si hay app de reparto instalada). Sin casa conocida o sin saber dónde se está, vale cualquier sitio.
 */
fun nearbyKind(
    now: Long,
    zone: ZoneId,
    here: PlaceCell?,
    home: PlaceCell?,
    inCar: Boolean,
    hasDeliveryApp: Boolean = false
): NearbyKind? {
    if (inCar) return NearbyKind.FUEL
    if (mealTimeAt(now, zone) == null) return null
    if (here != null && here == home && !hasDeliveryApp) return null
    return NearbyKind.FOOD
}

/** Los tipos de sitio que valen ahora para [kind]: de cena no se proponen cafeterías. */
fun nearbyAmenities(kind: NearbyKind, now: Long, zone: ZoneId): Set<String> = when (kind) {
    NearbyKind.FOOD -> (mealTimeAt(now, zone) ?: MealTime.LUNCH).amenities
    NearbyKind.FUEL -> setOf(FUEL_AMENITY)
}

/**
 * Lo que se pide a Overpass para [kind]: para comer, los tipos de la comida, que incluyen los de la
 * cena, así una respuesta guardada vale para las dos.
 */
fun nearbyQueryAmenities(kind: NearbyKind): Set<String> = when (kind) {
    NearbyKind.FOOD -> MealTime.LUNCH.amenities
    NearbyKind.FUEL -> setOf(FUEL_AMENITY)
}

/**
 * El sitio cercano para la placa: el más cercano de los tipos de ahora desde [latitude] y
 * [longitude], si se saben y hay [places] guardados de esta celda.
 */
fun nowNearby(
    now: Long,
    zone: ZoneId,
    kind: NearbyKind,
    latitude: Double?,
    longitude: Double?,
    places: List<NearbyPlace>?
): NowNearby {
    val maxMeters = nearbyMaxMeters(kind)
    val nearest =
        if (latitude == null || longitude == null || places == null) {
            null
        } else {
            nearestPlace(places, latitude, longitude, nearbyAmenities(kind, now, zone), maxMeters)
        }
    val spot =
        nearest?.let {
            NowSpot(it.place.name, it.place.latitude, it.place.longitude, roundedMeters(it.meters))
        }
    return NowNearby(kind, spot)
}

/** Como mucho una consulta a Overpass cada media hora, aunque cambie la celda. */
const val NEARBY_QUERY_GAP_MILLIS = 30 * 60 * 1000L

/** Lo guardado de una celda vale una semana: los sitios de un barrio no cambian cada día. */
const val NEARBY_CACHE_MILLIS = 7 * 24 * 60 * 60 * 1000L

// Las franjas en las que se consulta: hasta las 15:30 y las 22:30. Más tarde se sigue enseñando lo
// guardado hasta el final de la franja (16:00 y 23:00), pero ya no merece una consulta.
private const val LUNCH_QUERY_FROM_MINUTE = 13 * 60
private const val LUNCH_QUERY_TO_MINUTE = 15 * 60 + 30
private const val DINNER_QUERY_FROM_MINUTE = 20 * 60
private const val DINNER_QUERY_TO_MINUTE = 22 * 60 + 30

/**
 * Si toca preguntar a Overpass: sin respuesta guardada de esta celda que valga ([cachedAt]), sin otra
 * consulta en la última media hora ([lastQueryAt]) y, para comer, solo en la franja útil.
 */
fun nearbyQueryDue(now: Long, zone: ZoneId, kind: NearbyKind, lastQueryAt: Long?, cachedAt: Long?): Boolean {
    if (cachedAt != null && now - cachedAt in 0 until NEARBY_CACHE_MILLIS) return false
    if (lastQueryAt != null && now - lastQueryAt in 0 until NEARBY_QUERY_GAP_MILLIS) return false
    if (kind == NearbyKind.FUEL) return true
    val time = Instant.ofEpochMilli(now).atZone(zone)
    val minute = time.hour * 60 + time.minute
    return minute in LUNCH_QUERY_FROM_MINUTE until LUNCH_QUERY_TO_MINUTE ||
        minute in DINNER_QUERY_FROM_MINUTE until DINNER_QUERY_TO_MINUTE
}
