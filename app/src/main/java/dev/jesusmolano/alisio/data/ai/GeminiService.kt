package dev.jesusmolano.alisio.data.ai

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.GeminiModel
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.geminiRequestBody
import dev.jesusmolano.alisio.core.ai.geminiUrl
import dev.jesusmolano.alisio.core.ai.parseGeminiAnswer
import dev.jesusmolano.alisio.core.ai.parseGeminiError
import dev.jesusmolano.alisio.core.time.Clock
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Aparte de los ajustes: así la clave no viaja en la copia de Alisio (`settings.snapshot()`).
private val Context.geminiStore by preferencesDataStore("gemini")

private const val TAG = "Gemini"

// Una respuesta con búsqueda en Google puede tardar; más de esto ya no sirve en una barra.
private const val TIMEOUT_MILLIS = 30_000

// Lo ya respondido se guarda un rato en memoria: volver a escribir lo mismo no vuelve a pagar.
private const val CACHE_MILLIS = 30 * 60_000L
private const val CACHE_SIZE = 12

/** Qué es la petición: lo escrito en la barra o lo copiado. Cada una tiene su propia respuesta. */
data class GeminiRequest(val task: GeminiTask, val input: String)

/** En qué está la respuesta de una [GeminiRequest]. */
sealed interface GeminiReply {
    val request: GeminiRequest

    data class Loading(override val request: GeminiRequest) : GeminiReply

    data class Done(override val request: GeminiRequest, val answer: GeminiAnswer) : GeminiReply

    /**
     * @param code el código HTTP, o `null` sin red.
     * @param message el motivo que da la API, si lo da.
     */
    data class Failed(override val request: GeminiRequest, val code: Int?, val message: String?) : GeminiReply
}

/**
 * Preguntas a Gemini desde la barra (docs/PLAN.md §8, fase 7, G1). Solo pregunta cuando el dueño
 * toca la fila: nunca al escribir ni con Enter, y nada en segundo plano. Lo que sale del teléfono es
 * lo escrito (o lo copiado, al pedir un resumen) y la clave del dueño, que va en una cabecera. Quien
 * llama comprueba antes el interruptor: esta clase no sabe de ajustes.
 */
class GeminiService(context: Context, private val clock: Clock, private val scope: CoroutineScope) {
    private val store = context.applicationContext.geminiStore
    private val current = MutableStateFlow<GeminiReply?>(null)
    private val cache = LinkedHashMap<GeminiRequest, Pair<Long, GeminiAnswer>>()
    private var job: Job? = null

    /** La última petición y en qué está; `null` hasta la primera. */
    val reply: StateFlow<GeminiReply?> = current.asStateFlow()

    /** La clave guardada; `null` si no hay. */
    val key: StateFlow<String?> =
        store.data
            .catch { emit(emptyPreferences()) }
            .map { it[KEY]?.takeIf(String::isNotBlank) }
            .stateIn(scope, SharingStarted.Eagerly, null)

    fun setKey(value: String?) {
        scope.launch {
            try {
                store.edit { prefs ->
                    val clean = value?.trim().orEmpty()
                    if (clean.isEmpty()) prefs.remove(KEY) else prefs[KEY] = clean
                }
            } catch (e: IOException) {
                Log.w(TAG, "No se ha podido guardar la clave", e)
            }
        }
    }

    /**
     * Pregunta [request] a [model]. Si ya está respondida hace poco, la respuesta sale de memoria. Una
     * petición nueva cancela la anterior: solo se ve una respuesta a la vez.
     */
    fun ask(request: GeminiRequest, model: GeminiModel, search: Boolean, language: String) {
        val now = clock.now()
        cache[request]?.let { (at, answer) ->
            if (now - at < CACHE_MILLIS) {
                current.value = GeminiReply.Done(request, answer)
                return
            }
        }
        val apiKey = key.value
        if (apiKey == null) {
            current.value = GeminiReply.Failed(request, code = null, message = null)
            return
        }
        job?.cancel()
        current.value = GeminiReply.Loading(request)
        job =
            scope.launch {
                val body = geminiRequestBody(request.task, request.input, language, search)
                val result = post(geminiUrl(model), body, apiKey)
                val answer = result.body?.takeIf { result.code in 200..299 }?.let(::parseGeminiAnswer)
                current.value =
                    if (answer != null) {
                        remember(request, answer, clock.now())
                        GeminiReply.Done(request, answer)
                    } else {
                        GeminiReply.Failed(request, result.code, parseGeminiError(result.body))
                    }
            }
    }

    /** Olvida la respuesta a la vista (al cerrar la barra), sin tocar la memoria de lo respondido. */
    fun clear() {
        job?.cancel()
        current.value = null
    }

    private fun remember(request: GeminiRequest, answer: GeminiAnswer, at: Long) {
        cache.remove(request)
        cache[request] = at to answer
        while (cache.size > CACHE_SIZE) cache.remove(cache.keys.first())
    }

    private class Response(val code: Int?, val body: String?)

    private suspend fun post(url: String, body: String, apiKey: String): Response = withContext(Dispatchers.IO) {
        val connection =
            try {
                URL(url).openConnection() as HttpURLConnection
            } catch (e: IOException) {
                Log.w(TAG, "No se ha podido preparar la petición", e)
                return@withContext Response(null, null)
            }
        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.useCaches = false
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            // Al registro va solo el código: ni lo escrito ni la respuesta.
            if (code !in 200..299) Log.w(TAG, "Gemini ha respondido $code")
            Response(code, stream?.bufferedReader()?.use { it.readText() })
        } catch (e: IOException) {
            Log.i(TAG, "Sin respuesta de Gemini: ${e.javaClass.simpleName}")
            Response(null, null)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        val KEY = stringPreferencesKey("api_key")
    }
}
