package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.json.JsonException
import dev.jesusmolano.alisio.core.json.parseJson
import java.net.URLEncoder

/**
 * Lo que se pide a Gemini Nano. Cada tarea tiene su [TaskSpec] ([specOf]). [geminiPrompt] solo
 * escribe el texto de las de la barra que ya existen (ANSWER y SUMMARY); el resto lleva su propio texto
 * en su módulo y llega a `GeminiNano.generate` ya escrito.
 */
enum class GeminiTask {
    /** Una pregunta escrita en la barra. */
    ANSWER,

    /** Un resumen de lo copiado. */
    SUMMARY,

    /** Una orden de la barra o de una nota convertida en JSON (cita, alarma, llamada…). */
    INTENT,

    /** Corregir lo copiado. */
    FIX,

    /** Traducir lo copiado. */
    TRANSLATE,

    /** Reescribir lo copiado en tono formal. */
    REWRITE_FORMAL,

    /** Reescribir lo copiado más corto. */
    REWRITE_SHORT,

    /** Elegir apps instaladas por lo que hacen. */
    FIND_APPS,

    /** Describir una imagen copiada. */
    IMAGE_DESCRIBE,

    /** Copiar el texto de una imagen. */
    IMAGE_TEXT,

    /** Sugerir respuestas a un mensaje. */
    REPLY,

    /** Resumir los avisos pendientes. */
    DIGEST,

    /** La frase de Tu día. */
    DAY_BRIEF,

    /** Repartir apps en Zonas. */
    ZONES,

    /** Por qué Ahora propone su placa, en una frase (al mantenerla). */
    NOW_WHY
}

/** Cómo se limpia la salida de Nano antes de dársela a quien la pidió ([nanoOutput]). */
enum class Output {
    /** Texto para leer: sin markdown, con viñetas «• » ([plainText]). */
    PLAIN,

    /** Texto del dueño reescrito: se deja tal cual salvo las vallas de código, porque un «- » suyo vale. */
    VERBATIM,

    /** JSON para un lector: sin vallas; `plainText` lo estropearía (cambia «- » y quita comillas invertidas). */
    JSON
}

/**
 * Cómo se pide cada [GeminiTask].
 *
 * @param maxInputChars lo que cabe de lo escrito o lo copiado; entrada y salida comparten unos 4.000 tokens.
 * @param yields si una petición de la barra la cancela: es trabajo del Inicio o de Zonas, que se puede
 *   repetir, y el dueño espera a la barra con el dedo puesto.
 * @param busyRetries cuántas veces se repite sola con BUSY tras su espera ([nanoBackoff]).
 */
data class TaskSpec(
    val temperature: Float,
    val maxOutputTokens: Int,
    val maxInputChars: Int,
    val output: Output,
    val yields: Boolean = false,
    val busyRetries: Int = 0
)

// Los topes de cada tarea salen de los diseños de G4: lo justo para la respuesta que se pinta.
private const val BAR_TEMPERATURE = 0.2f
private const val REPLY_TEMPERATURE = 0.4f
private const val REWRITE_MAX_INPUT = 1_500
private const val REWRITE_MAX_OUTPUT = 700
private const val SHORT_MAX_OUTPUT = 400
private const val INTENT_MAX_INPUT = 500

// Deja sitio al texto de un mensaje dentro del JSON: cortado, el JSON queda sin cerrar y no se lee.
private const val INTENT_MAX_OUTPUT = 200
private const val FIND_APPS_MAX_OUTPUT = 60
private const val IMAGE_DESCRIBE_MAX_OUTPUT = 120
private const val IMAGE_TEXT_MAX_OUTPUT = 600
private const val REPLY_MAX_INPUT = 1_000
private const val REPLY_MAX_OUTPUT = 60
private const val DIGEST_MAX_INPUT = 3_000
private const val BRIEF_MAX_INPUT = 2_000
private const val BRIEF_MAX_OUTPUT = 80
private const val ZONES_MAX_OUTPUT = 512

// La barra repite una vez con BUSY; Zonas, que es largo y pedido, hasta cinco (docs de ML Kit: de 5 a 10).
private const val BAR_BUSY_RETRIES = 1
private const val ZONES_BUSY_RETRIES = 5

/**
 * La [TaskSpec] de [task]. Lo que lee un programa (JSON) y lo que debe copiar sin inventar va con
 * temperatura 0; las respuestas sugeridas, con algo más, para que no salgan tres iguales.
 */
fun specOf(task: GeminiTask): TaskSpec = when (task) {
    GeminiTask.ANSWER, GeminiTask.SUMMARY ->
        TaskSpec(
            BAR_TEMPERATURE,
            GEMINI_MAX_OUTPUT_TOKENS,
            GEMINI_MAX_INPUT,
            Output.PLAIN,
            busyRetries = BAR_BUSY_RETRIES
        )

    GeminiTask.INTENT ->
        TaskSpec(0f, INTENT_MAX_OUTPUT, INTENT_MAX_INPUT, Output.JSON, busyRetries = BAR_BUSY_RETRIES)

    GeminiTask.FIX, GeminiTask.TRANSLATE, GeminiTask.REWRITE_FORMAL ->
        TaskSpec(
            BAR_TEMPERATURE,
            REWRITE_MAX_OUTPUT,
            REWRITE_MAX_INPUT,
            Output.VERBATIM,
            busyRetries = BAR_BUSY_RETRIES
        )

    GeminiTask.REWRITE_SHORT ->
        TaskSpec(BAR_TEMPERATURE, SHORT_MAX_OUTPUT, REWRITE_MAX_INPUT, Output.VERBATIM, busyRetries = BAR_BUSY_RETRIES)

    GeminiTask.FIND_APPS ->
        TaskSpec(0f, FIND_APPS_MAX_OUTPUT, GEMINI_MAX_INPUT, Output.JSON, busyRetries = BAR_BUSY_RETRIES)

    GeminiTask.IMAGE_DESCRIBE ->
        TaskSpec(
            BAR_TEMPERATURE,
            IMAGE_DESCRIBE_MAX_OUTPUT,
            GEMINI_MAX_INPUT,
            Output.PLAIN,
            busyRetries = BAR_BUSY_RETRIES
        )

    GeminiTask.IMAGE_TEXT ->
        TaskSpec(0f, IMAGE_TEXT_MAX_OUTPUT, GEMINI_MAX_INPUT, Output.VERBATIM, busyRetries = BAR_BUSY_RETRIES)

    GeminiTask.REPLY ->
        TaskSpec(REPLY_TEMPERATURE, REPLY_MAX_OUTPUT, REPLY_MAX_INPUT, Output.PLAIN, yields = true)

    GeminiTask.DIGEST ->
        TaskSpec(BAR_TEMPERATURE, BRIEF_MAX_OUTPUT, DIGEST_MAX_INPUT, Output.PLAIN, yields = true)

    GeminiTask.DAY_BRIEF ->
        TaskSpec(BAR_TEMPERATURE, BRIEF_MAX_OUTPUT, BRIEF_MAX_INPUT, Output.PLAIN, yields = true)

    GeminiTask.ZONES ->
        TaskSpec(0f, ZONES_MAX_OUTPUT, GEMINI_MAX_INPUT, Output.JSON, yields = true, busyRetries = ZONES_BUSY_RETRIES)

    // Se pide al mantener la placa, pero es trabajo del Inicio: la barra lo corta y la hoja se queda
    // con el motivo de la regla.
    GeminiTask.NOW_WHY ->
        TaskSpec(BAR_TEMPERATURE, BRIEF_MAX_OUTPUT, BRIEF_MAX_INPUT, Output.PLAIN, yields = true)
}

/** Lo que devuelve `GeminiNano.generate`. */
sealed interface NanoResult {
    /**
     * La salida ya limpia según su [Output]. Nunca en blanco, salvo al copiar el texto de una imagen
     * ([GeminiTask.IMAGE_TEXT]): ahí vacía es «no hay texto» (`cleanTranscript`).
     */
    data class Ok(val text: String) : NanoResult

    data class Failed(val reason: NanoFailure) : NanoResult

    /** Una petición de la barra ha cancelado esta ([TaskSpec.yields]): se puede pedir otra vez luego. */
    data object Yielded : NanoResult
}

// Con BUSY sin plazo, la espera empieza en 1 s y se dobla en cada intento, hasta 32 s.
private const val BUSY_BASE_MILLIS = 1_000L
private const val BUSY_MAX_SHIFT = 5

// Con la cuota agotada y sin plazo, ML Kit pide esperar una hora.
private const val QUOTA_DEFAULT_MILLIS = 60 * 60_000L

/**
 * Cuándo se puede volver a pedir a Nano tras [failure], según ML Kit: con BUSY, tras [retryDelayMillis]
 * o, sin él, con espera exponencial por [attempt]; con QUOTA, tras [retryDelayMillis] o una hora. Con
 * cualquier otro fallo no sirve repetir y da `null`. La cuota es por app: quien la recibe la guarda para
 * todas las peticiones (`GeminiNano.quotaUntil`).
 */
fun nanoBackoff(failure: NanoFailure, retryDelayMillis: Long, now: Long, attempt: Int = 0): Long? = when (failure) {
    NanoFailure.BUSY ->
        now + if (retryDelayMillis > 0) retryDelayMillis else BUSY_BASE_MILLIS shl attempt.coerceIn(0, BUSY_MAX_SHIFT)

    NanoFailure.QUOTA -> now + if (retryDelayMillis > 0) retryDelayMillis else QUOTA_DEFAULT_MILLIS

    else -> null
}

private val Fence = Regex("""^\s*```[\w-]*\s*\n?|\n?\s*```\s*$""")

/**
 * Limpia la salida cruda de Nano según [output]. Nano envuelve a veces el JSON o el texto en vallas de
 * markdown aunque se le pida que no; solo [Output.PLAIN] pasa por [plainText].
 */
fun nanoOutput(raw: String, output: Output): String = when (output) {
    Output.PLAIN -> plainText(raw)
    Output.VERBATIM, Output.JSON -> raw.replace(Fence, "").trim()
}

/**
 * Por qué el modelo no está o no se puede usar, para decirlo en Ajustes → Búsqueda → Gemini Nano.
 * Sale del código de `GenAiException` de AICore ([nanoReason]).
 */
enum class NanoReason {
    /** AICore falta o está desactivado. */
    NO_AICORE,

    /** Hay que actualizar AICore o Android. */
    UPDATE_NEEDED,

    /** El teléfono no lo admite (o tiene el bootloader abierto). */
    NOT_SUPPORTED,

    /** AICore dice que no está sin dar un código: puede estar preparándose tras una actualización. */
    NOT_NOW,

    /** No cabe el modelo. */
    NO_SPACE,

    /** Android ha limitado el uso de Alisio por batería. */
    QUOTA,

    /** Ocupado con otra app. */
    BUSY,

    /** Solo funciona con Alisio a la vista. */
    BACKGROUND,

    /** Un código que no se conoce. */
    OTHER
}

/**
 * Traduce el código de `GenAiException.ErrorCode` (ML Kit GenAI 1.0.0) a [NanoReason]; `null`, cuando
 * `checkStatus` dice UNAVAILABLE sin excepción, es [NanoReason.NOT_NOW].
 */
fun nanoReason(errorCode: Int?): NanoReason = when (errorCode) {
    null -> NanoReason.NOT_NOW

    // NOT_AVAILABLE
    8 -> NanoReason.NO_AICORE

    // NEEDS_SYSTEM_UPDATE, AICORE_INCOMPATIBLE
    604, -101 -> NanoReason.UPDATE_NEEDED

    // NOT_SUPPORTED, FEATURE_NOT_FOUND
    16, 606 -> NanoReason.NOT_SUPPORTED

    // NOT_ENOUGH_DISK_SPACE
    501 -> NanoReason.NO_SPACE

    // PER_APP_BATTERY_USE_QUOTA_EXCEEDED
    27 -> NanoReason.QUOTA

    // BUSY
    9 -> NanoReason.BUSY

    // BACKGROUND_USE_BLOCKED
    30 -> NanoReason.BACKGROUND

    else -> NanoReason.OTHER
}

/**
 * La respuesta ya lista para pintar: texto plano, sin markdown.
 *
 * @param sources de dónde ha leído Nano antes de responder («Wikipedia · Torre Eiffel», «Google
 *   Noticias»), si se ha buscado en internet.
 */
data class GeminiAnswer(val text: String, val sources: List<String> = emptyList())

/** El principio de un artículo de Wikipedia: lo que Nano lee antes de responder. */
data class WikiExtract(val title: String, val text: String)

/** Un titular de Google Noticias y el medio que lo da. */
data class Headline(val title: String, val source: String?)

/**
 * Lo encontrado en internet para una pregunta. Nano no sabe nada de después de entrenarse ni qué día
 * es: con esto puede responder a lo de hoy.
 *
 * @param today la fecha de hoy en palabras, para que sepa qué es «ayer».
 */
data class WebContext(val today: String, val wiki: WikiExtract? = null, val headlines: List<Headline> = emptyList()) {
    val isEmpty: Boolean get() = wiki == null && headlines.isEmpty()
}

/** Cuántos titulares se pasan a Nano: más no caben junto a la entradilla. */
const val MAX_HEADLINES = 6

/** Lo que se pasa a Nano de un artículo: la entradilla, que es donde están los datos. */
const val WIKI_MAX_CONTEXT = 2_500

/**
 * Lo que cabe de entrada. Gemini Nano admite unos 4.000 tokens entre entrada y salida; 6.000
 * caracteres dejan sitio a las instrucciones y a la respuesta en español o en inglés.
 */
const val GEMINI_MAX_INPUT = 6_000

/** Lo más largo que se deja escribir a Nano: una respuesta de barra, no un ensayo. */
const val GEMINI_MAX_OUTPUT_TOKENS = 320

/** Palabras que bastan para que lo escrito parezca una pregunta y no el nombre de una app. */
private const val QUESTION_WORDS = 3

/**
 * Si la barra ofrece «Responder aquí con Gemini» para [query]. Siempre que no se encuentra nada
 * ([fallback]); con resultados, solo si lo escrito parece una pregunta: acaba o empieza en
 * interrogación o tiene varias palabras. Así no estorba al buscar una app por su nombre.
 */
fun offersGemini(query: String, fallback: Boolean): Boolean {
    val text = query.trim()
    if (text.length < 2) return false
    if (fallback) return true
    if (text.endsWith('?') || text.startsWith('¿')) return true
    return text.split(Regex("\\s+")).size >= QUESTION_WORDS
}

/**
 * El texto que se manda a Nano: las instrucciones y, detrás, lo escrito o lo copiado (recortado al
 * [TaskSpec.maxInputChars] de [task]). Solo ANSWER y SUMMARY; otra tarea lanza
 * `IllegalArgumentException`. Van en el mismo texto porque no todas las versiones de Nano admiten
 * instrucciones de sistema. Están en inglés, que Nano sigue mejor, y piden contestar en el idioma de
 * [language] (el del sistema, como «es»): la pregunta puede ser una palabra suelta.
 */
fun geminiPrompt(task: GeminiTask, input: String, language: String, context: WebContext? = null): String {
    val text = input.trim().take(specOf(task).maxInputChars)
    return when (task) {
        GeminiTask.ANSWER -> {
            val excerpt = context?.let(::contextText).orEmpty()
            "You answer questions typed into a phone's search bar. Reply in the language with code " +
                "'$language' unless the question is clearly in another language. Be direct and brief: at " +
                "most 80 words, the answer first, no preamble. If you are not sure, say so in one sentence " +
                "instead of guessing. Plain text only, no markdown; for a list, start each line with '• '." +
                excerpt + "\n\nQuestion: $text"
        }

        GeminiTask.SUMMARY ->
            "Summarize the text below, which the user copied on their phone. Reply in the language with " +
                "code '$language' unless the text is clearly in another language. At most 3 short lines, each " +
                "starting with '• ', the most important point first. Plain text only, no markdown, no preamble." +
                "\n\nText:\n$text"

        // Las demás tareas escriben su texto en su módulo (respuestas, Tu día, Zonas…).
        else -> throw IllegalArgumentException("$task no se pregunta desde la barra")
    }
}

/** Si Gemini Nano está en el teléfono, según `checkStatus` de AICore. */
enum class NanoAvailability {
    /** Aún no se ha mirado. */
    UNKNOWN,

    /** Este teléfono no lo tiene (o el sistema no lo deja usar ahora). */
    UNAVAILABLE,

    /** Lo tiene, pero falta bajar el modelo: lo baja Android, no Alisio. */
    DOWNLOADABLE,

    /** Android lo está bajando. */
    DOWNLOADING,

    /** Listo para usar. */
    AVAILABLE
}

/** Por qué no ha respondido Nano, en lo que le importa al dueño. */
enum class NanoFailure {
    /** Ocupado con otra app: probar en un momento. */
    BUSY,

    /** Android limita cuánto lo usa cada app para cuidar la batería: probar más tarde. */
    QUOTA,

    /** El modelo no está (sin bajar, o el teléfono no lo tiene). */
    NOT_READY,

    /** Lo copiado es demasiado largo para Nano. */
    TOO_LARGE,

    /** Nano no ha querido responder a eso o no ha sabido. */
    NO_ANSWER,

    /** Este Nano solo lee texto: AICore ha rechazado la imagen (`GeminiNano.imageInput`). */
    NO_IMAGE,

    /** El dueño salió de Alisio a mitad: AICore solo atiende en primer plano. Pasa al volver. */
    BACKGROUND,

    /** Cualquier otra cosa. */
    OTHER
}

/**
 * Traduce el código de `GenAiException.ErrorCode` a [NanoFailure]. Los números son los de ML Kit
 * GenAI 1.0.0; uno que no se conoce es [NanoFailure.OTHER].
 */
fun nanoFailure(errorCode: Int): NanoFailure = when (errorCode) {
    // BUSY
    9 -> NanoFailure.BUSY

    // PER_APP_BATTERY_USE_QUOTA_EXCEEDED
    27 -> NanoFailure.QUOTA

    // NOT_AVAILABLE, NOT_SUPPORTED, NEEDS_SYSTEM_UPDATE, FEATURE_NOT_FOUND, AICORE_INCOMPATIBLE
    8, 16, 604, 606, -101 -> NanoFailure.NOT_READY

    // REQUEST_TOO_LARGE
    12 -> NanoFailure.TOO_LARGE

    // RESPONSE_PROCESSING_ERROR, RESPONSE_GENERATION_ERROR
    11, 15 -> NanoFailure.NO_ANSWER

    // BACKGROUND_USE_BLOCKED: transitorio; no dice nada de lo que el modelo admite.
    30 -> NanoFailure.BACKGROUND

    else -> NanoFailure.OTHER
}

private val Bold = Regex("""\*\*(.+?)\*\*|__(.+?)__""")
private val Italic = Regex("""(?<![*\w])\*(?!\s)(.+?)(?<!\s)\*(?![*\w])""")
private val Code = Regex("`([^`]+)`")
private val Link = Regex("""\[([^\]]+)]\((\S+?)\)""")
private val Heading = Regex("""^#{1,6}\s+""")
private val Bullet = Regex("""^\s*[-*+]\s+""")

/**
 * Quita el markdown que Nano pone aunque se le pida texto plano: negritas, cursivas, código,
 * enlaces y títulos. Las viñetas pasan a «• » y sobran las líneas en blanco repetidas.
 */
fun plainText(text: String): String = text.lines()
    .map { line ->
        line.replace(Heading, "")
            .replace(Bullet, "• ")
            .replace(Bold) { it.groupValues[1].ifEmpty { it.groupValues[2] } }
            .replace(Italic) { it.groupValues[1] }
            .replace(Code) { it.groupValues[1] }
            .replace(Link) { it.groupValues[1] }
            .trimEnd()
    }
    .joinToString("\n")
    .replace(Regex("\n{3,}"), "\n\n")
    .trim()

/**
 * La consulta a Wikipedia en el idioma [language]: una sola petición que busca [query] y devuelve
 * la entradilla en texto plano del primer artículo. Sin cuenta ni clave; solo sale lo escrito.
 */
fun wikiUrl(query: String, language: String): String {
    val lang = language.lowercase().takeIf { it.matches(Regex("[a-z]{2,3}")) } ?: "en"
    val q = URLEncoder.encode(query.trim().take(WIKI_MAX_QUERY), "UTF-8")
    return "https://$lang.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&redirects=1" +
        "&generator=search&gsrlimit=1&gsrsearch=$q&prop=extracts&exintro=1&explaintext=1"
}

/** Más larga que esto, lo escrito ya no es una búsqueda. */
private const val WIKI_MAX_QUERY = 200

/** Lee la respuesta de [wikiUrl]: el título y la entradilla; `null` si no hay artículo o viene vacío. */
fun parseWikiExtract(body: String): WikiExtract? {
    val root =
        try {
            parseJson(body) as? Map<*, *>
        } catch (e: JsonException) {
            null
        } ?: return null
    val page = ((root["query"] as? Map<*, *>)?.get("pages") as? List<*>)?.firstOrNull() as? Map<*, *> ?: return null
    val title = page["title"] as? String ?: return null
    val extract = (page["extract"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return WikiExtract(title, extract.take(WIKI_MAX_CONTEXT))
}

/** Lo encontrado, en el texto que lee Nano: la fecha, los titulares y la entradilla. */
private fun contextText(context: WebContext): String = buildString {
    append("\n\nToday is ${context.today}.")
    if (context.headlines.isNotEmpty()) {
        append(" Recent news headlines found for the question (use them for current events):")
        context.headlines.forEach { append("\n- ${it.title}${it.source?.let { s -> " ($s)" }.orEmpty()}") }
    }
    context.wiki?.let {
        append("\n\nExcerpt from the Wikipedia article \"${it.title}\" (use it if relevant, ignore it if not):\n")
        append(it.text.take(WIKI_MAX_CONTEXT))
    }
}

/**
 * La búsqueda de Google Noticias por RSS, en el idioma y el país del sistema: sin cuenta ni clave,
 * solo sale lo escrito.
 */
fun newsUrl(query: String, language: String, country: String): String {
    val lang = language.lowercase().takeIf { it.matches(Regex("[a-z]{2,3}")) } ?: "en"
    val region = country.uppercase().takeIf { it.matches(Regex("[A-Z]{2}")) } ?: "US"
    val q = URLEncoder.encode(query.trim().take(WIKI_MAX_QUERY), "UTF-8")
    return "https://news.google.com/rss/search?q=$q&hl=$lang-$region&gl=$region&ceid=$region:$lang"
}

private val Item = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
private val ItemTitle = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)
private val ItemSource = Regex("<source[^>]*>(.*?)</source>", RegexOption.DOT_MATCHES_ALL)

/**
 * Los primeros titulares del RSS de [newsUrl]. Google pone el medio detrás del título («… - El País»):
 * se quita de ahí, porque ya va aparte.
 */
fun parseNewsRss(body: String): List<Headline> = Item.findAll(body).mapNotNull { item ->
    val block = item.groupValues[1]
    val title = ItemTitle.find(block)?.groupValues?.get(1)?.let(::xmlText) ?: return@mapNotNull null
    val source = ItemSource.find(block)?.groupValues?.get(1)?.let(::xmlText)?.takeIf { it.isNotBlank() }
    val clean = if (source != null) title.removeSuffix(" - $source") else title
    clean.takeIf { it.isNotBlank() }?.let { Headline(it, source) }
}.take(MAX_HEADLINES).toList()

/** El texto de un elemento XML: sin CDATA y con las entidades corrientes resueltas. */
private fun xmlText(raw: String): String = raw.trim()
    .removePrefix("<![CDATA[").removeSuffix("]]>")
    .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
    .replace("&amp;", "&")
    .trim()
