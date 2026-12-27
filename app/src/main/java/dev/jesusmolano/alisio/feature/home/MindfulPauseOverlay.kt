package dev.jesusmolano.alisio.feature.home

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.pause.MINDFUL_PAUSE_SECONDS
import dev.jesusmolano.alisio.data.pause.PauseRequest
import dev.jesusmolano.alisio.feature.appmenu.usageText
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.ProgressOutline
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.blockInput
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

private const val SECOND_MILLIS = 1_000L
private val PauseIconSize = 56.dp
private val PauseRingSize = 84.dp

/**
 * Pantalla de pausa consciente fiel a «Alisio Instrumento II» (DISENO §6.6): contenido anclado al
 * pulgar en el filo de 24 dp, icono con anillo de progreso real, cifra display en Space Grotesk y
 * «No abrir» como acción principal.
 */
@Composable
internal fun MindfulPauseOverlay(request: PauseRequest, exiting: Boolean = false) {
    val totalMillis = MINDFUL_PAUSE_SECONDS * SECOND_MILLIS
    var remaining by remember(request.id) { mutableIntStateOf(MINDFUL_PAUSE_SECONDS) }
    var fraction by remember(request.id) { mutableFloatStateOf(1f) }
    val view = LocalView.current

    LaunchedEffect(request.id, exiting) {
        if (exiting) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val elapsedMillis = (now - start) / 1_000_000L
            val leftMillis = (totalMillis - elapsedMillis).coerceAtLeast(0L)
            fraction = leftMillis.toFloat() / totalMillis.toFloat()
            val secs = ((leftMillis + 999L) / 1_000L).toInt()
            remaining = secs
            if (leftMillis <= 0L) {
                AlisioHaptics.done(view)
                break
            }
        }
    }

    val stats =
        request.today?.takeIf { it.entries > 0 || it.millis >= 60_000L }?.let { today ->
            val time = usageText(today.millis)
            val count = today.entries.coerceAtLeast(1)
            if (count == 1) {
                stringResource(R.string.pause_stats_one, time)
            } else {
                stringResource(R.string.pause_stats, count, time)
            }
        } ?: ""

    Box(
        Modifier
            .fillMaxSize()
            .background(AlisioTokens.Background)
            .then(if (exiting) Modifier.blockInput() else Modifier.pointerInput(Unit) {})
            .systemBarsPadding()
            .padding(horizontal = AlisioTokens.Edge)
    ) {
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                ProgressOutline(fraction = fraction, size = PauseRingSize, ringWidth = 3.dp)
                AppIcon(request.app.icon, PauseIconSize)
            }
            Spacer(Modifier.height(28.dp))
            Text(
                text = remaining.toString(),
                style = AlisioTokens.Clock,
                color = AlisioTokens.Text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = request.app.label,
                style = MaterialTheme.typography.headlineLarge,
                color = AlisioTokens.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            // Reserva la línea de uso para que nada salte si el dato llega tras el primer fotograma.
            Crossfade(
                targetState = stats.ifEmpty { stringResource(R.string.pause_title_wait) },
                animationSpec = AlisioMotion.fast(),
                label = "pause-stats"
            ) { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = AlisioTokens.TextSecondary
                )
            }
            Spacer(Modifier.height(36.dp))
            TextAction(
                text = stringResource(R.string.pause_continue, request.app.label),
                enabled = remaining == 0,
                onClick = request.onContinue,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                text = stringResource(R.string.pause_back),
                onClick = request.onCancel,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
