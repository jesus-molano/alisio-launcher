package dev.jesusmolano.alisio.data.ai

import android.util.Log
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoReason
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.TaskSpec
import dev.jesusmolano.alisio.core.ai.nanoBackoff
import dev.jesusmolano.alisio.core.ai.nanoFailure
import dev.jesusmolano.alisio.core.ai.nanoOutput
import dev.jesusmolano.alisio.core.ai.nanoReason
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "GeminiNano"

// Lo ya respondido se guarda un rato en memoria: volver a escribir lo mismo no vuelve a gastar batería.
private const val CACHE_MILLIS = 30 * 60_000L
private const val CACHE_SIZE = 12

/**
 * Qué es la petición en caché para [GeminiNano.generateCached].
 */
data class GeminiRequest(val task: GeminiTask, val input: String, val target: String = "")

/**
 * En qué está el modelo en el teléfono.
 *
 * @param downloaded con [NanoAvailability.DOWNLOADING], lo bajado y el total en bytes, si se saben.
 * @param reason por qué no está o por qué falló la última descarga, para decirlo en Ajustes.
 * @param code el código de ML Kit de [reason], si AICore lo dio.
 */
data class NanoStatus(
    val availability: NanoAvailability,
    val downloaded: Long? = null,
    val total: Long? = null,
    val reason: NanoReason? = null,
    val code: Int? = null
)

/** Un intento contra AICore y el plazo que pidió para el siguiente (0 si no dio ninguno). */
private class Attempt(val result: NanoResult, val retryDelayMillis: Long = 0)

// Una repetición automática con BUSY no espera más que esto: más, y el dueño ya ha desistido.
private const val MAX_RETRY_WAIT_MILLIS = 32_000L

/**
 * Gemini Nano en el teléfono (docs/PLAN.md §8, fase 7, G1–G2 y G4a), con ML Kit GenAI sobre AICore:
 * sin clave, sin coste y sin que lo escrito salga del teléfono. AICore rechaza el uso en segundo
 * plano y Android limita cuánto lo usa cada app; quien llama lo pide solo con Alisio a la vista y
 * comprueba antes los interruptores: esta clase no sabe de ajustes. El modelo lo baja Android, una
 * vez, para todas las apps que lo usan.
 */
class GeminiNano(private val clock: Clock, private val scope: CoroutineScope) {
    private val model: GenerativeModel by lazy { Generation.getClient() }
    private val statusFlow = MutableStateFlow(NanoStatus(NanoAvailability.UNKNOWN))
    private val quota = MutableStateFlow(0L)

    // La salida cruda de las tareas que lee un programa (generateCached); la comprueba quien la pide.
    private val rawCache = LinkedHashMap<GeminiRequest, Pair<Long, String>>()

    // AICore atiende una petición a la vez: el resto espera aquí su turno, en orden de llegada.
    private val turn = Mutex()

    // El trabajo en curso que cede ante la barra (TaskSpec.yields).
    private val yielding = mutableSetOf<Job>()
    private var downloadJob: Job? = null

    /** Si el modelo está en el teléfono. Se pone al día con [refresh], no solo. */
    val status: StateFlow<NanoStatus> = statusFlow.asStateFlow()

    /**
     * Hasta cuándo (en milisegundos de [Clock]) Android ha cortado a Alisio por batería; 0 o una hora
     * pasada si no. La cuota es por app: mientras dura, [generate] no llama a AICore.
     */
    val quotaUntil: StateFlow<Long> = quota.asStateFlow()

    /** Mira si el modelo está (al abrir los ajustes o al volver a ellos). No baja nada. */
    fun refresh() {
        if (downloadJob?.isActive == true) return
        scope.launch { statusFlow.value = check() }
    }

    /** Pide a Android que baje el modelo, con su progreso en [status]. Solo con un toque del dueño. */
    fun download() {
        if (downloadJob?.isActive == true) return
        // Se ve al momento que ha empezado: Android puede tardar en mandar el primer progreso.
        statusFlow.value = NanoStatus(NanoAvailability.DOWNLOADING)
        downloadJob =
            scope.launch {
                try {
                    model.download().collect { event ->
                        val before = statusFlow.value
                        statusFlow.value =
                            when (event) {
                                is DownloadStatus.DownloadStarted ->
                                    NanoStatus(NanoAvailability.DOWNLOADING, 0, event.bytesToDownload)

                                is DownloadStatus.DownloadProgress ->
                                    NanoStatus(NanoAvailability.DOWNLOADING, event.totalBytesDownloaded, before.total)

                                is DownloadStatus.DownloadFailed -> {
                                    val code = event.e.errorCode
                                    Log.i(TAG, "No se ha podido bajar el modelo: $code")
                                    check().copy(reason = nanoReason(code), code = code)
                                }

                                else -> NanoStatus(NanoAvailability.AVAILABLE)
                            }
                    }
                    // Si el flujo acaba sin decir cómo, se pregunta: no se queda «Bajando…» para siempre.
                    if (statusFlow.value.availability == NanoAvailability.DOWNLOADING) statusFlow.value = check()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: GenAiException) {
                    Log.i(TAG, "No se ha podido bajar el modelo: ${e.errorCode}")
                    statusFlow.value = unavailable(e.errorCode)
                } catch (e: RuntimeException) {
                    Log.w(TAG, "No se ha podido bajar el modelo", e)
                    statusFlow.value = NanoStatus(NanoAvailability.UNAVAILABLE, reason = NanoReason.OTHER)
                }
            }
    }

    /**
     * Pide [prompt] a Nano con la temperatura, el tope y la limpieza de [spec]. Es el único sitio que
     * llama a AICore: pone las peticiones en fila, no llama mientras dura la cuota ([quotaUntil]) y repite
     * con BUSY solo [TaskSpec.busyRetries] veces. Una petición que no cede (la barra) cancela antes el
     * trabajo que sí cede, que entonces devuelve [NanoResult.Yielded]. Cancelar a quien llama cancela la
     * petición. Solo con Alisio a la vista.
     */
    suspend fun generate(prompt: String, spec: TaskSpec): NanoResult {
        blockedByQuota()?.let { return it }
        if (!spec.yields) cancelYielding()
        return if (spec.yields) {
            yieldable { withRetries(prompt, spec) }
        } else {
            withRetries(prompt, spec)
        }
    }

    /**
     * Como [generate] con la [TaskSpec] de la tarea de [request], pero lo que salió bien hace menos de
     * 30 minutos sale de memoria: volver a tocar «Entender con Gemini» con lo mismo escrito no gasta
     * batería ni cuota. Guarda la salida tal cual; quien llama la lee y la comprueba cada vez.
     *
     * @param fresh no mira la memoria: «Reintentar» tras una salida que quien llama no ha podido leer.
     */
    suspend fun generateCached(request: GeminiRequest, prompt: String, fresh: Boolean = false): NanoResult {
        if (!fresh) cached(request)?.let { return NanoResult.Ok(it) }
        val result = generate(prompt, specOf(request.task))
        if (result is NanoResult.Ok) {
            synchronized(rawCache) {
                rawCache.remove(request)
                rawCache[request] = clock.now() to result.text
                while (rawCache.size > CACHE_SIZE) rawCache.remove(rawCache.keys.first())
            }
        }
        return result
    }

    /**
     * La salida guardada por [generateCached] para [request] si tiene menos de 30 minutos; `null` si no.
     * Deja mirar la memoria antes de preparar una petición cara (medir tokens con [fits]).
     */
    fun cached(request: GeminiRequest): String? {
        val (at, text) = synchronized(rawCache) { rawCache[request] } ?: return null
        return text.takeIf { clock.now() - at < CACHE_MILLIS }
    }

    /**
     * Si [prompt] y la respuesta de [spec] caben juntos en el contexto de Nano, medido con `countTokens`
     * frente a `getTokenLimit` (unos 4.000 tokens). Sirve donde la entrada no se puede recortar por
     * caracteres sin romperla, como la lista de apps de «Buscar apps». `null` si AICore no lo sabe decir
     * (ocupado, cuota…): quien llama manda la petición tal cual y, si no cabe, recibe TOO_LARGE. Va por la
     * misma fila que [generate] porque AICore atiende una llamada a la vez; con la cuota agotada no llama.
     */
    suspend fun fits(prompt: String, spec: TaskSpec): Boolean? {
        if (blockedByQuota() != null) return null
        if (!spec.yields) cancelYielding()
        return turn.withLock {
            try {
                val used = model.countTokens(generateContentRequest(TextPart(prompt)) {}).totalTokens
                used + spec.maxOutputTokens <= model.getTokenLimit()
            } catch (e: CancellationException) {
                throw e
            } catch (e: GenAiException) {
                Log.i(TAG, "No se han podido contar los tokens: ${e.errorCode}")
                // La cuota vale igual aquí: hasta quotaUntil no se vuelve a llamar a AICore.
                if (nanoFailure(e.errorCode) == NanoFailure.QUOTA) {
                    val retryDelay = e.retryDelay?.toMillis() ?: 0L
                    quota.value = nanoBackoff(NanoFailure.QUOTA, retryDelay, clock.now()) ?: 0L
                }
                null
            } catch (e: RuntimeException) {
                Log.w(TAG, "No se han podido contar los tokens", e)
                null
            }
        }
    }

    /** El estado según AICore, con el motivo si no está. */
    private suspend fun check(): NanoStatus = try {
        val availability = availability(model.checkStatus())
        NanoStatus(availability, reason = NanoReason.NOT_NOW.takeIf { availability == NanoAvailability.UNAVAILABLE })
    } catch (e: CancellationException) {
        throw e
    } catch (e: GenAiException) {
        Log.i(TAG, "No se ha podido mirar el modelo: ${e.errorCode}")
        unavailable(e.errorCode)
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se ha podido mirar el modelo", e)
        NanoStatus(NanoAvailability.UNAVAILABLE, reason = NanoReason.OTHER)
    }

    private fun unavailable(code: Int) =
        NanoStatus(NanoAvailability.UNAVAILABLE, reason = nanoReason(code), code = code)

    private fun blockedByQuota(): NanoResult? = NanoResult.Failed(NanoFailure.QUOTA).takeIf {
        clock.now() < quota.value
    }

    private fun cancelYielding() {
        synchronized(yielding) { yielding.toList() }.forEach { it.cancel() }
    }

    /**
     * Corre [block] en un hijo que [cancelYielding] puede cancelar sin cancelar a quien llama: así
     * quien llama recibe [NanoResult.Yielded] y decide si lo pide otra vez.
     */
    private suspend fun yieldable(block: suspend () -> NanoResult): NanoResult = coroutineScope {
        val work = async { block() }
        synchronized(yielding) { yielding += work }
        try {
            work.await()
        } catch (e: CancellationException) {
            // Si quien llama sigue vivo, lo ha cancelado la barra; si no, se propaga su cancelación.
            ensureActive()
            NanoResult.Yielded
        } finally {
            synchronized(yielding) { yielding -= work }
        }
    }

    /** Repite con BUSY tras la espera de [nanoBackoff], fuera de la fila para no frenar a los demás. */
    private suspend fun withRetries(prompt: String, spec: TaskSpec): NanoResult {
        var attempt = 0
        while (true) {
            val tried = once(prompt, spec)
            val result = tried.result
            if (result !is NanoResult.Failed || result.reason != NanoFailure.BUSY || attempt >= spec.busyRetries) {
                return result
            }
            val now = clock.now()
            val wait = (nanoBackoff(NanoFailure.BUSY, tried.retryDelayMillis, now, attempt) ?: return result) - now
            if (wait > MAX_RETRY_WAIT_MILLIS) return result
            delay(wait)
            attempt++
        }
    }

    private suspend fun once(prompt: String, spec: TaskSpec): Attempt = turn.withLock {
        // Otra petición ha podido agotar la cuota mientras esta esperaba su turno.
        blockedByQuota()?.let { return@withLock Attempt(it) }
        try {
            val config: GenerateContentRequest.Builder.() -> Unit = {
                temperature = spec.temperature
                maxOutputTokens = spec.maxOutputTokens
            }
            val request = generateContentRequest(TextPart(prompt), config)
            val response = model.generateContent(request)
            val text = nanoOutput(response.candidates.firstOrNull()?.text.orEmpty(), spec.output)
            Attempt(if (text.isBlank()) NanoResult.Failed(NanoFailure.NO_ANSWER) else NanoResult.Ok(text))
        } catch (e: CancellationException) {
            throw e
        } catch (e: GenAiException) {
            // Al registro va solo el código: ni lo escrito ni la respuesta.
            Log.i(TAG, "Nano no ha respondido: ${e.errorCode}")
            val failure = nanoFailure(e.errorCode)
            val retryDelay = e.retryDelay?.toMillis() ?: 0L
            if (failure == NanoFailure.QUOTA) {
                quota.value = nanoBackoff(failure, retryDelay, clock.now()) ?: 0L
            }
            Attempt(NanoResult.Failed(failure), retryDelay)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Nano no admite la petición", e)
            Attempt(NanoResult.Failed(NanoFailure.OTHER))
        } catch (e: RuntimeException) {
            // AICore puede fallar de otras formas (servicio caído, actualización a medias).
            Log.w(TAG, "Nano ha fallado", e)
            Attempt(NanoResult.Failed(NanoFailure.OTHER))
        }
    }

    private fun availability(status: Int): NanoAvailability = when (status) {
        FeatureStatus.AVAILABLE -> NanoAvailability.AVAILABLE
        FeatureStatus.DOWNLOADING -> NanoAvailability.DOWNLOADING
        FeatureStatus.DOWNLOADABLE -> NanoAvailability.DOWNLOADABLE
        else -> NanoAvailability.UNAVAILABLE
    }
}
