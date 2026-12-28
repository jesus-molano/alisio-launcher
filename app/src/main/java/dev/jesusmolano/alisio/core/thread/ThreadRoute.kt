package dev.jesusmolano.alisio.core.thread

import kotlin.math.hypot

/**
 * El recorrido de la línea, punto a punto, con lo andado hasta cada uno. Se construye entero y después se
 * dibuja solo el tramo que toque: así recogerla o alargarla no cambia por dónde pasa.
 */
class ThreadRoute {
    private var xs = FloatArray(INITIAL_POINTS)
    private var ys = FloatArray(INITIAL_POINTS)
    private var travelled = FloatArray(INITIAL_POINTS)
    private var count = 0

    /** Lo que mide hasta ahora. Leído a medio construir marca un punto por el que cortar después. */
    val length: Float get() = if (count == 0) 0f else travelled[count - 1]

    fun lineTo(x: Float, y: Float) {
        if (count > 0 && xs[count - 1] == x && ys[count - 1] == y) return
        if (count == xs.size) {
            xs = xs.copyOf(count * 2)
            ys = ys.copyOf(count * 2)
            travelled = travelled.copyOf(count * 2)
        }
        xs[count] = x
        ys[count] = y
        travelled[count] = if (count == 0) 0f else length + hypot(x - xs[count - 1], y - ys[count - 1])
        count++
    }

    /** Dobla hasta ([x], [y]) con la esquina en ([cornerX], [cornerY]). */
    fun turnTo(cornerX: Float, cornerY: Float, x: Float, y: Float) {
        if (count == 0) return lineTo(x, y)
        val fromX = xs[count - 1]
        val fromY = ys[count - 1]
        for (step in 1..TURN_STEPS) {
            val t = step / TURN_STEPS.toFloat()
            val u = 1 - t
            lineTo(
                u * u * fromX + 2 * u * t * cornerX + t * t * x,
                u * u * fromY + 2 * u * t * cornerY + t * t * y
            )
        }
    }

    /**
     * El tramo entre [from] y [to], medidos sobre el recorrido: x, y y lo andado de cada punto, seguidos.
     * `null` si no queda nada que dibujar.
     */
    fun cut(from: Float, to: Float): FloatArray? {
        val start = from.coerceAtLeast(0f)
        val end = to.coerceAtMost(length)
        if (count < 2 || end - start < MIN_CUT) return null
        // Se corta en cada fotograma: sin listas de Float, que serían cientos de objetos por dibujo.
        val out = FloatArray((count + 1) * 3)
        var used = 0

        fun add(x: Float, y: Float, at: Float) {
            out[used++] = x
            out[used++] = y
            out[used++] = at
        }
        for (i in 1 until count) {
            val before = travelled[i - 1]
            val after = travelled[i]
            if (after <= start) continue
            if (before >= end) break
            val span = after - before
            if (used == 0) {
                val t = ((start - before) / span).coerceIn(0f, 1f)
                add(xs[i - 1] + (xs[i] - xs[i - 1]) * t, ys[i - 1] + (ys[i] - ys[i - 1]) * t, maxOf(start, before))
            }
            val t = ((end - before) / span).coerceIn(0f, 1f)
            add(xs[i - 1] + (xs[i] - xs[i - 1]) * t, ys[i - 1] + (ys[i] - ys[i - 1]) * t, minOf(end, after))
        }
        return out.copyOf(used)
    }

    /** Lo mismo sin los tramos de [gaps], que pueden venir en cualquier orden y pisarse. */
    fun cut(from: Float, to: Float, gaps: List<ClosedFloatingPointRange<Float>>): List<FloatArray> {
        val pieces = ArrayList<FloatArray>(gaps.size + 1)
        var start = from
        for (gap in gaps.sortedBy { it.start }) {
            if (gap.start > start) cut(start, minOf(gap.start, to))?.let(pieces::add)
            start = maxOf(start, gap.endInclusive)
        }
        cut(start, to)?.let(pieces::add)
        return pieces
    }

    private companion object {
        const val INITIAL_POINTS = 256
        const val TURN_STEPS = 14

        // En píxeles: por debajo no se vería ni un punto.
        const val MIN_CUT = 0.5f
    }
}
