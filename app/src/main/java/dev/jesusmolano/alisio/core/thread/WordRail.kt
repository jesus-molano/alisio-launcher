package dev.jesusmolano.alisio.core.thread

/**
 * Dónde cae cada palabra de una fila de opciones y dónde se hunde el hilo.
 *
 * @param starts el principio de cada palabra.
 * @param left y [right], los bordes del tramo hundido; a medio cambio, entre las dos palabras.
 * @param depth cuánto se hunde, de 0 (ninguna elegida) a 1.
 */
class WordRail(val starts: List<Float>, val width: Float, val left: Float, val right: Float, val depth: Float)

/**
 * Reparte palabras de [widths] de filo a filo en [available] o, si no caben, una tras otra.
 *
 * @param chosen cuánto lo está cada una, de 0 a 1. Al cambiar de una a otra las dos van a medias, y el
 *   tramo hundido queda entre ellas en la misma proporción: por eso viaja en vez de saltar.
 * @param margin aire a cada lado de la fila.
 */
fun wordRail(widths: List<Float>, chosen: List<Float>, available: Float, margin: Float): WordRail {
    val content = widths.sum() + margin * 2
    val gap = if (widths.size > 1) ((available - content) / (widths.size - 1)).coerceAtLeast(0f) else 0f
    var x = margin
    val starts = widths.map { width -> x.also { x += width + gap } }
    val weights = chosen.map { it.coerceAtLeast(0f) }
    val total = weights.sum()
    if (total <= 0f) return WordRail(starts, maxOf(available, content), margin, margin, 0f)
    val left = starts.indices.sumOf { (starts[it] * weights[it]).toDouble() }.toFloat() / total
    val right = starts.indices.sumOf { ((starts[it] + widths[it]) * weights[it]).toDouble() }.toFloat() / total
    return WordRail(starts, maxOf(available, content), left, right, total.coerceAtMost(1f))
}
