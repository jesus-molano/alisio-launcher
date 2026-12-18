package dev.jesusmolano.alisio.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.pause.MINDFUL_PAUSE_SECONDS
import dev.jesusmolano.alisio.data.pause.PauseRequest
import dev.jesusmolano.alisio.feature.appmenu.usageText
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlinx.coroutines.delay

private const val SECOND_MILLIS = 1_000L

/**
 * Pantalla serena de pausa consciente antes de abrir una app marcada por el usuario.
 */
@Composable
internal fun MindfulPauseOverlay(request: PauseRequest) {
    var remaining by remember(request.id) { mutableIntStateOf(MINDFUL_PAUSE_SECONDS) }
    LaunchedEffect(request.id) {
        while (remaining > 0) {
            delay(SECOND_MILLIS)
            remaining = (remaining - 1).coerceAtLeast(0)
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(AlisioTokens.Background)
            .pointerInput(Unit) {}
            .systemBarsPadding()
            .padding(horizontal = AlisioTokens.Edge),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AlisioTokens.SubGroupGap)
        ) {
            AppIcon(request.app.icon, AlisioTokens.DockIconSize + 12.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = request.app.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = AlisioTokens.Text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(AlisioTokens.InlineGap))
                val stats =
                    request.today?.takeIf { it.entries > 0 || it.millis >= 60_000L }?.let { today ->
                        val time = usageText(today.millis)
                        val count = today.entries.coerceAtLeast(1)
                        if (count == 1) {
                            stringResource(R.string.pause_stats_one, time)
                        } else {
                            stringResource(R.string.pause_stats, count, time)
                        }
                    } ?: stringResource(R.string.pause_title_wait)
                Text(
                    text = stats,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = AlisioTokens.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(AlisioTokens.InlineGap))
            PrimaryButton(
                text =
                    if (remaining > 0) {
                        stringResource(R.string.pause_waiting, remaining)
                    } else {
                        stringResource(R.string.pause_continue, request.app.label)
                    },
                enabled = remaining == 0,
                onClick = request.onContinue
            )
            TextAction(
                text = stringResource(R.string.pause_back),
                secondary = true,
                onClick = request.onCancel
            )
        }
    }
}
