package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.data.media.NowPlaying
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.LocalIconShape
import kotlin.math.abs
import kotlinx.coroutines.launch

private val PlayerMinHeight = 64.dp
private val CoverSize = AlisioTokens.IconSlot
private val PlayerIconSize = 26.dp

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
@Composable
internal fun PlayerBar(
    player: NowPlaying,
    appIcon: Bitmap?,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = AlisioTokens.PillShape
    val hideLabel = stringResource(R.string.player_hide)
    // Lo que la placa se ha movido tras el dedo; al soltar vuelve a su sitio o se va.
    val slide = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val hide by rememberUpdatedState(onHide)
    val compact = LocalHomePlate.current.compact
    val vertical = if (compact) AlisioTokens.TightGap else AlisioTokens.ControlPadding
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) AlisioTokens.PlateMinHeightCompact else PlayerMinHeight)
                // Deslizarla a un lado la aparta y pausa lo que suena (HomeViewModel.hidePlayer): una
                // sesión en pausa puede quedarse horas en el Inicio, y la música puesta sin abrir la app
                // no se puede cerrar desde Recientes.
                .pointerInput(Unit) {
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
                            change.consume()
                            break
                        }
                        // El recorrido se suma aquí y no sobre `slide.value`: cada `snapTo` va en su
                        // corrutina y varios leerían el mismo valor viejo, así que se perdía arrastre y
                        // al soltar no llegaba al umbral.
                        var offset = slide.value
                        // `horizontalDrag` da `false` si el gesto se cancela: entonces no se aparta.
                        val finished =
                            horizontalDrag(down.id) { change ->
                                offset += change.positionChange().x
                                val target = offset
                                scope.launch { slide.snapTo(target) }
                                change.consume()
                            }
                        if (finished && abs(offset) >= hideAt) hide()
                        scope.launch { slide.animateTo(0f, AlisioMotion.follow()) }
                    }
                }
                .graphicsLayer {
                    translationX = slide.value
                    // Se desvanece según se aleja: al pasar el umbral ya casi no está.
                    alpha = (1f - abs(slide.value) / (2 * HideDrag.toPx())).coerceIn(0f, 1f)
                }
                .clip(shape)
                .background(LocalHomePlate.current.fill, shape)
                .clickable(onClickLabel = stringResource(R.string.player_open, player.appLabel), onClick = onOpen)
                // El gesto no existe para TalkBack: apartar el reproductor va como acción con nombre.
                .semantics {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(hideLabel) {
                                hide()
                                true
                            }
                        )
                }
                .padding(start = 12.dp, end = 4.dp, top = vertical, bottom = vertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Cover(player.art, appIcon)
        Spacer(Modifier.width(AlisioTokens.IconGap))
        val subtitle =
            player.artist?.let { stringResource(R.string.player_subtitle, it, player.appLabel) } ?: player.appLabel
        // Compacta: la app sigue al título en la misma línea, como el motivo en Ahora.
        if (compact) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(AlisioTokens.ControlPadding)) {
                PlayerText(player.title, subtitle, Modifier.weight(1f, fill = false).alignByBaseline())
            }
        } else {
            Column(Modifier.weight(1f)) { PlayerText(player.title, subtitle, Modifier) }
        }
        RoundIconButton(
            icon = if (player.playing) R.drawable.ic_pause else R.drawable.ic_play,
            description = stringResource(if (player.playing) R.string.player_pause else R.string.player_play),
            tint = AlisioTokens.Text,
            onClick = onToggle,
            iconSize = PlayerIconSize
        )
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
}

/** El título y la línea de la app, en columna o en fila según quien llama; [textModifier] va en los dos. */
@Composable
private fun PlayerText(title: String, subtitle: String, textModifier: Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = AlisioTokens.Text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = textModifier
    )
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = LocalHomePlate.current.secondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = textModifier
    )
}

@Composable
private fun Cover(art: Bitmap?, appIcon: Bitmap?) {
    val shape = LocalIconShape.current
    when {
        art != null ->
            Image(
                bitmap = remember(art) { art.asImageBitmap() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(CoverSize).clip(shape)
            )

        appIcon != null -> AppIcon(appIcon, CoverSize)

        else ->
            Box(Modifier.size(CoverSize).background(AlisioTokens.Fill, shape), contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = LocalHomePlate.current.secondary,
                    modifier = Modifier.size(22.dp)
                )
            }
    }
}
