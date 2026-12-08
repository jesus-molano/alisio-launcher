package dev.jesusmolano.alisio.data.currency

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.jesusmolano.alisio.core.calc.DatedRates
import dev.jesusmolano.alisio.core.calc.parseEcbRates
import dev.jesusmolano.alisio.core.calc.ratesExpired
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.net.httpGetText
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.currencyStore by preferencesDataStore("currency")

private const val TAG = "CurrencyRates"

// Tipos del BCE, sin clave ni cuenta. La petición no lleva nada del usuario: ni la cantidad ni el par
// de monedas, porque se piden todos los tipos de una vez y se convierte en el teléfono.
private const val RATES_URL = "https://api.frankfurter.app/latest"

// Sin red, cada conversión escrita volvería a intentarlo; se espera un rato entre intentos fallidos.
private const val RETRY_AFTER_FAILURE_MILLIS = 15 * 60 * 1_000L

/**
 * Los tipos de cambio de la barra (docs/PLAN.md §7): solo se piden al escribir una conversión con el
 * interruptor de divisas encendido y la caché caducada ([ratesExpired], 24 h). La última respuesta se
 * guarda en disco y sirve sin red; la fila enseña siempre su fecha. Nada corre en segundo plano.
 */
class CurrencyRatesSource(context: Context, private val clock: Clock, private val scope: CoroutineScope) {
    private val store = context.applicationContext.currencyStore
    private val current = MutableStateFlow<DatedRates?>(null)

    /** Los últimos tipos conocidos; `null` hasta leer el disco o si nunca se han pedido. */
    val rates: StateFlow<DatedRates?> = current.asStateFlow()

    private var fetchedAt: Long? = null
    private var loaded = false
    private var lastFailure = Long.MIN_VALUE / 2
    private var job: Job? = null

    /**
     * Lee lo guardado la primera vez y pide tipos nuevos si los guardados han caducado. Quien llama
     * comprueba antes el interruptor: esta clase no sabe de ajustes. Una sola petición a la vez.
     */
    fun request() {
        if (job?.isActive == true) return
        job =
            scope.launch {
                if (!loaded) load()
                val now = clock.now()
                if (!ratesExpired(fetchedAt, now) || now - lastFailure < RETRY_AFTER_FAILURE_MILLIS) return@launch
                val body = httpGetText(RATES_URL, TAG, "Frankfurter")
                val dated = body?.let(::parseEcbRates)
                if (body == null || dated == null) {
                    lastFailure = now
                    return@launch
                }
                current.value = dated
                fetchedAt = now
                try {
                    store.edit {
                        it[BODY] = body
                        it[FETCHED_AT] = now
                    }
                } catch (e: IOException) {
                    Log.w(TAG, "No se han podido guardar los tipos", e)
                }
            }
    }

    private suspend fun load() {
        val stored = store.data.catch { emit(emptyPreferences()) }.first()
        loaded = true
        val dated = stored[BODY]?.let(::parseEcbRates) ?: return
        current.value = dated
        fetchedAt = stored[FETCHED_AT]
    }

    private companion object {
        val BODY = stringPreferencesKey("body")
        val FETCHED_AT = longPreferencesKey("fetched_at")
    }
}
