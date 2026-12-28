package dev.jesusmolano.alisio.feature.wallpaper

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.wallpaper.WallpaperFrame
import dev.jesusmolano.alisio.core.wallpaper.WallpaperGeometry
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.ClockBlock
import dev.jesusmolano.alisio.feature.home.FooterVeil
import dev.jesusmolano.alisio.feature.home.HomeThread
import dev.jesusmolano.alisio.feature.home.HomeThreadScene
import dev.jesusmolano.alisio.feature.home.RailClearance
import dev.jesusmolano.alisio.feature.home.ThreadBeyond
import dev.jesusmolano.alisio.feature.home.rememberHomeInk
import dev.jesusmolano.alisio.ui.components.ClockFigure
import dev.jesusmolano.alisio.ui.components.DarkStatusIcons
import dev.jesusmolano.alisio.ui.components.FooterBottom
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.ThreadEdge
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.stableSystemBars
import dev.jesusmolano.alisio.ui.components.wallpaperVeil
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAccent
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.WallpaperInk
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// Lo que recorre la imagen, en partes de pantalla, y lo que se amplía con cada acción de TalkBack.
private const val ACTION_STEP = 0.2f
private const val ACTION_ZOOM = 1.25f

// Una foto del teléfono se abre antes que esto: sin la espera, el aviso saldría un instante.
private const val OPENING_NOTICE_MILLIS = 600L

/**
 * Encuadrar el fondo de pantalla: la foto a pantalla completa bajo el velo, la hora y la línea del
 * Inicio, puestas donde van a quedar. Se arrastra y se pellizca; siempre cubre la pantalla y se pone justo
 * lo que se ve. Lo de abajo, que en el Inicio son el dock y la búsqueda, aquí son las dos salidas.
 */
@Composable
internal fun WallpaperFrameScreen(state: WallpaperFrameState, prefs: Prefs, viewModel: WallpaperFrameViewModel) {
    val density = LocalDensity.current
    val pane = stringResource(R.string.wallpaper_frame_pane)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(AlisioTokens.Background)
            // Los toques no llegan a lo de debajo, tampoco antes de abrirse la foto.
            .pointerInput(Unit) {}
            .semantics { paneTitle = pane }
    ) {
        val screenWidth = constraints.maxWidth
        val screenHeight = constraints.maxHeight
        // También con el paso: la misma foto elegida otra vez mientras esto se cierra hay que volver a abrirla.
        LaunchedEffect(state.uri, state.step, screenWidth, screenHeight) {
            viewModel.load(screenWidth, screenHeight)
        }
        val photo = state.photo
        val geometry =
            remember(photo, screenWidth, screenHeight) {
                photo?.geometry?.takeIf { screenWidth > 0 && screenHeight > 0 }
                    ?.copy(screenWidth = screenWidth, screenHeight = screenHeight)
            }
        val ink = rememberHomeInk(prefs, LocalAccent.current)
        DarkStatusIcons(on = ink.isDark && photo != null)

        if (photo != null && geometry != null) {
            FramedPhoto(remember(photo) { photo.bitmap.asImageBitmap() }, geometry, viewModel)
        }

        // Desde aquí, encima de la foto y sin tocarla: la hora y la línea dejan pasar los dedos.
        val bars = stableSystemBars().asPaddingValues()
        val clockTop = bars.calculateTopPadding() + AlisioTokens.ClockTop
        val lift = if (prefs.showSearchPill) bars.calculateBottomPadding() + FooterBottom else -ThreadBeyond
        var footerPx by remember { mutableIntStateOf(0) }
        val footerTop = { (screenHeight - footerPx).toFloat() }
        Box(
            Modifier
                .matchParentSize()
                .wallpaperVeil(prefs.wallpaperDim.factor, photo?.light == true, clear = { ink.darkness })
        )
        FooterVeil(top = footerTop, color = AlisioTokens.footerVeil(prefs.plateOpacity))
        val figure = remember { ClockFigure() }
        Box(
            Modifier
                .clearAndSetSemantics {}
                .padding(top = clockTop, start = AlisioTokens.Edge, end = AlisioTokens.Edge + RailClearance)
        ) {
            ClockBlock(prefs, rememberNow(), ink, pieces = emptyList(), figure = figure)
        }
        HomeThread(
            HomeThreadScene(
                figure = figure,
                ink = ink,
                clockOrigin = { with(density) { Offset(AlisioTokens.Edge.toPx(), clockTop.toPx()) } },
                searchY = { screenHeight - with(density) { lift.toPx() } },
                footerTop = footerTop
            )
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { footerPx = it.height }
                // El texto de «Cancelar» cae en el filo, y el botón deja el mismo aire a los dos lados de la esquina.
                .padding(start = AlisioTokens.Outset, end = AlisioTokens.Edge)
                .padding(bottom = bars.calculateBottomPadding() + FooterBottom + (AlisioTokens.Edge - ThreadEdge)),
            verticalArrangement = Arrangement.spacedBy(AlisioTokens.PlateGap)
        ) {
            FrameNotice(state.step)
            Row(
                horizontalArrangement = Arrangement.spacedBy(AlisioTokens.InlineGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextAction(
                    stringResource(R.string.wallpaper_frame_cancel),
                    onClick = viewModel::close,
                    plain = true,
                    enabled = state.step != WallpaperFrameStep.SETTING
                )
                PrimaryButton(
                    stringResource(R.string.wallpaper_frame_set),
                    onClick = { geometry?.let(viewModel::set) },
                    modifier = Modifier.weight(1f),
                    enabled = geometry != null && state.step.movable
                )
            }
        }
    }
}

@Composable
private fun FramedPhoto(image: ImageBitmap, geometry: WallpaperGeometry, viewModel: WallpaperFrameViewModel) {
    val animationsOn = LocalAnimationsOn.current
    var arrived by remember(image) { mutableStateOf(!animationsOn) }
    LaunchedEffect(image) { arrived = true }
    val alpha =
        animateFloatAsState(
            if (arrived) 1f else 0f,
            if (animationsOn) AlisioMotion.standard() else snap(),
            label = "framed-photo"
        )
    val shape by rememberUpdatedState(geometry)
    val description = stringResource(R.string.wallpaper_frame_photo)
    // En enteros y derivado: arrastrar no rehace la semántica en cada fotograma.
    val spoken by remember {
        derivedStateOf {
            val frame = shape.settle(viewModel.frame)
            Triple(frame.zoom.percent(), frame.centerX.percent(), frame.centerY.percent())
        }
    }
    val (zoom, across, down) = spoken
    val stateText = stringResource(R.string.wallpaper_frame_state, zoom, across, down)
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { focus, pan, zoomBy, _ ->
                    viewModel.move(shape.drag(viewModel.frame, pan.x, pan.y, zoomBy, focus.x, focus.y))
                }
            }
            .semantics {
                contentDescription = description
                stateDescription = stateText
            }
            .frameActions(viewModel) { shape }
    ) {
        val place = shape.place(viewModel.frame)
        withTransform({
            translate(place.left, place.top)
            scale(place.width / image.width, place.height / image.height, pivot = Offset.Zero)
        }) {
            drawImage(image, alpha = alpha.value)
        }
    }
}

private fun Float.percent(): Int = (this * 100).roundToInt()

/** Lo mismo que hacen los dedos, para TalkBack: una acción que ya no puede mover nada no se dice hecha. */
@Composable
private fun Modifier.frameActions(viewModel: WallpaperFrameViewModel, geometry: () -> WallpaperGeometry): Modifier {
    fun action(label: String, to: WallpaperGeometry.(WallpaperFrame) -> WallpaperFrame) =
        CustomAccessibilityAction(label) {
            val before = viewModel.frame
            viewModel.move(geometry().to(before))
            viewModel.frame != before
        }
    val actions =
        listOf(
            action(stringResource(R.string.wallpaper_frame_zoom_in)) { drag(it, 0f, 0f, zoomBy = ACTION_ZOOM) },
            action(stringResource(R.string.wallpaper_frame_zoom_out)) { drag(it, 0f, 0f, zoomBy = 1f / ACTION_ZOOM) },
            action(stringResource(R.string.wallpaper_frame_left)) { drag(it, screenWidth * ACTION_STEP, 0f) },
            action(stringResource(R.string.wallpaper_frame_right)) { drag(it, -screenWidth * ACTION_STEP, 0f) },
            action(stringResource(R.string.wallpaper_frame_up)) { drag(it, 0f, screenHeight * ACTION_STEP) },
            action(stringResource(R.string.wallpaper_frame_down)) { drag(it, 0f, -screenHeight * ACTION_STEP) },
            action(stringResource(R.string.wallpaper_frame_reset)) { WallpaperFrame() }
        )
    return semantics { customActions = actions }
}

/** Un renglón sobre los botones: cómo se encuadra o qué está pasando. Su sitio no cambia de alto. */
@Composable
private fun FrameNotice(step: WallpaperFrameStep) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(step) {
        slow = false
        if (step == WallpaperFrameStep.OPENING) {
            delay(OPENING_NOTICE_MILLIS)
            slow = true
        }
    }
    val text =
        when (step) {
            WallpaperFrameStep.OPENING -> R.string.wallpaper_frame_opening.takeIf { slow }
            WallpaperFrameStep.OPEN_FAILED -> R.string.wallpaper_frame_open_failed
            WallpaperFrameStep.READY -> R.string.wallpaper_frame_hint
            WallpaperFrameStep.SETTING -> R.string.wallpaper_frame_setting
            WallpaperFrameStep.SET_FAILED -> R.string.wallpaper_failed
        }
    AnimatedContent(
        targetState = text,
        transitionSpec = { AlisioMotion.contentChange() },
        modifier = Modifier.fillMaxWidth().padding(start = AlisioTokens.Outset).semantics {
            liveRegion =
                LiveRegionMode.Polite
        },
        label = "frame-notice"
    ) { shown ->
        Text(
            text = shown?.let { stringResource(it) }.orEmpty(),
            style = MaterialTheme.typography.bodyMedium.onWallpaper(WallpaperInk.Light),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
