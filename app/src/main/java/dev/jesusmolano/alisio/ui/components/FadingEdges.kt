package dev.jesusmolano.alisio.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val FadeHeight = 28.dp

/** Funde lo de arriba con lo que haya detrás. Necesita una capa propia (`CompositingStrategy.Offscreen`). */
internal fun Modifier.fadingTop(height: Dp): Modifier = drawWithContent {
    drawContent()
    val end = height.toPx()
    drawRect(
        Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, endY = end),
        size = Size(size.width, end),
        blendMode = BlendMode.DstIn
    )
}

/**
 * Como [fadingTop], pero abajo.
 *
 * @param foot lo de abajo que no se ve nada, porque ahí va una barra; el fundido acaba donde empieza.
 */
internal fun Modifier.fadingFoot(height: Dp, foot: Dp): Modifier = drawWithContent {
    drawContent()
    val clear = size.height - foot.toPx()
    val start = clear - height.toPx()
    // Por debajo de [clear] el degradado sigue con su último color: transparente.
    drawRect(
        Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = start, endY = clear),
        topLeft = Offset(0f, start),
        size = Size(size.width, size.height - start),
        blendMode = BlendMode.DstIn
    )
}

/**
 * Lo que se desplaza se funde con la página en sus dos bordes, en vez de cortarse contra ellos. Cada
 * fundido crece con lo que queda por ver en su lado: al principio y al final de la página no hay.
 *
 * Va antes de `verticalScroll`.
 *
 * @param ground el color de la página, opaco.
 */
internal fun Modifier.fadingEdges(scroll: ScrollState, ground: Color): Modifier = drawWithContent {
    drawContent()
    val height = FadeHeight.toPx()
    val clear = ground.copy(alpha = 0f)
    val top = (scroll.value / height).coerceIn(0f, 1f)
    val bottom = ((scroll.maxValue - scroll.value) / height).coerceIn(0f, 1f)
    if (top > 0f) {
        drawRect(
            Brush.verticalGradient(0f to ground, 1f to clear, endY = height),
            size = Size(size.width, height),
            alpha = top
        )
    }
    if (bottom > 0f) {
        val start = size.height - height
        drawRect(
            Brush.verticalGradient(0f to clear, 1f to ground, startY = start, endY = size.height),
            topLeft = Offset(0f, start),
            size = Size(size.width, height),
            alpha = bottom
        )
    }
}
