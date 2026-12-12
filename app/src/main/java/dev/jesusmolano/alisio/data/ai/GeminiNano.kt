package dev.jesusmolano.alisio.data.ai

import android.util.Log
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import dev.jesusmolano.alisio.core.ai.GEMINI_MAX_OUTPUT_TOKENS
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.WebContext
import dev.jesusmolano.alisio.core.ai.geminiPrompt
import dev.jesusmolano.alisio.core.ai.nanoFailure
import dev.jesusmolano.alisio.core.ai.newsUrl
import dev.jesusmolano.alisio.core.ai.parseNewsRss
import dev.jesusmolano.alisio.core.ai.parseWikiExtract
import dev.jesusmolano.alisio.core.ai.plainText
import dev.jesusmolano.alisio.core.ai.wikiUrl
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.net.httpGetText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "GeminiNano"

// Lo ya respondido se guarda un rato en memoria: volver a escribir lo mismo no vuelve a gastar batería.
private const val CACHE_MILLIS = 30 * 60_000L
private const val CACHE_SIZE = 12

// Respuestas parecidas cada vez: es una barra, no un cuentacuentos.
private const val TEMPERATURE = 0.2f

/** Qué es la petición: lo escrito en la barra o lo copiado. Cada una tiene su propia respuesta. */
data class GeminiRequest(val task: GeminiTask, val input: String)

/** En qué está la respuesta de una [GeminiRequest]. */
sealed interface GeminiReply {
    val request: GeminiRequest

    data class Loading(override val request: GeminiRequest) : GeminiReply

    data class Done(override val request: GeminiRequest, val answer: GeminiAnswer) : GeminiReply

    data class Failed(override val request: GeminiRequest, val reason: NanoFailure) : GeminiReply
}

/**
 * En qué está el modelo en el teléfono.
 *
 * @param downloaded con [NanoAvailability.DOWNLOADING], lo bajado y el total en bytes, si se saben.
 */
data class NanoStatus(val availability: NanoAvailability, val downloaded: Long? = null, val total: Long? = null)

/**
 * Gemini Nano en el teléfono (docs/PLAN.md §8, fase 7, G1–G2), con ML Kit GenAI sobre AICore: sin
 * clave, sin coste y sin que lo escrito salga del teléfono. Solo trabaja cuando el dueño toca la fila
 * (AICore además rechaza el uso en segundo plano) y Android limita cuánto lo usa cada app. El modelo
 * lo baja Android, una vez, para todas las apps que lo usan. Quien llama comprueba antes los
 * interruptores: esta clase no sabe de ajustes.
 */
class GeminiNano(private val clock: Clock, private val scope: CoroutineScope) {
    private val model: GenerativeModel by lazy { Generation.getClient() }
    private val current = MutableStateFlow<GeminiReply?>(null)
    private val statusFlow = MutableStateFlow(NanoStatus(NanoAvailability.UNKNOWN))
    private val cache = LinkedHashMap<Pair<GeminiRequest, Boolean>, Pair<Long, GeminiAnswer>>()
    private var job: Job? = null
    private var downloadJob: Job? = null

    /** La última petición y en qué está; `null` hasta la primera. */
    val reply: StateFlow<GeminiReply?> = current.asStateFlow()

    /** Si el modelo está en el teléfono. Se pone al día con [refresh], no solo. */
    val status: StateFlow<NanoStatus> = statusFlow.asStateFlow()

    /** Mira si el modelo está (al abrir los ajustes o al encender la opción). No baja nada. */
    fun refresh() {
        if (downloadJob?.isActive == true) return
        scope.launch {
            statusFlow.value =
                try {
                    NanoStatus(availability(model.checkStatus()))
                } catch (e: GenAiException) {
                    Log.i(TAG, "No se ha podido mirar el modelo: ${e.errorCode}")
                    NanoStatus(NanoAvailability.UNAVAILABLE)
                } catch (e: RuntimeException) {
                    Log.w(TAG, "No se ha podido mirar el modelo", e)
                    NanoStatus(NanoAvailability.UNAVAILABLE)
                }
        }
    }

    /** Pide a Android que baje el modelo, con su progreso en [status]. Solo con un toque del dueño. */
    fun download() {
        if (downloadJob?.isActive == true) return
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
                                    Log.i(TAG, "No se ha podido bajar el modelo: ${event.e.errorCode}")
                                    NanoStatus(availability(model.checkStatus()))
                                }

                                else -> NanoStatus(NanoAvailability.AVAILABLE)
                            }
                    }
                } catch (e: GenAiException) {
                    Log.i(TAG, "No se ha podido bajar el modelo: ${e.errorCode}")
                    statusFlow.value = NanoStatus(NanoAvailability.UNAVAILABLE)
                } catch (e: RuntimeException) {
                    Log.w(TAG, "No se ha podido bajar el modelo", e)
                    statusFlow.value = NanoStatus(NanoAvailability.UNAVAILABLE)
                }
            }
    }

    /**
     * Pregunta [request] a Nano. Con [web], antes busca lo escrito en Google Noticias y en Wikipedia
     * (a la vez, en el idioma y el país de [locale]) y se lo pasa con la fecha de hoy: es lo único que
     * sale del teléfono, y solo en las preguntas. Lo respondido hace poco sale de memoria. Una
     * petición nueva cancela la anterior: solo se ve una respuesta a la vez.
     */
    fun ask(request: GeminiRequest, locale: Locale, web: Boolean) {
        val language = locale.language
        val useWiki = web && request.task == GeminiTask.ANSWER
        val cacheKey = request to useWiki
        val now = clock.now()
        cache[cacheKey]?.let { (at, answer) ->
            if (now - at < CACHE_MILLIS) {
                current.value = GeminiReply.Done(request, answer)
                return
            }
        }
        job?.cancel()
        current.value = GeminiReply.Loading(request)
        job =
            scope.launch {
                val context = if (useWiki) web(request.input, locale).takeUnless { it.isEmpty } else null
                val result =
                    try {
                        val response =
                            model.generateContent(
                                generateContentRequest(
                                    TextPart(geminiPrompt(request.task, request.input, language, context))
                                ) {
                                    temperature = TEMPERATURE
                                    maxOutputTokens = GEMINI_MAX_OUTPUT_TOKENS
                                }
                            )
                        val text = plainText(response.candidates.firstOrNull()?.text.orEmpty())
                        if (text.isBlank()) {
                            GeminiReply.Failed(request, NanoFailure.NO_ANSWER)
                        } else {
                            val answer = GeminiAnswer(text, context?.let(::sourcesOf).orEmpty())
                            remember(cacheKey, answer, clock.now())
                            GeminiReply.Done(request, answer)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: GenAiException) {
                        // Al registro va solo el código: ni lo escrito ni la respuesta.
                        Log.i(TAG, "Nano no ha respondido: ${e.errorCode}")
                        GeminiReply.Failed(request, nanoFailure(e.errorCode))
                    } catch (e: RuntimeException) {
                        // AICore puede fallar de otras formas (servicio caído, actualización a medias).
                        Log.w(TAG, "Nano ha fallado", e)
                        GeminiReply.Failed(request, NanoFailure.OTHER)
                    }
                current.value = result
            }
    }

    /** Olvida la respuesta a la vista (al cerrar la barra), sin tocar la memoria de lo respondido. */
    fun clear() {
        job?.cancel()
        current.value = null
    }

    /** Noticias y Wikipedia a la vez: lo que tarde la más lenta, con el tope de `httpGetText`. */
    private suspend fun web(query: String, locale: Locale): WebContext = coroutineScope {
        val news = async { httpGetText(newsUrl(query, locale.language, locale.country), TAG, "Google News") }
        val wiki = async { httpGetText(wikiUrl(query, locale.language), TAG, "Wikipedia") }
        WebContext(
            today = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)),
            wiki = wiki.await()?.let(::parseWikiExtract),
            headlines = news.await()?.let(::parseNewsRss).orEmpty()
        )
    }

    private fun sourcesOf(context: WebContext): List<String> = listOfNotNull(
        "Google News".takeIf { context.headlines.isNotEmpty() },
        context.wiki?.let { "Wikipedia · ${it.title}" }
    )

    private fun remember(key: Pair<GeminiRequest, Boolean>, answer: GeminiAnswer, at: Long) {
        cache.remove(key)
        cache[key] = at to answer
        while (cache.size > CACHE_SIZE) cache.remove(cache.keys.first())
    }

    private fun availability(status: Int): NanoAvailability = when (status) {
        FeatureStatus.AVAILABLE -> NanoAvailability.AVAILABLE
        FeatureStatus.DOWNLOADING -> NanoAvailability.DOWNLOADING
        FeatureStatus.DOWNLOADABLE -> NanoAvailability.DOWNLOADABLE
        else -> NanoAvailability.UNAVAILABLE
    }
}
