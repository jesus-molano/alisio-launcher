package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.notify.QUICK_REPLY_MAX
import dev.jesusmolano.alisio.core.notify.QUICK_REPLY_MAX_CHARS
import dev.jesusmolano.alisio.core.notify.looksLikeCode
import java.text.Normalizer

/**
 * Un mensaje de la conversación que lee Nano para sugerir respuestas. Solo vive en memoria.
 *
 * @param sender quién lo escribió; `null` si la app no lo dice.
 * @param fromOwner lo escribió el dueño del teléfono.
 */
data class ChatLine(val sender: String?, val text: String, val fromOwner: Boolean = false)

/** Cuántos mensajes del final de la conversación lee Nano: el último y lo justo para entenderlo. */
const val REPLY_PROMPT_MESSAGES = 5

/** Lo que se pasa de cada mensaje: un mensaje largo no cabe junto a los demás. */
const val REPLY_LINE_MAX_CHARS = 300

// Con menos de dos respuestas la fila no deja elegir: es mejor no enseñar ninguna (diseño de G4j).
private const val REPLY_MIN = 2

// Una respuesta de más palabras ya no es «rápida» y no cabe en un chip.
private const val REPLY_MAX_WORDS = 8

/**
 * El texto que se manda a Nano para sugerir respuestas al último mensaje de [lines]. Va en inglés,
 * que Nano sigue mejor, pero pide contestar en el idioma de la conversación: si Sam escribe en inglés,
 * se le contesta en inglés; solo si no se sabe, en el de [language] (el del sistema). Se quedan los
 * [REPLY_PROMPT_MESSAGES] últimos, cada uno recortado, y se quitan los más viejos hasta caber en el
 * [TaskSpec.maxInputChars] de [GeminiTask.REPLY].
 */
fun replyPrompt(lines: List<ChatLine>, language: String): String {
    val budget = specOf(GeminiTask.REPLY).maxInputChars
    val rendered =
        ArrayDeque(
            lines.takeLast(REPLY_PROMPT_MESSAGES).map { line ->
                val who = if (line.fromOwner) "Me" else line.sender?.oneLine()?.takeIf { it.isNotEmpty() } ?: "Them"
                "$who: ${line.text.oneLine().take(REPLY_LINE_MAX_CHARS)}"
            }
        )
    while (rendered.size > 1 && rendered.sumOf { it.length + 1 } > budget) rendered.removeFirst()
    return "Write 3 different short replies the phone owner could send to the last message of the chat " +
        "below. Lines starting with 'Me:' were written by the owner. Reply in the language of the " +
        "conversation; if unclear, use the language with code '$language'. Each reply at most 6 words. " +
        "One per line, only the reply text: no 'Me:' or name prefix, no numbering, no quotes, no emojis. " +
        "Do not invent times, places, amounts or facts " +
        "that are not in the conversation.\n\nChat:\n" + rendered.joinToString("\n").take(budget)
}

private fun String.oneLine(): String = replace(Regex("\\s+"), " ").trim()

// Lo que Nano pone delante aunque se le pida que no: viñetas («• » tras plainText) y números. El
// número pide un espacio detrás para no comerse una hora de la conversación («10:30»).
private val ListMark = Regex("""^\s*(?:[-*•·]+\s*|\(?\d{1,2}[.)]\s+)""")

// «Reply 1:», «Respuesta:», «Opción 2 -»: se quita la etiqueta y se mira lo que queda.
private val Label =
    Regex("""^(?:reply|response|answer|option|respuesta|opci[oó]n)\s*\d*\s*[:.\-]\s*""", RegexOption.IGNORE_CASE)

// Un preámbulo («Here are three replies», «Aquí tienes…») no es una respuesta.
private val Preamble =
    Regex("""^(?:here (?:are|is)|sure\b|of course|aqu[ií] (?:tienes|van|est[aá]n)|claro\b)""", RegexOption.IGNORE_CASE)
private val Url = Regex("""https?://|www\.|\.(?:com|es|net|org)\b""", RegexOption.IGNORE_CASE)
private val Digits = Regex("""\d+""")
private const val QUOTES = "\"'«»“”‘’`"

/**
 * Las respuestas de Nano que se pueden enseñar, o una lista vacía. Quita viñetas, números, etiquetas y
 * comillas, y descarta lo vacío, los preámbulos, lo que no cabe en un chip ([QUICK_REPLY_MAX_CHARS] o
 * más de 8 palabras), lo que lleva enlaces o «@», las cifras que no están en [conversation] (una hora o
 * un importe inventados), lo que parece un código de un solo uso, las copias de un mensaje y las
 * repetidas sin contar mayúsculas, tildes ni signos. Se quedan [QUICK_REPLY_MAX]; si quedan menos de dos, ninguna.
 */
fun parseReplies(raw: String, conversation: List<ChatLine>): List<String> {
    val known = conversation.flatMap { line -> Digits.findAll(line.text).map { it.value } }.toSet()
    val received = conversation.map { comparable(it.text) }.toSet()
    val seen = HashSet<String>()
    val speakers = speakerLabel(conversation)
    val replies =
        plainText(raw).lines()
            .asSequence()
            .map { it.replace(ListMark, "").trim().replace(Label, "").trim() }
            // Nano imita el formato del chat de replyPrompt y a veces empieza con «Me:» o un nombre.
            .map { it.replace(speakers, "").trim().trim { c -> c in QUOTES }.trim() }
            .filter { it.isNotEmpty() && !it.endsWith(':') && !Preamble.containsMatchIn(it) }
            .filter { it.length <= QUICK_REPLY_MAX_CHARS && it.split(Regex("\\s+")).size <= REPLY_MAX_WORDS }
            .filter { !Url.containsMatchIn(it) && '@' !in it }
            .filter { reply -> Digits.findAll(reply).all { it.value in known } }
            // Un código de un mensaje anterior está entre las cifras conocidas: nunca sale en un chip.
            .filter { !looksLikeCode(it) }
            .filter { reply -> comparable(reply).let { it.isNotEmpty() && it !in received && seen.add(it) } }
            .take(QUICK_REPLY_MAX)
            .toList()
    return replies.takeIf { it.size >= REPLY_MIN }.orEmpty()
}

// Las etiquetas de quién habla que usa replyPrompt («Me», «Them» y los nombres del chat), más «Yo»,
// que Nano usa al contestar en español. Solo al principio y seguidas de «:».
private fun speakerLabel(conversation: List<ChatLine>): Regex {
    val names =
        conversation.mapNotNull { it.sender?.oneLine()?.takeIf(String::isNotEmpty) } + listOf("Me", "Them", "Yo")
    val alternatives = names.distinct().joinToString("|") { Regex.escape(it) }
    return Regex("""^(?:$alternatives)\s*:\s*""", RegexOption.IGNORE_CASE)
}

// Para comparar: sin mayúsculas, sin tildes y solo letras y cifras («¡Vale!» y «vale» son la misma).
private fun comparable(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "")
    .filter { it.isLetterOrDigit() }

/**
 * A qué mensaje se sugirieron respuestas: el aviso, su hora y el último texto. Un mensaje nuevo en la
 * misma conversación cambia la hora o el texto y pide otras.
 */
data class ReplyKey(val notificationKey: String, val postedAt: Long, val textHash: Int)

/** Cuánto vale una sugerencia guardada: lo mismo que lo respondido en la barra. */
const val REPLY_CACHE_MILLIS = 30 * 60_000L

/** Cuántas sugerencias se guardan a la vez. */
const val REPLY_CACHE_SIZE = 8

/**
 * Las respuestas de Nano ya validadas, por [ReplyKey], solo en memoria: volver al Inicio con el mismo
 * mensaje no vuelve a gastar batería ni cuota. Guarda también una lista vacía (Nano no dio nada que
 * valga), para no preguntar otra vez lo mismo; los fallos no se guardan, así «Reintentar» sí pregunta.
 */
class ReplyCache(private val ttlMillis: Long = REPLY_CACHE_MILLIS, private val size: Int = REPLY_CACHE_SIZE) {
    private val entries = LinkedHashMap<ReplyKey, Pair<Long, List<String>>>()

    /** Lo guardado para [key] si tiene menos de [ttlMillis]; `null` si no hay nada o ha caducado. */
    @Synchronized
    fun get(key: ReplyKey, now: Long): List<String>? {
        val (at, replies) = entries[key] ?: return null
        if (now - at >= ttlMillis) {
            entries.remove(key)
            return null
        }
        return replies
    }

    /** Guarda [replies] para [key]; si no caben, sale la más vieja. */
    @Synchronized
    fun put(key: ReplyKey, replies: List<String>, now: Long) {
        entries.remove(key)
        entries[key] = now to replies
        while (entries.size > size) entries.remove(entries.keys.first())
    }
}
