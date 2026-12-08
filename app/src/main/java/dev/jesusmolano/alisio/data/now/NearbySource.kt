package dev.jesusmolano.alisio.data.now

import dev.jesusmolano.alisio.core.now.NearbyKind
import dev.jesusmolano.alisio.core.now.NearbyPlace
import dev.jesusmolano.alisio.core.now.PlaceCell
import dev.jesusmolano.alisio.core.now.nearbyMaxMeters
import dev.jesusmolano.alisio.core.now.nearbyQueryAmenities
import dev.jesusmolano.alisio.core.now.nearbyQueryDue
import dev.jesusmolano.alisio.core.now.overpassQuery
import dev.jesusmolano.alisio.core.now.parseOverpass
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.net.httpGetText
import java.net.URLEncoder
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "NearbySource"
private const val OVERPASS_URL = "https://overpass-api.de/api/interpreter"

// Corto: la placa ya enseña «Comer cerca» sin nombre mientras tanto, y un servidor lento no debe
// dejar una conexión abierta mucho rato. Algo más que el `timeout` de la consulta (`overpassQuery`),
// para que llegue el aviso de Overpass antes de cortar.
private const val HTTP_TIMEOUT_MILLIS = 6_000

// Celdas guardadas como mucho: las de un día normal (casa, trabajo, algún sitio más) con holgura.
private const val CACHE_CELLS = 24

/** Lo que Overpass respondió para una celda y un tipo de sitio, y cuándo. */
class NearbyAnswer(val places: List<NearbyPlace>, val at: Long)

/**
 * Los sitios de comer o gasolineras alrededor de una celda, preguntados a OpenStreetMap (Overpass,
 * sin clave ni cuenta) para «Sitios cercanos» de Ahora. A Overpass solo va el centro de la celda
 * (~300 m, `overpassQuery`) y el tipo de sitio; la ubicación precisa no sale del teléfono.
 *
 * Solo pregunta cuando se lo pide el Inicio al volver a verse ([fetchIfDue]) y como dice
 * `nearbyQueryDue`: en la franja útil, una vez cada media hora como mucho y nunca por una celda ya
 * guardada. Lo guardado vive en memoria, mientras viva el proceso.
 */
class NearbySource(private val clock: Clock, private val scope: CoroutineScope) {
    // Por celda y tipo, la última respuesta. LinkedHashMap en orden de acceso: se va la más vieja.
    private val cache =
        object : LinkedHashMap<Pair<String, NearbyKind>, NearbyAnswer>(CACHE_CELLS, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, NearbyKind>, NearbyAnswer>) =
                size > CACHE_CELLS
        }

    private var lastQueryAt: Long? = null
    private var querying = false

    private val _version = MutableStateFlow(0)

    /** Sube con cada respuesta guardada: quien enseña la placa vuelve a mirar [cached]. */
    val version: StateFlow<Int> = _version.asStateFlow()

    /** Lo guardado de [cell] para [kind]; `null` si nunca se ha preguntado. Hilo principal. */
    fun cached(cell: PlaceCell, kind: NearbyKind): List<NearbyPlace>? = cache[cell.id to kind]?.places

    /** Pregunta por [cell] si toca ([nearbyQueryDue]). No bloquea; la respuesta sube [version]. */
    fun fetchIfDue(cell: PlaceCell, kind: NearbyKind, zone: ZoneId) {
        val now = clock.now()
        val key = cell.id to kind
        if (querying || !nearbyQueryDue(now, zone, kind, lastQueryAt, cache[key]?.at)) return
        querying = true
        lastQueryAt = now
        scope.launch {
            try {
                val query = overpassQuery(cell, nearbyQueryAmenities(kind), nearbyMaxMeters(kind))
                val url = "$OVERPASS_URL?data=" + URLEncoder.encode(query, Charsets.UTF_8.name())
                // Leer el JSON también fuera del hilo principal: una respuesta de un barrio céntrico es grande.
                val places =
                    withContext(Dispatchers.IO) {
                        httpGetText(url, TAG, "Overpass", HTTP_TIMEOUT_MILLIS)?.let(::parseOverpass)
                    }
                // Una respuesta sin datos fiables (aviso de Overpass, página de error) no se guarda: si se
                // guardara, la celda quedaría una semana sin nombres. Se vuelve a preguntar tras la espera.
                if (places != null) {
                    cache[key] = NearbyAnswer(places, clock.now())
                    _version.value++
                }
            } finally {
                querying = false
            }
        }
    }
}
