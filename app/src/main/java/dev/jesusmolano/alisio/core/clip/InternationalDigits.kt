package dev.jesusmolano.alisio.core.clip

/**
 * Cómo se escribe un teléfono de un país: su prefijo internacional, el prefijo de larga distancia
 * que se quita al marcar desde fuera (el «0» de Francia, el «1» de Estados Unidos) y, si se sabe,
 * cuántas cifras tiene el número nacional.
 */
private data class Numbering(
    val callingCode: String,
    val trunkPrefix: String? = null,
    val nationalLength: IntRange? = null
)

private val NANP = Numbering("1", trunkPrefix = "1", nationalLength = 10..10)

// Una tabla corta y propia en vez de libphonenumber: el PLAN §10 no admite dependencias nuevas, y
// para abrir un chat de WhatsApp basta con el prefijo. Donde la longitud nacional varía mucho
// (Alemania, Austria, Italia…) se deja sin longitud y solo se pide un número razonable.
// Italia, Portugal y España no tienen prefijo de larga distancia: en Italia el «0» forma parte
// del número y no se quita.
private val NUMBERING: Map<String, Numbering> =
    mapOf(
        "ES" to Numbering("34", nationalLength = 9..9),
        "PT" to Numbering("351", nationalLength = 9..9),
        "AD" to Numbering("376", nationalLength = 6..9),
        "FR" to Numbering("33", trunkPrefix = "0", nationalLength = 9..9),
        "DE" to Numbering("49", trunkPrefix = "0"),
        "IT" to Numbering("39"),
        "GB" to Numbering("44", trunkPrefix = "0", nationalLength = 9..10),
        "IE" to Numbering("353", trunkPrefix = "0", nationalLength = 7..9),
        "NL" to Numbering("31", trunkPrefix = "0", nationalLength = 9..9),
        "BE" to Numbering("32", trunkPrefix = "0", nationalLength = 8..9),
        "LU" to Numbering("352"),
        "CH" to Numbering("41", trunkPrefix = "0", nationalLength = 9..9),
        "AT" to Numbering("43", trunkPrefix = "0"),
        "PL" to Numbering("48", nationalLength = 9..9),
        "RO" to Numbering("40", trunkPrefix = "0", nationalLength = 9..9),
        "SE" to Numbering("46", trunkPrefix = "0"),
        "NO" to Numbering("47", nationalLength = 8..8),
        "DK" to Numbering("45", nationalLength = 8..8),
        "FI" to Numbering("358", trunkPrefix = "0"),
        "GR" to Numbering("30", nationalLength = 10..10),
        "MA" to Numbering("212", trunkPrefix = "0", nationalLength = 9..9),
        "US" to NANP,
        "CA" to NANP,
        "PR" to NANP,
        "DO" to NANP,
        "MX" to Numbering("52", nationalLength = 10..10),
        "AR" to Numbering("54", trunkPrefix = "0", nationalLength = 10..11),
        "CO" to Numbering("57", nationalLength = 10..10),
        "CL" to Numbering("56", nationalLength = 9..9),
        "PE" to Numbering("51", trunkPrefix = "0", nationalLength = 8..9),
        "VE" to Numbering("58", trunkPrefix = "0", nationalLength = 10..10),
        "EC" to Numbering("593", trunkPrefix = "0", nationalLength = 8..9),
        "UY" to Numbering("598", trunkPrefix = "0", nationalLength = 8..8),
        "BR" to Numbering("55", trunkPrefix = "0", nationalLength = 10..11),
        "CU" to Numbering("53", trunkPrefix = "0", nationalLength = 8..8)
    )

private const val MIN_DIGITS = 8
private const val MAX_DIGITS = 15
private const val MIN_NATIONAL_DIGITS = 6
private val PHONE_CHARS = Regex("""^\+?[\d\s().\-]+$""")

/**
 * El prefijo internacional (sin «+») del país [countryIso] en ISO 3166 de dos letras, como lo da la
 * SIM o el idioma. `null` si el país no está en la tabla.
 */
fun callingCodeFor(countryIso: String?): String? = countryIso?.trim()?.uppercase()?.let { NUMBERING[it]?.callingCode }

/**
 * Las cifras de [number] con el prefijo del país delante y sin «+», como las pide wa.me. Si el
 * número ya lleva «+» o «00», se respeta. Si no, se le pone el prefijo de [countryIso] y se le quita
 * el de larga distancia.
 *
 * Devuelve `null` siempre que haya duda: un prefijo mal puesto abriría el chat de otra persona, y
 * entonces es mejor que el botón de WhatsApp no salga.
 */
fun internationalDigits(number: String, countryIso: String?): String? {
    // «+44 (0)20…» es como se escribe en el Reino Unido el «0» que no se marca desde fuera.
    val text = number.trim().replace("(0)", "")
    if (!PHONE_CHARS.matches(text)) return null
    val digits = text.filter(Char::isDigit)
    when {
        text.startsWith('+') -> return digits.takeIf { it.length in MIN_DIGITS..MAX_DIGITS }
        digits.startsWith("00") -> return digits.drop(2).takeIf { it.length in MIN_DIGITS..MAX_DIGITS }
    }
    val numbering = countryIso?.trim()?.uppercase()?.let(NUMBERING::get) ?: return null
    val code = numbering.callingCode
    val length = numbering.nationalLength
    // Copiado sin el «+» pero ya con el prefijo («34612345678»): solo se reconoce si la longitud
    // nacional del país lo deja claro, porque si no se pondría el prefijo dos veces.
    if (length != null && digits.startsWith(code) && digits.length - code.length in length &&
        digits.length !in length
    ) {
        return digits
    }
    val trunk = numbering.trunkPrefix
    val national = if (trunk != null && digits.startsWith(trunk)) digits.drop(trunk.length) else digits
    val valid =
        if (length != null) {
            national.length in length
        } else {
            national.length >= MIN_NATIONAL_DIGITS && code.length + national.length <= MAX_DIGITS
        }
    return if (valid) code + national else null
}
