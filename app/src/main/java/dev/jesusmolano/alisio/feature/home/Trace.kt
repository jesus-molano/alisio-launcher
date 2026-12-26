package dev.jesusmolano.alisio.feature.home

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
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
import dev.jesusmolano.alisio.core.trace.EDGE_FLING_MILLIS
import dev.jesusmolano.alisio.core.trace.RestRail
import dev.jesusmolano.alisio.core.trace.TraceBand
import dev.jesusmolano.alisio.core.trace.TraceGrid
import dev.jesusmolano.alisio.core.trace.TraceRail
import dev.jesusmolano.alisio.core.trace.isEdgeFling
import dev.jesusmolano.alisio.core.trace.traceColumns
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppSection
import dev.jesusmolano.alisio.data.apps.OTHER_SECTION
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.ProgressOutline
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.pressScale
import dev.jesusmolano.alisio.ui.components.selectedTile
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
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

private val CellIconTop = 12.dp
private val HeaderHeight = 104.dp
private val HeaderIconSize = 48.dp
private val HeaderRingSize = 62.dp
private val GridGap = 8.dp
private val GridMargin = 12.dp
private val CellWidthSpare = 28.dp
private val CellBottomSpare = 10.dp

// Lupa: la letra bajo el dedo crece hasta 1 + LENS_SCALE y sale LensShift hacia la izquierda.
private const val LENS_SCALE = 0.9f
private const val LENS_REACH = 2.5f
private val LensShift = 28.dp
private val LetterBox = 24.dp

@Composable
private fun railLetterBox(): Dp = with(LocalDensity.current) {
    maxOf(LetterBox, AlisioTokens.RailLetter.lineHeight.toDp())
}

@Composable
private fun labelMinPitch(): Dp = with(LocalDensity.current) {
    maxOf(LabelMinPitch, AlisioTokens.RailLetter.lineHeight.toDp())
}

private fun railGridGap(letterBox: Dp): Dp = LensShift + letterBox * (1 + LENS_SCALE) / 2 - TraceRailWidth / 2 + 4.dp

private val DotSize = 3.dp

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
 * Trazo: índice de letras en el borde derecho con doble modo:
 * 1. **Gesto continuo**: tocar letra, deslizar sobre sus apps y soltar para abrir (o quedarse quieto
 *    sobre una app para ver sus opciones, con anillo de progreso en la cabecera sin oclusión).
 * 2. **Panel fijado**: tocar una letra y soltar deja la rejilla desplazable y tocable abierta hasta
 *    elegir app, tocar fuera o volver atrás (así ninguna app se recorta ni exige gesto sostenido).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoxScope.Trace(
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
    closeSignal: Int = 0
) {
    if (sections.isEmpty() || mode == TraceRail.NEVER) return
    val view = LocalView.current
    val density = LocalDensity.current
    val insets = WindowInsets.systemBarsIgnoringVisibility
    val launch by rememberUpdatedState(onLaunch)
    val menu by rememberUpdatedState(onMenu)
    var trace by remember(sections) { mutableStateOf<TraceState?>(null) }
    var lastTrace by remember(sections) { mutableStateOf<TraceState?>(null) }
    var pinnedLetter by remember(sections) { mutableStateOf<Int?>(null) }
    var lastPinnedLetter by remember(sections) { mutableStateOf<Int?>(null) }
    val fingerY = remember { mutableFloatStateOf(0f) }
    val holdProgress = remember { mutableFloatStateOf(0f) }
    val active = trace != null || pinnedLetter != null

    LaunchedEffect(active) { onTracing(active) }
    LaunchedEffect(pinnedLetter) { if (pinnedLetter != null) lastPinnedLetter = pinnedLetter }
    LaunchedEffect(closeSignal) {
        if (closeSignal > 0) {
            trace = null
            pinnedLetter = null
        }
    }
    BackHandler(enabled = pinnedLetter != null) { pinnedLetter = null }

    val spread = remember { Animatable(0f) }
    LaunchedEffect(trace != null) {
        spread.animateTo(
            if (trace != null) 1f else 0f,
            if (trace != null) AlisioMotion.standard() else AlisioMotion.exit()
        )
    }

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
            remember(sections.size, height, railTop, railBottom, railTopLimit) {
                RestRail.place(
                    count = sections.size,
                    softTop = px.of(railTop),
                    hardTop = px.of(railTopLimit),
                    bottom = height - px.of(railBottom),
                    reachTop = height * REACH_FRACTION,
                    maxPitch = px.of(RestMaxPitch),
                    minPitch = px.of(RestMinPitch)
                )
            }
        val labelStep = rest.labelStep(px.of(labelPitch))

        AnimatedVisibility(
            visible = trace != null,
            enter = fadeIn(AlisioMotion.fast()),
            exit = fadeOut(AlisioMotion.exit())
        ) {
            lastTrace?.let { current ->
                sections.getOrNull(current.letter)?.let { section ->
                    TraceOverlay(
                        trace = current,
                        section = section,
                        railLeft = railLeft,
                        iconSize = iconSize,
                        hasMenu = menu != null,
                        holdProgress = { holdProgress.floatValue },
                        unread = unread,
                        unreadNumber = unreadNumber
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = trace == null && pinnedLetter != null,
            enter = fadeIn(AlisioMotion.fast()),
            exit = fadeOut(AlisioMotion.exit())
        ) {
            val index = lastPinnedLetter ?: return@AnimatedVisibility
            val section = sections.getOrNull(index) ?: return@AnimatedVisibility
            val gridRight = with(density) { (railLeft - gridGap.toPx()).toDp() }
            PinnedTracePanel(
                section = section,
                topInset = with(density) { statusTop.toDp() },
                bottomInset = with(density) { navBottom.toDp() },
                endClearance = maxWidth - gridRight,
                iconSize = iconSize,
                cellWidth = cellWidth,
                unread = unread,
                unreadNumber = unreadNumber,
                onLaunch = { app ->
                    pinnedLetter = null
                    launch(app)
                },
                onMenu = menu?.let { openMenu ->
                    { app ->
                        pinnedLetter = null
                        openMenu(app)
                    }
                },
                onClose = { pinnedLetter = null }
            )
        }

        RailLetters(
            sections = sections,
            mode = mode,
            rest = rest,
            labelStep = labelStep,
            trace = lastTrace,
            activeLetter = trace?.letter ?: pinnedLetter,
            fingerY = fingerY,
            spread = { spread.value },
            railLeft = railLeft,
            letterBox = letterBox,
            forceVisible = pinnedLetter != null
        )

        val dead = px.of(DeadZone)
        val zoneTop = rest.top - dead
        val railDescription = stringResource(R.string.trace_rail_description)
        val openZones = stringResource(R.string.trace_open_zones)
        Box(
            Modifier
                .offset { IntOffset(railLeft.roundToInt(), zoneTop.roundToInt()) }
                .size(TraceRailWidth, with(density) { (rest.bottom - rest.top + 2 * dead).toDp() })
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
                .pointerInput(sections, rest, height, width, statusTop, navBottom, gridGap, cellWidth, cellHeight) {
                    val bandMinTop = statusTop + BandTopGap.toPx()
                    val bandMaxBottom = max(height - navBottom - BandBottomGap.toPx(), rest.bottom)
                    val reachTopPx = (height * REACH_FRACTION).coerceAtLeast(bandMinTop)
                    val minReachPitchPx = MinReachPitch.toPx()
                    val gridRight = railLeft - gridGap.toPx()
                    val gridMinTop = statusTop + HeaderHeight.toPx()
                    val gridMaxBottom = height - navBottom - GridGap.toPx() * 2
                    val cellWidthPx = cellWidth.toPx()
                    val cellHeightPx = cellHeight.toPx()
                    val lock = LockDistance.toPx()

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.isConsumed || pressedFingers() > 1) return@awaitEachGesture
                        down.consume()
                        val startY = down.position.y + zoneTop
                        if (startY < rest.top || startY > rest.bottom) {
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                            return@awaitEachGesture
                        }
                        val anchor = rest.letterAt(startY)
                        val band =
                            TraceBand(
                                count = sections.size,
                                anchor = anchor,
                                anchorY = startY,
                                minTop = bandMinTop,
                                maxBottom = bandMaxBottom,
                                maxPitch = BandMaxPitch.toPx(),
                                reachTop = reachTopPx,
                                minReachPitch = minReachPitchPx
                            )

                        fun gridFor(letter: Int) = TraceGrid(
                            count = sections[letter].items.size,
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
                            trace = state
                            lastTrace = state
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
                        val wasPinned = pinnedLetter != null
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
                                val y = change.position.y + zoneTop
                                fingerY.floatValue = y
                                if (x >= railLeft) {
                                    if (!left) verticalTravel = max(verticalTravel, abs(y - startY))
                                } else if (!left) {
                                    left = true
                                    if (isEdgeFling(change.uptimeMillis - down.uptimeMillis, verticalTravel, slop)) {
                                        fled = true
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
                                                grid = if (letter != current.letter) gridFor(letter) else current.grid,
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
                            trace = null
                        }
                        if (fled) {
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                            if (edgeFlingPins) {
                                pinnedLetter = current.letter
                                AlisioHaptics.select(view)
                            }
                            return@awaitEachGesture
                        }
                        val app = current.selected?.let { sections.getOrNull(current.letter)?.items?.getOrNull(it) }
                        val openMenu = menu
                        when {
                            released && current.held && app != null && openMenu != null -> {
                                pinnedLetter = null
                                openMenu(app)
                            }

                            open && app != null -> {
                                pinnedLetter = null
                                AlisioHaptics.done(view)
                                launch(app)
                            }

                            // Tocar una letra y soltar en el borde deja el panel fijado (en vez de cancelar).
                            released && !current.locked -> {
                                pinnedLetter =
                                    if (wasPinned && !felt && pinnedLetter == current.letter) null else current.letter
                                if (pinnedLetter != null) AlisioHaptics.select(view)
                            }
                        }
                    }
                }
        )
    }
}

/**
 * Las letras del índice. En reposo están en [rest]; durante un trazo leen [fingerY] directamente en
 * `graphicsLayer` para seguir al pulgar a 120 Hz sin recomponer.
 */
@Composable
private fun RailLetters(
    sections: List<AppSection<AppEntry>>,
    mode: TraceRail,
    rest: RestRail,
    labelStep: Int,
    trace: TraceState?,
    activeLetter: Int?,
    fingerY: MutableFloatState,
    spread: () -> Float,
    railLeft: Float,
    letterBox: Dp,
    forceVisible: Boolean
) {
    val density = LocalDensity.current
    val box = with(density) { letterBox.toPx() }
    val dot = with(density) { DotSize.toPx() }
    val shift = with(density) { LensShift.toPx() }
    val center = railLeft + with(density) { TraceRailWidth.toPx() } / 2
    val style = AlisioTokens.RailLetter.onWallpaper()
    val always = mode == TraceRail.ALWAYS || forceVisible
    val first = sections.indexOfFirst { it.letter != OTHER_SECTION }.coerceAtLeast(0)
    val labels = remember(rest, labelStep, first) { rest.labels(labelStep, first) }
    sections.forEachIndexed { index, section ->
        val labeled = index in labels

        fun y(): Float {
            val band = trace?.band ?: return rest.centerOf(index)
            return lerp(rest.centerOf(index), band.centerOf(index), spread())
        }

        fun lens(): Float {
            val current = trace ?: return 0f
            val focus =
                if (current.locked) current.letter.toFloat() else current.band.positionAt(fingerY.floatValue)
            return max(0f, 1f - abs(index - focus) / LENS_REACH) * spread()
        }
        if (always && !labeled) {
            Box(
                Modifier
                    .offset { IntOffset((center - dot / 2).roundToInt(), (y() - dot / 2).roundToInt()) }
                    .size(DotSize)
                    .graphicsLayer { alpha = 1f - spread() }
                    .background(AlisioTokens.Text, CircleShape)
            )
        }
        val active = activeLetter == index
        Box(
            Modifier
                .offset { IntOffset(railLeft.roundToInt(), (y() - box / 2).roundToInt()) }
                .size(TraceRailWidth, letterBox)
                .graphicsLayer {
                    val lens = lens()
                    translationX = -shift * lens
                    scaleX = 1f + LENS_SCALE * lens
                    scaleY = scaleX
                    alpha = if (always && labeled) 1f else spread()
                },
            contentAlignment = Alignment.Center
        ) {
            Text(text = section.letter, style = if (active) style.copy(color = AlisioTokens.Accent) else style)
        }
    }
}

/**
 * Muestra del índice derecho para Ajustes → Gestos → Trazo.
 */
@Composable
internal fun TraceRailSample(letters: List<String>, mode: TraceRail, modifier: Modifier = Modifier) {
    val style = AlisioTokens.RailLetter.onWallpaper()
    val middle = letters.size / 2
    val letterBox = railLetterBox()
    Column(
        modifier.size(TraceRailWidth, letterBox * letters.size),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        letters.forEachIndexed { index, letter ->
            val lens = if (mode == TraceRail.EDGE) max(0f, 1f - abs(index - middle) / LENS_REACH) else 0f
            Box(
                Modifier
                    .size(TraceRailWidth, letterBox)
                    .graphicsLayer {
                        translationX = -LensShift.toPx() * lens
                        scaleX = 1f + LENS_SCALE * lens
                        scaleY = scaleX
                        alpha =
                            when (mode) {
                                TraceRail.ALWAYS -> 1f
                                TraceRail.EDGE -> max(0.3f, 1f - abs(index - middle) / letters.size.toFloat() * 2)
                                TraceRail.NEVER -> 0f
                            }
                    },
                contentAlignment = Alignment.Center
            ) {
                val active = mode == TraceRail.EDGE && index == middle
                Text(text = letter, style = if (active) style.copy(color = AlisioTokens.Accent) else style)
            }
        }
    }
}

/**
 * Lo que se ve durante un trazo continuo: scrim oscuro (92 %), cabecera siempre legible (al elegir
 * app enseña su icono y nombre grandes con el arco de mantener pulsado) y rejilla instantánea sin
 * parpadeo al cambiar de letra.
 */
@Composable
private fun TraceOverlay(
    trace: TraceState,
    section: AppSection<AppEntry>,
    railLeft: Float,
    iconSize: Dp,
    hasMenu: Boolean,
    holdProgress: () -> Float,
    unread: Map<String, Int>,
    unreadNumber: Boolean
) {
    val grid = trace.grid
    val density = LocalDensity.current
    val selectedApp = trace.selected?.let(section.items::getOrNull)
    val top by animateFloatAsState(grid.top, AlisioMotion.follow(), label = "trace-grid")
    val headerEnd = with(density) { (railLeft - grid.right).toDp() } + TraceRailWidth
    var headerHeightPx by remember { mutableIntStateOf(with(density) { HeaderHeight.roundToPx() }) }
    Box(Modifier.fillMaxSize().background(AlisioTokens.Scrim)) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerHeightPx = it.height }
                    .offset { IntOffset(0, (top - headerHeightPx).roundToInt().coerceAtLeast(0)) }
                    .heightIn(min = HeaderHeight)
                    .padding(start = AlisioTokens.Edge, end = headerEnd, bottom = GridGap),
            contentAlignment = Alignment.BottomEnd
        ) {
            if (selectedApp != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text(
                            text = selectedApp.label,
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
                        val ring = holdProgress()
                        if (hasMenu && ring > 0f) {
                            ProgressOutline(fraction = ring, size = HeaderRingSize, ringWidth = 2.5.dp)
                        }
                        AppIcon(selectedApp.icon, HeaderIconSize)
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Bottom) {
                    Text(text = section.letter, style = AlisioTokens.Numeral, color = AlisioTokens.Text)
                    Text(
                        text =
                            if (grid.overflow > 0) {
                                stringResource(R.string.trace_more_apps, grid.overflow)
                            } else {
                                stringResource(
                                    if (trace.locked) R.string.trace_hint_cancel else R.string.trace_hint_slide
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
        GridCells(trace, section, top, iconSize, unread, unreadNumber)
    }
}

@Composable
private fun GridCells(
    trace: TraceState,
    section: AppSection<AppEntry>,
    top: Float,
    iconSize: Dp,
    unread: Map<String, Int>,
    unreadNumber: Boolean
) {
    val grid = trace.grid
    val density = LocalDensity.current
    val cellWidth = with(density) { grid.cellWidth.toDp() }
    val cellHeight = with(density) { grid.cellHeight.toDp() }
    section.items.take(grid.shown).forEachIndexed { index, app ->
        val selected = trace.selected == index
        val count = unreadCountFor(listOf(app.component.packageName), unread)
        Box(
            modifier =
                Modifier
                    .offset {
                        IntOffset(
                            grid.cellLeft(index).roundToInt(),
                            (grid.cellTop(index) - grid.top + top).roundToInt()
                        )
                    }
                    .size(cellWidth, cellHeight)
                    .padding(2.dp)
                    .selectedTile(selected, AlisioTokens.RowShape)
                    .padding(top = CellIconTop - 2.dp, start = 4.dp, end = 4.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            DockIcon(
                label = app.label,
                showLabel = true,
                size = iconSize,
                unread = count > 0,
                unreadCount = count.takeIf { unreadNumber },
                iconModifier = Modifier.pressScale(selected),
                labelMaxLines = 2
            ) { AppIcon(app.icon, iconSize) }
        }
    }
}

/**
 * Panel fijado al tocar una letra en el índice: todas sus apps en un `LazyVerticalGrid` desplazable
 * y tocable (cero recortes), con cierre al tocar fuera, «Cerrar» o atrás.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedTracePanel(
    section: AppSection<AppEntry>,
    topInset: Dp,
    bottomInset: Dp,
    endClearance: Dp,
    iconSize: Dp,
    cellWidth: Dp,
    unread: Map<String, Int>,
    unreadNumber: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onMenu: ((AppEntry) -> Unit)?,
    onClose: () -> Unit
) {
    val menuLabel = stringResource(R.string.dock_app_menu)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(AlisioTokens.Scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .padding(
                top = topInset + 20.dp,
                bottom = bottomInset + 16.dp,
                start = AlisioTokens.Edge,
                end = endClearance
            )
    ) {
        val maxCols = (maxWidth / cellWidth).toInt().coerceAtLeast(1)
        val columns = traceColumns(section.items.size, maxCols)
        val gridWidth = (cellWidth * columns + 8.dp * (columns - 1)).coerceAtMost(maxWidth)
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomEnd) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Text(
                        text = section.letter,
                        style = AlisioTokens.Numeral,
                        color = AlisioTokens.Text,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.width(gridWidth).weight(1f, fill = false),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(section.items, key = { it.key.toString() }) { app ->
                            val count = unreadCountFor(listOf(app.component.packageName), unread)
                            Box(
                                Modifier
                                    .combinedClickable(
                                        role = Role.Button,
                                        onLongClickLabel = menuLabel.takeIf { onMenu != null },
                                        onLongClick = onMenu?.let { { it(app) } },
                                        onClick = { onLaunch(app) }
                                    )
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                DockIcon(
                                    label = app.label,
                                    showLabel = true,
                                    size = iconSize,
                                    unread = count > 0,
                                    unreadCount = count.takeIf { unreadNumber },
                                    labelMaxLines = 2
                                ) { AppIcon(app.icon, iconSize) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(AlisioTokens.Surface, AlisioTokens.RowShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.trace_pinned_label,
                            section.items.size,
                            section.letter,
                            section.items.size
                        ),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = AlisioTokens.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                TextAction(
                    text = stringResource(R.string.trace_close),
                    onClick = onClose
                )
            }
        }
    }
}
