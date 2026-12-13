package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.feature.home.MessageCard
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Ahora → «Mensajes»: las respuestas rápidas en el sitio de Ahora. Se elige viendo la miniatura de
 * arriba, que pone un mensaje de muestra con sus chips. Las respuestas salen de la app o de Android;
 * las de Gemini y las apps que Gemini no lee están en el panel de Gemini, al que lleva la última fila.
 * El acceso a notificaciones lo pide una sola vez la primera fila de la página ([NowPage]).
 *
 * @param onOpenGemini abre el panel de Gemini en una sección.
 */
@Composable
internal fun MessagesOptions(context: SettingsContext, gemini: GeminiNano, onOpenGemini: (GeminiSection) -> Unit) {
    val prefs = context.prefs
    val settings = context.settings
    val met = context.access.notifications && prefs.nowEnabled
    DependentSwitch(
        title = R.string.settings_quick_replies,
        icon = R.drawable.ic_channel_chat,
        on = prefs.quickReplies,
        met = met,
        onToggle = {
            context.hint(PreviewHint.Now(NowSlot.REPLY))
            settings.toggleQuickReplies()
        },
        subtitle = stringResource(R.string.settings_quick_replies_hint),
        modifier = Modifier.settingAnchor("now.quick_replies")
    )
    Note(stringResource(R.string.settings_quick_replies_note))
    DependentSwitch(
        title = R.string.settings_quick_replies_groups,
        icon = R.drawable.ic_contacts,
        on = prefs.quickRepliesGroups,
        met = met && prefs.quickReplies,
        onToggle = {
            context.hint(PreviewHint.Now(NowSlot.REPLY))
            settings.toggleQuickRepliesGroups()
        },
        subtitle = stringResource(R.string.settings_quick_replies_groups_hint),
        modifier = Modifier.settingAnchor("now.quick_replies_groups")
    )
    // Apagado, lo que se queda fuera: un mensaje de grupo, tenue y con «No sale». Encendido lo enseña la
    // miniatura, que pasa a una muestra de grupo.
    if (met && prefs.quickReplies && !prefs.quickRepliesGroups) GroupLeftOutSample()
    GeminiLink(
        title = R.string.settings_gemini_link_messages,
        section = GeminiSection.MESSAGES,
        features = listOf(GeminiFeature.QUICK_REPLIES, GeminiFeature.QUICK_REPLIES_AUTO),
        prefs = prefs,
        gemini = gemini,
        onOpen = onOpenGemini
    )
}

/** La placa de un mensaje de grupo, pequeña y atenuada, con lo que pasa sin «También en grupos». */
@Composable
private fun GroupLeftOutSample() {
    val density = LocalDensity.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f).alpha(AlisioTokens.DISABLED_ALPHA).clip(AlisioTokens.CardShape)) {
            // A escala: es un recordatorio de la placa, no la placa.
            CompositionLocalProvider(
                LocalDensity provides Density(density.density * GROUP_SAMPLE_SCALE, density.fontScale)
            ) {
                MessageCard(
                    title = stringResource(R.string.settings_preview_reply_group),
                    appLabel = stringResource(R.string.settings_preview_reply_app),
                    text = stringResource(R.string.settings_preview_reply_text),
                    replies = emptyList(),
                    avatar = null,
                    appIcon = null,
                    onOpen = {},
                    onReply = {},
                    onDismiss = {}
                )
            }
            Spacer(Modifier.matchParentSize().exampleShield())
        }
        Spacer(Modifier.width(AlisioTokens.IconGap))
        Text(
            text = stringResource(R.string.settings_quick_replies_groups_left_out),
            style = MaterialTheme.typography.labelMedium,
            color = AlisioTokens.TextSecondary
        )
    }
}

private const val GROUP_SAMPLE_SCALE = 0.6f
