package dev.jesusmolano.alisio.core.dock

import dev.jesusmolano.alisio.core.search.moved
import kotlin.math.abs

/**
 * Los huecos que cambian de puesto al llevar el hueco [from] a [to] entre los [count] primeros: puesto
 * viejo → puesto nuevo. Los de en medio corren uno hacia el sitio que deja [from]; los de fuera del
 * tramo no salen. Vacío si no cambia nada o si algún puesto no existe. Aplicar después
 * `dockMoves(to, from, count)` lo deja todo como estaba: es lo que hace el deshacer.
 */
fun dockMoves(from: Int, to: Int, count: Int): Map<Int, Int> {
    if (from == to || from !in 0 until count || to !in 0 until count) return emptyMap()
    return (0 until count).toList()
        .moved(from, to)
        .withIndex()
        .filter { (new, old) -> new != old }
        .associate { (new, old) -> old to new }
}

/**
 * Hacia dónde se aparta el hueco [index] mientras el de [from] va por encima de [target]: −1 a la
 * izquierda, +1 a la derecha o 0 si se queda. El propio [from] da 0: lo mueve el dedo.
 */
fun dockShift(index: Int, from: Int, target: Int): Int = when {
    index == from -> 0
    target > from && index in (from + 1)..target -> -1
    target < from && index in target until from -> 1
    else -> 0
}

/**
 * El hueco cuyo centro queda más cerca de [x], con [centers] de izquierda a derecha. A medio camino
 * entre dos gana el de la izquierda, para que el destino no tiemble en la frontera; fuera de la fila
 * gana el extremo. −1 sin huecos.
 */
fun dockDropIndex(x: Float, centers: List<Float>): Int {
    var best = -1
    var bestDistance = Float.MAX_VALUE
    centers.forEachIndexed { index, center ->
        val distance = abs(center - x)
        if (distance < bestDistance) {
            best = index
            bestDistance = distance
        }
    }
    return best
}
