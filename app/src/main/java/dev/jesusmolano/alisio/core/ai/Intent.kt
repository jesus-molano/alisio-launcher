package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.agenda.AgendaKind
import dev.jesusmolano.alisio.core.agenda.TimeOfDay
import dev.jesusmolano.alisio.core.agenda.agendaFor
import dev.jesusmolano.alisio.core.agenda.agendaWords
import dev.jesusmolano.alisio.core.agenda.findDay
import dev.jesusmolano.alisio.core.agenda.findTimeOfDay
import dev.jesusmolano.alisio.core.agenda.splitWords
import dev.jesusmolano.alisio.core.agenda.trimEdges
import dev.jesusmolano.alisio.core.json.JsonException
import dev.jesusmolano.alisio.core.json.parseJson
import dev.jesusmolano.alisio.core.json.text
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.search.QUALITY_WORD_START
import dev.jesusmolano.alisio.core.search.match
import dev.jesusmolano.alisio.core.text.normalize
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Locale

/**
 * Lo que Gemini Nano ha entendido de una orden escrita en la barra (o en una nota), ya comprobado
 * contra lo escrito. El dueño lo ve en una fila y lo confirma con un toque.
 */
sealed interface NanoIntent {
    /** Una alarma, un evento o un recordatorio, con las mismas reglas que la agenda ([agendaFor]). */
    data class Agenda(val command: AgendaCommand) : NanoIntent

    /**
     * Llamar a alguien. [contact] es el nombre tal como se escribió; se busca con [resolveName].
     * [channel] es [Channel.WHATSAPP_CALL] solo si lo escrito nombra WhatsApp; si no, `null`.
     */
    data class Call(val contact: String, val channel: Channel? = null) : NanoIntent

    /**
     * Escribir a alguien. [channel] es [Channel.SMS] o [Channel.WHATSAPP_CHAT] solo si lo escrito lo
     * nombra; si no, `null` y la barra elige el canal de la persona. [text] puede ir vacío.
     */
    data class Message(val contact: String, val channel: Channel?, val text: String) : NanoIntent

    /** Abrir una app. [name] es el nombre tal como se escribió; se busca con [resolveName]. */
    data class OpenApp(val name: String) : NanoIntent
}

/**
 * Algo que una orden puede nombrar: una persona o una app, con sus nombres ([names]: el que se ve y,
 * si se renombró, el de siempre). Con [visible] en `false` no se resuelve nunca: así una app oculta,
 * en pausa o que el sistema pide no sugerir no sale por una orden, ni con el candado apagado.
 */
class Named<T>(val names: List<String>, val value: T, val visible: Boolean = true)

/** Lo más que enseña la barra cuando el nombre encaja con varios. */
private const val RESOLVE_MAX = 4

/**
 * Busca [name] entre [candidates] con [match] y solo con coincidencias fuertes (nombre entero, su
 * principio o el principio de una de sus palabras). Devuelve los que encajan mejor: uno si es único,
 * varios si el nombre es ambiguo (dos «Laura»: el dueño elige) o ninguno. No adivina con letras
 * sueltas ni con erratas, porque la fila llama o escribe a quien salga.
 */
fun <T> resolveName(name: String, candidates: List<Named<T>>): List<T> {
    val query = normalize(name)
    if (query.isEmpty()) return emptyList()
    val scored =
        candidates.filter { it.visible }.mapNotNull { candidate ->
            val quality =
                candidate.names.mapNotNull { match(query, normalize(it), letters = false)?.quality }.maxOrNull()
            quality?.takeIf { it >= QUALITY_WORD_START }?.let { candidate to it }
        }
    val best = scored.maxOfOrNull { it.second } ?: return emptyList()
    return scored.filter { it.second == best }.take(RESOLVE_MAX).map { it.first.value }
}

/** Palabras que bastan para que lo escrito pueda ser una orden y no el nombre de algo. */
private const val COMMAND_MIN_WORDS = 3

/** Lo más largo que se acepta de título: el prompt pide como mucho 8 palabras. */
private const val TITLE_MAX_WORDS = 8

/** Lo mínimo para que una palabra del título cuente como sacada de lo escrito: «a» o «de» no valen. */
private const val SHARED_WORD_MIN = 3

// Verbos con los que empieza una orden de agenda, normalizados (sin tildes, en minúsculas).
private val COMMAND_VERBS =
    setOf(
        "recuerdame", "recordar", "recordatorio", "avisame", "despiertame", "despertar", "despertador",
        "alarma", "pon", "ponme", "apunta", "apuntame", "anota", "agenda", "agendar", "programa", "crea",
        "crear", "cita", "evento", "remind", "reminder", "wake", "alarm", "set", "schedule", "add", "create",
        "event", "appointment", "meeting", "book"
    )

// Verbos con los que empieza una orden de llamar, escribir o abrir. Solo cuentan para ofrecer
// «Entender con Gemini»: el título de la agenda no los quita, porque «llamar a mamá» es un título.
private val ACTION_VERBS =
    setOf(
        "llama", "llamale", "llamar", "telefonea", "escribe", "escribele", "escribir", "manda", "mandale",
        "envia", "enviale", "dile", "abre", "abreme", "abrir", "call", "phone", "ring", "text", "message",
        "tell", "send", "open", "launch", "whatsapp", "wasap", "sms"
    )

// Palabras de lo escrito que nombran el canal. Si Nano dice un canal que no está aquí, lo ha inventado.
private val WHATSAPP_WORDS = setOf("whatsapp", "wasap", "wassap", "guasap", "whats", "wa")
private val SMS_WORDS = setOf("sms")

// Enlaces que sobran delante del título cuando Nano copia también el verbo: «recuérdame que…».
private val TITLE_LEADS = setOf("que", "de", "to", "para", "about", "me", "a")

// Lo que sobra delante de un nombre o del texto de un mensaje: «a Laura», «que llego tarde», «la app
// de Spotify». Sin quitarlo, «a» o «que» no saldrían en el nombre de nadie.
private val CONTACT_LEADS = setOf("a", "to")
private val TEXT_LEADS = setOf("que", "that", "diciendo", "saying")
private val APP_LEADS = setOf("la", "el", "app", "aplicacion", "de", "the", "application")

/** Lo más largo que se acepta de un nombre de persona o de app: un nombre y sus apellidos. */
private const val NAME_MAX_WORDS = 4

/** Lo más largo que se acepta del texto de un mensaje, para que la fila lo enseñe entero. */
private const val MESSAGE_MAX_CHARS = 300

private val TIME = Regex("""^([01]?\d|2[0-3]):([0-5]\d)$""")
private val DIGITS = Regex("""\d+""")
private val WORD = Regex("""[\p{L}\p{N}]+""")

/**
 * Si la barra ofrece «Entender con Gemini» para [query]. Quien llama ya ha comprobado que la cadena
 * Quick y el cálculo no han dado nada. Hacen falta al menos tres palabras y, además, que empiece por
 * un verbo de agenda, de llamar, de escribir o de abrir, o que tenga un día o una hora marcada en
 * alguna parte ([findDay] y [findTimeOfDay], que buscan dentro del texto). Un número suelto no
 * cuenta: «la casa de papel 3» es una búsqueda. Una pregunta solo cuenta si empieza por el verbo:
 * «¿qué tiempo hará mañana?» es para responder, no para la agenda.
 */
fun looksLikeCommand(query: String, today: LocalDate): Boolean {
    val words = agendaWords(query)
    if (words.size < COMMAND_MIN_WORDS) return false
    if (words.first() in COMMAND_VERBS || words.first() in ACTION_VERBS) return true
    val text = query.trim()
    if (text.startsWith('¿') || text.endsWith('?')) return false
    return findDay(words, today) != null || findTimeOfDay(words)?.time?.strong == true
}

/**
 * Lo que se pide a Nano para entender [query]: un objeto JSON con el tipo, el título, las palabras del
 * día y la hora. Nano no calcula fechas: copia las palabras del día y [parseNanoIntent] las lee con
 * [findDay], así que el prompt no necesita la fecha de hoy y la respuesta se puede guardar un rato.
 * Va en inglés, que Nano sigue mejor; el título se copia en el idioma de lo escrito.
 *
 * @param actions si también puede ser llamar, escribir o abrir una app. La barra lo pide; las notas
 *   del Inicio no, porque su hoja solo crea eventos y alarmas. Nano no ve la agenda ni las apps: solo
 *   copia el nombre, que la barra busca después con [resolveName]. No se le pide el canal: lo lee
 *   [parseNanoIntent] en lo escrito.
 */
fun intentPrompt(query: String, actions: Boolean = false): String {
    val text = query.trim().take(specOf(GeminiTask.INTENT).maxInputChars)
    val types = "alarm | event | reminder | " + (if (actions) "call | message | open_app | none" else "none")
    val actionKeys =
        if (actions) {
            "\"contact\": the person's name exactly as written, for call or message, or \"\"\n" +
                "\"text\": the message to send, copied from the instruction in its own language, or \"\"\n" +
                "\"app\": the app name exactly as written, for open_app, or \"\"\n"
        } else {
            ""
        }
    val invented = if (actions) "title, day, time, name, message or app" else "title, day or time"
    // La misma petición sirve para la barra y para las notas del Inicio: dice «instrucción o nota».
    return "You turn one instruction or note written on a phone into JSON. Output exactly one JSON " +
        "object and nothing else: no prose, no markdown.\n" +
        "Keys (all strings):\n" +
        "\"type\": $types\n" +
        "\"title\": what it is about, copied from the instruction in its own language, at most 8 words, " +
        "without the command verb, or \"\"\n" +
        "\"day\": the exact words of the instruction that name the day (e.g. \"mañana\", \"el viernes\", " +
        "\"25 de diciembre\"), or \"\"\n" +
        "\"time\": the time as HH:MM in 24-hour format, or \"\"\n" +
        actionKeys +
        "Use \"none\" if it is not one of these types. Never invent a $invented that is not in " +
        "the instruction.\n\nInstruction: $text"
}

/**
 * Lee la respuesta de [intentPrompt] y la comprueba contra [query], escrita en [now]. Devuelve `null`
 * si el JSON está mal, si el tipo no es uno de los pedidos o si no queda lo imprescindible. Nano puede
 * inventar, así que nada pasa sin salir de lo escrito:
 * - el día tiene que estar en lo escrito; si no, o si no se lee, vale el que lea [findDay] en lo escrito;
 * - la hora, si lo escrito tiene cifras, tiene que ser una de ellas (o su hora de 12); si no se acepta,
 *   vale una hora marcada que lea [findTimeOfDay] en lo escrito;
 * - el título tiene que compartir una palabra de verdad con lo escrito.
 * El comando sale de [agendaFor], la misma regla que la barra: un recordatorio para otro día es un
 * evento y una alarma para un día que no es el siguiente no da nada.
 *
 * Llamar, escribir y abrir ([intentPrompt] con `actions`) se comprueban con [nanoAction]: el nombre
 * tiene que estar escrito entero y el canal solo vale si lo escrito lo nombra.
 */
fun parseNanoIntent(raw: String, query: String, now: ZonedDateTime): NanoIntent? {
    val json = jsonObject(raw) ?: return null
    val kind =
        when (val type = json.text("type")?.trim()?.lowercase(Locale.ROOT)) {
            "alarm" -> AgendaKind.Alarm
            "event" -> AgendaKind.Event
            "reminder" -> AgendaKind.Reminder
            else -> return nanoAction(type, json, query)
        }
    val today = now.toLocalDate()
    val queryWords = agendaWords(query)
    val written = normalize(query)
    val dayWords = json.text("day")?.let(::normalize)?.takeIf { it.isNotBlank() && written.contains(it) }
    val day =
        dayWords?.let { findDay(agendaWords(it), today)?.date }
            ?: findDay(queryWords, today)?.date
    // Las cifras del día («el 12») no son de la hora: se quitan antes de comprobarla.
    val digitsText = if (dayWords != null) written.replace(dayWords, " ") else written
    val time =
        json.text("time")?.let { nanoTime(it, digitsText) }
            ?: findTimeOfDay(queryWords)?.time?.takeIf { it.strong }
    val title = json.text("title")?.let { nanoTitle(it, queryWords) }
    val command = agendaFor(kind, day, time, title, now) ?: return null
    return NanoIntent.Agenda(command)
}

/**
 * Llamar, escribir o abrir una app, comprobado contra [query]. `null` si el tipo no es uno de esos o
 * si falta el nombre. El canal no se toma de Nano sino de lo escrito: solo hay WhatsApp o SMS si se
 * ha escrito («por WhatsApp», «sms a…»), así un canal inventado no cambia por dónde sale el mensaje.
 */
private fun nanoAction(type: String?, json: Map<*, *>, query: String): NanoIntent? {
    val written = writtenWords(query)
    val whatsapp = agendaWords(query).any { it in WHATSAPP_WORDS }
    val sms = agendaWords(query).any { it in SMS_WORDS }
    return when (type) {
        "call" -> {
            val contact = json.text("contact")?.let { nanoName(it, CONTACT_LEADS, written) } ?: return null
            NanoIntent.Call(contact, Channel.WHATSAPP_CALL.takeIf { whatsapp })
        }

        "message" -> {
            val contact = json.text("contact")?.let { nanoName(it, CONTACT_LEADS, written) } ?: return null
            val channel =
                when {
                    whatsapp -> Channel.WHATSAPP_CHAT
                    sms -> Channel.SMS
                    else -> null
                }
            NanoIntent.Message(contact, channel, json.text("text")?.let { nanoMessage(it, written) }.orEmpty())
        }

        "open_app" -> json.text("app")?.let { nanoName(it, APP_LEADS, written) }?.let(NanoIntent::OpenApp)

        else -> null
    }
}

/** Las palabras de [query] normalizadas, para ver si algo de Nano sale de lo escrito. */
private fun writtenWords(query: String): Set<String> = WORD.findAll(normalize(query)).map { it.value }.toSet()

/**
 * Un nombre de persona o de app de Nano sin los enlaces de delante ([leads]). `null` si queda vacío,
 * si es más largo que un nombre y sus apellidos o si alguna de sus palabras no está en lo escrito:
 * el nombre tiene que estar escrito entero, porque la barra llama o abre a quien encaje con él.
 */
private fun nanoName(raw: String, leads: Set<String>, written: Set<String>): String? {
    val words = splitWords(raw).map(::trimEdges).filter { it.isNotEmpty() }
    val kept = words.dropWhile { normalize(it) in leads }
    if (kept.isEmpty() || kept.size > NAME_MAX_WORDS) return null
    val parts = kept.flatMap { WORD.findAll(normalize(it)).map { m -> m.value }.toList() }
    if (parts.isEmpty() || parts.any { it !in written }) return null
    return kept.joinToString(" ")
}

/**
 * El texto del mensaje de Nano sin comillas ni «que» delante. Vacío si es demasiado largo o si no
 * comparte con lo escrito ninguna palabra de tres letras: entonces no es lo que dictó el dueño.
 * Antes de enviarlo, el dueño lo ve en la fila y en la app de mensajes.
 */
private fun nanoMessage(raw: String, written: Set<String>): String {
    val words = splitWords(raw.trim().trim('"', '\'', '«', '»', '“', '”'))
    val text = words.dropWhile { normalize(trimEdges(it)) in TEXT_LEADS }.joinToString(" ")
    if (text.isEmpty() || text.length > MESSAGE_MAX_CHARS) return ""
    val shared =
        WORD.findAll(normalize(text)).map { it.value }
            .any { it.length >= SHARED_WORD_MIN && it.any(Char::isLetter) && it in written }
    return if (shared) text else ""
}

/**
 * El primer objeto `{…}` de la salida, aunque Nano lo envuelva en vallas o en texto. También lo usa
 * `parseAppIds` de «Buscar apps».
 */
internal fun jsonObject(raw: String): Map<*, *>? {
    val start = raw.indexOf('{')
    val end = raw.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return try {
        parseJson(raw.substring(start, end + 1)) as? Map<*, *>
    } catch (e: JsonException) {
        null
    }
}

/**
 * La hora de Nano si tiene el formato y sale de lo escrito: con cifras en [written], la hora (o su
 * hora de 12) tiene que estar entre ellas. Sin cifras («siete menos cuarto») se acepta; la fila la
 * enseña y el reloj abre su pantalla antes de ponerla.
 */
private fun nanoTime(raw: String, written: String): TimeOfDay? {
    val match = TIME.matchEntire(raw.trim()) ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    // Una tira larga (un teléfono) no cabe en Int y nunca es una hora: se salta en vez de lanzar.
    val numbers = DIGITS.findAll(written).mapNotNull { it.value.toIntOrNull() }.toSet()
    val twelve = if (hour % 12 == 0) 12 else hour % 12
    if (numbers.isNotEmpty() && hour !in numbers && twelve !in numbers) return null
    // Si lo escrito da los minutos («7:30», «7 y media»), Nano no puede cambiarlos.
    val given = writtenTimes(written)
    if (given.isNotEmpty() && given.none { (h, m) -> (h == hour || h == twelve) && m == minute }) return null
    return TimeOfDay(hour, minute, strong = true)
}

private val CLOCK_WRITTEN = Regex("""(?<!\d)(\d{1,2})[:.h](\d{2})(?!\d)""")
private val QUARTER_WRITTEN = Regex("""(?<!\d)(\d{1,2})\s+y\s+(media|cuarto)\b""")
private val HALF_PAST_WRITTEN = Regex("""\b(half|quarter)\s+past\s+(\d{1,2})(?!\d)""")

// Las horas con minutos que da lo escrito, como (hora, minuto). Vacía si solo hay horas en punto.
private fun writtenTimes(written: String): List<Pair<Int, Int>> =
    CLOCK_WRITTEN.findAll(written).map { it.groupValues[1].toInt() to it.groupValues[2].toInt() }.toList() +
        QUARTER_WRITTEN.findAll(written).map {
            it.groupValues[1].toInt() to if (it.groupValues[2] == "media") 30 else 15
        } +
        HALF_PAST_WRITTEN.findAll(written).map {
            it.groupValues[2].toInt() to if (it.groupValues[1] == "half") 30 else 15
        }

/**
 * El título de Nano sin el verbo de la orden ni enlaces delante, recortado a 8 palabras y con la
 * primera en mayúscula. `null` si no comparte con lo escrito ninguna palabra de tres letras o más.
 */
private fun nanoTitle(raw: String, queryWords: List<String>): String? {
    val words = splitWords(raw).map(::trimEdges).filter { it.isNotEmpty() }
    var first = 0
    while (first < words.size && normalize(words[first]).let { it in COMMAND_VERBS || it in TITLE_LEADS }) first++
    val kept = words.drop(first).take(TITLE_MAX_WORDS)
    if (kept.none { word -> word.any(Char::isLetter) }) return null
    val written = queryWords.flatMap { WORD.findAll(it).map { m -> m.value }.toList() }.toSet()
    val shared =
        kept.flatMap { WORD.findAll(normalize(it)).map { m -> m.value }.toList() }
            .any { it.length >= SHARED_WORD_MIN && it.any(Char::isLetter) && it in written }
    if (!shared) return null
    return kept.joinToString(" ").replaceFirstChar { it.titlecase(Locale.ROOT) }
}
