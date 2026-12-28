package dev.jesusmolano.alisio.feature.home

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.notify.unreadCountFor
import dev.jesusmolano.alisio.core.thread.threadBend
import dev.jesusmolano.alisio.core.trace.EDGE_FLING_MILLIS
import dev.jesusmolano.alisio.core.trace.RestRail
import dev.jesusmolano.alisio.core.trace.TraceBand
import dev.jesusmolano.alisio.core.trace.TraceGrid
import dev.jesusmolano.alisio.core.trace.TraceRail
import dev.jesusmolano.alisio.core.trace.isEdgeFling
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppSection
import dev.jesusmolano.alisio.data.apps.OTHER_SECTION
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.BackFollowLayer
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.FollowingBackHandler
import dev.jesusmolano.alisio.ui.components.ProgressOutline
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.blockInput
import dev.jesusmolano.alisio.ui.components.pressScale
import dev.jesusmolano.alisio.ui.components.rememberBackFollow
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.WallpaperInk
import dev.jesusmolano.alisio.ui.theme.appIconSize
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Ancho de la franja del índice, pegada al borde derecho: un toque mínimo de 48 dp. */
val TraceRailWidth = AlisioTokens.MinTouch

// Índice en reposo: pegado al pie y, mientras quepa, por debajo de la línea de alcance del pulgar.
private const val REACH_FRACTION = 0.34f
private val RestMaxPitch = 20.dp
internal val RestMinPitch = 9.dp
private val LabelMinPitch = 14.dp
private val MinReachPitch = 14.dp

// Franja que se abre desde el dedo: hasta esta separación, sin tocar la barra de estado ni la zona
// del gesto de inicio del sistema.
private val BandMaxPitch = 30.dp
private val BandTopGap = 16.dp
private val BandBottomGap = 40.dp

// Encima y debajo del índice, una franja que no hace nada: separa el trazo del atrás del sistema.
private val DeadZone = 20.dp

// El dedo tiene que salir del índice esto antes de que la letra quede fijada y se elija app.
private val LockDistance = 16.dp

// Una app solo se abre si lleva este tiempo elegida al soltar.
private const val ARM_MILLIS = 70L

// Antes de dibujar el arco de mantener pulsado, deja un respiro para no parpadear al recorrer apps.
private const val HOLD_RING_DELAY_MILLIS = 150L
private const val HOLD_RING_STEP_MILLIS = 16L

// Alto reservado siempre abajo para el pie «N apps en X · Cerrar»: al soltar sin elegir app la
// rejilla no se recoloca porque el pie ya tenía su hueco.
private val FooterReserve = 76.dp
private val FooterBottomGap = 12.dp

private val CellIconTop = 12.dp
private val HeaderHeight = 104.dp
private val HeaderIconSize = 48.dp
private val HeaderRingSize = 62.dp
private val GridGap = 8.dp
private val GridMargin = 12.dp
private val CellWidthSpare = 28.dp
private val CellBottomSpare = 10.dp

// Lupa: la letra bajo el dedo crece hasta 1 + LENS_SCALE. Todas van por dentro del hilo y se apartan con
// su curva; la de debajo del dedo, algo más, porque es más grande.
private const val LENS_SCALE = 0.9f
private const val LENS_REACH = 2.5f
private val LensShift = ThreadDepth + 8.dp

// En reposo las letras se arriman un poco hacia dentro para no tocar el hilo.
private val RailInset = 4.dp
private val LetterBox = 24.dp

// Con menos tensión que esta, el hilo está recto: lo que venga es un trazo nuevo.
private const val FRESH_PULL = 0.05f

private object TraceBackLayer

@Composable
private fun railLetterBox(): Dp = with(LocalDensity.current) {
    maxOf(LetterBox, AlisioTokens.RailLetter.lineHeight.toDp())
}

@Composable
private fun labelMinPitch(): Dp = with(LocalDensity.current) {
    maxOf(LabelMinPitch, AlisioTokens.RailLetter.lineHeight.toDp())
}

private fun railGridGap(letterBox: Dp): Dp =
    LensShift + RailInset + letterBox * (1 + LENS_SCALE) / 2 - TraceRailWidth / 2 + 4.dp

private val DotSize = 3.dp

// Lo que queda de las apps que no están bajo el dedo.
private const val LETTER_OUT_MS = 70
private const val LETTER_IN_MS = 130
private const val ASIDE_ALPHA = 0.32f

private class PxOf(private val density: Density) {
    fun of(dp: Dp): Float = with(density) { dp.toPx() }
}

/**
 * Un trazo en curso sin `fingerY`: la posición continua del dedo se guarda aparte en un
 * [MutableFloatState] que se lee en la fase de dibujo para no recomponer al mover el pulgar.
 */
private data class TraceState(
    val band: TraceBand,
    val letter: Int,
    val grid: TraceGrid,
    val locked: Boolean,
    val selected: Int?,
    val held: Boolean = false
)

/**
 * Sesión unificada de Trazo: el modo continuo y el fijado comparten el mismo velo, la misma
 * cabecera y la misma geometría [TraceGrid], así que soltar sin elegir app no mueve la rejilla.
 */
private sealed interface TraceSession {
    val state: TraceState
    val letterKey: String

    data class Tracing(override val state: TraceState, override val letterKey: String) : TraceSession

    data class Pinned(override val state: TraceState, override val letterKey: String) : TraceSession
}

/**
 * Trazo: índice de letras en el borde derecho con doble modo sobre un único árbol visual:
 * 1. **Gesto continuo**: tocar letra, deslizar sobre sus apps y soltar para abrir (o quedarse quieto
 *    sobre una app para ver sus opciones, con anillo de progreso en la cabecera sin oclusión).
 * 2. **Panel fijado**: tocar una letra y soltar (o tirón rápido desde el borde) deja esa misma
 *    rejilla en su sitio exacto, desplazable si desborda, hasta elegir app, tocar fuera o atrás.
 *
 * @param thread la línea del borde, que se dobla con el índice.
 * @param ink con valor, las letras siguen a una línea oscura; en Zonas van sobre su velo, siempre claras.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BoxScope.Trace(
    sections: List<AppSection<AppEntry>>,
    mode: TraceRail,
    railTop: Dp,
    railBottom: Dp,
    onLaunch: (AppEntry) -> Unit,
    railTopLimit: Dp = railTop,
    onMenu: ((AppEntry) -> Unit)? = null,
    onOpenZones: (() -> Unit)? = null,
    pressedFingers: () -> Int = { 0 },
    onTracing: (Boolean) -> Unit = {},
    leaving: Boolean = false,
    unread: Map<String, Int> = emptyMap(),
    unreadNumber: Boolean = false,
    edgeFlingPins: Boolean = onOpenZones != null,
    closeSignal: Int = 0,
    thread: TraceThread,
    ink: HomeInk? = null
) {
    if (sections.isEmpty() || mode == TraceRail.NEVER) return
    val view = LocalView.current
    val density = LocalDensity.current
    val insets = WindowInsets.systemBarsIgnoringVisibility
    val launch by rememberUpdatedState(onLaunch)
    val menu by rememberUpdatedState(onMenu)
    val currentSections by rememberUpdatedState(sections)
    var session by remember { mutableStateOf<TraceSession?>(null) }
    var lastSession by remember { mutableStateOf<TraceSession?>(null) }
    if (session != null) lastSession = session
    DisposableEffect(thread) { onDispose { thread.forget() } }
    val fingerY = thread.fingerY
    val holdProgress = remember { mutableFloatStateOf(0f) }
    val active = session != null
    val isPinned = session is TraceSession.Pinned
    val currentSession by rememberUpdatedState(session)

    // Si la lista de apps se refresca con Trazo abierto, se busca por letra para no cerrarlo por índice.
    val activeLetterIndex =
        session?.let { s -> sections.indexOfFirst { it.letter == s.letterKey } }?.takeIf { it >= 0 }
    LaunchedEffect(sections, session?.letterKey) {
        if (session != null && sections.none { it.letter == session?.letterKey }) session = null
    }

    LaunchedEffect(active) { onTracing(active) }
    LaunchedEffect(closeSignal) { if (closeSignal > 0) session = null }

    val back = rememberBackFollow()
    FollowingBackHandler(back, enabled = isPinned, layer = { TraceBackLayer }) {
        session = null
    }

    // La banda se mantiene abierta tanto al arrastrar como con el panel fijado.
    val spread = thread.open
    LaunchedEffect(active) {
        spread.animateTo(if (active) 1f else 0f, AlisioMotion.standard())
    }
    LaunchedEffect(active) {
        thread.pull.animateTo(if (active) 1f else 0f, if (active) AlisioMotion.standard() else AlisioMotion.release())
    }
    // Con la letra ya elegida la curva deja el dedo y se queda en ella; al volver al índice lo alcanza.
    val lockedTo = session?.state?.takeIf { it.locked || isPinned }
    LaunchedEffect(lockedTo?.letter, lockedTo?.band, active) {
        if (lockedTo != null) {
            thread.lockedLetter.floatValue = lockedTo.letter.toFloat()
            thread.lockedY.floatValue = lockedTo.band.centerOf(lockedTo.letter)
            thread.lock.animateTo(1f, AlisioMotion.follow())
        } else if (active) {
            // Recién abierto, la curva nace bajo el dedo y no viaja desde la letra de la otra vez.
            if (thread.pull.value <
                FRESH_PULL
            ) {
                thread.lock.snapTo(0f)
            } else {
                thread.lock.animateTo(0f, AlisioMotion.follow())
            }
        }
    }

    // Congela el pie mientras dura el trazo para que una placa nueva no reinicie pointerInput.
    var frozenRailBottom by remember { mutableStateOf(railBottom) }
    if (!active) frozenRailBottom = railBottom
    // Congela la zona táctil del índice mientras haya un dedo encima para que cambiar entre
    // panel fijado y arrastre (o un tirón desde el borde) no reinicie pointerInput a medias.
    var gestureActive by remember { mutableStateOf(false) }
    var frozenTouchBand by remember { mutableStateOf<TraceBand?>(null) }
    if (!gestureActive) {
        frozenTouchBand = (session as? TraceSession.Pinned)?.state?.band
    }
    val animatedRailBottom by animateDpAsState(
        targetValue = frozenRailBottom,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.standard() else snap(),
        label = "trace-rail-bottom"
    )

    val iconSize = appIconSize()
    val letterBox = railLetterBox()
    val labelPitch = labelMinPitch()
    val gridGap = railGridGap(letterBox)
    // Alto dinámico: crece con icono Grande y con fuente del sistema 1,3× sin recortar nombres.
    val cellWidth = iconSize + CellWidthSpare
    val cellHeight =
        with(density) {
            CellIconTop + iconSize + AlisioTokens.IconLabelGap +
                AlisioTokens.DockLabel.lineHeight.toDp() * 2 + CellBottomSpare
        }

    BoxWithConstraints(Modifier.matchParentSize()) {
        val height = constraints.maxHeight.toFloat()
        val width = constraints.maxWidth.toFloat()
        val px = PxOf(density)
        val statusTop = insets.getTop(density).toFloat()
        val navBottom = insets.getBottom(density).toFloat()
        val railLeft = width - px.of(TraceRailWidth)
        val rest =
            remember(sections.size, height, railTop, frozenRailBottom, railTopLimit) {
                RestRail.place(
                    count = sections.size,
                    softTop = px.of(railTop),
                    hardTop = px.of(railTopLimit),
                    bottom = height - px.of(frozenRailBottom),
                    reachTop = height * REACH_FRACTION,
                    maxPitch = px.of(RestMaxPitch),
                    minPitch = px.of(RestMinPitch)
                )
            }
        val drawnRest =
            remember(sections.size, height, railTop, animatedRailBottom, railTopLimit) {
                RestRail.place(
                    count = sections.size,
                    softTop = px.of(railTop),
                    hardTop = px.of(railTopLimit),
                    bottom = height - px.of(animatedRailBottom),
                    reachTop = height * REACH_FRACTION,
                    maxPitch = px.of(RestMaxPitch),
                    minPitch = px.of(RestMinPitch)
                )
            }
        val labelStep = drawnRest.labelStep(px.of(labelPitch))

        AnimatedVisibility(
            visible = active,
            enter = fadeIn(AlisioMotion.fast()),
            exit = fadeOut(AlisioMotion.exit())
        ) {
            val shownSession = session ?: lastSession ?: return@AnimatedVisibility
            val section = sections.firstOrNull { it.letter == shownSession.letterKey } ?: return@AnimatedVisibility
            BackFollowLayer(back, TraceBackLayer) {
                TraceOverlay(
                    session = shownSession,
                    section = section,
                    railLeft = railLeft,
                    statusTop = statusTop,
                    navBottom = navBottom,
                    iconSize = iconSize,
                    hasMenu = menu != null,
                    holdProgress = { holdProgress.floatValue },
                    unread = unread,
                    unreadNumber = unreadNumber,
                    exiting = !active,
                    onLaunch = { app ->
                        session = null
                        launch(app)
                    },
                    onMenu = menu?.let { openMenu ->
                        { app ->
                            session = null
                            openMenu(app)
                        }
                    },
                    onClose = { session = null }
                )
            }
        }

        RailLetters(
            sections = sections,
            mode = mode,
            rest = drawnRest,
            labelStep = labelStep,
            trace = (session ?: lastSession)?.state,
            activeLetter = activeLetterIndex ?: (session ?: lastSession)?.state?.letter,
            thread = thread,
            railLeft = railLeft,
            letterBox = letterBox,
            forceVisible = isPinned,
            ink = ink
        )

        val dead = px.of(DeadZone)
        val touchBand = frozenTouchBand
        val touchTop = if (touchBand != null) touchBand.centerOf(0) - dead else rest.top - dead
        val touchBottom =
            if (touchBand != null) {
                touchBand.centerOf((touchBand.count - 1).coerceAtLeast(0)) + dead
            } else {
                rest.bottom + dead
            }
        val railDescription = stringResource(R.string.trace_rail_description)
        val openZones = stringResource(R.string.trace_open_zones)
        Box(
            Modifier
                .offset { IntOffset(railLeft.roundToInt(), touchTop.roundToInt()) }
                .size(TraceRailWidth, with(density) { (touchBottom - touchTop).coerceAtLeast(0f).toDp() })
                .then(if (leaving) Modifier else Modifier.systemGestureExclusion())
                .semantics {
                    contentDescription = railDescription
                    if (onOpenZones != null) {
                        customActions =
                            listOf(
                                CustomAccessibilityAction(openZones) {
                                    onOpenZones()
                                    true
                                }
                            )
                    }
                }
                .pointerInput(
                    rest,
                    height,
                    width,
                    statusTop,
                    navBottom,
                    gridGap,
                    cellWidth,
                    cellHeight,
                    touchTop
                ) {
                    val bandMinTop = statusTop + BandTopGap.toPx()
                    val bandMaxBottom = max(height - navBottom - BandBottomGap.toPx(), rest.bottom)
                    val reachTopPx = (height * REACH_FRACTION).coerceAtLeast(bandMinTop)
                    val minReachPitchPx = MinReachPitch.toPx()
                    val gridRight = railLeft - gridGap.toPx()
                    val gridMinTop = statusTop + HeaderHeight.toPx()
                    // Reserva siempre el alto del pie fijado para que la rejilla no salte al soltar.
                    val gridMaxBottom =
                        max(gridMinTop + cellHeight.toPx(), height - navBottom - FooterReserve.toPx())
                    val cellWidthPx = cellWidth.toPx()
                    val cellHeightPx = cellHeight.toPx()
                    val lock = LockDistance.toPx()

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed || pressedFingers() > 1) return@awaitEachGesture
                        val list = currentSections
                        if (list.isEmpty()) return@awaitEachGesture
                        down.consume()
                        gestureActive = true
                        try {
                            val startY = down.position.y + touchTop
                            val previousSession = currentSession
                            val pinnedBand = (previousSession as? TraceSession.Pinned)?.state?.band
                            val validTop =
                                pinnedBand?.let { it.centerOf(0) - BandMaxPitch.toPx() / 2f } ?: rest.top
                            val validBottom =
                                pinnedBand?.let { it.centerOf(list.lastIndex) + BandMaxPitch.toPx() / 2f }
                                    ?: rest.bottom
                            if (startY < validTop || startY > validBottom) {
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                                return@awaitEachGesture
                            }
                            val band =
                                pinnedBand?.takeIf { it.count == list.size } ?: run {
                                    val anchor = rest.letterAt(startY).coerceIn(0, list.lastIndex)
                                    TraceBand(
                                        count = list.size,
                                        anchor = anchor,
                                        anchorY = startY,
                                        minTop = bandMinTop,
                                        maxBottom = bandMaxBottom,
                                        maxPitch = BandMaxPitch.toPx(),
                                        reachTop = reachTopPx,
                                        minReachPitch = minReachPitchPx
                                    )
                                }
                            val anchor = if (pinnedBand != null) band.letterAt(startY) else band.anchor

                            fun gridFor(letter: Int) = TraceGrid(
                                count = list[letter].items.size,
                                maxColumns = ((gridRight - AlisioTokens.Edge.toPx()) / cellWidthPx).toInt(),
                                maxRows = ((gridMaxBottom - gridMinTop) / cellHeightPx).toInt(),
                                cellWidth = cellWidthPx,
                                cellHeight = cellHeightPx,
                                right = gridRight,
                                centerY = band.centerOf(letter),
                                minTop = gridMinTop,
                                maxBottom = gridMaxBottom,
                                margin = GridMargin.toPx()
                            )

                            fun publish(state: TraceState) {
                                val next = TraceSession.Tracing(state, list[state.letter].letter)
                                session = next
                                lastSession = next
                            }

                            var current = TraceState(band, anchor, gridFor(anchor), locked = false, selected = null)
                            var selectedAt = 0L
                            var holdAt = 0L
                            var holdFrom = Offset.Zero
                            var lastAt = down.uptimeMillis
                            val holdMillis = viewConfiguration.longPressTimeoutMillis
                            var open = false
                            var released = false
                            var felt = false
                            val slop = viewConfiguration.touchSlop
                            var verticalTravel = 0f
                            var left = false
                            var fled = false
                            val wasPinned = previousSession is TraceSession.Pinned
                            val wasPinnedLetter = previousSession?.letterKey
                            var keepPinned = false
                            fingerY.floatValue = startY
                            holdProgress.floatValue = 0f
                            publish(current)

                            try {
                                while (true) {
                                    val waitHold =
                                        menu != null && current.locked && current.selected != null && !current.held
                                    val event =
                                        if (waitHold) {
                                            val elapsed = (lastAt - holdAt).coerceAtLeast(0L)
                                            val toEnd = (holdMillis - elapsed).coerceAtLeast(0L)
                                            val step =
                                                if (elapsed < HOLD_RING_DELAY_MILLIS) {
                                                    minOf(HOLD_RING_DELAY_MILLIS - elapsed, toEnd)
                                                } else {
                                                    minOf(HOLD_RING_STEP_MILLIS, toEnd)
                                                }
                                            val arrived = withTimeoutOrNull(step) { awaitPointerEvent() }
                                            if (arrived == null) {
                                                lastAt = SystemClock.uptimeMillis()
                                                val newElapsed = (lastAt - holdAt).coerceAtLeast(0L)
                                                if (newElapsed >= holdMillis) {
                                                    holdProgress.floatValue = 1f
                                                    AlisioHaptics.hold(view)
                                                    current = current.copy(held = true)
                                                    publish(current)
                                                } else if (newElapsed >= HOLD_RING_DELAY_MILLIS) {
                                                    val range = (holdMillis - HOLD_RING_DELAY_MILLIS).coerceAtLeast(1L)
                                                    holdProgress.floatValue =
                                                        ((newElapsed - HOLD_RING_DELAY_MILLIS).toFloat() / range)
                                                            .coerceIn(0f, 1f)
                                                }
                                                continue
                                            }
                                            arrived
                                        } else {
                                            awaitPointerEvent()
                                        }
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    lastAt = change.uptimeMillis
                                    val fingers = maxOf(event.changes.count { it.pressed }, pressedFingers())
                                    if (fingers > 1 || change.isConsumed) break
                                    if (!change.pressed) {
                                        released = true
                                        open = current.locked && current.selected != null &&
                                            change.uptimeMillis - selectedAt >= ARM_MILLIS
                                        break
                                    }
                                    change.consume()
                                    val x = change.position.x + railLeft
                                    val y = change.position.y + touchTop
                                    fingerY.floatValue = y
                                    if (x >= railLeft) {
                                        if (!left) verticalTravel = max(verticalTravel, abs(y - startY))
                                    } else if (!left) {
                                        left = true
                                        val fling =
                                            isEdgeFling(change.uptimeMillis - down.uptimeMillis, verticalTravel, slop)
                                        if (fling) {
                                            fled = true
                                            if (edgeFlingPins) {
                                                keepPinned = true
                                                val pinned =
                                                    TraceSession.Pinned(
                                                        current.copy(locked = false, selected = null, held = false),
                                                        list[current.letter].letter
                                                    )
                                                session = pinned
                                                lastSession = pinned
                                                AlisioHaptics.select(view)
                                            }
                                            break
                                        }
                                    }
                                    val next =
                                        when {
                                            x >= railLeft -> {
                                                val letter = band.letterAt(y, current.letter)
                                                if (letter != current.letter && felt) AlisioHaptics.step(view)
                                                holdProgress.floatValue = 0f
                                                current.copy(
                                                    letter = letter,
                                                    grid =
                                                        if (letter != current.letter) gridFor(letter) else current.grid,
                                                    locked = false,
                                                    selected = null,
                                                    held = false
                                                )
                                            }

                                            !current.locked && x > railLeft - lock -> current

                                            else -> {
                                                val selected = current.grid.indexAt(x, y, current.selected)
                                                if (selected != current.selected) {
                                                    selectedAt = change.uptimeMillis
                                                    holdAt = change.uptimeMillis
                                                    holdFrom = change.position
                                                    holdProgress.floatValue = 0f
                                                    if (selected != null && felt) AlisioHaptics.step(view)
                                                } else if (
                                                    !current.held && (change.position - holdFrom).getDistance() > slop
                                                ) {
                                                    holdAt = change.uptimeMillis
                                                    holdFrom = change.position
                                                    holdProgress.floatValue = 0f
                                                }
                                                current.copy(
                                                    locked = true,
                                                    selected = selected,
                                                    held = current.held && selected == current.selected
                                                )
                                            }
                                        }
                                    val moved =
                                        abs(change.position.y - down.position.y) > slop ||
                                            (
                                                change.uptimeMillis - down.uptimeMillis >= EDGE_FLING_MILLIS &&
                                                    (change.position - down.position).getDistance() > slop
                                                )
                                    if (!felt && (moved || next.letter != current.letter)) {
                                        felt = true
                                        AlisioHaptics.step(view)
                                    }
                                    current = next
                                    publish(next)
                                }
                            } finally {
                                holdProgress.floatValue = 0f
                                if (!keepPinned) session = null
                            }
                            if (fled) {
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                                return@awaitEachGesture
                            }
                            val app = current.selected?.let { list.getOrNull(current.letter)?.items?.getOrNull(it) }
                            val openMenu = menu
                            when {
                                released && current.held && app != null && openMenu != null -> {
                                    session = null
                                    openMenu(app)
                                }

                                open && app != null -> {
                                    session = null
                                    AlisioHaptics.done(view)
                                    launch(app)
                                }

                                // Tocar una letra y soltar en el borde fija el panel en el mismo sitio exacto.
                                released && !current.locked -> {
                                    val key = list[current.letter].letter
                                    if (wasPinned && !felt && wasPinnedLetter == key) {
                                        session = null
                                    } else {
                                        val pinned =
                                            TraceSession.Pinned(
                                                current.copy(locked = false, selected = null, held = false),
                                                key
                                            )
                                        session = pinned
                                        lastSession = pinned
                                        AlisioHaptics.select(view)
                                    }
                                }
                            }
                        } finally {
                            gestureActive = false
                        }
                    }
                }
        )
    }
}

/**
 * Las letras del índice. En reposo están en [rest]; durante un trazo (continuo o fijado) leen
 * [fingerY] en `graphicsLayer` para seguir al pulgar a 120 Hz sin recomponer.
 */
@Composable
private fun RailLetters(
    sections: List<AppSection<AppEntry>>,
    mode: TraceRail,
    rest: RestRail,
    labelStep: Int,
    trace: TraceState?,
    activeLetter: Int?,
    thread: TraceThread,
    railLeft: Float,
    letterBox: Dp,
    forceVisible: Boolean,
    ink: HomeInk?
) {
    val density = LocalDensity.current
    val box = with(density) { letterBox.toPx() }
    val dot = with(density) { DotSize.toPx() }
    val shift = with(density) { LensShift.toPx() }
    val reach = with(density) { ThreadReach.toPx() }
    val inset = with(density) { RailInset.toPx() }
    val center = railLeft + with(density) { TraceRailWidth.toPx() } / 2 - inset
    val spread = { thread.open.value }
    // Con una línea clara no se lee la apertura al componer: el índice se recompondría en cada fotograma.
    val inked = ink != null && ink.darkness > 0f
    val closed = if (inked) 1f - spread() else 0f
    val turn =
        remember(rest, density) {
            density.footerTurn(rest.bottom + with(density) { AlisioTokens.PlateGap.toPx() })
        }

    // Cada letra es clara u oscura según lo sea ya la línea a su altura: a medias no se leería.
    fun letterInk(index: Int): WallpaperInk {
        if (!inked) return WallpaperInk.Light
        val turned = rest.centerOf(index) > (turn.start + turn.endInclusive) / 2
        return if (turned) WallpaperInk.Light else ink.textAt(closed)
    }
    val always = mode == TraceRail.ALWAYS || forceVisible
    val alwaysAlpha by animateFloatAsState(
        targetValue = if (always) 1f else 0f,
        animationSpec =
            when {
                !LocalAnimationsOn.current -> snap()
                always -> AlisioMotion.standard()
                else -> AlisioMotion.exit()
            },
        label = "trace-rail-always"
    )
    val first = sections.indexOfFirst { it.letter != OTHER_SECTION }.coerceAtLeast(0)
    val labels = remember(rest, labelStep, first) { rest.labels(labelStep, first) }
    sections.forEachIndexed { index, section ->
        val labeled = index in labels

        fun y(): Float {
            val band = trace?.band ?: return rest.centerOf(index)
            val safeIndex = index.coerceIn(0, (band.count - 1).coerceAtLeast(0))
            return lerp(rest.centerOf(index), band.centerOf(safeIndex), spread())
        }

        fun lens(): Float {
            val current = trace ?: return 0f
            val focus =
                lerp(
                    current.band.positionAt(thread.fingerY.floatValue),
                    thread.lockedLetter.floatValue,
                    thread.lock.value
                )
            return max(0f, 1f - abs(index - focus) / LENS_REACH) * spread()
        }
        val letter = letterInk(index)
        // Con menos sitio se escriben menos letras: la que deja de escribirse se funde con su punto.
        val written by animateFloatAsState(if (labeled) 1f else 0f, AlisioMotion.standard(), label = "trace-letter")
        if (written < 1f && alwaysAlpha > 0f) {
            Box(
                Modifier
                    .offset { IntOffset((center - dot / 2).roundToInt(), (y() - dot / 2).roundToInt()) }
                    .size(DotSize)
                    .graphicsLayer { alpha = alwaysAlpha * (1f - written) * (1f - spread()) }
                    .background(letter.text, CircleShape)
            )
        }
        val active = activeLetter == index
        Box(
            Modifier
                .offset { IntOffset(railLeft.roundToInt(), (y() - box / 2).roundToInt()) }
                .size(TraceRailWidth, letterBox)
                .graphicsLayer {
                    val lens = lens()
                    translationX = -inset - shift * threadBend(y() - thread.at, reach) * thread.pull.value
                    scaleX = 1f + LENS_SCALE * lens
                    scaleY = scaleX
                    alpha = max(alwaysAlpha * written, spread())
                },
            contentAlignment = Alignment.Center
        ) {
            val style = AlisioTokens.RailLetter.onWallpaper(letter)
            Text(text = section.letter, style = if (active) style.copy(color = AlisioTokens.Accent) else style)
        }
    }
}

/**
 * Overlay unificado de Trazo: el mismo velo, la misma cabecera y la misma rejilla [TraceGrid] en
 * modo continuo y en panel fijado. Soltar sin elegir app solo activa toques y muestra el pie.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TraceOverlay(
    session: TraceSession,
    section: AppSection<AppEntry>,
    railLeft: Float,
    statusTop: Float,
    navBottom: Float,
    iconSize: Dp,
    hasMenu: Boolean,
    holdProgress: () -> Float,
    unread: Map<String, Int>,
    unreadNumber: Boolean,
    exiting: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onMenu: ((AppEntry) -> Unit)?,
    onClose: () -> Unit
) {
    val trace = session.state
    val isPinned = session is TraceSession.Pinned
    val grid = trace.grid
    val density = LocalDensity.current
    val selectedApp = trace.selected?.let(section.items::getOrNull)
    var lastSelectedApp by remember { mutableStateOf(selectedApp) }
    if (selectedApp != null) lastSelectedApp = selectedApp
    val top by animateFloatAsState(
        targetValue = grid.top,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.follow() else snap(),
        label = "trace-grid-top"
    )
    val headerEnd = with(density) { (railLeft - grid.right).toDp() } + TraceRailWidth
    var headerHeightPx by remember { mutableIntStateOf(with(density) { HeaderHeight.roundToPx() }) }
    val rise = with(density) { AlisioMotion.enterRise.roundToPx() }
    val ringAlpha by animateFloatAsState(
        targetValue = if (hasMenu && holdProgress() > 0f) 1f else 0f,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        label = "trace-hold-ring"
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(AlisioTokens.Scrim)
            .then(
                when {
                    exiting -> Modifier.blockInput()

                    isPinned -> Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )

                    else -> Modifier
                }
            )
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerHeightPx = it.height }
                    .offset { IntOffset(0, (top - headerHeightPx).roundToInt().coerceAtLeast(statusTop.roundToInt())) }
                    .heightIn(min = HeaderHeight)
                    .padding(start = AlisioTokens.Edge, end = headerEnd, bottom = GridGap),
            contentAlignment = Alignment.BottomEnd
        ) {
            Crossfade(
                targetState = selectedApp != null,
                animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
                label = "trace-header"
            ) { hasApp ->
                val shownApp = if (hasApp) selectedApp else lastSelectedApp
                if (hasApp && shownApp != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(
                                text = shownApp.label,
                                style = MaterialTheme.typography.headlineSmall,
                                color = AlisioTokens.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text =
                                    stringResource(
                                        when {
                                            trace.held -> R.string.trace_hint_options
                                            hasMenu -> R.string.trace_hint_hold
                                            else -> R.string.trace_hint_cancel
                                        }
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (trace.held) AlisioTokens.Accent else AlisioTokens.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.size(HeaderRingSize), contentAlignment = Alignment.Center) {
                            if (ringAlpha > 0f) {
                                Box(Modifier.graphicsLayer { alpha = ringAlpha }) {
                                    ProgressOutline(
                                        fraction = holdProgress(),
                                        size = HeaderRingSize,
                                        ringWidth = 2.5.dp
                                    )
                                }
                            }
                            AppIcon(shownApp.icon, HeaderIconSize)
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Bottom) {
                        Text(
                            text = section.letter,
                            style = AlisioTokens.Numeral,
                            color = AlisioTokens.Text,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text =
                                if (grid.overflow > 0 && !isPinned) {
                                    stringResource(R.string.trace_more_apps, grid.overflow)
                                } else {
                                    stringResource(
                                        when {
                                            isPinned && hasMenu -> R.string.trace_hint_pinned_hold
                                            isPinned -> R.string.trace_hint_pinned
                                            trace.locked -> R.string.trace_hint_cancel
                                            else -> R.string.trace_hint_slide
                                        }
                                    )
                                },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlisioTokens.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Cada letra anima en su propia geometría y con sus propias apps para que al cambiar no
        // desaparezcan de golpe las anteriores ni nazcan las nuevas en el sitio viejo.
        AnimatedContent(
            targetState = Triple(section.letter, grid, section.items),
            contentKey = { it.first },
            transitionSpec = {
                // La nueva espera a que casi se vaya la anterior: dos rejillas a la vez serían un revoltijo.
                (
                    fadeIn(tween(LETTER_IN_MS, delayMillis = LETTER_OUT_MS / 2)) togetherWith
                        fadeOut(tween(LETTER_OUT_MS))
                    ) using SizeTransform(clip = false)
            },
            label = "trace-letter-grid"
        ) { (letterKey, frameGrid, frameItems) ->
            val itemsToShow = if (isPinned) frameItems else frameItems.take(frameGrid.shown)
            val scrollState = rememberScrollState()
            val gridWidth = with(density) { (frameGrid.columns * frameGrid.cellWidth).toDp() }
            val gridHeight = with(density) { (frameGrid.rows * frameGrid.cellHeight).toDp() }
            val fullHeight = with(density) { frameGrid.fullContentHeight.toDp() }
            val cellWidthDp = with(density) { frameGrid.cellWidth.toDp() }
            val cellHeightDp = with(density) { frameGrid.cellHeight.toDp() }
            val menuLabel = stringResource(R.string.dock_app_menu)
            val frameTop = if (letterKey == section.letter) top else frameGrid.top

            // A toda la pantalla: al fundirse, la capa de cada letra recorta lo que se sale de su tamaño.
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .offset { IntOffset(frameGrid.left.roundToInt(), frameTop.roundToInt()) }
                        .size(gridWidth, gridHeight)
                        .then(
                            if (isPinned && frameGrid.overflow > 0) {
                                Modifier.verticalScroll(scrollState)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Box(Modifier.size(gridWidth, if (isPinned) fullHeight else gridHeight)) {
                        itemsToShow.forEachIndexed { index, app ->
                            key(letterKey, app.key.toString()) {
                                val selected = !isPinned && trace.selected == index
                                val count = unreadCountFor(listOf(app.component.packageName), unread)
                                val interactions = remember { MutableInteractionSource() }
                                // Lo elegido no lleva marca: se apartan las demás, y su nombre sale en la cabecera.
                                val cellAlpha by animateFloatAsState(
                                    targetValue = if (isPinned || trace.selected == null ||
                                        selected
                                    ) {
                                        1f
                                    } else {
                                        ASIDE_ALPHA
                                    },
                                    animationSpec = if (LocalAnimationsOn.current) AlisioMotion.standard() else snap(),
                                    label = "trace-cell"
                                )
                                val cellX = (frameGrid.totalCellLeft(index) - frameGrid.left).roundToInt()
                                val cellY = (frameGrid.totalCellTop(index) - frameGrid.top).roundToInt()
                                Box(
                                    modifier =
                                        Modifier
                                            .offset { IntOffset(cellX, cellY) }
                                            .size(cellWidthDp, cellHeightDp)
                                            .padding(2.dp)
                                            .graphicsLayer { alpha = cellAlpha }
                                            .then(
                                                if (isPinned) {
                                                    Modifier.combinedClickable(
                                                        interactionSource = interactions,
                                                        indication = null,
                                                        role = Role.Button,
                                                        onLongClickLabel = menuLabel.takeIf { onMenu != null },
                                                        onLongClick = onMenu?.let { { it(app) } },
                                                        onClick = { onLaunch(app) }
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(top = CellIconTop - 2.dp, start = 4.dp, end = 4.dp),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    DockIcon(
                                        label = app.label,
                                        showLabel = true,
                                        size = iconSize,
                                        unread = count > 0,
                                        unreadCount = count.takeIf { unreadNumber },
                                        iconModifier =
                                            if (isPinned) {
                                                Modifier.pressScale(interactions)
                                            } else {
                                                Modifier.pressScale(selected)
                                            },
                                        labelMaxLines = 2
                                    ) { AppIcon(app.icon, iconSize) }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isPinned,
            enter = fadeIn(AlisioMotion.standard()) + slideInVertically(AlisioMotion.move()) { rise },
            exit = fadeOut(AlisioMotion.exit()),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = AlisioTokens.Edge,
                        end = headerEnd,
                        bottom = with(density) { navBottom.toDp() } + FooterBottomGap
                    )
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (isPinned) Modifier else Modifier.blockInput())
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {},
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.trace_pinned_label,
                            section.items.size,
                            section.items.size
                        ),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = AlisioTokens.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                RoundIconButton(
                    icon = R.drawable.ic_close,
                    description = stringResource(R.string.trace_close),
                    tint = AlisioTokens.Text,
                    onClick = onClose
                )
            }
        }
    }
}
