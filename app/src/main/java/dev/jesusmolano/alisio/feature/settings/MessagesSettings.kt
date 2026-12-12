package dev.jesusmolano.alisio.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.ui.components.Note

/**
 * Inicio → «Mensajes»: las respuestas rápidas en el sitio de Ahora. Se elige viendo la miniatura de
 * arriba, que pone un mensaje de muestra con sus chips. Las respuestas salen de la app o de Android;
 * las de Gemini y las apps que Gemini no lee están en el panel de Gemini, al que lleva la última fila.
 *
 * @param askNotifications si este grupo pide el acceso a notificaciones (no lo pidió uno anterior).
 * @param onOpenGemini abre el panel de Gemini en una sección.
 */
@Composable
internal fun MessagesOptions(
    context: SettingsContext,
    askNotifications: Boolean,
    gemini: GeminiNano,
    onOpenGemini: (GeminiSection) -> Unit
) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    val met = access.notifications && prefs.nowEnabled
    if (askNotifications) RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
    DependentSwitch(
        title = R.string.settings_quick_replies,
        icon = R.drawable.ic_channel_chat,
        on = prefs.quickReplies,
        met = met,
        onToggle = {
            context.focusNow(NowSlot.REPLY)
            settings.toggleQuickReplies()
        },
        subtitle = stringResource(R.string.settings_quick_replies_hint)
    )
    Note(stringResource(R.string.settings_quick_replies_note))
    DependentSwitch(
        title = R.string.settings_quick_replies_groups,
        icon = R.drawable.ic_contacts,
        on = prefs.quickRepliesGroups,
        met = met && prefs.quickReplies,
        onToggle = {
            context.focusNow(NowSlot.REPLY)
            settings.toggleQuickRepliesGroups()
        },
        subtitle = stringResource(R.string.settings_quick_replies_groups_hint)
    )
    GeminiLink(
        title = R.string.settings_gemini_link_messages,
        section = GeminiSection.MESSAGES,
        features = listOf(GeminiFeature.QUICK_REPLIES, GeminiFeature.QUICK_REPLIES_AUTO),
        prefs = prefs,
        gemini = gemini,
        onOpen = onOpenGemini
    )
}
