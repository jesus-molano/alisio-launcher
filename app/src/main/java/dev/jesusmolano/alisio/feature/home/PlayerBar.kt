package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animate
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.media.trackProgress
import dev.jesusmolano.alisio.data.media.NowPlaying
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.rememberTicker
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.floatingPlate
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val PlayerMinHeight = 68.dp
private val CompactCoverSize = 36.dp
private val CoverShape = RoundedCornerShape(10.dp)
private val PlayerIconSize = 26.dp
private val ProgressHeight = 2.dp
private const val PROGRESS_TICK_MS = 1_000L

// Recorrido en horizontal a partir del cual soltar aparta el reproductor.
private val HideDrag = 96.dp

// Lo de lado que tiene que ser el arrastre, frente a lo vertical, para que la placa se lo quede.
private const val SIDEWAYS_RATIO = 2f

/**
 * Reproductor del Inicio: una placa con la carátula, el título, la app y dos botones. Tocar fuera de
 * los botones abre la app que suena. Mismo material y mismo ancho que Ahora y la píldora.
 *
 * @param appIcon icono de la app, para cuando la sesión no trae carátula.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlayerBar(
    player: NowPlaying,
    appIcon: Bitmap?,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
    onAudioOutput: (() -> Unit)? = null,
    visible: Boolean = true
) {
    val shape = AlisioTokens.CardShape
    val hideLabel = stringResource(R.string.player_hide)
    val audioOutputLabel = stringResource(R.string.player_audio_output)
    // Lo que la placa se ha movido tras el dedo; al soltar vuelve a su sitio o se va.
    var slidePx by remember { mutableFloatStateOf(0f) }
    var slideJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val hide by rememberUpdatedState(onHide)
    // Al pulsar «Deshacer» mientras salía hacia el borde, la placa vuelve desde ahí.
    LaunchedEffect(visible) {
        if (visible && slidePx != 0f) {
            slideJob?.cancel()
            animate(slidePx, 0f, animationSpec = AlisioMotion.follow()) { v, _ -> slidePx = v }
        }
    }
    val compact = LocalHomePlate.current.compact
    val vertical = if (compact) AlisioTokens.TightGap else AlisioTokens.ControlPadding
    val coverSize = if (compact) CompactCoverSize else AlisioTokens.IconSlot
    val minHeight = if (compact) AlisioTokens.PlateMinHeightCompact else PlayerMinHeight
    val density = LocalDensity.current
    val config = LocalViewConfiguration.current
    val exitDistancePx = LocalWindowInfo.current.containerSize.width.toFloat().coerceAtLeast(
        with(density) {
            HideDrag.toPx() *
                3f
        }
    )
    val hasProgress = player.durationMillis != null && player.durationMillis > 0L && player.positionMillis >= 0L
    val ticker = rememberTicker(PROGRESS_TICK_MS, active = player.playing && hasProgress)
    val progress =
        if (hasProgress) {
            trackProgress(
                position = player.positionMillis,
                positionAt = player.positionAt,
                speed = player.speed,
                duration = player.durationMillis,
                playing = player.playing,
                now = ticker
            )
        } else {
            null
        }
    val progressState by rememberUpdatedState(progress)
    val accent = AlisioTokens.Accent
    val track = AlisioTokens.TextSecondary.copy(alpha = 0.16f)

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = minHeight)
                // Deslizarla a un lado la aparta y pausa lo que suena (HomeViewModel.hidePlayer): una
                // sesión en pausa puede quedarse horas en el Inicio, y la música puesta sin abrir la app
                // no se puede cerrar desde Recientes.
                .pointerInput(config, density) {
                    val hideAt = HideDrag.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Solo un arrastre claramente de lado es suyo: un pulgar que sube en diagonal
                        // desde la placa quiere la barra, y ese gesto es del Inicio.
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed || change.isConsumed) return@awaitEachGesture
                            val moved = change.position - down.position
                            if (moved.getDistance() <= viewConfiguration.touchSlop) continue
                            if (abs(moved.x) < SIDEWAYS_RATIO * abs(moved.y)) return@awaitEachGesture
                            slideJob?.cancel()
                            change.consume()
                            break
                        }
                        var offset = slidePx
                        var finished = false
                        var dismissing = false
                        try {
                            // `horizontalDrag` da `false` si el gesto se cancela: entonces no se aparta.
                            finished =
                                horizontalDrag(down.id) { change ->
                                    offset += change.positionChange().x
                                    slidePx = offset
                                    change.consume()
                                }
                            val cancelled = SystemCancel.at >= down.uptimeMillis
                            dismissing = finished && !cancelled && abs(offset) >= hideAt
                        } finally {
                            slideJob?.cancel()
                            slideJob =
                                scope.launch {
                                    if (dismissing) {
                                        val edge = if (offset >= 0f) exitDistancePx else -exitDistancePx
                                        animate(slidePx, edge, animationSpec = AlisioMotion.exit()) { v, _ ->
                                            slidePx = v
                                        }
                                        hide()
                                    } else {
                                        animate(slidePx, 0f, animationSpec = AlisioMotion.follow()) { v, _ ->
                                            slidePx = v
                                        }
                                    }
                                }
                        }
                    }
                }
                .graphicsLayer {
                    translationX = slidePx
                    // Se desvanece según se aleja: al pasar el umbral ya casi no está.
                    alpha = (1f - abs(slidePx) / (2 * HideDrag.toPx())).coerceIn(0f, 1f)
                }
                .floatingPlate(shape, LocalHomePlate.current.fill)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.player_open, player.appLabel),
                    onClick = onOpen,
                    onLongClickLabel = audioOutputLabel.takeIf { onAudioOutput != null },
                    onLongClick = onAudioOutput
                )
                // El gesto no existe para TalkBack: apartar el reproductor y cambiar de salida van como acciones.
                .semantics {
                    customActions =
                        listOfNotNull(
                            CustomAccessibilityAction(hideLabel) {
                                hide()
                                true
                            },
                            onAudioOutput?.let { switchAudio ->
                                CustomAccessibilityAction(audioOutputLabel) {
                                    switchAudio()
                                    true
                                }
                            }
                        )
                },
        verticalAlignment = Alignment.CenterVertically
    ) {
        // En el filo y del tamaño de los iconos de las otras filas: las tres se leen como una lista.
        Spacer(Modifier.width(AlisioTokens.Outset))
        Cover(player.art, appIcon, coverSize)
        Spacer(Modifier.width(AlisioTokens.IconGap - AlisioTokens.Outset))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = AlisioTokens.Outset, end = 4.dp, top = vertical, bottom = vertical),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val subtitle =
                    player.artist?.let {
                        stringResource(R.string.player_subtitle, it, player.appLabel)
                    } ?: player.appLabel
                // Compacta: la app sigue al título en la misma línea, como el motivo en Ahora.
                if (compact) {
                    Row(
                        Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(AlisioTokens.ControlPadding)
                    ) {
                        PlayerText(player.title, subtitle, Modifier.weight(1f, fill = false).alignByBaseline())
                    }
                } else {
                    Column(Modifier.weight(1f)) { PlayerText(player.title, subtitle, Modifier) }
                }
                Crossfade(
                    targetState = player.playing,
                    animationSpec = AlisioMotion.fast(),
                    label = "player-toggle"
                ) { playing ->
                    RoundIconButton(
                        icon = if (playing) R.drawable.ic_pause else R.drawable.ic_play,
                        description = stringResource(if (playing) R.string.player_pause else R.string.player_play),
                        tint = AlisioTokens.Text,
                        onClick = onToggle,
                        iconSize = PlayerIconSize
                    )
                }
                if (player.canSkip) {
                    RoundIconButton(
                        icon = R.drawable.ic_skip_next,
                        description = stringResource(R.string.player_next),
                        tint = LocalHomePlate.current.secondary,
                        onClick = onNext,
                        iconSize = PlayerIconSize
                    )
                }
            }
            // La pista empieza donde el título: es la línea en la que se apoya la canción.
            if (hasProgress) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = AlisioTokens.Outset, end = 16.dp, bottom = 0.dp)
                        .height(ProgressHeight)
                        .drawBehind {
                            val radius = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(track, cornerRadius = radius)
                            val fraction = progressState ?: return@drawBehind
                            if (fraction > 0f) {
                                drawRoundRect(
                                    color = accent,
                                    size = Size(size.width * fraction.coerceIn(0f, 1f), size.height),
                                    cornerRadius = radius
                                )
                            }
                        }
                )
            }
        }
    }
}

/** El título y la línea de la app, en columna o en fila según quien llama; [modifier] va en los dos. */
@Composable
private fun PlayerText(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Crossfade(targetState = title, animationSpec = AlisioMotion.fast(), modifier = modifier, label = "player-title") {
        Text(
            text = it,
            style = MaterialTheme.typography.titleMedium,
            color = AlisioTokens.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    Crossfade(
        targetState = subtitle,
        animationSpec = AlisioMotion.fast(),
        modifier = modifier,
        label = "player-subtitle"
    ) {
        Text(
            text = it,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalHomePlate.current.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private sealed interface CoverArt {
    data class Art(val bitmap: Bitmap) : CoverArt

    data class Icon(val bitmap: Bitmap) : CoverArt

    data object None : CoverArt
}

@Composable
private fun Cover(art: Bitmap?, appIcon: Bitmap?, size: Dp) {
    val cover =
        when {
            art != null -> CoverArt.Art(art)
            appIcon != null -> CoverArt.Icon(appIcon)
            else -> CoverArt.None
        }
    Crossfade(
        targetState = cover,
        animationSpec = AlisioMotion.fast(),
        modifier = Modifier.size(size).clip(CoverShape),
        label = "player-cover"
    ) { current ->
        when (current) {
            is CoverArt.Art ->
                Box(Modifier.size(size)) {
                    Image(
                        bitmap = remember(current.bitmap) { current.bitmap.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }

            is CoverArt.Icon ->
                Box(
                    Modifier.size(size),
                    contentAlignment = Alignment.Center
                ) { AppIcon(current.bitmap, size) }

            CoverArt.None ->
                Box(
                    Modifier.size(size).background(AlisioTokens.Fill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_music_note),
                        contentDescription = null,
                        tint = LocalHomePlate.current.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
        }
    }
}
