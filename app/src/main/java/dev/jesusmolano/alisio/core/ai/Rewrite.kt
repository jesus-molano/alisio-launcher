package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.text.normalize
import java.util.Locale

/** Las tareas de «Arreglar lo copiado»: devuelven el texto del dueño cambiado, no una respuesta. */
val REWRITE_TASKS: Set<GeminiTask> =
    setOf(GeminiTask.FIX, GeminiTask.TRANSLATE, GeminiTask.REWRITE_FORMAL, GeminiTask.REWRITE_SHORT)

/** Los idiomas que se pueden elegir en «Traducir a», además de Automático (""). */
val TRANSLATE_LANGUAGES: List<String> = listOf("es", "en", "fr", "de", "it", "pt")

private val LanguageCode = Regex("[a-z]{2,3}")

/**
 * A qué idioma traduce Traducir lo que está en el idioma del sistema [system]: el elegido en
 * [chosen] si vale y no es el del sistema; si no (Automático), inglés, o español con el sistema en
 * inglés. Lo que no está en el idioma del sistema se traduce siempre al del sistema ([rewritePrompt]).
 */
fun translateTarget(system: String, chosen: String): String {
    val own = system.lowercase()
    val pick = chosen.lowercase()
    if (pick.matches(LanguageCode) && pick != own) return pick
    return if (own == "en") "es" else "en"
}

/** Si [text] cabe en [task]: por encima, el chip sale atenuado (entrada y salida comparten los tokens). */
fun rewriteFits(task: GeminiTask, text: String): Boolean = text.trim().length <= specOf(task).maxInputChars

/**
 * Los idiomas a los que Traducir prueba a llevar el texto, en orden: el del sistema [language] y
 * después [target] ([translateTarget]). Nano no acierta a elegir el sentido él solo (con «si está en
 * 'en', a 'es'; si no, a 'en'» devolvía el texto sin traducir), pero sí traduce bien a un idioma
 * dado; si la primera salida queda igual, el texto ya estaba en ese idioma y toca el segundo.
 */
fun translateSteps(language: String, target: String): List<String> =
    listOf(language.lowercase(), target.lowercase()).filter { it.isNotBlank() }.distinct()

// El nombre en inglés del idioma [code] («es» → «Spanish»), que Nano entiende mejor que el código.
private fun languageName(code: String): String =
    Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH).ifBlank { code }

/**
 * El texto que se manda a Nano para arreglar [input]. En inglés, que Nano sigue mejor. Traducir
 * lleva el texto al idioma [target], uno de [translateSteps]; [language] es el del sistema y solo
 * cuenta si [target] viene vacío. Todas piden conservar nombres, cifras, enlaces y correos, que
 * luego comprueba [cleanRewrite].
 */
fun rewritePrompt(task: GeminiTask, input: String, language: String, target: String): String {
    val text = input.trim().take(specOf(task).maxInputChars)
    val keep = "Keep line breaks, names, numbers, links and emails exactly. Do not add or remove information."
    val only = "Reply with the resulting text only: no quotes, no preamble, no explanation."
    val instruction =
        when (task) {
            GeminiTask.FIX ->
                "Correct the spelling, grammar and punctuation of the text below. Keep its language, meaning " +
                    "and tone. $keep"

            GeminiTask.TRANSLATE ->
                "Translate the text below into ${languageName(target.ifBlank { language })}. $keep"

            GeminiTask.REWRITE_FORMAL ->
                "Rewrite the text below in a polite, formal register, in the same language. $keep"

            GeminiTask.REWRITE_SHORT ->
                "Rewrite the text below so it is about half as long, in the same language. Keep its meaning, " +
                    "names, numbers, links and emails."

            else -> throw IllegalArgumentException("$task no arregla lo copiado")
        }
    return "$instruction $only\n\nText:\n$text"
}

/** Lo que queda de la salida de Nano tras [cleanRewrite]. */
sealed interface RewriteResult {
    /**
     * El texto listo para copiar.
     *
     * @param check falta en él una cifra, un enlace o un correo de lo copiado ([keepsTokens]): se avisa
     *   de revisarlo en vez de tirarlo, porque al traducir una cifra puede cambiar de forma.
     */
    data class Ok(val text: String, val check: Boolean = false) : RewriteResult

    /** Nano lo ha dejado igual: no hay nada que copiar. */
    data object Unchanged : RewriteResult

    /** Vacío, disparado de largo o un «Más corto» que no acorta: no vale. */
    data object Rejected : RewriteResult
}

// Las comillas con que Nano envuelve a veces todo el texto aunque se le pida que no.
private val WrappingQuotes = listOf("\"" to "\"", "“" to "”", "«" to "»", "'" to "'", "‘" to "’")

// Palabras de un preámbulo («Here is the corrected text:», «Aquí tienes la traducción:»). Sin ellas,
// una primera línea con «:» es del dueño («Lista de la compra:») y se queda.
private val PreambleWords =
    Regex(
        """\b(here|here's|sure|aqui|claro|corrected|correction|corregido|corregida|translation|translated|""" +
            """traduccion|traducido|traducida|version|rewritten|reescrito|reescrita|formal|shorter|corto|""" +
            """text|texto|image|imagen|transcription|transcripcion)\b"""
    )
private const val MAX_PREAMBLE = 80

// La salida no puede pasar de 2 veces la entrada más este margen (3 veces al traducir: otro idioma
// puede ser más largo, y una frase corta crece mucho en proporción).
private const val GROWTH = 2
private const val TRANSLATE_GROWTH = 3
private const val GROWTH_MARGIN = 40

private val Spaces = Regex("""\s+""")

/**
 * Limpia y comprueba la salida de Nano para [task] sobre [input]: quita las vallas, las comillas que
 * envuelven todo y una primera línea de preámbulo; no pasa por [plainText], porque un «- » del dueño
 * vale. Da [RewriteResult.Unchanged] si queda igual (salvo espacios) y [RewriteResult.Rejected] si
 * queda vacía, se dispara de largo o, con «Más corto», no acorta.
 */
fun cleanRewrite(task: GeminiTask, input: String, output: String): RewriteResult {
    val original = input.trim()
    val text = stripPreamble(stripQuotes(nanoOutput(output, Output.VERBATIM), original))
    if (text.isBlank()) return RewriteResult.Rejected
    val growth = if (task == GeminiTask.TRANSLATE) TRANSLATE_GROWTH else GROWTH
    if (text.length > original.length * growth + GROWTH_MARGIN) return RewriteResult.Rejected
    if (text.replace(Spaces, " ") == original.replace(Spaces, " ")) return RewriteResult.Unchanged
    if (task == GeminiTask.REWRITE_SHORT) {
        // Acortar puede quitar una cifra secundaria: aquí no se comprueba, pero sí que acorte.
        return if (text.length < original.length) RewriteResult.Ok(text) else RewriteResult.Rejected
    }
    return RewriteResult.Ok(text, check = !keepsTokens(original, text))
}

private val Url = Regex("""https?://[^\s<>"]+|www\.[^\s<>"]+""", RegexOption.IGNORE_CASE)
private val Email = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9\-]+(?:\.[A-Za-z0-9\-]+)*\.[A-Za-z]{2,}""")
private val Digits = Regex("""\d+""")
private const val URL_TRAILING = ".,;:!?)]}»\"'"

/**
 * Si [output] conserva todos los enlaces, correos y números de [input]. Los números se miran por
 * grupos de cifras: «1,5» y «1.5» o «1.000» y «1,000» valen igual, porque al traducir cambia el
 * separador y no la cifra.
 */
fun keepsTokens(input: String, output: String): Boolean {
    val urls = Url.findAll(input).map { it.value.trimEnd { c -> c in URL_TRAILING } }
    val emails = Email.findAll(input).map { it.value }
    if ((urls + emails).any { it !in output }) return false
    val left = Digits.findAll(output).map { it.value }.toMutableList()
    // Cada grupo de cifras de la entrada gasta uno igual de la salida: «5 y 5» pide dos cincos.
    return Digits.findAll(input).all { left.remove(it.value) }
}

private fun stripQuotes(text: String, input: String): String {
    val pair = WrappingQuotes.firstOrNull { (open, close) ->
        text.length > open.length + close.length && text.startsWith(open) && text.endsWith(close)
    } ?: return text
    // Si lo copiado ya iba entre esas comillas, son del dueño.
    if (input.startsWith(pair.first) && input.endsWith(pair.second)) return text
    return text.removePrefix(pair.first).removeSuffix(pair.second).trim()
}

/** Quita una primera línea de preámbulo («Here is the text:»). También la usa `cleanTranscript`. */
internal fun stripPreamble(text: String): String {
    val first = text.substringBefore('\n').trim()
    val rest = text.substringAfter('\n', missingDelimiterValue = "").trim()
    val preamble =
        rest.isNotEmpty() &&
            first.endsWith(':') &&
            first.length <= MAX_PREAMBLE &&
            PreambleWords.containsMatchIn(normalize(first))
    return if (preamble) rest else text
}
