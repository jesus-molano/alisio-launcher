package dev.jesusmolano.alisio.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.LocationRequest
import android.os.CancellationSignal
import android.os.SystemClock
import android.util.Log
import dev.jesusmolano.alisio.core.now.PlaceCell
import dev.jesusmolano.alisio.core.now.placeCell
import dev.jesusmolano.alisio.core.time.Clock
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "PlaceSource"
private const val LOCATION_TIMEOUT_MILLIS = 10_000L

// Donde no llega la posición, cada vuelta al Inicio volvería a esperar hasta 10 s: una lectura nueva
// se intenta como mucho cada cinco minutos y, mientras, vale la última que conozca el sistema.
private const val FRESH_RETRY_MILLIS = 5 * 60 * 1_000L

// La última ubicación del sistema vale si tiene menos de diez minutos: en ese rato se anda menos
// que una celda (300 m) casi siempre.
private const val LAST_KNOWN_MAX_AGE_NANOS = 10 * 60 * 1_000_000_000L

/**
 * Cuánto vale la celda leída para apuntarla junto a una apertura: lo que se abre al poco de mirar el
 * Inicio. Pasado ese rato el teléfono puede estar en otro sitio y es mejor no apuntar nada.
 */
private const val CELL_FOR_OPENING_MILLIS = 15 * 60 * 1_000L

/** Sin poder leerla de nuevo, cuánto se sigue dando por buena la última ubicación para las reglas. */
private const val HERE_MAX_AGE_MILLIS = 30 * 60 * 1_000L

/**
 * Dónde está el teléfono, leído al volver al Inicio. Solo en memoria: las coordenadas no se guardan
 * en ningún sitio; lo único que llega al disco es la celda de ~300 m de cada apertura (`LaunchHistory`).
 *
 * @param cell la celda aproximada; [latitude] y [longitude] solo sirven para medir distancias en el
 *   propio teléfono (sitios cercanos).
 * @param precise si el sistema la dio precisa. Con solo la aproximada, Android la mueve a una rejilla
 *   de unos 2 km, y una distancia «a 250 m» medida desde ella no significaría nada.
 * @param at cuándo se leyó.
 */
class Here(val cell: PlaceCell, val latitude: Double, val longitude: Double, val precise: Boolean, val at: Long)

/**
 * La ubicación para las reglas de Ahora que dependen del sitio. No escucha nada: [refresh] la lee una
 * vez al volver al Inicio, con baja precisión de energía (red y Wi-Fi), y solo si [wanted] lo pide.
 *
 * @param wanted si alguna regla encendida necesita el sitio; apagado, [here] queda vacío.
 */
class PlaceSource(
    context: Context,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val wanted: StateFlow<Boolean>
) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(LocationManager::class.java)

    private val _granted = MutableStateFlow(coarseGranted())

    /** Si hay algún permiso de ubicación, aproximada o precisa. */
    val granted: StateFlow<Boolean> = _granted.asStateFlow()

    private val _precise = MutableStateFlow(preciseGranted())

    /** Si el permiso es el de la ubicación precisa. */
    val precise: StateFlow<Boolean> = _precise.asStateFlow()

    private val _here = MutableStateFlow<Here?>(null)

    /** La última lectura; `null` sin pedirla, sin permiso o sin ubicación. */
    val here: StateFlow<Here?> = _here.asStateFlow()

    private var lastFreshAttempt = Long.MIN_VALUE / 2
    private var reading: Job? = null

    /** Tras conceder o retirar el permiso. */
    fun onPermissionChanged() {
        _granted.value = coarseGranted()
        _precise.value = preciseGranted()
    }

    /**
     * El Inicio vuelve a verse: lee la ubicación si hace falta. No bloquea: el resultado llega por [here].
     * Devuelve la lectura en curso, para que Ahora pueda esperarla un rato; `null` si no lee nada.
     */
    fun refresh(): Job? {
        onPermissionChanged()
        if (!wanted.value || !_granted.value) {
            _here.value = null
            return null
        }
        // Una lectura en curso ya traerá la ubicación de ahora.
        reading?.takeIf { it.isActive }?.let { return it }
        val job =
            scope.launch {
                val location = read()
                if (location == null) {
                    // Sin lectura nueva, la anterior solo vale un rato: luego el teléfono puede estar lejos.
                    _here.update { old -> old?.takeIf { clock.now() - it.at < HERE_MAX_AGE_MILLIS } }
                    return@launch
                }
                _here.value =
                    Here(
                        cell = placeCell(location.latitude, location.longitude),
                        latitude = location.latitude,
                        longitude = location.longitude,
                        precise = _precise.value,
                        at = clock.now()
                    )
            }
        reading = job
        return job
    }

    /** La celda para apuntar junto a una apertura hecha en [at]; `null` si no se sabe dónde está. */
    fun cellForOpening(at: Long): PlaceCell? {
        val current = _here.value ?: return null
        if (!wanted.value) return null
        return current.cell.takeIf { at - current.at in 0 until CELL_FOR_OPENING_MILLIS }
    }

    @SuppressLint("MissingPermission")
    private suspend fun read(): Location? = withContext(Dispatchers.IO) {
        try {
            val providers = locationManager.getProviders(true)
            val last = providers.mapNotNull { locationManager.getLastKnownLocation(it) }.maxByOrNull { it.time }
            if (last != null && last.ageNanos() < LAST_KNOWN_MAX_AGE_NANOS) return@withContext last
            val now = SystemClock.elapsedRealtime()
            if (now - lastFreshAttempt < FRESH_RETRY_MILLIS) return@withContext null
            lastFreshAttempt = now
            // Red y Wi-Fi bastan para una celda de 300 m; el GPS solo si no hay otro.
            val provider =
                listOf(
                    LocationManager.FUSED_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.GPS_PROVIDER
                ).firstOrNull { it in providers } ?: return@withContext null
            withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) { fresh(provider) }
        } catch (e: RuntimeException) {
            // Permiso retirado a medias o proveedor que desaparece: esta vez no se sabe dónde está.
            Log.w(TAG, "No se ha podido leer la ubicación", e)
            null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fresh(provider: String): Location? = suspendCancellableCoroutine { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }
        val request = LocationRequest.Builder(0).setQuality(LocationRequest.QUALITY_LOW_POWER).build()
        locationManager.getCurrentLocation(provider, request, signal, appContext.mainExecutor) { location ->
            if (continuation.isActive) continuation.resume(location)
        }
    }

    private fun Location.ageNanos(): Long = SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos

    private fun coarseGranted(): Boolean = preciseGranted() ||
        appContext.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun preciseGranted(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
}
