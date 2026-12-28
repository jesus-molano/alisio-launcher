package dev.jesusmolano.alisio.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.thread.UNDO_TAIL_PHASE
import dev.jesusmolano.alisio.core.thread.UndoThreadDock
import dev.jesusmolano.alisio.core.thread.undoArchFraction
import dev.jesusmolano.alisio.core.thread.undoContentAlpha
import dev.jesusmolano.alisio.core.thread.undoLoopCorner
import dev.jesusmolano.alisio.core.thread.undoTailFraction
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Lo que tarda en irse la barra si no se toca.
private const val UNDO_MILLIS = 6_000L

// Un aviso sin acción solo hay que leerlo: dura menos que uno que se puede deshacer.
private const val INFORM_MILLIS = 4_000L
private val UndoBarHeight = 56.dp

/**
 * El único patrón para lo que borra configuración (docs/DISENO.md §4.8): se hace al primer toque y
 * durante unos segundos se puede deshacer. No hay confirmaciones de dos toques.
 */
@Stable
class UndoState internal constructor(
    private val scope: CoroutineScope,
    private val actionLabel: String,
    private val accessibility: AccessibilityManager?
) {
    internal val host = SnackbarHostState()
    private var showing: Job? = null
    private var replaced: (() -> Unit)? = null

    /**
     * Enseña la barra con [message] y la acción «Deshacer». Una barra nueva sustituye a la que
     * hubiera: lo anterior ya no se puede deshacer.
     *
     * @param onUndo devuelve las cosas a como estaban; quien llama guarda lo que haga falta para ello.
     */
    fun show(message: String, onUndo: () -> Unit) = show(message, actionLabel, onUndo)

    /**
     * La barra de «Deshacer» con un plazo propio de [millis] antes de ajustarlo a la accesibilidad
     * ([timeoutFor]). Para lo que se hace al vencer el plazo, como enviar una respuesta: quien llama
     * espera lo mismo que dura la barra.
     */
    fun show(message: String, millis: Long, onUndo: () -> Unit) = show(message, actionLabel, onUndo, millis)

    /**
     * Igual, y [onReplaced] corre si otra barra la sustituye o se retira antes de que venza el plazo:
     * desde entonces ya no se puede deshacer, así que lo que esperaba debe ejecutarse ya.
     */
    fun show(message: String, millis: Long, onUndo: () -> Unit, onReplaced: () -> Unit) =
        show(message, actionLabel, onUndo, millis, onReplaced)

    /**
     * Lo que dura de verdad una barra de [millis]: con lector de pantalla o con controles por
     * conmutador, el sistema pide más tiempo.
     */
    fun timeoutFor(millis: Long): Long = accessibility?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = millis,
        containsText = true,
        containsControls = true
    ) ?: millis

    /**
     * La misma barra con otra acción en lugar de «Deshacer»: deshace algo que ha hecho el sistema,
     * como quitarle a Alisio el papel de inicio.
     */
    fun show(message: String, action: String, onAction: () -> Unit) = show(message, action, onAction, UNDO_MILLIS)

    /**
     * La misma barra solo para informar, sin acción: un fallo o una confirmación que no se puede
     * deshacer. Sustituye a los Toast del sistema para que todos los avisos tengan el estilo de Alisio.
     */
    fun inform(message: String) = show(message, null, {}, INFORM_MILLIS)

    private fun show(
        message: String,
        action: String?,
        onAction: () -> Unit,
        millis: Long,
        onReplaced: (() -> Unit)? = null
    ) {
        cancelShowing()
        replaced = onReplaced
        showing =
            scope.launch {
                val timeout =
                    if (action == null) {
                        // Sin botón no hace falta el tiempo extra de los controles por conmutador.
                        accessibility?.calculateRecommendedTimeoutMillis(millis, containsText = true) ?: millis
                    } else {
                        timeoutFor(millis)
                    }
                val result =
                    withTimeoutOrNull(timeout) {
                        host.showSnackbar(message, action, duration = SnackbarDuration.Indefinite)
                    }
                if (result == SnackbarResult.ActionPerformed) onAction()
            }
    }

    /** Retira la barra sin deshacer nada: al cambiar de pantalla, lo borrado ya no viene a cuento. */
    fun dismiss() {
        cancelShowing()
    }

    // Quita la barra que hubiera. Si aún esperaba, avisa a quien pidió onReplaced: ya no se deshará.
    private fun cancelShowing() {
        val pending = replaced.takeIf { showing?.isActive == true }
        replaced = null
        showing?.cancel()
        pending?.invoke()
    }
}

@Composable
fun rememberUndoState(): UndoState {
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.undo)
    val accessibility = LocalAccessibilityManager.current
    return remember(scope, label, accessibility) { UndoState(scope, label, accessibility) }
}

/** La barra de deshacer de la actividad; la pone quien dibuja [UndoBar]. */
val LocalUndo = staticCompositionLocalOf<UndoState> { error("Falta un UndoState: lo provee la actividad") }

/**
 * Donde aparece la barra de deshacer: una sola por actividad, anclada abajo sobre el propio recorrido del
 * hilo ([ThreadEdge], [FooterBottom] y esquina cuadrática [ThreadCorner]). Cuando [thread] apunta al
 * hilo visible, el lazo nace y se cierra sobre él sin doble trazo ni rabillos sobrantes.
 */
@Composable
fun UndoBar(state: UndoState, modifier: Modifier = Modifier, thread: UndoThreadBridge? = null) {
    val current = state.host.currentSnackbarData
    var held by remember { mutableStateOf(current) }
    if (current != null) held = current
    val progress = remember { Animatable(0f) }
    val animations = LocalAnimationsOn.current
    LaunchedEffect(current != null, animations) {
        if (current != null) {
            if (animations) progress.animateTo(1f, AlisioMotion.standard()) else progress.snapTo(1f)
        } else {
            if (animations) progress.animateTo(0f, AlisioMotion.exit()) else progress.snapTo(0f)
            if (state.host.currentSnackbarData == null) held = null
        }
    }
    DisposableEffect(thread, progress) {
        if (thread != null) thread.progress = { progress.value }
        onDispose { if (thread != null) thread.progress = { 0f } }
    }
    val shown = current ?: held ?: return
    val visible = current != null
    DisposableEffect(thread) { onDispose { thread?.placed = false } }

    val density = LocalDensity.current
    val background = AlisioTokens.Background
    val line = AlisioTokens.Line
    val loopPath = remember { Path() }
    val strokePath = remember { Path() }
    val archPath = remember { Path() }
    val segmentPath = remember { Path() }
    val measure = remember { PathMeasure() }

    Box(
        modifier
            .padding(start = ThreadEdge, end = ThreadEdge, bottom = FooterBottom)
            .fillMaxWidth()
            .heightIn(min = UndoBarHeight)
            .onGloballyPositioned { coords ->
                if (thread != null) {
                    val pos = coords.positionInRoot()
                    val dx = with(density) { ThreadEdge.roundToPx() - ThreadEdge.toPx() }
                    val dy = with(density) { FooterBottom.roundToPx() - FooterBottom.toPx() }
                    val cornerPx = with(density) { ThreadCorner.toPx() }
                    thread.top = pos.y
                    thread.bottom = pos.y + coords.size.height + dy
                    thread.corner = undoLoopCorner(coords.size.width + dx * 2f, coords.size.height + dy, cornerPx)
                    thread.placed = true
                }
            }
            .drawWithContent {
                val p = progress.value
                if (p <= 0f) return@drawWithContent
                val ctx = thread?.query?.invoke() ?: UndoThreadContext.Standalone
                val insetPx = ThreadEdge.toPx()
                val dx = ThreadEdge.roundToPx() - insetPx
                val dy = FooterBottom.roundToPx() - FooterBottom.toPx()
                val l = -dx
                val r = size.width + dx
                val t = 0f
                val b = size.height + dy
                val c = undoLoopCorner(r - l, b - t, ThreadCorner.toPx())

                loopPath.reset()
                loopPath.moveTo(l + c, t)
                loopPath.lineTo(r - c, t)
                loopPath.quadraticTo(r, t, r, t + c)
                loopPath.lineTo(r, b - c)
                loopPath.quadraticTo(r, b, r - c, b)
                loopPath.lineTo(l + c, b)
                loopPath.quadraticTo(l, b, l, b - c)
                loopPath.lineTo(l, t + c)
                loopPath.quadraticTo(l, t, l + c, t)
                loopPath.close()

                val contentAlpha = undoContentAlpha(p, ctx.dock)
                if (contentAlpha > 0f) {
                    drawPath(loopPath, background.copy(alpha = contentAlpha))
                }
                clipPath(loopPath) { this@drawWithContent.drawContent() }

                val strokeColor = ctx.lineColor ?: line.color
                val strokePx = (ctx.lineWidth ?: line.width).toPx()
                val strokeStyle = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                when {
                    p >= 1f -> drawPath(loopPath, strokeColor, style = Stroke(strokePx, join = StrokeJoin.Round))

                    ctx.dock == UndoThreadDock.STANDALONE ->
                        drawPath(
                            loopPath,
                            strokeColor.copy(alpha = p),
                            style = Stroke(strokePx, join = StrokeJoin.Round)
                        )

                    ctx.dock == UndoThreadDock.RIGHT_LINE || ctx.dock == UndoThreadDock.LEFT_LINE -> {
                        val rightSide = ctx.dock == UndoThreadDock.RIGHT_LINE
                        val hasRail = if (rightSide) ctx.hasRail else true
                        val dir = if (rightSide) -1f else 1f
                        val near = if (rightSide) r else l
                        val far = if (rightSide) l else r
                        val startY = if (hasRail) t + c else b - c
                        strokePath.reset()
                        strokePath.moveTo(near, startY)
                        if (hasRail) strokePath.lineTo(near, b - c)
                        strokePath.quadraticTo(near, b, near + dir * c, b)
                        strokePath.lineTo(far - dir * c, b)
                        if (p < UNDO_TAIL_PHASE) {
                            val tailEnd = if (rightSide) far + (AlisioTokens.Edge.toPx() - insetPx) else far + insetPx
                            strokePath.lineTo(lerp(far - dir * c, tailEnd, undoTailFraction(p)), b)
                            drawPath(strokePath, strokeColor, style = strokeStyle)
                        } else {
                            drawPath(strokePath, strokeColor, style = strokeStyle)
                            archPath.reset()
                            archPath.moveTo(far - dir * c, b)
                            archPath.quadraticTo(far, b, far, b - c)
                            archPath.lineTo(far, t + c)
                            archPath.quadraticTo(far, t, far - dir * c, t)
                            archPath.lineTo(near + dir * c, t)
                            archPath.quadraticTo(near, t, near, t + c)
                            if (!hasRail) archPath.lineTo(near, b - c)
                            drawMeasuredSegment(
                                archPath,
                                measure,
                                segmentPath,
                                undoArchFraction(p),
                                strokeColor,
                                strokeStyle
                            )
                        }
                    }

                    ctx.dock == UndoThreadDock.RIGHT_RAIL || ctx.dock == UndoThreadDock.LEFT_RAIL -> {
                        if (p >= UNDO_TAIL_PHASE) {
                            val rightSide = ctx.dock == UndoThreadDock.RIGHT_RAIL
                            val dir = if (rightSide) -1f else 1f
                            val near = if (rightSide) r else l
                            val far = if (rightSide) l else r
                            strokePath.reset()
                            strokePath.moveTo(near, t + c)
                            strokePath.lineTo(near, b - c)
                            drawPath(strokePath, strokeColor, style = strokeStyle)
                            archPath.reset()
                            archPath.moveTo(near, b - c)
                            archPath.quadraticTo(near, b, near + dir * c, b)
                            archPath.lineTo(far - dir * c, b)
                            archPath.quadraticTo(far, b, far, b - c)
                            archPath.lineTo(far, t + c)
                            archPath.quadraticTo(far, t, far - dir * c, t)
                            archPath.lineTo(near + dir * c, t)
                            archPath.quadraticTo(near, t, near, t + c)
                            drawMeasuredSegment(
                                archPath,
                                measure,
                                segmentPath,
                                undoArchFraction(p),
                                strokeColor,
                                strokeStyle
                            )
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        AnimatedContent(
            targetState = shown,
            transitionSpec = { AlisioMotion.contentChange() },
            modifier =
                Modifier.fillMaxWidth().graphicsLayer {
                    val ctx = thread?.query?.invoke() ?: UndoThreadContext.Standalone
                    alpha = undoContentAlpha(progress.value, ctx.dock)
                },
            label = "undo-bar-content"
        ) { data: SnackbarData ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = UndoBarHeight - 8.dp)
                    .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                    .then(
                        if (visible) {
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        } else {
                            Modifier.clearAndSetSemantics {}
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AlisioTokens.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                data.visuals.actionLabel?.let { TextAction(it, onClick = { if (visible) data.performAction() }) }
            }
        }
    }
}

private fun DrawScope.drawMeasuredSegment(
    path: Path,
    measure: PathMeasure,
    segment: Path,
    fraction: Float,
    color: androidx.compose.ui.graphics.Color,
    style: Stroke
) {
    measure.setPath(path, forceClosed = false)
    segment.reset()
    val length = measure.length * fraction
    if (measure.getSegment(0f, length, segment, startWithMoveTo = true)) {
        drawPath(segment, color, style = style)
    }
}
