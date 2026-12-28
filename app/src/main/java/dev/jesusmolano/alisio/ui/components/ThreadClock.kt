package dev.jesusmolano.alisio.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import dev.jesusmolano.alisio.core.theme.LineWidth
import dev.jesusmolano.alisio.core.time.ClockLayout
import dev.jesusmolano.alisio.core.time.ClockShape
import dev.jesusmolano.alisio.core.time.ClockSize
import dev.jesusmolano.alisio.core.time.ClockWeight
import dev.jesusmolano.alisio.core.time.blendClock
import dev.jesusmolano.alisio.core.time.clockShape
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import kotlin.math.roundToInt

/** Cómo se dibuja la hora: lo que se elige en Ajustes › Inicio y el grosor de la línea que sale de ella. */
data class ClockLook(val weight: ClockWeight, val size: ClockSize, val layout: ClockLayout, val line: LineWidth) {
    val stacked: Boolean get() = layout == ClockLayout.STACKED
}

fun Prefs.clockLook() = ClockLook(clockWeight, clockSize, clockLayout, lineWidth)

/** El alto de las cifras en píxeles, y el grosor de las horas y de los minutos. */
internal fun Density.clockMeasures(look: ClockLook, scale: Float = 1f): Triple<Float, Float, Float> {
    val (hour, minute) = AlisioTokens.clockStrokes(look.weight, look.stacked, look.line)
    val height = AlisioTokens.ClockHeight.toPx() * AlisioTokens.clockScale(look.size)
    return Triple(height * scale, hour.toPx() * scale, minute.toPx() * scale)
}

/**
 * La hora que se está viendo, a medio cambio o quieta. Vive fuera de [ThreadClock] cuando la pinta otra
 * pieza: en el Inicio la hora y el hilo son un mismo dibujo.
 */
@Stable
class ClockFigure {
    private var from by mutableStateOf<ClockShape?>(null)
    private var to by mutableStateOf<ClockShape?>(null)
    private var progress by mutableFloatStateOf(1f)
    private var shownText = ""

    /** Aún no se ha medido nunca. No es estado: se consulta y se cambia al componer. */
    internal var empty = true
        private set

    /** La hora tal como se ve ahora; `null` antes de medirse. */
    val shape: ClockShape?
        get() {
            val target = to ?: return null
            return blendClock(from ?: target, target, progress)
        }

    /** La altura de la línea en la que se apoya, animada. Sin rehacer los trazos: la lee la colocación. */
    val baseline: Float
        get() {
            val target = to ?: return 0f
            val start = from ?: target
            return start.baseline + (target.baseline - start.baseline) * progress
        }

    internal fun snapTo(target: ClockShape, text: String) {
        from = target
        to = target
        progress = 1f
        shownText = text
        empty = false
    }

    /**
     * Pasa a [target] transformando los trazos desde donde estén, también a medio cambio anterior.
     *
     * @param rewrite si un cambio de hora se anima (`Prefs.clockAnimate`). Los de aspecto, siempre.
     */
    internal suspend fun moveTo(target: ClockShape, text: String, rewrite: Boolean) {
        if (to === target) return
        val now = shape
        if (now == null || (text != shownText && !rewrite)) {
            snapTo(target, text)
            return
        }
        from = now
        to = target
        progress = 0f
        shownText = text
        animate(0f, 1f, animationSpec = AlisioMotion.line()) { value, _ -> progress = value }
    }
}

// En una muestra pequeña la línea no se encoge tanto como la hora: por debajo de esto no se vería.
private const val MIN_LINE_SCALE = 0.6f

/**
 * La hora escrita con el hilo: cada cifra es un trazo sin levantar el lápiz, apoyado en la línea que
 * sigue por el borde (docs/DISENO.md). Al cambiar, el trazo de una cifra se transforma en el de la
 * siguiente; lo mismo al elegir otro grosor, tamaño, sitio o disposición.
 *
 * Ocupa todo el ancho, pero solo responde al toque donde hay tinta: el resto del renglón es del Inicio.
 *
 * @param spoken la hora para TalkBack.
 * @param scale el tamaño frente al del Inicio (la bienvenida la lleva más pequeña).
 * @param center `null` con la hora a la izquierda; si no, la x del centro en píxeles según el ancho que
 *   le toca a esta pieza.
 * @param figure con valor propio, quien llama la pinta con el hilo; sin él se pinta aquí, con la línea
 *   que sale de la última cifra hasta el final de la pieza.
 * @param animate si las cifras se transforman al cambiar el minuto.
 */
@Composable
fun ThreadClock(
    hour: String,
    minute: String,
    spoken: String,
    look: ClockLook,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    center: ((width: Float) -> Float)? = null,
    animate: Boolean = true,
    figure: ClockFigure? = null,
    color: Color = AlisioTokens.Text
) {
    val density = LocalDensity.current
    val own = remember { ClockFigure() }
    val shown = figure ?: own
    val ink = remember(color) { ThreadInk(SolidColor(color)) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxWidth = constraints.maxWidth.toFloat()
        val target =
            remember(hour, minute, look, scale, center != null, maxWidth, density) {
                val (height, hourWidth, minuteWidth) = density.clockMeasures(look, scale)
                clockShape(
                    hour = hour,
                    minute = minute,
                    stacked = look.stacked,
                    height = height,
                    maxWidth = maxWidth,
                    hourWidth = hourWidth,
                    minuteWidth = minuteWidth,
                    center = center?.invoke(maxWidth)
                )
            }
        // Ya colocada en el primer fotograma: si esperase al efecto, la hora aparecería tarde y de golpe.
        if (shown.empty) shown.snapTo(target, spoken)
        val rewrite = animate && LocalAnimationsOn.current
        LaunchedEffect(shown, target) { shown.moveTo(target, spoken, rewrite) }
        Box(
            Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val height = shown.baseline.roundToInt()
                    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(placeable.width, height) { placeable.place(0, 0) }
                }
                .then(
                    if (figure == null) {
                        Modifier.drawBehind {
                            shown.shape?.let { shape ->
                                val line =
                                    AlisioTokens.lineWidth(look.line).toPx() * scale.coerceAtLeast(MIN_LINE_SCALE)
                                val tail = clockTail(shape, Offset.Zero, endX = size.width, width = line)
                                drawThread(shape.threadLines(Offset.Zero) + listOfNotNull(tail), ink)
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(
                Modifier
                    .layout { measurable, _ ->
                        val width = target.width.roundToInt().coerceAtLeast(0)
                        val placeable =
                            measurable.measure(Constraints.fixed(width, target.baseline.roundToInt().coerceAtLeast(0)))
                        layout(placeable.width, placeable.height) { placeable.place(target.left.roundToInt(), 0) }
                    }
                    .then(modifier)
                    .semantics { contentDescription = spoken }
            )
        }
    }
}
