package dev.jesusmolano.alisio.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.IMAGE_TASKS
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoReason
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.Output
import dev.jesusmolano.alisio.core.ai.REWRITE_TASKS
import dev.jesusmolano.alisio.core.ai.RewriteResult
import dev.jesusmolano.alisio.core.ai.TaskSpec
import dev.jesusmolano.alisio.core.ai.WebContext
import dev.jesusmolano.alisio.core.ai.cleanRewrite
import dev.jesusmolano.alisio.core.ai.geminiPrompt
import dev.jesusmolano.alisio.core.ai.imagePrompt
import dev.jesusmolano.alisio.core.ai.nanoBackoff
import dev.jesusmolano.alisio.core.ai.nanoFailure
import dev.jesusmolano.alisio.core.ai.nanoOutput
import dev.jesusmolano.alisio.core.ai.nanoReason
import dev.jesusmolano.alisio.core.ai.newsUrl
import dev.jesusmolano.alisio.core.ai.parseNewsRss
import dev.jesusmolano.alisio.core.ai.parseWikiExtract
import dev.jesusmolano.alisio.core.ai.rewritePrompt
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.ai.translateSteps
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
 * Qué es la petición: lo escrito en la barra o lo copiado. Cada una tiene su propia respuesta.
 *
 * @param target con TRANSLATE, el idioma de `translateTarget`: va en la clave de la caché para que
 *   cambiar «Traducir a» no devuelva la traducción de antes.
 */
data class GeminiRequest(val task: GeminiTask, val input: String, val target: String = "")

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
    private val current = MutableStateFlow<GeminiReply?>(null)
    private val statusFlow = MutableStateFlow(NanoStatus(NanoAvailability.UNKNOWN))
    private val quota = MutableStateFlow(0L)
    private val imageFlow = MutableStateFlow<Boolean?>(null)
    private val cache = LinkedHashMap<Pair<GeminiRequest, Boolean>, Pair<Long, GeminiAnswer>>()

    // La salida cruda de las tareas que lee un programa (generateCached); la comprueba quien la pide.
    private val rawCache = LinkedHashMap<GeminiRequest, Pair<Long, String>>()

    // AICore atiende una petición a la vez: el resto espera aquí su turno, en orden de llegada.
    private val turn = Mutex()

    // El trabajo en curso que cede ante la barra (TaskSpec.yields).
    private val yielding = mutableSetOf<Job>()
    private var job: Job? = null
    private var downloadJob: Job? = null

    /** La última petición y en qué está; `null` hasta la primera. */
    val reply: StateFlow<GeminiReply?> = current.asStateFlow()

    /** Si el modelo está en el teléfono. Se pone al día con [refresh], no solo. */
    val status: StateFlow<NanoStatus> = statusFlow.asStateFlow()

    /**
     * Hasta cuándo (en milisegundos de [Clock]) Android ha cortado a Alisio por batería; 0 o una hora
     * pasada si no. La cuota es por app: mientras dura, [generate] no llama a AICore.
     */
    val quotaUntil: StateFlow<Long> = quota.asStateFlow()

    /**
     * Si Nano acepta imágenes en este teléfono: `null` hasta la primera petición con imagen, `true` si
     * ha respondido a una y `false` si AICore la ha rechazado ([NanoFailure.NO_IMAGE]). ML Kit 1.0.0 no
     * lo dice de antemano (`getAvailableFeatures` no tiene una función de imagen), así que se sabe al
     * probar. Vive en memoria: tras una actualización de AICore se vuelve a probar al abrir Alisio.
     */
    val imageInput: StateFlow<Boolean?> = imageFlow.asStateFlow()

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
     *
     * @param image una imagen que va delante de [prompt] en la misma petición (Prompt API multimodal).
     */
    suspend fun generate(prompt: String, spec: TaskSpec, image: Bitmap? = null): NanoResult {
        blockedByQuota()?.let { return it }
        if (!spec.yields) cancelYielding()
        return if (spec.yields) {
            yieldable { withRetries(prompt, spec, image) }
        } else {
            withRetries(prompt, spec, image)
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

    /**
     * Pregunta [request] a Nano. Con [web], antes busca lo escrito en Google Noticias y en Wikipedia
     * (a la vez, en el idioma y el país de [locale]) y se lo pasa con la fecha de hoy: es lo único que
     * sale del teléfono, y solo en las preguntas. Lo respondido hace poco sale de memoria. Una
     * petición nueva cancela la anterior: solo se ve una respuesta a la vez. Las de [REWRITE_TASKS]
     * devuelven el texto sin limpiar del todo ([Output.VERBATIM]); lo comprueba quien lo pinta con
     * `cleanRewrite`.
     *
     * @param fresh no mira la memoria: «Reintentar» tras una salida que `cleanRewrite` no acepta.
     */
    fun ask(request: GeminiRequest, locale: Locale, web: Boolean, fresh: Boolean = false) {
        val language = locale.language
        val useWiki = web && request.task == GeminiTask.ANSWER
        val cacheKey = request to useWiki
        val now = clock.now()
        if (!fresh) {
            cache[cacheKey]?.let { (at, answer) ->
                if (now - at < CACHE_MILLIS) {
                    current.value = GeminiReply.Done(request, answer)
                    return
                }
            }
        }
        job?.cancel()
        current.value = GeminiReply.Loading(request)
        job =
            scope.launch {
                val context = if (useWiki) web(request.input, locale).takeUnless { it.isEmpty } else null
                val result =
                    when (request.task) {
                        GeminiTask.TRANSLATE -> translate(request, language)

                        in REWRITE_TASKS ->
                            generate(
                                rewritePrompt(request.task, request.input, language, request.target),
                                specOf(request.task)
                            )

                        else -> generate(
                            geminiPrompt(request.task, request.input, language, context),
                            specOf(request.task)
                        )
                    }
                current.value =
                    when (result) {
                        is NanoResult.Ok -> {
                            val answer = GeminiAnswer(result.text, context?.let(::sourcesOf).orEmpty())
                            remember(cacheKey, answer, clock.now())
                            GeminiReply.Done(request, answer)
                        }

                        is NanoResult.Failed -> GeminiReply.Failed(request, result.reason)

                        // Las tareas de la barra no ceden (specOf); si pasara, es como si estuviera ocupado.
                        NanoResult.Yielded -> GeminiReply.Failed(request, NanoFailure.BUSY)
                    }
            }
    }

    // Traducir prueba los idiomas de translateSteps en orden: si Nano deja el texto igual, ya estaba en
    // ese idioma y se pasa al siguiente. Si todos lo dejan igual, la última salida dice «nada que cambiar».
    private suspend fun translate(request: GeminiRequest, language: String): NanoResult {
        val steps = translateSteps(language, request.target)
        var last: NanoResult = NanoResult.Failed(NanoFailure.BUSY)
        for (target in steps) {
            last =
                generate(
                    rewritePrompt(GeminiTask.TRANSLATE, request.input, language, target),
                    specOf(GeminiTask.TRANSLATE)
                )
            if (last !is NanoResult.Ok) return last
            if (cleanRewrite(GeminiTask.TRANSLATE, request.input, last.text) !is RewriteResult.Unchanged) return last
        }
        return last
    }

    /**
     * Pide a Nano que describa o copie el texto de una imagen ([IMAGE_TASKS]), con la respuesta en
     * [reply] como [ask]. [request] lleva en `input` una clave de la imagen (no sus píxeles), para que
     * volver a tocar el mismo chip salga de memoria sin leer la imagen otra vez. [load] la lee y la
     * reduce solo si hace falta preguntar; `null` si ya no se puede leer. La imagen no se guarda ni sale
     * del teléfono. Si AICore no acepta imágenes, falla con [NanoFailure.NO_IMAGE] y [imageInput] pasa
     * a `false`.
     */
    fun askImage(request: GeminiRequest, locale: Locale, load: suspend () -> Bitmap?) {
        require(request.task in IMAGE_TASKS) { "${request.task} no es una tarea de imagen" }
        val cacheKey = request to false
        cache[cacheKey]?.let { (at, answer) ->
            if (clock.now() - at < CACHE_MILLIS) {
                current.value = GeminiReply.Done(request, answer)
                return
            }
        }
        job?.cancel()
        current.value = GeminiReply.Loading(request)
        job =
            scope.launch {
                val image = load()
                if (image == null) {
                    current.value = GeminiReply.Failed(request, NanoFailure.OTHER)
                    return@launch
                }
                val prompt = imagePrompt(request.task, locale.language)
                current.value =
                    when (val result = generate(prompt, specOf(request.task), image)) {
                        is NanoResult.Ok -> {
                            val answer = GeminiAnswer(result.text)
                            remember(cacheKey, answer, clock.now())
                            GeminiReply.Done(request, answer)
                        }

                        is NanoResult.Failed -> GeminiReply.Failed(request, result.reason)

                        NanoResult.Yielded -> GeminiReply.Failed(request, NanoFailure.BUSY)
                    }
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
    private suspend fun withRetries(prompt: String, spec: TaskSpec, image: Bitmap?): NanoResult {
        var attempt = 0
        while (true) {
            val tried = once(prompt, spec, image)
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

    private suspend fun once(prompt: String, spec: TaskSpec, image: Bitmap?): Attempt = turn.withLock {
        // Otra petición ha podido agotar la cuota mientras esta esperaba su turno.
        blockedByQuota()?.let { return@withLock Attempt(it) }
        try {
            val config: GenerateContentRequest.Builder.() -> Unit = {
                temperature = spec.temperature
                maxOutputTokens = spec.maxOutputTokens
            }
            val request =
                if (image != null) {
                    generateContentRequest(ImagePart(image), TextPart(prompt), config)
                } else {
                    generateContentRequest(TextPart(prompt), config)
                }
            val response = model.generateContent(request)
            if (image != null) imageFlow.value = true
            val text = nanoOutput(response.candidates.firstOrNull()?.text.orEmpty(), spec.output)
            // Con VERBATIM una salida vacía puede ser la respuesta («no hay texto en la imagen»): la
            // lee quien la pidió. Con lo demás, vacía es que no ha respondido.
            val empty = text.isBlank() && !(image != null && spec.output == Output.VERBATIM)
            Attempt(if (empty) NanoResult.Failed(NanoFailure.NO_ANSWER) else NanoResult.Ok(text))
        } catch (e: CancellationException) {
            throw e
        } catch (e: GenAiException) {
            // Al registro va solo el código: ni lo escrito ni la respuesta.
            Log.i(TAG, "Nano no ha respondido${if (image != null) " (con imagen)" else ""}: ${e.errorCode}")
            val failure = imageFailure(image, nanoFailure(e.errorCode))
            val retryDelay = e.retryDelay?.toMillis() ?: 0L
            if (failure == NanoFailure.QUOTA) {
                quota.value = nanoBackoff(failure, retryDelay, clock.now()) ?: 0L
            }
            Attempt(NanoResult.Failed(failure), retryDelay)
        } catch (e: IllegalArgumentException) {
            // ML Kit rechaza así una parte que este modelo no admite (la imagen en un Nano solo de texto).
            Log.w(TAG, "Nano no admite la petición", e)
            Attempt(NanoResult.Failed(imageFailure(image, NanoFailure.OTHER, rejected = true)))
        } catch (e: RuntimeException) {
            // AICore puede fallar de otras formas (servicio caído, actualización a medias).
            Log.w(TAG, "Nano ha fallado", e)
            Attempt(NanoResult.Failed(NanoFailure.OTHER))
        }
    }

    /**
     * Con imagen, un «no está» con el modelo listo o el rechazo de ML Kit a la parte de imagen
     * ([rejected], su IllegalArgumentException) es que este Nano no acepta imágenes: se recuerda en
     * [imageInput] para no volver a ofrecerlas hasta reiniciar Alisio. Un OTHER de AICore no cuenta:
     * llega también por fallos pasajeros, y apagaría la función toda la sesión. Sin imagen, [failure] tal cual.
     */
    private fun imageFailure(image: Bitmap?, failure: NanoFailure, rejected: Boolean = false): NanoFailure {
        if (image == null) return failure
        val modelReady = statusFlow.value.availability == NanoAvailability.AVAILABLE
        if (!rejected && !(failure == NanoFailure.NOT_READY && modelReady)) return failure
        // Si ya ha respondido a una imagen, el fallo es de esta petición, no del teléfono.
        if (imageFlow.value == true) return failure
        imageFlow.value = false
        return NanoFailure.NO_IMAGE
    }

    private fun availability(status: Int): NanoAvailability = when (status) {
        FeatureStatus.AVAILABLE -> NanoAvailability.AVAILABLE
        FeatureStatus.DOWNLOADING -> NanoAvailability.DOWNLOADING
        FeatureStatus.DOWNLOADABLE -> NanoAvailability.DOWNLOADABLE
        else -> NanoAvailability.UNAVAILABLE
    }
}
