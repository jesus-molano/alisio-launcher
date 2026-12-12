package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.json.JsonException
import dev.jesusmolano.alisio.core.json.parseJson
import dev.jesusmolano.alisio.core.json.toJson
import java.net.URI

/**
 * El modelo de Gemini al que pregunta la barra. Los alias `-latest` siguen al último modelo de cada
 * familia, así que Alisio no se queda atrás cuando Google saca uno nuevo.
 */
enum class GeminiModel(val id: String, val apiName: String) {
    /** Rápido y barato: lo justo para una respuesta corta en la barra. */
    FLASH("flash", "gemini-flash-latest"),

    /** Más lento, para preguntas que piden pensar. */
    PRO("pro", "gemini-pro-latest");

    companion object {
        /** Un valor que no se reconoce cae en [FLASH]. */
        fun parse(id: String?): GeminiModel = entries.firstOrNull { it.id == id } ?: FLASH
    }
}

/** Lo que se pide a Gemini: una pregunta de la barra o un resumen de lo copiado. */
enum class GeminiTask { ANSWER, SUMMARY }

/** Una fuente de la respuesta: la página de la que sale lo que dice, cuando ha buscado en Google. */
data class GeminiSource(val title: String, val uri: String)

/** La respuesta ya lista para pintar: texto plano, sin markdown, y sus fuentes. */
data class GeminiAnswer(val text: String, val sources: List<GeminiSource> = emptyList())

/** Más largo que esto no se manda: un texto copiado puede ser un libro, y se paga por palabra. */
const val GEMINI_MAX_INPUT = 12_000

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
 * Las instrucciones de cada tarea. Van en inglés, que Gemini sigue mejor, y piden contestar en el
 * idioma de [language] (el del sistema, como «es» o «en»): la pregunta puede ser una palabra suelta.
 */
fun geminiInstructions(task: GeminiTask, language: String): String = when (task) {
    GeminiTask.ANSWER ->
        "You answer questions typed into a phone launcher's search bar. Reply in the language with code " +
            "'$language' unless the question is clearly in another language. Be direct and brief: at most " +
            "80 words, the answer first, no preamble, no follow-up questions. Plain text only, no markdown; " +
            "for a list, put each item on its own line starting with '• '."

    GeminiTask.SUMMARY ->
        "Summarize the text the user copied on their phone. Reply in the language with code '$language' " +
            "unless the text is clearly in another language. At most 3 short lines, each starting with " +
            "'• ', the most important point first. Plain text only, no markdown, no preamble."
}

/**
 * El cuerpo de `generateContent`. Con [search], Gemini puede buscar en Google antes de responder
 * (`google_search`), para lo que pasa hoy: resultados, horarios, noticias.
 */
fun geminiRequestBody(task: GeminiTask, input: String, language: String, search: Boolean): String {
    val body =
        mutableMapOf<String, Any?>(
            "systemInstruction" to mapOf("parts" to listOf(mapOf("text" to geminiInstructions(task, language)))),
            "contents" to
                listOf(mapOf("role" to "user", "parts" to listOf(mapOf("text" to input.take(GEMINI_MAX_INPUT)))))
        )
    if (search && task == GeminiTask.ANSWER) body["tools"] = listOf(mapOf("google_search" to emptyMap<String, Any?>()))
    return toJson(body)
}

/** La dirección de `generateContent` para [model]. La clave va en una cabecera, nunca en la URL. */
fun geminiUrl(model: GeminiModel): String =
    "https://generativelanguage.googleapis.com/v1beta/models/${model.apiName}:generateContent"

/** Cuántas fuentes se enseñan bajo la respuesta: más no caben en un vistazo. */
private const val MAX_SOURCES = 3

/**
 * Lee la respuesta de `generateContent`: el texto de la primera candidata, ya sin markdown, y las
 * fuentes de la búsqueda si las hay. `null` si no trae texto (bloqueada, vacía o mal formada).
 */
fun parseGeminiAnswer(body: String): GeminiAnswer? {
    val root =
        try {
            parseJson(body) as? Map<*, *>
        } catch (e: JsonException) {
            null
        } ?: return null
    val candidate = (root["candidates"] as? List<*>)?.firstOrNull() as? Map<*, *> ?: return null
    val parts = ((candidate["content"] as? Map<*, *>)?.get("parts") as? List<*>).orEmpty()
    val text =
        parts.mapNotNull { part ->
            val map = part as? Map<*, *> ?: return@mapNotNull null
            // Los pensamientos del modelo no son la respuesta.
            if (map["thought"] == true) null else map["text"] as? String
        }.joinToString("")
    val plain = plainText(text)
    if (plain.isBlank()) return null
    val chunks = ((candidate["groundingMetadata"] as? Map<*, *>)?.get("groundingChunks") as? List<*>).orEmpty()
    val sources =
        chunks.mapNotNull { chunk ->
            val web = (chunk as? Map<*, *>)?.get("web") as? Map<*, *> ?: return@mapNotNull null
            val uri = web["uri"] as? String ?: return@mapNotNull null
            val title = (web["title"] as? String)?.takeIf { it.isNotBlank() } ?: hostOf(uri) ?: return@mapNotNull null
            GeminiSource(title, uri)
        }.distinctBy { it.title }.take(MAX_SOURCES)
    return GeminiAnswer(plain, sources)
}

/**
 * El mensaje de error de la API, si lo trae (`{"error": {"message": …}}`), para decir por qué no
 * ha respondido: una clave mal pegada se ve enseguida.
 */
fun parseGeminiError(body: String?): String? {
    if (body == null) return null
    val root =
        try {
            parseJson(body) as? Map<*, *>
        } catch (e: JsonException) {
            null
        }
    return ((root?.get("error") as? Map<*, *>)?.get("message") as? String)?.lines()?.firstOrNull()?.takeIf {
        it.isNotBlank()
    }
}

private val Bold = Regex("""\*\*(.+?)\*\*|__(.+?)__""")
private val Italic = Regex("""(?<![*\w])\*(?!\s)(.+?)(?<!\s)\*(?![*\w])""")
private val Code = Regex("`([^`]+)`")
private val Link = Regex("""\[([^\]]+)]\((\S+?)\)""")
private val Heading = Regex("""^#{1,6}\s+""")
private val Bullet = Regex("""^\s*[-*+]\s+""")

/**
 * Quita el markdown que Gemini pone aunque se le pida texto plano: negritas, cursivas, código,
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

/** El sitio de [uri] sin «www.», para nombrar una fuente que no trae título. */
fun hostOf(uri: String): String? = try {
    URI(uri).host?.removePrefix("www.")
} catch (e: IllegalArgumentException) {
    null
}
