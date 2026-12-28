package dev.jesusmolano.alisio.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.ui.components.ItemRow

/**
 * Panel Hoy: qué bloques salen en el panel derecho, las personas del Círculo cercano y la app de
 * música o las sugerencias con Gemini asociadas.
 */
@Composable
internal fun TodayPage(
    context: SettingsContext,
    home: HomeViewModel,
    gemini: GeminiNano,
    onOpenFocus: (String) -> Unit,
    onOpenGemini: (GeminiSection) -> Unit
) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    val musicApp by home.musicApp.collectAsStateWithLifecycle()

    SettingsGroup(stringResource(R.string.settings_today_group_sections), first = true, id = "today.sections") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.today_close_circle)),
            leadingIcon = R.drawable.ic_person,
            subtitle = stringResource(R.string.settings_today_close_circle_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.todayCloseCircle,
            onClick = settings::toggleTodayCloseCircle,
            modifier = Modifier.settingAnchor("today.close_circle")
        )
        ItemRow(
            title = AnnotatedString(stringResource(R.string.today_context_music)),
            leadingIcon = R.drawable.ic_music_note,
            subtitle = stringResource(R.string.settings_today_music_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.todayMusic,
            onClick = settings::toggleTodayMusic,
            modifier = Modifier.settingAnchor("today.music")
        )
        ItemRow(
            title = AnnotatedString(stringResource(R.string.today_agenda)),
            leadingIcon = R.drawable.ic_event,
            subtitle = stringResource(R.string.settings_today_agenda_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.todayAgenda,
            onClick = settings::toggleTodayAgenda,
            modifier = Modifier.settingAnchor("today.agenda")
        )
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_today_notes)),
            leadingIcon = R.drawable.ic_note,
            subtitle = stringResource(R.string.settings_today_notes_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.todayNotes,
            onClick = settings::toggleTodayNotes,
            modifier = Modifier.settingAnchor("today.notes")
        )
    }

    SettingsGroup(stringResource(R.string.settings_today_group_people), id = "today.people") {
        SettingReveal(visible = !access.contacts) {
            RequirementRow(R.string.settings_needs_contacts, access.onContacts)
        }
        SettingAnchor("today.favorites") { FavoritesOptions(context, home) }
    }

    SettingsGroup(stringResource(R.string.settings_today_group_food), id = "today.food") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_music_app)),
            icon = musicApp?.icon,
            leadingIcon = R.drawable.ic_music_note.takeIf { musicApp == null },
            subtitle = musicApp?.label ?: stringResource(R.string.settings_music_none),
            onClickLabel = stringResource(R.string.settings_open),
            onClick = { onOpenFocus("home.music_app") }
        )
        SettingAnchor("today.food_app") { FoodDeliveryAppOption(context, enabled = true) }
        GeminiLink(
            title = R.string.settings_gemini_link_today_playlists,
            section = GeminiSection.NOW,
            features = listOf(GeminiFeature.PLAYLISTS),
            prefs = prefs,
            gemini = gemini,
            onOpen = onOpenGemini
        )
    }
}
