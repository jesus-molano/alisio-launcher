package dev.jesusmolano.alisio.core.now

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max

/** Metros que mide un grado de latitud (y de longitud en el ecuador), con el radio medio de la Tierra. */
private const val METERS_PER_DEGREE = 111_195.0

/** Lado aproximado de una celda. Basta para distinguir casa, trabajo o el gimnasio sin guardar la ubicación. */
const val PLACE_CELL_METERS = 300.0

private const val LATITUDE_STEP = PLACE_CELL_METERS / METERS_PER_DEGREE

/**
 * Por debajo de este coseno (latitudes por encima de ~84°) el paso de longitud se dispararía; se
 * fija para que la cuenta no se salga de rango cerca de los polos.
 */
private const val MIN_COSINE = 0.1
private const val FULL_TURN_DEGREES = 360.0
private const val HALF_TURN_DEGREES = 180.0

/**
 * Celda aproximada de ~300 × 300 m. Lo que se guarda con cada apertura es la celda, nunca las
 * coordenadas: así el historial no dice dónde se estuvo con más precisión que esa.
 *
 * [row] cuenta pasos de latitud desde el ecuador y [column] pasos de longitud desde Greenwich, con un
 * paso de longitud propio de cada fila para que la celda mida lo mismo de ancho a cualquier latitud.
 */
data class PlaceCell(val row: Int, val column: Int) {
    /** Texto estable para guardar en la base: `fila:columna`. */
    val id: String get() = "$row:$column"

    /** Latitud del centro de la celda. */
    val centerLatitude: Double get() = (row + 0.5) * LATITUDE_STEP

    /** Longitud del centro de la celda, en [-180, 180). */
    val centerLongitude: Double get() = wrapLongitude((column + 0.5) * longitudeStep(row))

    companion object {
        /** Lee un [id]; `null` si el texto no es de una celda (dato viejo o roto). */
        fun parse(id: String?): PlaceCell? {
            val parts = id?.split(':') ?: return null
            if (parts.size != 2) return null
            val row = parts[0].toIntOrNull() ?: return null
            val column = parts[1].toIntOrNull() ?: return null
            return PlaceCell(row, column)
        }
    }
}

/**
 * La celda de una ubicación. Se usa `floor` y no el redondeo: cada punto cae en una sola celda y las
 * celdas no se solapan. La longitud se normaliza antes, para que 180° y -180° den la misma celda.
 */
fun placeCell(latitude: Double, longitude: Double): PlaceCell {
    val row = floor(latitude.coerceIn(-90.0, 90.0) / LATITUDE_STEP).toInt()
    val column = floor(wrapLongitude(longitude) / longitudeStep(row)).toInt()
    return PlaceCell(row, column)
}

/** El paso de longitud de una fila, medido en su centro: un grado de longitud encoge con el coseno. */
private fun longitudeStep(row: Int): Double {
    val latitude = (row + 0.5) * LATITUDE_STEP
    return LATITUDE_STEP / max(cos(latitude * PI / HALF_TURN_DEGREES), MIN_COSINE)
}

private fun wrapLongitude(longitude: Double): Double {
    val wrapped = (longitude + HALF_TURN_DEGREES) % FULL_TURN_DEGREES
    return (if (wrapped < 0) wrapped + FULL_TURN_DEGREES else wrapped) - HALF_TURN_DEGREES
}

/** Una apertura de app con la celda en la que estaba el teléfono. */
class PlacedOpening(val at: Long, val cell: PlaceCell)

/** Cuántos días atrás mira «Sueles abrirla aquí». Dos semanas: un sitio al que se va una vez por semana cuenta. */
const val PLACE_HABIT_DAYS = 14

/** Días distintos con apertura en la celda para sugerir; con menos, una visita suelta ya sería costumbre. */
const val PLACE_HABIT_MIN_DAYS = 3

/**
 * Candidata de «Sueles abrirla aquí».
 *
 * @param evidence días de los últimos [PLACE_HABIT_DAYS] (sin contar hoy) con alguna apertura en la
 *   celda; el motivo largo dice «N de los últimos 14 días».
 */
data class PlaceHabit(val appKey: String, val evidence: Int)

/**
 * La app que más días se ha abierto en [here] dentro de los últimos [PLACE_HABIT_DAYS] días, si llega
 * a [PLACE_HABIT_MIN_DAYS]. Sin celda (sin ubicación o sin permiso) no hay nada que sugerir.
 *
 * Hoy no cuenta como evidencia, y una app ya abierta hoy en esta celda no se sugiere: el motivo habla
 * de días anteriores y lo abierto aquí hoy ya está a mano en recientes.
 *
 * @param skip apps que la integración descarta antes de elegir: no instaladas, en el dock, tapadas por
 *   el reproductor o descartadas. Se filtran antes de elegir, así sale la siguiente candidata.
 */
fun placeHabit(
    now: Long,
    zone: ZoneId,
    here: PlaceCell?,
    openings: Map<String, List<PlacedOpening>>,
    skip: (String) -> Boolean = { false }
): PlaceHabit? {
    val cell = here ?: return null
    val today = dateOf(now, zone)
    val first = today.minusDays(PLACE_HABIT_DAYS.toLong())
    return openings
        .filterKeys { !skip(it) }
        .mapNotNull { (key, all) ->
            val days = all
                .filter { it.cell == cell && it.at <= now }
                .mapTo(HashSet()) { dateOf(it.at, zone) }
            if (today in days) return@mapNotNull null
            val evidence = days.count { !it.isBefore(first) && it.isBefore(today) }
            if (evidence >= PLACE_HABIT_MIN_DAYS) PlaceHabit(key, evidence) else null
        }
        // En empate, la clave: la sugerencia no debe bailar entre dos apps igual de habituales.
        .maxWithOrNull(compareBy<PlaceHabit> { it.evidence }.thenByDescending { it.appKey })
}

private fun dateOf(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
