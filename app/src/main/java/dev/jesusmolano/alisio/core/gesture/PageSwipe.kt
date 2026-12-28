package dev.jesusmolano.alisio.core.gesture

import kotlin.math.abs

// Cuánto más de lado que de alto tiene que ir el dedo para que pase de página.
private const val SIDEWAYS_RATIO = 2f

// Recorrido de lado que hace falta, en veces la holgura del sistema: más que el de un desplazamiento vertical,
// que con el mismo gesto en diagonal arranca antes.
private const val SIDEWAYS_SLOP = 2f

// Lo que hay que arrastrar, en páginas, para que al soltar pase a la otra sin haber lanzado el dedo.
private const val TURN_AT = 0.3f

/**
 * Si un dedo que se ha movido [dx], [dy] va a pasar de página.
 *
 * @param slop la holgura del sistema, en las mismas unidades.
 * @return `null` mientras no se sabe; `false`, el gesto es de otro y ya no se vuelve a mirar.
 */
fun turnsPage(dx: Float, dy: Float, slop: Float): Boolean? = when {
    abs(dy) > slop && abs(dx) < abs(dy) * SIDEWAYS_RATIO -> false
    abs(dx) > slop * SIDEWAYS_SLOP && abs(dx) >= abs(dy) * SIDEWAYS_RATIO -> true
    else -> null
}

/**
 * La página en la que se queda el carrusel al soltar.
 *
 * @param from la página en la que empezó el gesto: no se pasa de sus vecinas.
 * @param place dónde está ahora, en páginas.
 * @param velocity la del dedo hacia delante, en px/s; por encima de [fling] basta para pasar.
 */
fun settledPage(from: Int, place: Float, velocity: Float, fling: Float, last: Int): Int {
    val moved = place - from
    val turn =
        when {
            velocity > fling && moved > 0f -> 1
            velocity < -fling && moved < 0f -> -1
            abs(velocity) > fling -> 0
            moved > TURN_AT -> 1
            moved < -TURN_AT -> -1
            else -> 0
        }
    return (from + turn).coerceIn(0, last)
}
