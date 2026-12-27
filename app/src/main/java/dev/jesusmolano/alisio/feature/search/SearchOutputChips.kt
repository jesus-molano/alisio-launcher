package dev.jesusmolano.alisio.feature.search

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.search.VisibleOutputs
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/** Otra app de IA instalada para alternar o enviar la consulta en un toque. */
internal data class AssistantChip(val packageName: String, val label: String, val icon: Bitmap?)

private val OutputCircleSize = 40.dp
private val OutputAppIconSize = 24.dp
private val OutputVectorSize = 20.dp

/**
 * Las salidas bajo la lista en una sola franja de iconos: a dónde mandar lo escrito si no está en
 * el teléfono. Cada botón lleva su descripción completa para TalkBack.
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
    webIcon: Bitmap?,
    mapsIcon: Bitmap?,
    playIcon: Bitmap?,
    webLabel: String,
    mapsLabel: String,
    onAssistant: (String) -> Unit,
    onWeb: () -> Unit,
    onMaps: () -> Unit,
    onPlay: () -> Unit,
    secondaryAssistants: List<AssistantChip> = emptyList(),
    onSecondaryAssistant: (packageName: String, label: String) -> Unit = { _, _ -> }
) {
    val showPrimaryAi = outputs.assistant && assistant != null
    val showSecondaryAi = outputs.any && assistant != null && secondaryAssistants.isNotEmpty()
    val hasAiGroup = showPrimaryAi || showSecondaryAi
    val hasSearchGroup = outputs.web || outputs.maps || outputs.play
    Row(
        Modifier
            .fillMaxWidth()
            .animateContentSize(AlisioMotion.standard())
            .padding(horizontal = AlisioTokens.Outset, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = outputs.assistant && assistant != null,
            enter = fadeIn(AlisioMotion.fast()) + scaleIn(AlisioMotion.fast(), initialScale = 0.85f),
            exit = fadeOut(AlisioMotion.fast())
        ) {
            assistant?.let { name ->
                OutputIconButton(
                    description = typed?.let { stringResource(R.string.search_ask_assistant, name, it) } ?: name,
                    appIcon = assistantIcon,
                    fallbackIcon = R.drawable.ic_auto_awesome,
                    selected = true,
                    onClick = { onAssistant(name) }
                )
            }
        }
        // Con fallback activo `outputs.assistant` pasa a false para no repetir la fila principal,
        // pero las IAs alternativas siguen disponibles para alternar o enviar en 1 toque.
        if (showSecondaryAi) {
            secondaryAssistants.forEach { other ->
                OutputIconButton(
                    description =
                        typed?.let { stringResource(R.string.search_ask_assistant, other.label, it) }
                            ?: stringResource(R.string.search_switch_ai, other.label),
                    appIcon = other.icon,
                    fallbackIcon = R.drawable.ic_auto_awesome,
                    onClick = { onSecondaryAssistant(other.packageName, other.label) }
                )
            }
        }
        if (hasAiGroup && hasSearchGroup) Spacer(Modifier.width(4.dp))
        AnimatedVisibility(
            visible = outputs.web,
            enter = fadeIn(AlisioMotion.fast()) + scaleIn(AlisioMotion.fast(), initialScale = 0.85f),
            exit = fadeOut(AlisioMotion.fast())
        ) {
            OutputIconButton(
                description = typed?.let { stringResource(R.string.search_ask_web, it) } ?: webLabel,
                appIcon = webIcon,
                fallbackIcon = R.drawable.ic_search,
                onClick = onWeb
            )
        }
        AnimatedVisibility(
            visible = outputs.maps,
            enter = fadeIn(AlisioMotion.fast()) + scaleIn(AlisioMotion.fast(), initialScale = 0.85f),
            exit = fadeOut(AlisioMotion.fast())
        ) {
            OutputIconButton(
                description =
                    typed?.let { stringResource(R.string.search_chip_maps_desc, it) } ?: mapsLabel,
                appIcon = mapsIcon,
                fallbackIcon = R.drawable.ic_place,
                onClick = onMaps
            )
        }
        AnimatedVisibility(
            visible = outputs.play,
            enter = fadeIn(AlisioMotion.fast()) + scaleIn(AlisioMotion.fast(), initialScale = 0.85f),
            exit = fadeOut(AlisioMotion.fast())
        ) {
            val playLabel = stringResource(R.string.search_chip_play)
            OutputIconButton(
                description = typed?.let { stringResource(R.string.search_chip_play_desc, it) } ?: playLabel,
                appIcon = playIcon,
                fallbackIcon = R.drawable.ic_open_in_new,
                onClick = onPlay
            )
        }
    }
}

@Composable
private fun OutputIconButton(
    description: String,
    appIcon: Bitmap?,
    @DrawableRes fallbackIcon: Int,
    onClick: () -> Unit,
    selected: Boolean = false
) {
    Box(
        Modifier
            .size(AlisioTokens.MinTouch)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(OutputCircleSize)
                .background(if (selected) AlisioTokens.AccentSoft else AlisioTokens.Fill, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (appIcon != null) {
                AppIcon(appIcon, OutputAppIconSize)
            } else {
                Icon(
                    painter = painterResource(fallbackIcon),
                    contentDescription = null,
                    tint = AlisioTokens.Text,
                    modifier = Modifier.size(OutputVectorSize)
                )
            }
        }
    }
}
