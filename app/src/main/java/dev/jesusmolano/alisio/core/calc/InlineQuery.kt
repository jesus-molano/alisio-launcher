package dev.jesusmolano.alisio.core.calc

import dev.jesusmolano.alisio.core.text.normalize

/** Cantidad al principio de una consulta y el texto que la sigue, ya normalizado. */
internal data class LeadingQuantity(val value: Double, val rest: String)

// Coma o punto como decimal y nunca separador de miles: así «2.5» y «2,5» valen lo mismo en
// español y en inglés, como pide la corrección S10 del plan para el calculador.
private val LEADING_NUMBER = Regex("""^(-?\d+(?:[.,]\d+)?)\s*(.*)$""")

// Palabras que unen el origen con el destino: «en», «a», «to», «in», «into», «->», «→» y «=».
internal val CONVERSION_CONNECTORS = setOf("en", "a", "to", "in", "into", "->", "→", "=")

/** Lee un número con coma o punto decimal; `null` si sobra algo o no es finito. */
internal fun parseDecimal(text: String): Double? = text.takeIf {
    Regex("""-?\d+(?:[.,]\d+)?""").matches(it)
}?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() }

/**
 * Normaliza la consulta (minúsculas, sin tildes, espacios simples) y separa el número inicial del
 * resto: «10km en millas» → 10 y «km en millas». Devuelve `null` si no empieza por un número.
 */
internal fun leadingQuantity(input: String): LeadingQuantity? {
    val match = LEADING_NUMBER.matchEntire(cleanQuery(input)) ?: return null
    val value = parseDecimal(match.groupValues[1]) ?: return null
    return LeadingQuantity(value, match.groupValues[2].trim())
}

/** [normalize] más espacios simples, para comparar frases de varias palabras con un mapa fijo. */
internal fun cleanQuery(input: String): String = normalize(input).replace(Regex("""\s+"""), " ")

/**
 * Prueba cada conector de [text] como frontera entre origen y destino y devuelve el primer par que
 * [resolve] acepta. Se prueban todos porque el propio origen puede contener un conector: en
 * «50 km a la hora a mph» el primer «a» forma parte de la unidad.
 */
internal fun <T> splitOnConnector(text: String, resolve: (from: String, to: String) -> T?): T? {
    val words = text.split(' ').filter { it.isNotEmpty() }
    for (index in 1 until words.size - 1) {
        if (words[index] !in CONVERSION_CONNECTORS) continue
        val from = words.subList(0, index).joinToString(" ")
        val to = words.subList(index + 1, words.size).joinToString(" ")
        resolve(from, to)?.let { return it }
    }
    return null
}
