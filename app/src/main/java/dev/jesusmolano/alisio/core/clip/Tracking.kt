package dev.jesusmolano.alisio.core.clip

import java.net.URLEncoder

/** Transportistas cuyo código de envío reconoce la barra. */
enum class Carrier {
    UPS,

    /** Correos nacional: el código de 23 caracteres que empieza por «P». */
    CORREOS,

    /** Correo internacional con el formato S10 de la UPU («RR123456785ES»). */
    UPU_S10,
    DHL,
    SEUR,
    AMAZON
}

/** Un envío reconocido: el transportista y el código ya limpio (mayúsculas, sin espacios). */
data class Shipment(val carrier: Carrier, val code: String)

// Un código suelto dentro de un texto más largo que esto no se busca: sería un correo o un
// documento entero, no un aviso de envío copiado.
private const val MAX_SHIPMENT_TEXT = 300

private val UPS = Regex("""^1Z[0-9A-Z]{16}$""")
private val S10 = Regex("""^[A-Z]{2}\d{9}[A-Z]{2}$""")
private val CORREOS = Regex("""^P[0-9A-Z]{22}$""")
private val AMAZON = Regex("""^TBA\d{12}$""")
private val DHL_PARCEL = Regex("""^(?:JJD\d{18,21}|JVGL\d{8,20})$""")

// Sin letras que lo identifiquen, un número solo es de DHL Express o de SEUR si el texto nombra al
// transportista: «1234567890» a secas es un teléfono.
private val DHL_NAME = Regex("""(?<![A-Za-z])DHL(?![A-Za-z])""", RegexOption.IGNORE_CASE)
private val SEUR_NAME = Regex("""(?<![A-Za-z])SEUR(?![A-Za-z])""", RegexOption.IGNORE_CASE)
private val DHL_EXPRESS = Regex("""^\d{10}$""")

// Un número con forma de teléfono español (9 cifras desde 6, 7, 8 o 9) no es de SEUR: «Llama a SEUR
// al 902101010» no es un envío.
private val SEUR_NUMBER = Regex("""^(?![6-9]\d{8}$)\d{8,20}$""")

// Un código de Correos lleva muchas cifras: así una palabra larga que empiece por «P» no pasa.
private const val MIN_CORREOS_DIGITS = 10

private val TOKEN = Regex("""[A-Za-z0-9]+""")
private val SEPARATORS = Regex("""[\s\-]+""")

/**
 * El envío que hay en [raw], o `null`. Vale el código solo (con espacios o guiones, como lo parte la
 * web del transportista) o dentro de un aviso corto («Tu pedido va con UPS: 1Z…»).
 *
 * UPS y S10 tienen que cuadrar con su dígito de control: un código mal copiado no abre la web de
 * otro envío. DHL Express y SEUR solo cuentan si el texto nombra al transportista.
 */
fun detectShipment(raw: String): Shipment? {
    val text = raw.trim()
    if (text.isEmpty() || text.length > MAX_SHIPMENT_TEXT) return null
    val compact = text.replace(SEPARATORS, "").uppercase()
    if (compact.all(Char::isLetterOrDigit)) selfIdentified(compact)?.let { return it }
    val tokens = TOKEN.findAll(text).map { it.value.uppercase() }.toList()
    tokens.firstNotNullOfOrNull(::selfIdentified)?.let { return it }
    return named(text, tokens, DHL_NAME, DHL_EXPRESS, Carrier.DHL)
        ?: named(text, tokens, SEUR_NAME, SEUR_NUMBER, Carrier.SEUR)
}

/** Los formatos que se reconocen sin que el texto diga de quién son. */
private fun selfIdentified(code: String): Shipment? = when {
    UPS.matches(code) && upsCheckDigitOk(code) -> Shipment(Carrier.UPS, code)
    S10.matches(code) && s10CheckDigitOk(code) -> Shipment(Carrier.UPU_S10, code)
    AMAZON.matches(code) -> Shipment(Carrier.AMAZON, code)
    DHL_PARCEL.matches(code) -> Shipment(Carrier.DHL, code)
    CORREOS.matches(code) && code.count(Char::isDigit) >= MIN_CORREOS_DIGITS -> Shipment(Carrier.CORREOS, code)
    else -> null
}

private fun named(text: String, tokens: List<String>, name: Regex, number: Regex, carrier: Carrier): Shipment? {
    if (!name.containsMatchIn(text)) return null
    // Con dos números candidatos no se sabe cuál es el envío: mejor no ofrecer nada.
    val code = tokens.filter(number::matches).distinct().singleOrNull() ?: return null
    return Shipment(carrier, code)
}

/**
 * Dígito de control de UPS: de las 15 posiciones tras «1Z», las letras pasan a cifra con
 * `(código − 63) mód 10`, las pares cuentan doble y el último carácter completa la decena.
 */
internal fun upsCheckDigitOk(code: String): Boolean {
    val body = code.substring(2, code.length - 1)
    val sum =
        body.withIndex().sumOf { (i, c) ->
            val value = if (c.isDigit()) c.digitToInt() else (c.code - 63) % 10
            if (i % 2 == 1) value * 2 else value
        }
    return (10 - sum % 10) % 10 == code.last().digitToIntOrNull()
}

private val S10_WEIGHTS = intArrayOf(8, 6, 4, 2, 3, 5, 9, 7)

/** Dígito de control S10 de la UPU: módulo 11 con sus pesos; 10 se escribe 0 y 11 se escribe 5. */
internal fun s10CheckDigitOk(code: String): Boolean {
    val digits = code.substring(2, 11).map(Char::digitToInt)
    val sum = S10_WEIGHTS.indices.sumOf { S10_WEIGHTS[it] * digits[it] }
    val expected =
        when (val check = 11 - sum % 11) {
            10 -> 0
            11 -> 5
            else -> check
        }
    return digits[8] == expected
}

/**
 * La web de seguimiento de [code]. No va a la red: solo compone la dirección que abrirá el navegador.
 * El S10 va a Correos porque los envíos internacionales que llegan a España los entrega Correos y
 * su localizador los sigue; así el código no pasa por un rastreador de terceros.
 */
fun trackingUrl(carrier: Carrier, code: String): String {
    val id = URLEncoder.encode(code, "UTF-8")
    return when (carrier) {
        Carrier.UPS -> "https://www.ups.com/track?tracknum=$id"

        Carrier.CORREOS, Carrier.UPU_S10 ->
            "https://www.correos.es/es/es/herramientas/localizador/envios/detalle?tracking-number=$id"

        Carrier.DHL -> "https://www.dhl.com/es-es/home/tracking.html?tracking-id=$id&submit=1"

        Carrier.SEUR -> "https://www.seur.com/livetracking/?segOnlineIdentificador=$id"

        Carrier.AMAZON -> "https://track.amazon.com/tracking/$id"
    }
}
