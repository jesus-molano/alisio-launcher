package dev.jesusmolano.alisio.core.welcome

import kotlin.math.sign

/**
 * Un valor que pasa por unos puntos a su hora, sin tirones y sin pasarse de ninguno (cúbica monótona de
 * Fritsch–Carlson): entre dos puntos iguales se queda quieto de verdad.
 *
 * @param at las horas, crecientes.
 */
class Timeline(private val at: FloatArray, private val values: FloatArray) {
    private val slopes = FloatArray(at.size)

    init {
        val steps = FloatArray(at.size - 1) { (values[it + 1] - values[it]) / (at[it + 1] - at[it]) }
        for (i in 1 until at.size - 1) {
            val before = steps[i - 1]
            val after = steps[i]
            // Donde cambia de sentido o se para, llega parado.
            slopes[i] = if (before == 0f || before.sign != after.sign) 0f else 2 / (1 / before + 1 / after)
        }
        // En los extremos arranca y acaba parado.
    }

    operator fun get(t: Float): Float {
        if (t <= at.first()) return values.first()
        if (t >= at.last()) return values.last()
        var i = 0
        while (t > at[i + 1]) i++
        val span = at[i + 1] - at[i]
        val s = (t - at[i]) / span
        val u = 1 - s
        return (1 + 2 * s) * u * u * values[i] + s * u * u * span * slopes[i] +
            s * s * (3 - 2 * s) * values[i + 1] - s * s * u * span * slopes[i + 1]
    }
}
