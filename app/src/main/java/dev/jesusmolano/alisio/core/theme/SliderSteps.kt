package dev.jesusmolano.alisio.core.theme

/**
 * El tramo en que cae [value] al partir [start]..[end] en [steps] tramos iguales (de 0 a steps − 1).
 * El deslizador de color vibra al pasar de un tramo a otro; el extremo final cuenta como el último
 * tramo, para que llegar al tope no dé una vibración de más.
 */
fun sliderStep(value: Float, start: Float, end: Float, steps: Int): Int {
    if (steps <= 1 || end <= start) return 0
    val fraction = ((value - start) / (end - start)).coerceIn(0f, 1f)
    return (fraction * steps).toInt().coerceAtMost(steps - 1)
}
