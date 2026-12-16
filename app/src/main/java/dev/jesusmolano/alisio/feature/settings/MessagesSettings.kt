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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.feature.home.MessageCard
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.selectedFirst
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Ahora → «Mensajes»: el último mensaje sin contestar en el sitio de Ahora. Se elige viendo la
 * miniatura de arriba, que pone un mensaje de muestra. El acceso a notificaciones lo pide una sola
 * vez la primera fila de la página ([NowPage]).
 */
@Composable
internal fun MessagesOptions(context: SettingsContext) {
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
    if (prefs.quickRepliesOn()) {
        SettingAnchor("now.messages_excluded") { ExcludedApps(context) }
    }
}

/**
 * «Apps que no salen»: sus notificaciones no se leen ni se muestran en Ahora. La hoja deja marcar
 * varias; las ocultas no salen en ella para no delatarlas.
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
        subtitleLines = Int.MAX_VALUE,
        trailing = stringResource(R.string.settings_change),
        onClick = { picking = true }
    )
    Note(stringResource(R.string.settings_ai_excluded_note))
    if (picking) {
        // El orden se fija al abrir la hoja: si cambiara con cada toque, la fila saltaría bajo el dedo.
        val candidates =
            remember(apps) { selectedFirst(apps, prefs.notificationAiExcluded) { it.component.packageName } }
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
                    avatar = null,
                    appIcon = null,
                    onOpen = {},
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
