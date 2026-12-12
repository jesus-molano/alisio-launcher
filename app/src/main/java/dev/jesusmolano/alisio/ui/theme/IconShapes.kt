package dev.jesusmolano.alisio.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.core.icons.APP_ICON_DP
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.PathOp

/**
 * La forma elegida para los iconos ([IconShape]) como `Shape` de Compose: placas de pila, caras de
 * los iconos vivos, carátula y anillos de elección. Sale de `IconShape.outline`, la misma geometría
 * que recorta los bitmaps en `AppIcons`, para que el dibujo y su fondo o su anillo casen.
 */
class IconOutlineShape private constructor(val shape: IconShape) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(path(size.width, size.height))

    /** El contorno inscrito en el rectángulo dado: lo usan quienes dibujan la silueta a mano. */
    fun path(width: Float, height: Float, left: Float = 0f, top: Float = 0f): Path =
        Path().apply { addOps(shape.outline(width, height, left, top)) }

    override fun toString(): String = "IconOutlineShape(${shape.id})"

    companion object {
        // Una instancia por forma: así dos lecturas de la misma forma son iguales para Compose.
        private val shapes = IconShape.entries.associateWith(::IconOutlineShape)

        fun of(shape: IconShape): IconOutlineShape = shapes.getValue(shape)
    }
}

/** La forma de los iconos en esta composición; la provee `AlisioTheme` con la elegida en los ajustes. */
val LocalIconShape = staticCompositionLocalOf { IconOutlineShape.of(IconShape.ROUNDED) }

/** El tamaño de los iconos de app en esta composición; lo provee `AlisioTheme` con el elegido. */
val LocalIconScale = staticCompositionLocalOf { IconScale.NORMAL }

/**
 * El lado de un icono de app en Zonas y Trazo con el tamaño elegido: [APP_ICON_DP] (el lado de
 * [AlisioTokens.DockIconSize]) escalado y par. El dock lo calcula aparte (`rememberDockIconSize`) porque encoge con muchos huecos.
 */
@Composable
@ReadOnlyComposable
fun appIconSize(): Dp = LocalIconScale.current.sizeDp(APP_ICON_DP).dp

private fun Path.addOps(ops: List<PathOp>) {
    ops.forEach { op ->
        when (op) {
            is PathOp.MoveTo -> moveTo(op.x, op.y)
            is PathOp.LineTo -> lineTo(op.x, op.y)
            is PathOp.CubicTo -> cubicTo(op.x1, op.y1, op.x2, op.y2, op.x, op.y)
            PathOp.Close -> close()
        }
    }
}
