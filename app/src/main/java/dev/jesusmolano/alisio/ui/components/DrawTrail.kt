package dev.jesusmolano.alisio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// El rastro es fino, como un trazo de lápiz; la sombra, el doble, para que se vea sobre un fondo claro.
private val TrailWidth = 3.dp
private val TrailShadowWidth = 7.dp
private val TrailColor = AlisioTokens.Text.copy(alpha = 0.85f)
private val TrailShadow = Color.Black.copy(alpha = 0.22f)

// La cola: el primer punto lleva esta parte del grosor y de la alfa de la punta.
private const val TAIL_WIDTH = 0.35f
private const val TAIL_ALPHA = 0.25f

// Tramos de grosor y alfa distintos: bastan para que el afinado se vea continuo y acotan el trabajo
// de cada fotograma aunque la letra lleve cientos de puntos.
private const val MAX_BANDS = 24

/**
 * El rastro del dedo mientras se dibuja una letra en el Inicio (o una muestra en los ajustes). No
 * recibe toques: solo dibuja [points], en coordenadas de quien lo pinta.
 *
 * La línea pasa por los puntos medios entre muestras con curvas cuadráticas, así que no hace esquinas,
 * y se afina y se apaga hacia el principio: la punta, bajo el dedo, es la parte más marcada.
 */
@Composable
fun DrawTrail(points: List<Offset>, modifier: Modifier = Modifier) {
    if (points.size < 2) return
    val path = remember { Path() }
    // Capa propia: cada tramo se pinta con Src, así que donde se solapan los extremos redondos de dos
    // tramos no se suman las alfas (saldrían cuentas más oscuras o más claras en cada unión).
    Canvas(modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        // Toda la sombra antes que todo el trazo: un tramo de sombra no tapa el trazo del anterior.
        drawBands(points, path, TrailShadowWidth.toPx(), TrailShadow)
        drawBands(points, path, TrailWidth.toPx(), TrailColor)
    }
}

/**
 * Pinta la curva de [points] en tramos que crecen en grosor y alfa del primero al último. El tramo
 * `i` (1..último) va del punto medio entre `i-1` e `i` al punto medio entre `i` e `i+1`, con el punto
 * `i` de control; el primero sale del primer punto y el último acaba en el último.
 */
private fun DrawScope.drawBands(points: List<Offset>, path: Path, width: Float, color: Color) {
    val last = points.lastIndex
    val bands = minOf(last, MAX_BANDS)
    var segment = 1
    for (band in 0 until bands) {
        // Reparto entero de los tramos entre las bandas: ninguna queda vacía y no se crean listas.
        val end = (band + 1) * last / bands
        path.reset()
        val start = if (segment == 1) points[0] else midpoint(points[segment - 1], points[segment])
        path.moveTo(start.x, start.y)
        while (segment <= end) {
            if (segment == last) {
                path.lineTo(points[last].x, points[last].y)
            } else {
                val control = points[segment]
                val to = midpoint(control, points[segment + 1])
                path.quadraticTo(control.x, control.y, to.x, to.y)
            }
            segment++
        }
        val fraction = (band + 1).toFloat() / bands
        drawPath(
            path,
            color,
            alpha = TAIL_ALPHA + (1f - TAIL_ALPHA) * fraction,
            style =
                Stroke(
                    width * (TAIL_WIDTH + (1f - TAIL_WIDTH) * fraction),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                ),
            blendMode = BlendMode.Src
        )
    }
}

private fun midpoint(a: Offset, b: Offset) = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
