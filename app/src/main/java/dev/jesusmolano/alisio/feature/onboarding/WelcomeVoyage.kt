package dev.jesusmolano.alisio.feature.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import dev.jesusmolano.alisio.core.welcome.Voyage
import dev.jesusmolano.alisio.core.welcome.Voyage.Companion.ease
import dev.jesusmolano.alisio.core.welcome.VoyageFill
import dev.jesusmolano.alisio.core.welcome.VoyageStroke
import dev.jesusmolano.alisio.ui.components.ClockFigure
import dev.jesusmolano.alisio.ui.components.ThreadInk
import dev.jesusmolano.alisio.ui.components.ThreadLine
import dev.jesusmolano.alisio.ui.components.clockTail
import dev.jesusmolano.alisio.ui.components.drawThread
import dev.jesusmolano.alisio.ui.components.threadLines
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import kotlin.math.abs
import kotlin.math.floor

// A qué altura va el suelo mientras se escribe el nombre y en las escenas entre pasos.
private const val NAME_GROUND = 0.54f
private const val FILM_GROUND = 0.64f

// Parte del camino entre dos pasos en la que el contenido del que se deja ya no está, o el siguiente aún no.
internal const val WELCOME_CONTENT_SPAN = 0.08f
private const val GROUND_SPAN = 0.11f

// Lo que se sale de la pantalla y aún se dibuja, para que no se vea dónde se corta.
private const val MARGIN = 6f

// Lo que anda la línea mientras una mancha acaba de salir.
private const val FILL_SPAN = 34f

/** Cuánto se ve el contenido de la bienvenida en [place]: entero en cada paso, nada entre dos. */
internal fun welcomeContentAt(place: Float): Float =
    if (place < -0.5f) 0f else 1f - ease(abs(place - floor(place + 0.5f)) / WELCOME_CONTENT_SPAN)

/**
 * El viaje de la bienvenida ([Voyage]), de fondo a pantalla completa. No recompone: todo se lee al dibujar.
 *
 * @param place dónde está la bienvenida: 0, 1, 2… en cada paso y entre medias al pasar de uno a otro; de
 *   -1 a 0, la entrada.
 * @param named cuánto se ha escrito del nombre, de 0 a 1.
 * @param figure la hora, que la pinta este dibujo.
 * @param clockLeft dónde empieza la hora en el primer paso.
 * @param ground la altura del suelo en los pasos, en píxeles.
 */
@Composable
internal fun WelcomeVoyage(
    place: () -> Float,
    named: () -> Float,
    figure: ClockFigure,
    clockLeft: Dp,
    ground: () -> Float,
    lineWidth: Dp,
    ink: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val voyage = remember { Voyage() }
    val line = remember(ink) { ThreadInk(SolidColor(ink)) }
    val time = windTime()
    Canvas(modifier.fillMaxSize()) {
        val now = place()
        val world = VoyageView(voyage.camera(now), size.width / 100f, groundAt(now, ground()), time())
        val width = lineWidth.toPx()
        val lines = ArrayList<ThreadLine>()
        var tip = Voyage.JOIN
        val pageX = (voyage.start - world.camera) * world.unit
        val shape = figure.shape
        // Dónde sale la línea de la hora, desde el borde del primer paso.
        val exit = if (shape == null) Voyage.JOIN * world.unit else clockLeft.toPx() + shape.exitX
        if (now < 0f) {
            val seen = voyage.prologueAt(now, exit / world.unit)
            val reached = if (now <= -1f) voyage.named * named() else seen.endInclusive
            tip -= voyage.prologue.length - reached
            // El nombre se va por donde vino la línea, detrás de su punta.
            val left = seen.start
            voyage.prologueFills.forEach { drawFill(it, reached, left, world, accent) }
            world.path(voyage.prologue, left, reached)?.let { lines += ThreadLine.Even(it, width) }
        }
        if (shape != null && now > CLOCK_FROM - 1f && pageX > -size.width) {
            val origin = Offset(pageX + clockLeft.toPx(), world.ground - shape.baseline)
            val written = (now + 1f - CLOCK_FROM) / (1f - CLOCK_FROM)
            val last = shape.strokes.lastIndex

            // Se escribe de la última cifra a la primera: la que toca la línea sale de ella.
            fun writtenAt(index: Int): Float {
                val late = CLOCK_STAGGER * (last - index) / last.coerceAtLeast(1)
                return ease((written - late) / (1f - CLOCK_STAGGER))
            }
            lines += shape.threadLines(origin) { 1f - writtenAt(it) }
            clockTail(
                shape,
                origin,
                endX = pageX + tip * world.unit,
                width = width,
                written = writtenAt(last)
            )?.let(lines::add)
        }
        val pen = voyage.pen(now)
        voyage.journeyFills.forEach { drawFill(it, pen, 0f, world, accent) }
        world.path(voyage.journey, 0f, pen)?.let { lines += ThreadLine.Even(it, width) }
        drawThread(lines, line)
    }
}

// En la entrada, cuándo empieza a escribirse la hora (la línea ya ha pasado por debajo) y cuánto espera la
// primera cifra a la última.
private const val CLOCK_FROM = 0.68f
private const val CLOCK_STAGGER = 0.35f

private fun DrawScope.groundAt(place: Float, step: Float): Float {
    if (place < 0f) return lerp(size.height * NAME_GROUND, step, ease(place + 1f))
    // Solo cambia de altura sin contenido delante: si no, cruzaría el título.
    val t = (place - floor(place)).let { minOf(it, 1f - it) } - WELCOME_CONTENT_SPAN
    return lerp(step, size.height * FILM_GROUND, ease(t / GROUND_SPAN))
}

/** Segundos de viento. Con las animaciones del sistema quitadas no sopla. */
@Composable
private fun windTime(): () -> Float {
    val on = LocalAnimationsOn.current
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on) {
        if (!on) return@LaunchedEffect
        val from = seconds
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds = from + (it - start) / 1e9f * WIND }
    }
    return { seconds }
}

private const val WIND = 1.5f

/** La parte del mundo que se ve: pasa sus medidas a píxeles. */
private class VoyageView(val camera: Float, val unit: Float, val ground: Float, val time: Float) {
    fun x(stroke: VoyageStroke, index: Int) = (stroke.xAt(index, time) - camera) * unit

    fun y(stroke: VoyageStroke, index: Int) = ground + stroke.yAt(index, time) * unit

    /** El tramo de [stroke] entre lo andado [from] y [to], solo lo que cae en la pantalla. */
    fun path(stroke: VoyageStroke, from: Float, to: Float): Path? {
        if (to - from < 0.01f) return null
        val path = Path()
        var drawing = false
        val first = (stroke.indexAt(from) - 1).coerceAtLeast(0)
        val last = stroke.indexAt(to)
        for (i in first..last) {
            if (stroke.x[i] < camera - MARGIN || stroke.x[i] > camera + 100f + MARGIN) {
                drawing = false
                continue
            }
            var px = x(stroke, i)
            var py = y(stroke, i)
            // Los extremos caen entre dos puntos: a saltos se vería avanzar la punta a tirones.
            if (i == first && first < last) {
                val t = part(stroke, i, from)
                px = lerp(px, x(stroke, i + 1), t)
                py = lerp(py, y(stroke, i + 1), t)
            } else if (i == last && i > 0) {
                val t = part(stroke, i - 1, to)
                px = lerp(x(stroke, i - 1), px, t)
                py = lerp(y(stroke, i - 1), py, t)
            }
            if (drawing) path.lineTo(px, py) else path.moveTo(px, py)
            drawing = true
        }
        return path.takeUnless { it.isEmpty }
    }

    private fun part(stroke: VoyageStroke, index: Int, at: Float): Float {
        val span = stroke.travelled[index + 1] - stroke.travelled[index]
        return if (span <= 0f) 0f else ((at - stroke.travelled[index]) / span).coerceIn(0f, 1f)
    }
}

/** Una mancha de color: crece desde su centro al pasar la línea y mengua si la línea se recoge ([left]). */
private fun DrawScope.drawFill(fill: VoyageFill, pen: Float, left: Float, world: VoyageView, color: Color) {
    val grown = ease((pen - fill.from) / FILL_SPAN) * (1f - ease((left - fill.from) / FILL_SPAN))
    val shape = fill.shape
    if (grown <= 0f || shape.x.none { it in world.camera - MARGIN..world.camera + 100f + MARGIN }) return
    var cx = 0f
    var cy = 0f
    for (i in 0 until shape.size) {
        cx += world.x(shape, i) / shape.size
        cy += world.y(shape, i) / shape.size
    }
    val path = Path()
    for (i in 0 until shape.size) {
        val x = lerp(cx, world.x(shape, i), grown)
        val y = lerp(cy, world.y(shape, i), grown)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}
