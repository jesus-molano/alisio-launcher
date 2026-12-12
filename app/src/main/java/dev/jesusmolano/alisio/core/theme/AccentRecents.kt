package dev.jesusmolano.alisio.core.theme

/** Cuántos colores propios recuerda el editor del acento. */
const val RECENT_ACCENTS_LIMIT = 6

private const val HEX_DIGITS = 6
private const val HEX_RADIX = 16
private const val OPAQUE_ALPHA = 0xFF000000.toInt()
private const val RGB_ONLY = 0xFFFFFF

/**
 * Lee un color escrito a mano como «#RRGGBB» o «RRGGBB», con o sin espacios y en mayúsculas o
 * minúsculas. Devuelve el ARGB opaco, o `null` si no son seis cifras hexadecimales: el campo solo
 * aplica el color cuando el código está completo y es válido.
 */
fun parseHexColor(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != HEX_DIGITS || digits.any { it.digitToIntOrNull(HEX_RADIX) == null }) return null
    return OPAQUE_ALPHA or digits.toInt(HEX_RADIX)
}

/**
 * La lista de recientes con [color] delante: sin repetidos (un color ya presente sube al principio) y
 * con [limit] como máximo, de modo que el más antiguo sale cuando entra uno nuevo.
 */
fun rememberRecentAccent(recents: List<Int>, color: Int, limit: Int = RECENT_ACCENTS_LIMIT): List<Int> {
    val opaque = OPAQUE_ALPHA or (color and RGB_ONLY)
    return (listOf(opaque) + recents.filter { it != opaque }).take(limit)
}

/** Los recientes como texto para guardarlos: «FF7A59,3366CC», del más nuevo al más viejo. */
fun formatRecentAccents(recents: List<Int>): String = recents.joinToString(",") { hexOf(it).removePrefix("#") }

/** El inverso de [formatRecentAccents]; descarta lo que no se lea (una copia vieja o editada a mano). */
fun parseRecentAccents(stored: String?): List<Int> = stored
    ?.split(',')
    ?.mapNotNull(::parseHexColor)
    ?.distinct()
    ?.take(RECENT_ACCENTS_LIMIT)
    .orEmpty()
