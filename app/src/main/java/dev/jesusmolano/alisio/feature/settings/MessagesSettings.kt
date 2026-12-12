package dev.jesusmolano.alisio.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.pause.pausedFirst
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ItemRow

/**
 * Inicio → «Mensajes con Gemini»: las respuestas rápidas en el sitio de Ahora y las apps cuyos
 * avisos Alisio no lee nunca. Se elige viendo la miniatura de arriba, que pone un mensaje de muestra
 * con sus chips. Las respuestas sin Nano salen de la app o de Android, así que no cuelgan de Gemini;
 * «Sugerir con Gemini» y «Al volver al Inicio» sí cuelgan del general de Gemini (Búsqueda), y si falta
 * el modelo el enlace a Búsqueda dice por qué ([GeminiModelRow]).
 *
 * @param askNotifications si este grupo pide el acceso a notificaciones (no lo pidió uno anterior).
 * @param onOpenGemini lleva a Búsqueda, donde están el general de Gemini Nano y «Bajar».
 */
@Composable
internal fun MessagesOptions(
    context: SettingsContext,
    askNotifications: Boolean,
    gemini: GeminiNano,
    onOpenGemini: () -> Unit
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
    DependentSwitch(
        title = R.string.settings_quick_replies_gemini,
        icon = R.drawable.ic_auto_awesome,
        on = prefs.quickRepliesGemini,
        met = met && prefs.quickReplies && prefs.geminiAnswers,
        onToggle = {
            context.focusNow(NowSlot.REPLY)
            settings.toggleQuickRepliesGemini()
        },
        subtitle = stringResource(R.string.settings_quick_replies_gemini_hint)
    )
    DependentSwitch(
        title = R.string.settings_quick_replies_gemini_auto,
        icon = R.drawable.ic_home,
        on = prefs.quickRepliesGeminiAuto,
        met = met && prefs.quickRepliesNano(),
        onToggle = {
            context.focusNow(NowSlot.REPLY)
            settings.toggleQuickRepliesGeminiAuto()
        },
        subtitle = stringResource(R.string.settings_quick_replies_gemini_auto_hint)
    )
    if (prefs.quickRepliesNano()) GeminiModelRow(gemini, onOpen = onOpenGemini)
    ExcludedApps(context)
}

/**
 * «Apps que Gemini no lee»: sus avisos no se leen nunca, ni para responder ni para lo que venga con
 * Gemini. La hoja deja marcar varias; las ocultas no salen en ella para no delatarlas.
 */
@Composable
private fun ExcludedApps(context: SettingsContext) {
    val prefs = context.prefs
    var picking by remember { mutableStateOf(false) }
    // Una app por paquete: la exclusión va por paquete, y la del perfil de trabajo repetiría fila.
    val apps = remember(context.apps) { context.apps.filter { !it.hidden }.distinctBy { it.component.packageName } }
    val excluded = apps.filter { it.component.packageName in prefs.notificationAiExcluded }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_ai_excluded)),
        leadingIcon = R.drawable.ic_visibility_off,
        subtitle =
            if (excluded.isEmpty()) {
                stringResource(R.string.settings_ai_excluded_hint)
            } else {
                excluded.joinToString(stringResource(R.string.list_separator)) { it.label }
            },
        subtitleLines = 2,
        trailing = stringResource(R.string.settings_change),
        onClick = { picking = true }
    )
    if (picking) {
        // El orden se fija al abrir la hoja: si cambiara con cada toque, la fila saltaría bajo el dedo.
        val candidates =
            remember(apps) { pausedFirst(apps, prefs.notificationAiExcluded) { it.component.packageName } }
        AppPickerSheet(
            title = stringResource(R.string.settings_ai_excluded),
            items = candidates,
            key = { it.component.packageName },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.component.packageName in prefs.notificationAiExcluded },
            onPick = { context.settings.toggleNotificationAiExcluded(it.component.packageName) },
            onDismiss = { picking = false },
            multiple = true
        )
    }
}
