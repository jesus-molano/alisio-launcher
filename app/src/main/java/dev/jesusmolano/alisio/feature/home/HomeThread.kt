package dev.jesusmolano.alisio.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.jesusmolano.alisio.core.thread.ThreadRoute
import dev.jesusmolano.alisio.core.thread.UndoThreadDock
import dev.jesusmolano.alisio.core.thread.threadBend
import dev.jesusmolano.alisio.core.thread.threadSlack
import dev.jesusmolano.alisio.core.thread.trimThreadForUndo
import dev.jesusmolano.alisio.ui.components.ClockFigure
import dev.jesusmolano.alisio.ui.components.FooterBottom
import dev.jesusmolano.alisio.ui.components.TailSettle
import dev.jesusmolano.alisio.ui.components.TailStep
import dev.jesusmolano.alisio.ui.components.TailTaper
import dev.jesusmolano.alisio.ui.components.ThreadCorner
import dev.jesusmolano.alisio.ui.components.ThreadEdge
import dev.jesusmolano.alisio.ui.components.ThreadInk
import dev.jesusmolano.alisio.ui.components.drawThread
import dev.jesusmolano.alisio.ui.components.smooth
import dev.jesusmolano.alisio.ui.components.tapered
import dev.jesusmolano.alisio.ui.components.threadLines
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Lo que se aparta el hilo del borde bajo el dedo: más que un pulgar, para que se vea a su lado. */
internal val ThreadDepth = 62.dp

/** Lo que alarga la curva a cada lado del dedo. */
internal val ThreadReach = 42.dp

/** De la esquina de la línea a la primera letra del índice. */
internal val RailLineGap = 8.dp

/** Lo que el hilo baja de la pantalla cuando no hay píldora que subrayar. */
internal val ThreadBeyond = 40.dp

// Lo que el velo del pie sube por encima de él, para que no se vea dónde empieza.
private val FooterVeilRise = 104.dp

// Y lo que tarda en llegar a su tono ya dentro del pie: su primera placa cae sobre un velo casi entero.
private val FooterVeilSettle = 36.dp
private const val VEIL_STEPS = 10

// Cada cuánto se calcula un punto de la curva: a esta distancia el tramo recto entre dos no se nota.
private val ThreadStep = 5.dp

// Hasta dónde llega la curva, en veces su alcance: más allá no se aparta ni un píxel.
private const val BEND_SPAN = 4f

/**
 * Lo que Trazo le hace al hilo. Todo se lee al dibujar: seguir al dedo no recompone nada.
 *
 * [lock] pasa la curva del dedo a la letra elegida: al salir del índice hacia las apps el dedo sube y
 * baja, pero la letra ya no cambia.
 */
@Stable
internal class TraceThread(private val scope: CoroutineScope) {
    /** La altura del dedo sobre el índice. */
    val fingerY = mutableFloatStateOf(0f)

    /** Trazo abierto, de 0 a 1: el hilo deja la hora y la búsqueda y cruza la pantalla. */
    val open = Animatable(0f)

    /** La tensión de la curva: con el movimiento Expresivo rebota al soltar. */
    val pull = Animatable(0f)
    val lock = Animatable(0f)
    val lockedY = mutableFloatStateOf(0f)
    val lockedLetter = mutableFloatStateOf(0f)

    /** Dónde está la curva. */
    val at: Float get() = lerp(fingerY.floatValue, lockedY.floatValue, lock.value)

    /** Trazo se ha quitado, quizá a medio cerrar: la línea vuelve igual a su sitio. */
    fun forget() {
        if (open.value > 0f) scope.launch { open.animateTo(0f, AlisioMotion.standard()) }
        if (pull.value != 0f) scope.launch { pull.animateTo(0f, AlisioMotion.standard()) }
    }
}

/**
 * Lo que hace falta para pintar la línea del Inicio. Todo se lee al dibujar.
 *
 * @property clockOrigin dónde empieza la caja de la hora, con lo que la mueva un gesto.
 * @property searchY la altura de la línea de la búsqueda. Más abajo que la pantalla si no hay píldora.
 * @property footerTop donde empieza el pie: una línea oscura se aclara al entrar en su velo.
 * @property stage las otras pantallas a las que va la línea; `null` en la miniatura de los ajustes.
 */
internal class HomeThreadScene(
    val figure: ClockFigure,
    val ink: HomeInk,
    val clockOrigin: () -> Offset,
    val searchY: () -> Float,
    val footerTop: () -> Float,
    val stage: ThreadStage? = null
)

// Las cifras se recogen en la línea al principio del paso a otra pantalla, y solo entonces se va su cola.
private const val GATHER_SPAN = 0.42f
private const val REEL_FROM = 0.12f

// Lo que la línea se abre a cada lado del centro de un icono de Hoy.
private val StopGap = 17.dp

/**
 * La línea de Alisio: sale de la última cifra de la hora, dobla por la esquina, baja por el borde, donde
 * es Trazo, y subraya la búsqueda. Es un solo recorrido, así que ir a otra pantalla es moverlo:
 *
 * - **Búsqueda**: el subrayado sube hasta el campo y el resto se recoge en él.
 * - **Zonas**: el tramo que sale de la hora sube y pasa a subrayar la primera zona.
 * - **Hoy**: está a la izquierda; el subrayado sigue hacia allí, sube por su borde y dobla bajo su
 *   cabecera, abriéndose en el icono de cada sección. El dedo recorre la línea de una pantalla a la otra.
 * - **Trazo**: los dos extremos salen de la pantalla y queda el tramo del borde, que se dobla.
 */
internal fun DrawScope.drawHomeThread(scene: HomeThreadScene, shadow: GraphicsLayer) {
    val shape = scene.figure.shape ?: return
    val stage = scene.stage
    val search = stage?.search?.shown ?: 0f
    val zones = stage?.zones?.shown ?: 0f
    val today = stage?.today?.shown ?: 0f
    val open = stage?.trace?.open?.value ?: 0f
    val away = maxOf(search, zones, today)

    val width = scene.ink.width.toPx()
    val corner = ThreadCorner.toPx()
    val margin = AlisioTokens.Edge.toPx()
    val inset = ThreadEdge.toPx()
    val beyond = corner + width * 2
    // Hoy está a la izquierda: el Inicio entero se corre a la derecha con su línea.
    val pan = today * size.width
    val edge = pan + size.width - inset
    val origin = scene.clockOrigin() + Offset(pan, 0f)

    val (zoneY, zoneShown) = if (stage != null && zones > 0f) stage.firstZone() else (0f to 0f)
    val lineY = lerp(lerp(origin.y + shape.baseline, zoneY, zones), -beyond, open)
    var bottom = scene.searchY()
    if (stage != null) bottom = stage.resolvedBottom(bottom, size.height, beyond)
    bottom = bottom.coerceAtLeast(lineY + corner * 2)

    val route = ThreadRoute()
    val startX = lerp(origin.x + shape.exitX, lerp(edge - corner, pan + margin, zoneShown), zones)
    if (startX < edge - 1f) {
        val rise = (shape.exitY - shape.baseline) * (1f - zones)
        val turn = min(corner, edge - startX)
        val settle = min(TailSettle.toPx(), edge - turn - startX)
        val step = TailStep.toPx()
        route.lineTo(startX, lineY + rise)
        var run = step
        while (run < settle) {
            route.lineTo(startX + run, lineY + rise * (1f - smooth(run / settle)))
            run += step
        }
        route.lineTo(edge - turn, lineY)
        route.turnTo(edge, lineY, edge, lineY + corner)
    }
    bendEdge(route, edge, lineY + corner, bottom - corner, stage?.trace)
    val head = route.length
    route.turnTo(edge, bottom, edge - corner, bottom)
    route.lineTo(pan + margin, bottom)
    val home = route.length
    val stops = ArrayList<ClosedFloatingPointRange<Float>>()
    var climb = 0f
    if (stage != null && today > 0f) {
        val rail = pan - size.width + inset
        val header = stage.todayHeader
        route.lineTo(rail + corner, bottom)
        route.turnTo(rail, bottom, rail, bottom - corner)
        climb = route.length + bottom - corner
        stage.todayStops.forEach { stop ->
            val half = StopGap.toPx() * stage.shown(stop, this)
            if (half > 0f) stops += (climb - stop.y - half)..(climb - stop.y + half)
        }
        route.lineTo(rail, header + corner)
        route.turnTo(rail, header, rail + corner, header)
        route.lineTo(pan - margin, header)
    }

    val reeled = head * ((search - REEL_FROM) / (1f - REEL_FROM)).coerceIn(0f, 1f)
    var cutFrom = reeled
    var cutTo = home + (route.length - home) * today
    if (stage != null) {
        val undoProgress = stage.undo.progress()
        if (undoProgress > 0f) {
            val undoCtx = stage.undoContext(this)
            val railTop =
                if (undoCtx.dock == UndoThreadDock.LEFT_LINE || undoCtx.dock == UndoThreadDock.LEFT_RAIL) {
                    stage.todayHeader + corner
                } else {
                    lineY + corner
                }
            val cut =
                trimThreadForUndo(
                    dock = undoCtx.dock,
                    progress = undoProgress,
                    from = cutFrom,
                    to = cutTo,
                    head = head,
                    climb = climb,
                    railTop = railTop,
                    railBottom = bottom - corner,
                    viewportHeight = size.height,
                    undoTop = stage.undo.top,
                    undoBottom = stage.undo.bottom,
                    undoCorner = stage.undo.corner,
                    seamOverlap = 1f
                )
            cutFrom = cut.from
            cutTo = cut.to
        }
    }
    val pieces = route.cut(cutFrom, cutTo, stops)
    val gathered = (maxOf(search, zones, open) / GATHER_SPAN).coerceIn(0f, 1f)
    val taper = min(TailTaper.toPx(), head).coerceAtLeast(1f)
    val from = lerp(shape.exitWidth, width, zones)
    val lines =
        shape.threadLines(origin, gathered) +
            pieces.map { piece -> tapered(piece) { at -> lerp(from, width, smooth(at / taper)) } }
    // Sobre el velo de otra pantalla la línea ya contrasta: la sombra sobra y su desenfoque cuesta.
    drawThread(lines, footerInk(scene.ink, scene.footerTop(), maxOf(open, away)), shadow.takeIf { away < 1f })
}

/** El tramo del borde, con la curva de Trazo bajo el dedo o en la letra elegida. */
private fun DrawScope.bendEdge(route: ThreadRoute, edge: Float, top: Float, bottom: Float, trace: TraceThread?) {
    if (bottom <= top) return
    route.lineTo(edge, top)
    val pull = trace?.pull?.value ?: 0f
    if (trace != null && pull != 0f) {
        val reach = ThreadReach.toPx()
        val depth = ThreadDepth.toPx() * pull
        val at = trace.at
        val from = (at - reach * BEND_SPAN).coerceIn(top, bottom)
        val to = (at + reach * BEND_SPAN).coerceIn(top, bottom)
        val step = ThreadStep.toPx()
        var y = from
        while (y < to) {
            route.lineTo(edge - depth * threadBend(y - at, reach) * threadSlack(y, top, bottom, reach), y)
            y += step
        }
        route.lineTo(edge - depth * threadBend(to - at, reach) * threadSlack(to, top, bottom, reach), to)
    }
    route.lineTo(edge, bottom)
}

/** La línea del Inicio en su miniatura de los ajustes, que no va a ninguna otra pantalla. */
@Composable
internal fun BoxScope.HomeThread(scene: HomeThreadScene) {
    val shadow = rememberGraphicsLayer()
    Canvas(Modifier.matchParentSize()) { drawHomeThread(scene, shadow) }
}

private fun DrawScope.footerInk(ink: HomeInk, footerTop: Float, open: Float = 0f): ThreadInk {
    val turn = footerTurn(footerTop)
    return ink.brushes(turn.start, turn.endInclusive, open)
}

/**
 * Entre qué alturas se aclara lo que va oscuro, con el pie empezando en [footerTop]: donde su velo pasa
 * de no notarse a oscurecer más de lo que aguanta un texto oscuro.
 */
internal fun Density.footerTurn(footerTop: Float): ClosedFloatingPointRange<Float> {
    val veilTop = footerTop - FooterVeilRise.toPx()
    return (veilTop + InkTurnFrom.toPx())..(veilTop + InkTurnTo.toPx())
}

private val InkTurnFrom = 40.dp
private val InkTurnTo = 76.dp

/**
 * El velo del pie del Inicio: oscurece el fondo bajo Ahora, el reproductor, el dock y la búsqueda para
 * que se lean sin una placa detrás de cada uno. Entra con una curva suave: en línea recta se nota la raya
 * donde empieza.
 *
 * @param top dónde empieza el pie; se lee al dibujar.
 * @param color el tono de abajo del todo (`AlisioTokens.footerVeil`).
 */
@Composable
internal fun FooterVeil(top: () -> Float, color: Color, modifier: Modifier = Modifier) {
    val shown by animateColorAsState(color, AlisioMotion.standard(), label = "footer-veil")
    Box(
        modifier.fillMaxSize().drawBehind {
            val footer = top()
            val start = footer - FooterVeilRise.toPx()
            val stops =
                Array(VEIL_STEPS + 1) {
                    val t = it / VEIL_STEPS.toFloat()
                    t to shown.copy(alpha = shown.alpha * t * t * (3 - 2 * t))
                }
            val veil = Brush.verticalGradient(*stops, startY = start, endY = footer + FooterVeilSettle.toPx())
            drawRect(veil, topLeft = Offset(0f, start), size = Size(size.width, size.height - start))
        }
    )
}
