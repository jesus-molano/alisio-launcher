package dev.jesusmolano.alisio.core.notify

import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.lock.LockTarget
import java.text.Normalizer

/** Cuántos grupos lee el resumen: más no caben en dos frases ni en el prompt de Nano. */
const val DIGEST_MAX_ITEMS = 12

/** Lo que se pasa del título de cada aviso: un nombre o un asunto, no un párrafo. */
const val DIGEST_TITLE_MAX_CHARS = 60

/** Lo que se pasa del texto de cada aviso. */
const val DIGEST_TEXT_MAX_CHARS = 140

/** Lo más largo que se deja a la frase de Nano: dos renglones bajo la hora. */
const val DIGEST_MAX_CHARS = 180

/** Con un solo grupo la versión sin Nano ya lo dice todo: Nano solo se pide desde dos. */
const val DIGEST_MIN_ITEMS = 2

/** Tiempo mínimo entre dos peticiones a Nano con avisos distintos: cuida la batería y la cuota. */
const val DIGEST_COOLDOWN_MILLIS = 2 * 60_000L

// Lo que se enseña sin Nano antes de resumir el resto en «+N».
private const val PLAIN_MAX_PARTS = 4

// Una frase de Nano que pase de esto ya no cabe en dos renglones bajo la hora.
private const val DIGEST_MAX_SENTENCES = 2

/**
 * Lo que el resumen de avisos mira de una notificación. Lo rellena el servicio de escucha solo con
 * «Resumen de avisos» encendido, con Alisio a la vista, y solo de las apps que [mayReadMessages] permite.
 *
 * @param appLabel el nombre de la app, para agrupar lo que no es un mensaje.
 * @param title quién escribe (en un mensaje) o el asunto; `null` si la app no lo pone.
 * @param isMessage es un mensaje de una persona (categoría mensaje o `MessagingStyle`): se agrupa por
 *   remitente; el resto, por app.
 * @param secret la app marcó el aviso como secreto (`VISIBILITY_SECRET`): cuenta, pero sin título ni texto.
 */
data class DigestSignals(
    val key: String,
    val target: LockTarget,
    val appLabel: String,
    val title: String?,
    val text: String?,
    val postedAt: Long,
    val facts: NotificationFacts,
    val isMessage: Boolean = false,
    val secret: Boolean = false
)

/**
 * Un renglón del resumen: los avisos de una persona en una app o, si no son mensajes, de una app.
 *
 * @param sender quién escribe; `null` en los grupos por app.
 * @param latestTitle el título del aviso más nuevo, ya recortado; `null` si es secreto o parece un código.
 * @param latestText su texto, con el mismo cuidado.
 */
data class DigestItem(
    val target: LockTarget,
    val appLabel: String,
    val sender: String?,
    val count: Int,
    val latestTitle: String?,
    val latestText: String?,
    val postedAt: Long
)

/**
 * Lo que sale del resumen: los grupos, del más nuevo al más viejo, y su [signature], el conjunto de
 * avisos («clave@hora») que lo forman. Si la firma no cambia, la frase de Nano ya hecha sigue valiendo.
 */
data class Digest(val items: List<DigestItem>, val signature: Set<String>) {
    val isEmpty: Boolean get() = items.isEmpty()
}

/**
 * Agrupa los avisos pendientes para el resumen. Solo cuenta lo que cuenta como sin leer
 * ([countsAsUnread]); nunca las apps excluidas ni las que protege el candado (ni con el candado
 * abierto: lo leído seguiría a la vista al volver a bloquear), ni [skipKey], la conversación que ya
 * enseña la placa de respuesta. De lo secreto y de lo que parece un código ([looksLikeCode]) se
 * cuenta el aviso pero no se guarda el texto: no debe quedar a la vista en el Inicio ni llegar a Nano.
 */
fun digestItems(
    notifications: List<DigestSignals>,
    excluded: Set<String>,
    lockEnabled: Boolean,
    locked: Set<LockTarget>,
    lockKnown: Boolean,
    skipKey: String? = null
): Digest {
    val readable =
        notifications.filter {
            it.key != skipKey &&
                it.facts.countsAsUnread() &&
                mayReadMessages(it.target, excluded, lockEnabled, locked, lockKnown)
        }
    val items =
        readable
            // Un mensaje se agrupa por quién escribe; el resto, por app. Secreto, ni el remitente se sabe.
            .groupBy {
                Triple(
                    it.target,
                    it.isMessage && !it.secret,
                    if (it.isMessage &&
                        !it.secret
                    ) {
                        it.title
                    } else {
                        null
                    }
                )
            }
            .map { (group, list) ->
                val latest = list.maxBy { it.postedAt }
                val sender = group.third?.clean(DIGEST_TITLE_MAX_CHARS)?.takeIf { !looksLikeCode(it) }
                DigestItem(
                    target = latest.target,
                    appLabel = latest.appLabel,
                    sender = sender,
                    count = list.size,
                    latestTitle = latest.title.takeUnless { latest.secret }?.clean(DIGEST_TITLE_MAX_CHARS)
                        ?.takeIf { !looksLikeCode(it) },
                    latestText = latest.text.takeUnless { latest.secret }?.clean(DIGEST_TEXT_MAX_CHARS)
                        ?.takeIf { !looksLikeCode(it) },
                    postedAt = latest.postedAt
                )
            }
            .sortedByDescending { it.postedAt }
            .take(DIGEST_MAX_ITEMS)
    val kept = items.map { it.target to it.sender }.toSet()
    val signature =
        readable
            .filter { (it.target to digestSender(it)) in kept }
            .mapTo(HashSet()) { "${it.key}@${it.postedAt}" }
    return Digest(items, signature)
}

// El remitente con el que digestItems agrupa ese aviso, para saber si su grupo ha entrado.
private fun digestSender(signals: DigestSignals): String? = if (signals.isMessage && !signals.secret) {
    signals.title?.clean(DIGEST_TITLE_MAX_CHARS)?.takeIf { !looksLikeCode(it) }
} else {
    null
}

private fun String.clean(max: Int): String? = replace(Regex("\\s+"), " ").trim().take(max).takeIf { it.isNotEmpty() }

/**
 * El resumen sin Nano, siempre a mano: «Sam · Banco Santander (2) · Gmail (3)». Con un solo aviso,
 * quién y qué: «Sam: ¿Quedamos esta noche?». Pasados cuatro grupos, el resto va en «+N». Vacío si no
 * hay nada. Los nombres y las cifras no se traducen, así que no depende del idioma.
 */
fun plainDigest(items: List<DigestItem>): String {
    if (items.isEmpty()) return ""
    val single = items.singleOrNull()?.takeIf { it.count == 1 }
    if (single != null) {
        val who = single.sender ?: single.appLabel
        val what = if (single.sender != null) single.latestText else single.latestTitle ?: single.latestText
        return if (what != null && what != who) "$who: $what" else who
    }
    val parts = items.take(PLAIN_MAX_PARTS).map { item ->
        val name = item.sender ?: item.appLabel
        if (item.count > 1) "$name (${item.count})" else name
    }
    val rest = items.size - parts.size
    return (if (rest > 0) parts + "+$rest" else parts).joinToString(" · ")
}

/**
 * Si toca pedir a Nano otra frase: los avisos han cambiado (quien llama lo sabe por la firma), hay al
 * menos [DIGEST_MIN_ITEMS] grupos y han pasado [DIGEST_COOLDOWN_MILLIS] desde la última petición
 * ([lastAt], `null` si no hubo ninguna). Mientras tanto se enseña [plainDigest].
 */
fun digestDue(lastAt: Long?, now: Long, items: Int): Boolean =
    items >= DIGEST_MIN_ITEMS && (lastAt == null || now - lastAt >= DIGEST_COOLDOWN_MILLIS)

/**
 * Si el resumen está oculto («Ocultar hasta que llegue algo nuevo»): lo está mientras todos sus avisos
 * ya estaban cuando se ocultó ([hidden], la firma de entonces). Que se vaya uno no lo enseña otra vez;
 * que llegue uno, sí.
 */
fun digestHidden(signature: Set<String>, hidden: Set<String>?): Boolean =
    hidden != null && hidden.containsAll(signature)

/**
 * El texto que se manda a Nano para resumir [items]. Las instrucciones van en inglés, que Nano sigue
 * mejor, y piden la respuesta en el idioma de [language] (el del sistema). Cada grupo va en un renglón
 * con su app, quién escribe, cuántos avisos y el último; si no cabe en el [TaskSpec.maxInputChars] de
 * [GeminiTask.DIGEST], se quitan los más viejos.
 */
fun digestPrompt(items: List<DigestItem>, language: String): String {
    val budget = specOf(GeminiTask.DIGEST).maxInputChars
    val lines =
        items.map { item ->
            buildString {
                append("- ").append(item.appLabel)
                item.sender?.let { append(" · ").append(it) }
                append(" (").append(item.count).append(')')
                val latest = listOfNotNull(item.latestTitle?.takeIf { it != item.sender }, item.latestText)
                if (latest.isNotEmpty()) append(": ").append(latest.joinToString(" — "))
            }
        }.toMutableList()
    while (lines.size > 1 && lines.sumOf { it.length + 1 } > budget) lines.removeAt(lines.lastIndex)
    return "Summarize these pending phone notifications in at most 2 short sentences in the language with " +
        "code '$language'. Mention people by name and group the rest by app with counts. Do not add " +
        "anything that is not in the list. Plain text, no markdown, no preamble.\n\nNotifications:\n" +
        lines.joinToString("\n").take(budget)
}

// «Resumen:», «Summary -»: una etiqueta delante se quita y se mira lo que queda.
private val DigestLabel = Regex("""^(?:summary|resumen)\s*[:.\-]\s*""", RegexOption.IGNORE_CASE)

// Un preámbulo («Here is a summary», «Aquí tienes…») no es el resumen.
private val DigestPreamble =
    Regex("""^(?:here (?:is|are)|sure\b|of course|aqu[ií] (?:tienes|va|est[aá])|claro\b)""", RegexOption.IGNORE_CASE)
private val DigestDigits = Regex("""\d+""")
private val SentenceEnd = Regex("""[.!?…]+(?:\s+|$)""")

/**
 * La frase de Nano si se puede enseñar, o `null` (y entonces sale [plainDigest]). Se queda en un
 * renglón, sin etiqueta delante, y se descarta si es un preámbulo, pasa de [DIGEST_MAX_CHARS] o de dos
 * frases, lleva cifras que no están en [items] (cuentas o importes inventados) o no nombra a nadie ni
 * ninguna app de la lista: entonces no sería un resumen de estos avisos.
 */
fun validDigest(text: String, items: List<DigestItem>): String? {
    val line = text.lines().joinToString(" ") { it.trim().removePrefix("• ") }.replace(Regex("\\s+"), " ").trim()
        .replace(DigestLabel, "").trim()
    if (line.isEmpty() || line.length > DIGEST_MAX_CHARS || DigestPreamble.containsMatchIn(line)) return null
    if (line.split(SentenceEnd).count { it.isNotBlank() } > DIGEST_MAX_SENTENCES) return null
    val known =
        items.flatMap { item ->
            listOfNotNull(item.latestTitle, item.latestText, item.sender, item.appLabel, item.count.toString())
                .flatMap { source -> DigestDigits.findAll(source).map { it.value } }
        }.toSet() + items.sumOf { it.count }.toString()
    if (DigestDigits.findAll(line).any { it.value !in known }) return null
    val folded = fold(line)
    val names = items.flatMap { listOfNotNull(it.sender, it.appLabel) }.map(::fold).filter { it.isNotEmpty() }
    return line.takeIf { names.any { it in folded } }
}

// Para comparar nombres: sin mayúsculas ni tildes («Mamá» y «mama» son el mismo).
private fun fold(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "")
    .trim()
