package dev.jesusmolano.alisio.core.settings

/** Qué parte del Inicio queda a la vista en la ventana de los ajustes, que es más baja que él. */
enum class PreviewAnchor {
    /** La hora y la línea bajo ella: lo que cambian la portada e Inicio. */
    TOP,

    /** El reproductor, el dock y la píldora: lo que cambian Aspecto e Iconos. */
    BOTTOM
}

/**
 * Cuánto sube el Inicio dentro de su ventana para enseñar la parte que toca.
 *
 * @param contentHeight lo que mide el contenido entero.
 * @param visibleHeight lo que mide ahora la ventana: al plegarla con el dedo baja, y con el pie anclado
 *   el contenido sube lo mismo que ella, sin saltos.
 * @param anchor qué parte se ve, de 0 ([PreviewAnchor.TOP]) a 1 ([PreviewAnchor.BOTTOM]). Va seguido para
 *   que al cambiar de página la vista recorra el Inicio de una a otra.
 * @return el desplazamiento hacia arriba, entre 0 y lo que no cabe.
 */
fun previewOffset(contentHeight: Float, visibleHeight: Float, anchor: Float): Float =
    (contentHeight - visibleHeight).coerceAtLeast(0f) * anchor.coerceIn(0f, 1f)
