package dev.jesusmolano.alisio.core.settings

/** Qué parte del Inicio en miniatura queda a la vista cuando el cuerpo de los ajustes sube sobre ella. */
enum class PreviewAnchor {
    /** La hora y la línea bajo ella: lo que cambian la portada e Inicio. */
    TOP,

    /** El reproductor, el dock y la píldora: lo que cambian Aspecto e Iconos. */
    BOTTOM
}

/**
 * Cuánto sube el contenido de la miniatura dentro de su ventana para que, plegada, enseñe la parte
 * de [anchor]. Con [PreviewAnchor.BOTTOM] sube lo mismo que el cuerpo ([collapsePx]) para seguir al
 * dedo sin saltos: el pie de la miniatura queda siempre justo encima del cuerpo que sube.
 *
 * @param contentHeight lo que mide el contenido entero, sin plegar.
 * @param visibleHeight lo que queda a la vista con la miniatura plegada del todo.
 * @param collapsePx cuánto ha subido el cuerpo, en píxeles; puede pasarse del límite.
 * @return el desplazamiento hacia arriba, entre 0 y `contentHeight - visibleHeight`.
 */
fun previewOffset(contentHeight: Float, visibleHeight: Float, anchor: PreviewAnchor, collapsePx: Float): Float {
    val hidden = (contentHeight - visibleHeight).coerceAtLeast(0f)
    return when (anchor) {
        PreviewAnchor.TOP -> 0f
        PreviewAnchor.BOTTOM -> collapsePx.coerceIn(0f, hidden)
    }
}
