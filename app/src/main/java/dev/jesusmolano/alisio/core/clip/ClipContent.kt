package dev.jesusmolano.alisio.core.clip

import dev.jesusmolano.alisio.core.text.normalize

/** Lo que hay en el portapapeles, si es algo con lo que la barra sabe hacer algo. */
sealed interface ClipContent {
    /** Texto que se enseña en la fila. */
    val text: String

    /**
     * Si Enter puede ejecutar la fila. Abrir un enlace, el marcador, el mapa, un correo por escribir
     * o la web de un envío no manda nada sin que la persona lo vea; preguntar al asistente sí envía
     * el texto a la nube, y eso solo debe pasar con un toque consciente en la fila.
     */
    val enterSafe: Boolean get() = true

    /** Una dirección web, ya con su esquema. */
    data class Url(val url: String) : ClipContent {
        override val text get() = url

        /**
         * El sitio al que lleva de verdad, para enseñarlo antes de abrirlo: sin esquema, sin «www.»,
         * sin puerto y sin lo que vaya delante de una «@», que es donde un enlace engañoso esconde
         * un nombre conocido («https://banco.es@otro.example» lleva a «otro.example»).
         */
        val host: String
            get() {
                val authority = url.substringAfter("://").takeWhile { it != '/' && it != '?' && it != '#' }
                val server = authority.substringAfterLast('@')
                // Una dirección IPv6 va entre corchetes y lleva sus propios «:».
                val name =
                    if (server.startsWith('[')) server.substringBefore(']') + "]" else server.substringBefore(':')
                return name.lowercase().removePrefix("www.")
            }
    }

    /** Un correo electrónico, para escribirle. */
    data class Email(val address: String) : ClipContent {
        override val text get() = address
    }

    /** Un código de envío de un transportista conocido. */
    data class Tracking(val carrier: Carrier, val code: String) : ClipContent {
        override val text get() = code

        /** La web de seguimiento con el código ya puesto ([trackingUrl]). */
        val url: String get() = trackingUrl(carrier, code)
    }

    /** Un teléfono, solo con sus cifras y el «+» si lo lleva. */
    data class Phone(val number: String, override val text: String) : ClipContent

    /** Una dirección postal, para buscarla en el mapa. */
    data class Address(override val text: String) : ClipContent

    /**
     * Un texto largo, para preguntar al asistente. [words] se cuenta una vez al detectarlo: el texto
     * puede tener miles de caracteres y la fila lo enseña en cada recomposición.
     */
    data class LongText(override val text: String, val words: Int) : ClipContent {
        override val enterSafe get() = false
    }

    /**
     * Una frase corta («q tal mñn voy a las 10»), solo para arreglarla con Gemini Nano en el teléfono
     * (docs/PLAN.md §8, G4g, decisión D4 del dueño): nunca se manda al asistente. Sale solo si
     * [detectClip] la pide.
     */
    data class Sentence(override val text: String) : ClipContent {
        override val enterSafe get() = false
    }
}

/**
 * Hasta este tamaño se buscan enlaces, correos, envíos, teléfonos y direcciones. Por encima ya es un
 * texto, y buscar en él con expresiones regulares solo daría falsos positivos.
 */
const val MAX_ACTION_LENGTH = 2_000

/**
 * Hasta este tamaño se ofrece preguntar al asistente. Más que esto no cabe en una pregunta y además
 * retrasaría la detección, que corre cada vez que se abre la barra.
 */
const val MAX_ASK_LENGTH = 20_000

// El mismo tope que un aviso de envío (Tracking.kt): por encima, un correo dentro del texto no se busca.
private const val MAX_EMAIL_TEXT = 300

private const val MAX_ADDRESS_LENGTH = 160
private const val MAX_ADDRESS_LINES = 4

// Un texto largo pide frases de verdad: así una contraseña, un token o una lista de cifras copiados
// desde una app que no los marca como sensibles nunca se ofrecen para mandarlos al asistente.
private const val MIN_LONG_TEXT_LENGTH = 60
private const val MIN_LONG_TEXT_WORDS = 8

private val WEB_URL = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

// Sin esquema solo se acepta lo que es claramente un dominio: «www.» o una terminación conocida.
// Si valiera cualquier punto, «informe.pdf» o «v1.2» pasarían por enlaces.
private const val KNOWN_ENDINGS = "com|es|org|net|io|dev|app|eu|info|me|co|ai|cat|gal|eus|uk|de|fr|it|pt|tv|gov|edu"
private val BARE_DOMAIN =
    Regex(
        """^(?:www\.[a-z0-9-]+(?:\.[a-z0-9-]+)+|(?:[a-z0-9-]+\.)+(?:$KNOWN_ENDINGS))(?::\d+)?(?:[/?#]\S*)?$""",
        RegexOption.IGNORE_CASE
    )
private const val URL_TRAILING = ".,;:!?)]}»\"'"

// Un correo dentro de una frase («Escríbeme a ana@example.es.»). El dominio acaba en letras, así el
// punto final de la frase no entra; y no puede ir pegado a otra palabra por delante ni por detrás.
private val EMAIL =
    Regex("""(?<![\w.%+\-])[A-Za-z0-9._%+\-]+@[A-Za-z0-9\-]+(?:\.[A-Za-z0-9\-]+)*\.[A-Za-z]{2,}(?![\w\-@])""")

private val PHONE = Regex("""^\+?[\d\s().\-]+$""")
private const val MIN_PHONE_DIGITS = 9
private const val MIN_INTERNATIONAL_DIGITS = 8
private const val MAX_PHONE_DIGITS = 15

// Tipos de vía en castellano, catalán y gallego, ya sin tildes. Solo cuentan al empezar una línea,
// que es como se escribe una dirección: «voy de camino, llego en 5» no lo es.
private const val STREET_TYPES =
    """calle|c/|cl\.|avenida|avda\.?|av\.|plaza|pza\.?|paseo|camino|carretera|ctra\.?|ronda|travesia|""" +
        """glorieta|rambla|urbanizacion|poligono|carrer|avinguda|passeig|placa|rua"""

// Tras el tipo de vía va un espacio, salvo en las abreviaturas que acaban en «/» o «.» («c/Mayor 5»):
// sin eso, «plazas libres para el 15» o «placas solares 3 kW» pasarían por direcciones.
private val STREET_FIRST = Regex("""(?:^|\n)\s*(?:$STREET_TYPES)(?:(?<=[/.])|\s)\s*[a-z].*\d""")

// En inglés el número va delante y el tipo de vía detrás: «221B Baker Street».
private const val STREET_SUFFIXES = """street|st|avenue|ave|road|rd|boulevard|blvd|lane|ln|drive|dr|square|court|way"""
private val NUMBER_FIRST = Regex("""(?:^|\n)\s*\d+[a-z]?\s+(?:[a-z'.\-]+\s+){1,4}(?:$STREET_SUFFIXES)(?=$|[\s,.])""")

// Código postal español (01000–52999) con letras alrededor: «28013 Madrid».
private val POSTAL_CODE = Regex("""(?:^|\D)(?:0[1-9]|[1-4]\d|5[0-2])\d{3}(?:$|\D)""")
private const val MIN_ADDRESS_LETTERS = 4

private val WHITESPACE = Regex("""\s+""")

// Una frase corta pide tres palabras con letras y nada que parezca un código o una clave: sin
// cinco cifras seguidas («482913») y sin palabras largas que mezclen letras y cifras («aB3xY9kL»).
private const val MIN_SENTENCE_WORDS = 3
private val LONG_DIGITS = Regex("""\d{5,}""")
private const val MIN_TOKEN_LENGTH = 8
private const val MAX_SENTENCE_LENGTH = 120

/** Una frase copiada hace más de esto ya no da fila en la barra vacía: no es lo que se quiere arreglar. */
const val SENTENCE_FRESH_MILLIS = 10 * 60_000L

/**
 * Si una copia de [copiedAt] cuenta como reciente a [now] (ambos en el mismo reloj, el de
 * `ClipDescription.getTimestamp`). Sin hora conocida, no: la frase solo sirve para los chips de
 * Nano y no debe llenar la barra con algo copiado hace horas.
 */
fun copiedRecently(copiedAt: Long?, now: Long): Boolean = copiedAt != null && now - copiedAt in 0..SENTENCE_FRESH_MILLIS

/**
 * Qué hay en [raw], el texto del portapapeles. El orden decide los empates: enlace (aunque venga
 * dentro de una frase, como al compartir), correo, envío, teléfono, dirección postal y, al final,
 * texto largo. `null` si no es nada de eso.
 *
 * El enlace va antes que el correo porque «https://banco.es@otro.example» es un enlace; el envío va
 * antes que el teléfono para que «DHL 1234567890» sea un envío. Un código de un solo uso
 * («123456», «G-482913») no da nada a propósito: ofrecerlo en la barra lo dejaría a la vista.
 *
 * La dirección postal es una apuesta: tiene que empezar por un tipo de vía y llevar un número
 * («Calle Mayor 5»), tener la forma inglesa («221B Baker Street») o llevar un código postal entre
 * palabras y comas. Se prefiere no ofrecer nada a ofrecer el mapa para una frase.
 *
 * @param sentences si, a falta de todo lo anterior, una frase corta da [ClipContent.Sentence]: solo
 *   con las herramientas de Gemini para lo copiado encendidas, porque no sirve para nada más.
 */
fun detectClip(raw: String, sentences: Boolean = false): ClipContent? {
    val text = raw.trim()
    if (text.isEmpty() || text.length > MAX_ASK_LENGTH) return null
    if (text.length <= MAX_ACTION_LENGTH) {
        val action = url(text) ?: email(text) ?: tracking(text) ?: phone(text) ?: address(text)
        if (action != null) return action
    }
    return longText(text) ?: if (sentences) sentence(text) else null
}

// Un teléfono dentro de un texto: cifras con los separadores de siempre, sin ir pegado a una palabra.
// Los límites de cifras los pone `phone`, igual que con un teléfono copiado solo.
private val PHONE_IN_TEXT = Regex("""(?<![\w+])\+?\d[\d ().\-]{6,}\d(?!\w)""")

// Una fecha («12-05-2024», «2024.05.12») tiene las cifras de un teléfono corto: no se ofrece llamar.
private val DATE_LIKE = Regex("""\d{1,4}[./\-]\d{1,2}[./\-]\d{2,4}""")

/** Cuántas filas da como mucho [findAllInText]: más no caben bajo la tarjeta de una imagen. */
const val MAX_FOUND_IN_TEXT = 6

/**
 * Todo lo que tiene acción dentro de [text], el texto de una imagen leído por Gemini Nano: enlaces,
 * correos, envíos, teléfonos y direcciones, en el orden del texto, sin repetidos y hasta [max]. Usa las
 * mismas reglas que [detectClip], pero busca en todo el texto en lugar de pedir que lo sea entero. Con
 * dos lecturas del mismo trozo gana la de [detectClip] (el enlace antes que el correo; el envío antes
 * que el teléfono). Un código de un solo uso («482913») tampoco da nada aquí.
 */
fun findAllInText(text: String, max: Int = MAX_FOUND_IN_TEXT): List<ClipContent> {
    if (text.isBlank() || max <= 0) return emptyList()
    // Por prioridad: cada trozo del texto solo da una fila, la de la primera lectura que lo reclama.
    val candidates = mutableListOf<Pair<IntRange, ClipContent>>()
    WEB_URL.findAll(text).forEach { match -> url(match.value)?.let { candidates += match.range to it } }
    EMAIL.findAll(text).forEach { match -> candidates += match.range to ClipContent.Email(match.value) }
    val lines = linesWithRanges(text)
    lines.forEach { (range, line) -> tracking(line)?.let { candidates += range to it } }
    PHONE_IN_TEXT.findAll(text).forEach { match ->
        val value = match.value.trim()
        if (!DATE_LIKE.containsMatchIn(value)) phone(value)?.let { candidates += match.range to it }
    }
    lines.forEach { (range, line) -> address(line)?.let { candidates += range to it } }

    val taken = mutableListOf<Pair<IntRange, ClipContent>>()
    candidates.forEach { candidate ->
        val overlaps = taken.any { (range, _) ->
            candidate.first.first <= range.last &&
                range.first <= candidate.first.last
        }
        if (!overlaps) taken += candidate
    }
    return taken.sortedBy { it.first.first }.map { it.second }.distinct().take(max)
}

/** Cada línea no vacía de [text] con su posición, para las lecturas que piden una línea entera. */
private fun linesWithRanges(text: String): List<Pair<IntRange, String>> {
    val result = mutableListOf<Pair<IntRange, String>>()
    var start = 0
    text.split('\n').forEach { line ->
        if (line.isNotBlank()) result += (start until start + line.length) to line.trim()
        start += line.length + 1
    }
    return result
}

private fun url(text: String): ClipContent.Url? {
    WEB_URL.find(text)?.let { match ->
        val url = match.value.trimEnd { it in URL_TRAILING }
        // «https://» a secas no lleva a ningún sitio.
        return if (url.substringAfter("://").isNotEmpty()) ClipContent.Url(url) else null
    }
    return if (BARE_DOMAIN.matches(text)) ClipContent.Url("https://$text") else null
}

private fun email(text: String): ClipContent.Email? {
    // Un párrafo con una firma al final es una pregunta para el asistente, no un correo que escribir.
    if (text.length > MAX_EMAIL_TEXT) return null
    return EMAIL.find(text)?.let { ClipContent.Email(it.value) }
}

private fun tracking(text: String): ClipContent.Tracking? =
    detectShipment(text)?.let { ClipContent.Tracking(it.carrier, it.code) }

/**
 * [text] entero leído como teléfono, con las mismas reglas que lo copiado: lo usa también lo escrito
 * en la barra (`dialable`), para que «600 12 34 56» se lea igual copiado que tecleado.
 */
fun detectPhone(text: String): ClipContent.Phone? = phone(text.trim())

private fun phone(text: String): ClipContent.Phone? {
    if (!PHONE.matches(text)) return null
    val digits = text.count(Char::isDigit)
    val international = text.startsWith('+')
    val min = if (international) MIN_INTERNATIONAL_DIGITS else MIN_PHONE_DIGITS
    if (digits !in min..MAX_PHONE_DIGITS) return null
    val number = (if (international) "+" else "") + text.filter(Char::isDigit)
    return ClipContent.Phone(number, text)
}

private fun address(text: String): ClipContent.Address? {
    if (text.length > MAX_ADDRESS_LENGTH || text.lines().size > MAX_ADDRESS_LINES) return null
    val plain = normalize(text)
    val letters = plain.count(Char::isLetter)
    val street = STREET_FIRST.containsMatchIn(plain) || NUMBER_FIRST.containsMatchIn(plain)
    val postal = POSTAL_CODE.containsMatchIn(plain) && letters >= MIN_ADDRESS_LETTERS && ',' in plain
    if (!street && !postal) return null
    // En una línea, que es como la espera el mapa.
    return ClipContent.Address(text.lines().map(String::trim).filter(String::isNotEmpty).joinToString(", "))
}

private fun longText(text: String): ClipContent.LongText? {
    if (text.length < MIN_LONG_TEXT_LENGTH) return null
    // Solo cuentan las palabras con alguna letra: una tabla de cifras no es una pregunta.
    val words = text.split(WHITESPACE).count { word -> word.any(Char::isLetter) }
    return if (words >= MIN_LONG_TEXT_WORDS) ClipContent.LongText(text, words) else null
}

private fun sentence(text: String): ClipContent.Sentence? {
    // Lo que no es texto largo por tener menos de 8 palabras y pasa de este tamaño es una lista o un
    // bloque pegado, no una frase.
    if (text.length > MAX_SENTENCE_LENGTH || LONG_DIGITS.containsMatchIn(text)) return null
    val words = text.split(WHITESPACE)
    val token = words.any { word ->
        word.length >= MIN_TOKEN_LENGTH && word.any(Char::isLetter) && word.any(Char::isDigit)
    }
    if (token) return null
    return if (words.count { word -> word.any(Char::isLetter) } >=
        MIN_SENTENCE_WORDS
    ) {
        ClipContent.Sentence(text)
    } else {
        null
    }
}
