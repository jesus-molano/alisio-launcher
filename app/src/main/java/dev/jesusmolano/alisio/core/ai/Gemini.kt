package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.json.JsonException
import dev.jesusmolano.alisio.core.json.parseJson
import java.net.URLEncoder

/** Lo que se pide a Gemini Nano: una pregunta de la barra o un resumen de lo copiado. */
enum class GeminiTask { ANSWER, SUMMARY }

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
 * El texto que se manda a Nano: las instrucciones y, detrás, lo escrito o lo copiado (recortado a
 * [GEMINI_MAX_INPUT]). Van en el mismo texto porque no todas las versiones de Nano admiten
 * instrucciones de sistema. Están en inglés, que Nano sigue mejor, y piden contestar en el idioma de
 * [language] (el del sistema, como «es»): la pregunta puede ser una palabra suelta.
 */
fun geminiPrompt(task: GeminiTask, input: String, language: String, context: WebContext? = null): String {
    val text = input.trim().take(GEMINI_MAX_INPUT)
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
