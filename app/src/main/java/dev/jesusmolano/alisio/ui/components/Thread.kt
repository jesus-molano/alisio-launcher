package dev.jesusmolano.alisio.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.util.lerp
import dev.jesusmolano.alisio.core.thread.ThreadRoute
import dev.jesusmolano.alisio.core.thread.UndoThreadDock
import dev.jesusmolano.alisio.core.time.ClockShape
import dev.jesusmolano.alisio.core.time.ClockStroke
import kotlin.math.hypot
import kotlin.math.min

/** Grosor del hilo en los controles. El de la línea del Inicio lo elige el dueño (`AlisioTokens.lineWidth`). */
val ThreadWidth = 2.dp

/** Del borde de la pantalla al hilo. El índice de Trazo va justo por dentro. */
val ThreadEdge = 14.dp

/** Brazo de la curva cuadrática del hilo en cada esquina. */
val ThreadCorner = 26.dp

/** De la línea de la búsqueda (y del lazo de deshacer) a la barra de navegación del sistema. */
val FooterBottom = 16.dp

/** Estado instantáneo de cómo se acopla la barra de deshacer al hilo compartido en este fotograma. */
data class UndoThreadContext(
    val dock: UndoThreadDock,
    val hasRail: Boolean = false,
    val lineColor: Color? = null,
    val lineWidth: Dp? = null
) {
    companion object {
        val Standalone = UndoThreadContext(UndoThreadDock.STANDALONE)
    }
}

/** Puente sin recomposición entre `UndoBar` y `ThreadStage` para coordinar posición, apertura y recorte del hilo. */
@Stable
class UndoThreadBridge {
    var progress: () -> Float = { 0f }
    var placed by mutableStateOf(false)
    var top by mutableFloatStateOf(0f)
    var bottom by mutableFloatStateOf(0f)
    var corner by mutableFloatStateOf(0f)
    var query: () -> UndoThreadContext = { UndoThreadContext.Standalone }
}

// La sombra del hilo sobre el fondo de pantalla: un poco más ancha que él y muy difuminada, para que se
// note en el contraste y no se vea como un contorno.
private val ShadeSpread = 4.dp
private val ShadeBlur = 7.dp
private const val SHADE_ALPHA = 0.5f

// Por debajo de esto un trazo que se escribe aún no enseña ni la punta redonda.
private const val MIN_DRAWN = 0.004f

// Lo que tarda la línea en pasar del grosor de la última cifra al suyo, y en asentarse en su altura.
internal val TailTaper = 84.dp
internal val TailSettle = 28.dp
internal val TailStep = 3.dp

/** El color del hilo y el de su sombra; `null` en [shade] si va sobre un fondo liso y no la necesita. */
class ThreadInk(val line: Brush, val shade: Brush? = null)

/** Una línea del hilo, lista para pintarse. */
internal sealed interface ThreadLine {
    /** Un trazo de grosor fijo, en píxeles. */
    class Even(val path: Path, val width: Float, val cap: StrokeCap = StrokeCap.Round) : ThreadLine

    /** Una línea que cambia de grosor: pares x, y en [points] y el de cada uno en [widths]. */
    class Tapered(val points: FloatArray, val widths: FloatArray) : ThreadLine {
        /** Su contorno, [extra] píxeles más ancho en total. */
        fun outline(extra: Float): Path {
            val path = Path()
            val last = widths.lastIndex
            for (step in 0..2 * last + 1) {
                val i = if (step <= last) step else 2 * last + 1 - step
                val before = (i - 1).coerceAtLeast(0)
                val after = (i + 1).coerceAtMost(last)
                val dx = points[after * 2] - points[before * 2]
                val dy = points[after * 2 + 1] - points[before * 2 + 1]
                val length = hypot(dx, dy)
                val side = (widths[i] + extra) / 2 * if (step <= last) 1 else -1
                val x = points[i * 2] + if (length == 0f) 0f else dy / length * side
                val y = points[i * 2 + 1] - if (length == 0f) side else dx / length * side
                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            return path
        }
    }
}

/**
 * Pinta varias líneas como si fueran una sola: debajo, la sombra de todas a la vez, y encima los trazos.
 * La sombra se junta opaca en [shadow] y se difumina de una pasada; una por línea se sumarían donde la
 * línea pisa la cifra de la que sale, y se vería el corte.
 *
 * @param shadow una capa propia de quien llama (`rememberGraphicsLayer`); sin ella no hay sombra.
 */
internal fun DrawScope.drawThread(lines: List<ThreadLine>, ink: ThreadInk, shadow: GraphicsLayer? = null) {
    if (shadow != null && ink.shade != null) {
        val blur = ShadeBlur.toPx()
        shadow.renderEffect = BlurEffect(blur, blur, TileMode.Decal)
        shadow.alpha = SHADE_ALPHA
        // Con una densidad suelta: la de este mismo ámbito, leída dentro de la capa, se llama a sí misma.
        shadow.record(Density(density, fontScale), layoutDirection, size.toIntSize()) {
            lines.forEach { drawLine(it, ink.shade, extra = ShadeSpread.toPx()) }
        }
        drawLayer(shadow)
    }
    lines.forEach { drawLine(it, ink.line, extra = 0f) }
}

private fun DrawScope.drawLine(line: ThreadLine, brush: Brush, extra: Float) = when (line) {
    is ThreadLine.Even ->
        drawPath(line.path, brush, style = Stroke(line.width + extra, cap = line.cap, join = StrokeJoin.Round))

    is ThreadLine.Tapered -> drawPath(line.outline(extra), brush, style = Fill)
}

/**
 * Los trazos de la hora como líneas del hilo, con su origen en [origin].
 *
 * @param gathered cuánto se han recogido ya, de 0 a 1: cada cifra se deshace desde donde empieza a
 *   escribirse y la última, hacia el punto del que sale la línea.
 */
internal fun ClockShape.threadLines(origin: Offset, gathered: Float = 0f): List<ThreadLine> =
    threadLines(origin) { gathered }

/** Como la otra, con cada trazo a su paso: [gathered] recibe su puesto en [ClockShape.strokes]. */
internal inline fun ClockShape.threadLines(origin: Offset, gathered: (Int) -> Float): List<ThreadLine> =
    strokes.mapIndexedNotNull { index, stroke ->
        gathered(index).let { if (it >= 1f) null else stroke.threadLine(origin, it, exitOf(stroke)) }
    }

internal fun ClockStroke.threadLine(origin: Offset, gathered: Float, exit: Float?): ThreadLine? {
    if (drawn <= MIN_DRAWN || width <= 0f) return null
    val path = Path()
    path.moveTo(origin.x + points[0], origin.y + points[1])
    for (i in 2 until points.size step 2) path.lineTo(origin.x + points[i], origin.y + points[i + 1])
    if (drawn >= 1f && gathered <= 0f) return ThreadLine.Even(path, width)
    val measure = PathMeasure().apply { setPath(path, forceClosed = false) }
    // Un punto de la hora no tiene recorrido que deshacer: mengua.
    if (measure.length < 1f) return ThreadLine.Even(path, width * (1f - gathered))
    val end = exit ?: 1f
    val from = measure.length * end * gathered
    val to = measure.length * drawn * (1f - (1f - end) * gathered)
    val written = Path()
    if (!measure.getSegment(from, to, written, startWithMoveTo = true)) return null
    return ThreadLine.Even(written, width)
}

/** Una línea de grosor variable con lo que da `ThreadRoute.cut`: [width] recibe lo andado en cada punto. */
internal fun tapered(cut: FloatArray, width: (Float) -> Float): ThreadLine.Tapered {
    val count = cut.size / 3
    return ThreadLine.Tapered(
        points = FloatArray(count * 2) { cut[it / 2 * 3 + it % 2] },
        widths = FloatArray(count) { width(cut[it * 3 + 2]) }
    )
}

/**
 * La línea que sale de la última cifra donde no hay un Inicio que la lleve más allá (la bienvenida, una
 * miniatura): nace con el grosor de la cifra, se afina hasta [width] y llega a [endX].
 *
 * `null` si la cifra llega ya hasta [endX].
 *
 * @param written cuánto se ha escrito la cifra: sin escribir, la línea es toda igual.
 */
internal fun DrawScope.clockTail(
    shape: ClockShape,
    origin: Offset,
    endX: Float,
    width: Float,
    written: Float = 1f
): ThreadLine? {
    val startX = origin.x + shape.exitX
    val lineY = origin.y + shape.baseline
    val rise = (shape.exitY - shape.baseline) * written
    val exitWidth = lerp(width, shape.exitWidth, written)
    if (endX - startX < 1f) return null
    val route = ThreadRoute()
    route.lineTo(startX, lineY + rise)
    val settle = min(TailSettle.toPx(), endX - startX)
    val taper = min(TailTaper.toPx(), endX - startX)
    var run = TailStep.toPx()
    while (run < taper) {
        route.lineTo(startX + run, lineY + rise * (1f - smooth(run / settle)))
        run += TailStep.toPx()
    }
    route.lineTo(endX, lineY)
    return route.cut(0f, route.length)?.let { tapered(it) { at -> lerp(exitWidth, width, smooth(at / taper)) } }
}

internal fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
