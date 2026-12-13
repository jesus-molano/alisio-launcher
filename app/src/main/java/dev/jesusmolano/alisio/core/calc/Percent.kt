package dev.jesusmolano.alisio.core.calc

/** Forma de la consulta de porcentaje, para que la interfaz pinte la expresión en secundario. */
enum class PercentKind {
    /** «15% de 80»: la parte. */
    OF,

    /** «80 + 15%»: la base con el porcentaje sumado. */
    PLUS,

    /** «80 - 15%»: la base con el porcentaje restado. */
    MINUS
}

/** Porcentaje leído y resuelto: [percent] por ciento aplicado a [base] da [result]. */
data class PercentAnswer(val kind: PercentKind, val percent: Double, val base: Double, val result: Double)

private const val NUMBER = """-?\d+(?:[.,]\d+)?"""

// «15% de 80», «15 % of 80», «15 por ciento de 80», «15 percent of 80».
private val PERCENT_OF = Regex("""^($NUMBER)\s*(?:%|por ciento|percent)\s+(?:de|del|of)\s+($NUMBER)$""")

// «80 + 15%» y «80 - 15 %». El cálculo no la coge: el «%» final lo deja sin resultado.
private val PERCENT_CHANGE = Regex("""^($NUMBER)\s*([+-])\s*($NUMBER)\s*%$""")

/**
 * Responde «15% de 80» (12), «80 + 15%» (92) y «80 - 15%» (68), en español y en inglés. Un número
 * con «%» sin más («15%») no es una pregunta y devuelve `null`.
 */
fun percentAnswer(input: String): PercentAnswer? {
    val text = cleanQuery(input)
    PERCENT_OF.matchEntire(text)?.let { match ->
        val percent = parseDecimal(match.groupValues[1]) ?: return null
        val base = parseDecimal(match.groupValues[2]) ?: return null
        // Con cifras de cientos de dígitos el producto se sale de Double y formatNumber no escribe Infinity.
        val result = (base * percent / 100).takeIf { it.isFinite() } ?: return null
        return PercentAnswer(PercentKind.OF, percent, base, result)
    }
    PERCENT_CHANGE.matchEntire(text)?.let { match ->
        val base = parseDecimal(match.groupValues[1]) ?: return null
        val percent = parseDecimal(match.groupValues[3]) ?: return null
        val plus = match.groupValues[2] == "+"
        val change = base * percent / 100
        // Igual que en «de»: sin resultado finito no hay respuesta que escribir.
        val result = (if (plus) base + change else base - change).takeIf { it.isFinite() } ?: return null
        return PercentAnswer(
            kind = if (plus) PercentKind.PLUS else PercentKind.MINUS,
            percent = percent,
            base = base,
            result = result
        )
    }
    return null
}
