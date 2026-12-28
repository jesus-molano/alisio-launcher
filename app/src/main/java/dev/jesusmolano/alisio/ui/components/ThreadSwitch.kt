package dev.jesusmolano.alisio.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn

private val SwitchWidth = 44.dp
private val SwitchHeight = 28.dp
private val KnotRadius = 7.dp
private val SwitchStroke = 2.dp

// Lo que cuelga el hilo apagado. Encendido queda tenso: el estado no lo dice solo el color.
private val Slack = 9.dp

// Apagado, más tenue que el texto de su fila y a más de 3:1 con el fondo.
private const val REST_ALPHA = 0.62f

/**
 * El interruptor de Alisio: un nudo que corre por un trozo de hilo. Apagado, el hilo cuelga flojo y el
 * nudo, hueco, está a la izquierda; encendido, el hilo se tensa y el nudo llega lleno al otro extremo.
 *
 * Es solo el dibujo: el toque, el papel y el estado para TalkBack son de la fila que lo lleva.
 */
@Composable
internal fun ThreadSwitch(on: Boolean, modifier: Modifier = Modifier) {
    val spec = if (LocalAnimationsOn.current) AlisioMotion.follow<Float>() else snap()
    val state by animateFloatAsState(if (on) 1f else 0f, spec, label = "switch")
    val rest = AlisioTokens.Line.color.copy(alpha = REST_ALPHA)
    val accent = AlisioTokens.Accent
    Canvas(modifier.size(SwitchWidth, SwitchHeight)) {
        val on01 = state.coerceIn(0f, 1f)
        val radius = KnotRadius.toPx()
        val stroke = SwitchStroke.toPx()
        val left = radius + stroke / 2
        val right = size.width - left
        val top = size.height / 2
        // Con el muelle el valor rebasa 0 y 1: el hilo vibra al tensarse, pero el nudo no se sale.
        val sag = Slack.toPx() * (1f - state)
        // El punto de una curva cuadrática de extremos fijos: por él corre el nudo.
        val knot = Offset(left + (right - left) * on01, top + 2 * on01 * (1 - on01) * sag)
        val color = lerpColor(rest, accent, on01)
        val thread =
            Path().apply {
                moveTo(left, top)
                quadraticTo(size.width / 2, top + sag, right, top)
            }
        val hole = Path().apply { addOval(Rect(knot, radius)) }
        clipPath(hole, ClipOp.Difference) {
            drawPath(thread, color, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        drawCircle(accent, radius, knot, alpha = on01)
        drawCircle(color, radius, knot, style = Stroke(stroke))
    }
}
