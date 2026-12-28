package dev.jesusmolano.alisio.feature.home

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.jesusmolano.alisio.core.thread.UndoThreadDock
import dev.jesusmolano.alisio.core.thread.undoThreadDock
import dev.jesusmolano.alisio.ui.components.ThreadCorner
import dev.jesusmolano.alisio.ui.components.UndoThreadBridge
import dev.jesusmolano.alisio.ui.components.UndoThreadContext
import dev.jesusmolano.alisio.ui.components.blockInputWhile
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// En cuánto se cierra una parada de Hoy al llegar a un borde.
private val StopFade = 16.dp

// Cuánto se deshace una pantalla con el gesto que la va a cerrar, antes de soltarlo.
private const val HELD_BACK = 0.16f

// El peso de la última muestra al medir la velocidad del dedo: suaviza un fotograma raro sin retrasarla.
private const val VELOCITY_BLEND = 0.6f

/**
 * Lo que ha avanzado el paso del Inicio a otra pantalla, de 0 a 1. Lo mueve el dedo ([follow]) o una
 * animación ([settle]), que sigue desde donde esté y con la velocidad que lleve.
 */
@Stable
internal class StageTrack(private val scope: CoroutineScope) {
    private val progress = mutableFloatStateOf(0f)
    private var job: Job? = null
    private var velocity = 0f
    private var followedAt = 0L

    /** Lo que lleva el gesto que cierra la pantalla (atrás, tirar de la búsqueda), de 0 a 1. */
    var held: () -> Float = { 0f }

    /** Sin contar [held]: para saber si ha empezado o acabado. */
    val value: Float get() = progress.floatValue

    /** Lo que se dibuja. */
    val shown: Float get() = value * (1f - HELD_BACK * held().coerceIn(0f, 1f))

    fun follow(to: Float, uptimeMillis: Long) {
        job?.cancel()
        val target = to.coerceIn(0f, 1f)
        val elapsed = uptimeMillis - followedAt
        if (elapsed in 1..MAX_SAMPLE_MILLIS) {
            val now = (target - value) / elapsed * 1_000f
            velocity += (now - velocity) * VELOCITY_BLEND
        } else if (elapsed != 0L) {
            velocity = 0f
        }
        followedAt = uptimeMillis
        progress.floatValue = target
    }

    fun settle(to: Float, spec: AnimationSpec<Float>) {
        if (value == to && velocity == 0f) return
        job?.cancel()
        job =
            scope.launch {
                animate(value, to, initialVelocity = velocity, animationSpec = spec) { now, speed ->
                    progress.floatValue = now.coerceIn(0f, 1f)
                    velocity = speed
                }
                velocity = 0f
            }
    }

    private companion object {
        // Una pausa más larga que esto es que el dedo se paró: lo de antes ya no dice a qué velocidad va.
        const val MAX_SAMPLE_MILLIS = 64L
    }
}

/**
 * Una parada en la línea del tiempo de Hoy.
 *
 * @param grown cuánto se ha abierto la línea al salir, de 0 a 1.
 */
@Stable
internal class ThreadStop(private val grown: () -> Float) {
    /** El centro del icono, desde arriba de la pantalla. */
    var y by mutableFloatStateOf(0f)

    /** Hasta que se coloca no se abre. */
    var placed by mutableStateOf(false)

    /**
     * Lo que se abre: se cierra al llegar a los bordes de lo que se desplaza, [top] y [foot]. Se mira al
     * dibujar, porque el teclado mueve los bordes sin mover la parada.
     */
    fun shown(top: Float, foot: Float, fade: Float): Float =
        if (placed) grown() * (minOf(y - top, foot - y) / fade).coerceIn(0f, 1f) else 0f
}

/**
 * El Inicio, Hoy, Zonas y la búsqueda comparten una sola línea: al pasar de uno a otro no se cambia de
 * dibujo, se alarga, se recoge o se dobla la misma. Cada pantalla dice aquí dónde la quiere y el Inicio
 * ([HomeScreen]) sabe pintarla ([painter]); [StageThread] la pinta por encima de todas.
 *
 * Las alturas van en píxeles desde arriba de la pantalla y se leen al dibujar: nada de esto recompone.
 */
@Stable
internal class ThreadStage(scope: CoroutineScope) {
    val search = StageTrack(scope)
    val zones = StageTrack(scope)

    /** Hoy está a la izquierda del Inicio: 1 es haber andado una pantalla entera hacia él. */
    val today = StageTrack(scope)

    /** Trazo es de una pantalla u otra, nunca de dos a la vez: la curva que hace también es la misma. */
    val trace = TraceThread(scope)

    /** La barra de deshacer cuando se acopla al hilo compartido. */
    val undo = UndoThreadBridge()

    /** Alto del área visible del Inicio, usado para saber si la línea sigue fuera de pantalla. */
    var viewportHeight by mutableFloatStateOf(0f)

    /** La línea de la búsqueda en reposo, con lo que la suba el dedo antes de abrirla. */
    var homeLine: () -> Float = { 0f }

    /** Donde va el pie de una pantalla sin teclado, haya o no búsqueda en el Inicio. */
    var footLine by mutableFloatStateOf(0f)

    /** La línea del campo de la búsqueda, encima del teclado. 0 mientras no se ha colocado. */
    var fieldLine by mutableFloatStateOf(0f)

    /** La del campo de notas de Hoy; `null` sin él: la línea sigue por debajo de la pantalla. */
    var noteLine by mutableStateOf<Float?>(null)

    /** La que subraya la cabecera de Hoy. */
    var todayHeader by mutableFloatStateOf(0f)

    /** Donde acaba lo que se desplaza en Hoy. */
    var todayFoot by mutableFloatStateOf(0f)

    /** Lo abierta que está [stop] entre la cabecera y el pie de Hoy. */
    fun shown(stop: ThreadStop, density: Density): Float = with(density) {
        stop.shown(todayHeader + ThreadCorner.toPx(), todayFoot, StopFade.toPx())
    }

    /** Los iconos de las secciones de Hoy: van sobre la línea, que se abre para dejarles sitio. */
    val todayStops = mutableStateListOf<ThreadStop>()

    /** La que subraya la primera zona, y cuánto se ve de 0 a 1: se recoge al salir por arriba. */
    var firstZone: () -> Pair<Float, Float> = { 0f to 1f }

    /** Altura de la línea horizontal inferior (o más allá de la pantalla) según la capa activa y sus transiciones. */
    internal fun resolvedBottom(homeBottom: Float, viewportHeight: Float, beyond: Float): Float {
        var bottom = lerp(homeBottom, noteLine ?: (viewportHeight + beyond), today.shown)
        bottom = lerp(bottom, footLine, zones.shown)
        if (fieldLine > 0f) bottom = lerp(bottom, fieldLine, search.shown)
        return lerp(bottom, viewportHeight + beyond, trace.open.value)
    }

    /** Contexto de acople de la barra de deshacer calculado en vivo sin depender de que `HomeThread` haya pintado. */
    internal fun undoContext(density: Density): UndoThreadContext {
        if (!undo.placed || viewportHeight <= 0f || alpha() < 0.99f) return UndoThreadContext.Standalone
        val lineInk = ink ?: return UndoThreadContext.Standalone
        val dock =
            with(density) {
                val beyond = ThreadCorner.toPx() + lineInk.width.toPx() * 2f
                val threadBottom = resolvedBottom(homeLine(), viewportHeight, beyond)
                undoThreadDock(
                    threadVisible = true,
                    today = today.shown,
                    zones = zones.shown,
                    search = search.shown,
                    traceOpen = trace.open.value,
                    tracePull = trace.pull.value,
                    threadBottom = threadBottom,
                    undoBottom = undo.bottom,
                    viewportHeight = viewportHeight,
                    tolerance = 2.dp.toPx()
                )
            }
        return if (dock == UndoThreadDock.STANDALONE) {
            UndoThreadContext.Standalone
        } else {
            UndoThreadContext(
                dock = dock,
                hasRail = search.shown < 0.999f,
                lineColor = lineInk.lineOverVeil,
                lineWidth = lineInk.width
            )
        }
    }

    /**
     * Cuánto queda del contenido del Inicio al ir a Zonas o a la búsqueda: nada cuando empieza a verse lo
     * suyo, que ocupa el mismo sitio. Al ir a Hoy no se quita, se corre a un lado.
     */
    fun homeLeft(): Float =
        (1f - zones.shown / ZONES_FROM).coerceIn(0f, 1f) * (1f - search.shown / SEARCH_LIST_FROM).coerceIn(0f, 1f)

    /** El color y el grosor de la línea, para lo que cada pantalla dibuje a juego. */
    var ink by mutableStateOf<HomeInk?>(null)

    /** Con los ajustes u otra cosa que no usa la línea encima, se desvanece con el Inicio. */
    var alpha: () -> Float = { 1f }

    /** Cómo se pinta la línea, con su sombra en la capa que se le da. */
    var painter by mutableStateOf<(DrawScope.(GraphicsLayer) -> Unit)?>(null)
}

@Composable
internal fun rememberThreadStage(): ThreadStage {
    val scope = rememberCoroutineScope()
    return remember { ThreadStage(scope) }
}

/**
 * Una de las pantallas de la línea. Está montada mientras quede algo de ella por ver, también al
 * traerla con el dedo antes de soltar; lo que se mueve o se funde lo decide su contenido con [track].
 *
 * @param open si es la que se quiere ver; al cambiar, [track] va hacia allí con [spec].
 * @param covered si tiene encima algo que no usa la línea (los ajustes): se desmonta tras fundirse.
 * @param held cuánto lleva el gesto que la va a cerrar.
 * @param gone por debajo de cuánto de [track] ya no se ve nada suyo: al cerrar se desmonta ahí, y el
 *   Inicio vuelve a recibir toques sin esperar a que la línea acabe de llegar.
 * @param place lo que la coloca, leído al dibujar.
 */
@Composable
internal fun StageLayer(
    track: StageTrack,
    open: Boolean,
    covered: Boolean,
    spec: () -> AnimationSpec<Float>,
    held: () -> Float,
    gone: Float = 0f,
    place: GraphicsLayerScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    val blocked by rememberUpdatedState(!open || covered)
    val currentHeld by rememberUpdatedState(held)
    SideEffect { track.held = { currentHeld() } }
    LaunchedEffect(open) { track.settle(if (open) 1f else 0f, spec()) }
    val alpha =
        animateFloatAsState(
            if (covered) 0f else 1f,
            if (covered) AlisioMotion.exit() else AlisioMotion.standard(),
            label = "stage-cover"
        )
    val present by remember(open, covered) {
        derivedStateOf { if (covered) alpha.value > 0f && track.value > gone else open || track.value > gone }
    }
    if (present) {
        // El modificador no cambia de forma al cerrar: quitar y poner nodos cortaría los toques en curso.
        Box(
            Modifier
                .graphicsLayer {
                    this.alpha = alpha.value
                    place()
                }
                .blockInputWhile { blocked }
        ) { content() }
    }
}

/**
 * Oscurece el Inicio bajo Hoy, Zonas o la búsqueda lo que cada una lleve abierta.
 *
 * @param ground el fondo de la búsqueda, que puede ser opaco (`Prefs.searchVeil`).
 */
@Composable
internal fun StageVeil(stage: ThreadStage, today: Color, zones: Color, ground: Color) {
    Box(
        Modifier.fillMaxSize().drawBehind {
            val side = stage.today.shown
            if (side > 0f) drawRect(today.copy(alpha = today.alpha * side))
            val apps = stage.zones.shown
            if (apps > 0f) drawRect(zones.copy(alpha = zones.alpha * apps))
            val search = stage.search.shown
            if (search > 0f) drawRect(ground.copy(alpha = ground.alpha * search))
        }
    )
}

/** Una raya fina a [y] de esta pieza, a juego con la línea: subraya un apartado y sale desde la derecha. */
internal fun Modifier.stageRule(
    stage: ThreadStage,
    y: () -> Float,
    start: Dp,
    end: Dp = start,
    drawn: () -> Float = { 1f }
): Modifier = drawBehind {
    val ink = stage.ink ?: return@drawBehind
    val right = size.width - end.toPx()
    val from = lerp(right, start.toPx(), drawn())
    if (from < right) {
        drawLine(ink.lineOverVeil.copy(alpha = RULE_ALPHA), Offset(from, y()), Offset(right, y()), RuleWidth.toPx())
    }
}

/**
 * Un nudo en la línea del tiempo de Hoy.
 *
 * @param x dónde queda la línea desde el principio de esta pieza.
 * @param y a qué altura de la pieza; `null`, en medio.
 */
internal fun Modifier.stageKnot(stage: ThreadStage, x: Dp, radius: Dp, y: Dp? = null): Modifier = drawBehind {
    val ink = stage.ink ?: return@drawBehind
    val center = Offset(x.toPx(), y?.toPx() ?: (size.height / 2))
    drawCircle(ink.lineOverVeil, radius.toPx() + ink.width.toPx() / 2, center)
}

private const val RULE_ALPHA = 0.32f
private val RuleWidth = 1.dp

/** Dice a qué altura de la pantalla acaba esta pieza: ahí va la línea que la subraya. */
internal fun Modifier.underlinedAt(report: (Float) -> Unit): Modifier =
    onGloballyPositioned { report(it.positionInRoot().y + it.size.height) }

/** Cuánto se ve lo que solo aparece a partir de [from] del recorrido, de 0 a 1. */
internal fun StageTrack.after(from: Float): Float = ((shown - from) / (1f - from)).coerceIn(0f, 1f)

// Lo que ya no se ve de Zonas y de la búsqueda al irse: su contenido solo existe a partir de aquí.
internal const val ZONES_FROM = 0.4f
internal const val SEARCH_FROM = 0.2f

// La lista de la búsqueda ocupa el sitio del dock: sale cuando este ya no se ve, para que no se crucen.
internal const val SEARCH_LIST_FROM = 0.5f

/** La línea compartida. Va por encima del Inicio y de las pantallas que la usan, y no recibe toques. */
@Composable
internal fun StageThread(stage: ThreadStage, modifier: Modifier = Modifier) {
    val shadow = rememberGraphicsLayer()
    Canvas(modifier.fillMaxSize().graphicsLayer { alpha = stage.alpha() }) { stage.painter?.invoke(this, shadow) }
}
