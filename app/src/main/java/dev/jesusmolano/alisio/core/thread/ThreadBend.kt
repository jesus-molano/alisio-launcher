package dev.jesusmolano.alisio.core.thread

import kotlin.math.exp

/**
 * Cuánto se dobla el hilo a [distance] del dedo, de 0 (recto) a 1 (justo a su altura). Es una campana
 * y no un pico: el hilo cede como una goma y las letras que lo siguen no dan saltos entre vecinas.
 *
 * @param reach hasta dónde se nota: a esa distancia aún conserva seis décimas de la curva.
 */
fun threadBend(distance: Float, reach: Float): Float =
    if (reach <= 0f) 0f else exp(-(distance * distance) / (2 * reach * reach))

/**
 * Cuánto puede doblarse el hilo en [y] según lo cerca que quede de sus extremos: ahí se une a la hora y
 * a la búsqueda, y si se doblara la unión se partiría.
 *
 * @param soft tramo de cada extremo en el que la curva pasa de nada a entera.
 */
fun threadSlack(y: Float, top: Float, bottom: Float, soft: Float): Float {
    if (soft <= 0f) return 1f
    val near = (minOf(y - top, bottom - y) / soft).coerceIn(0f, 1f)
    return near * near * (3 - 2 * near)
}
