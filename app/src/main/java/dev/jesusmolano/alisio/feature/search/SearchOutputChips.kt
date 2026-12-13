package dev.jesusmolano.alisio.feature.search

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.search.VisibleOutputs
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Las salidas bajo la lista: a dónde mandar lo escrito si no está en el teléfono. Si no caben en una
 * línea pasan a otra; nunca se cortan ni se desplazan.
 *
 * @param typed lo escrito, para la descripción de TalkBack; `null` con el campo vacío, donde basta el
 *   nombre corto.
 * @param onAssistant recibe el nombre del asistente, que aquí ya no es `null`.
 */
@Composable
internal fun SearchOutputChips(
    outputs: VisibleOutputs,
    typed: String?,
    assistant: String?,
    assistantIcon: Bitmap?,
    playIcon: Bitmap?,
    webLabel: String,
    onAssistant: (String) -> Unit,
    onWeb: () -> Unit,
    onPlay: () -> Unit
) {
    FlowRow(
        Modifier.padding(horizontal = AlisioTokens.Outset, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (outputs.assistant && assistant != null) {
            Chip(
                assistant,
                icon = R.drawable.ic_auto_awesome,
                appIcon = assistantIcon,
                contentDescription = typed?.let { stringResource(R.string.search_ask_assistant, assistant, it) }
            ) {
                onAssistant(assistant)
            }
        }
        if (outputs.web) {
            Chip(
                webLabel,
                icon = R.drawable.ic_search,
                contentDescription = typed?.let { stringResource(R.string.search_ask_web, it) }
            ) {
                onWeb()
            }
        }
        if (outputs.play) {
            Chip(
                stringResource(R.string.search_chip_play),
                icon = R.drawable.ic_open_in_new,
                appIcon = playIcon,
                contentDescription = typed?.let { stringResource(R.string.search_chip_play_desc, it) }
            ) {
                onPlay()
            }
        }
    }
}
