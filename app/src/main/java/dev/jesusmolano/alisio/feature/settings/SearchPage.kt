package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.search.SearchOutputs
import dev.jesusmolano.alisio.core.search.SearchRecents
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.contacts.ContactsRepository
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.SearchPill
import dev.jesusmolano.alisio.feature.search.appLabel
import dev.jesusmolano.alisio.feature.search.webSearchApps
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.WordChoices

/** Las hojas que abre la página para elegir una app. */
private enum class SearchChoice { ASSISTANT, WEB_SEARCH }

// Asistentes de IA conocidos: si están instalados salen los primeros al elegir, aquí y en la bienvenida.
internal val KNOWN_ASSISTANTS =
    setOf(
        "com.anthropic.claude",
        "com.openai.chatgpt",
        "com.google.android.apps.bard",
        "ai.x.grok",
        "ai.perplexity.app.android",
        "com.microsoft.copilot",
        "com.deepseek.chat",
        "ai.mistral.chat"
    )

/**
 * Búsqueda: qué enseña la barra al abrirla y cómo va el teclado, a quién pregunta y con qué busca en
 * la web, cómo enseña a las personas, qué hace con las apps, qué órdenes entiende y qué responde,
 * también con lo copiado (docs/AJUSTES.md §3.6).
 *
 * @param contacts la agenda: de ella sale la foto real de la tesela «Foto».
 * @param home las personas de la agenda y sus fotos, para las caras de la barra.
 * @param gemini Gemini Nano, para el estado de los enlaces al panel de Gemini.
 * @param onOpenGemini abre el panel de Gemini en una sección: lo de Gemini de la barra y de lo
 *   copiado está allí, y aquí solo su enlace.
 */
@Composable
internal fun SearchPage(
    context: SettingsContext,
    contacts: ContactsRepository,
    home: HomeViewModel,
    gemini: GeminiNano,
    onOpenGemini: (GeminiSection) -> Unit
) {
    val android = LocalContext.current
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    val apps = context.apps
    val webApps = remember { android.webSearchApps() }
    val iconByPackage = remember(apps) { apps.associate { it.component.packageName to it.icon } }
    var picking by remember { mutableStateOf<SearchChoice?>(null) }
    val assistantName = remember(prefs.assistantPackage) { android.appLabel(prefs.assistantPackage) }

    // Ordenados por uso diario: barra, salidas, órdenes, respuestas, apps, personas y teclado.
    SettingsGroup(stringResource(R.string.settings_section_bar), first = true, id = "search.bar") {
        SettingAnchor("search.veil") {
            SubLabel(stringResource(R.string.settings_search_backdrop), first = true)
            BackdropChoices(prefs.searchVeil) { veil ->
                if (veil != prefs.searchVeil) settings.toggleSearchVeil()
            }
        }
        SettingAnchor("search.recents") {
            SubLabel(stringResource(R.string.settings_search_recents))
            RecentsChoices(prefs.searchRecents, settings::setSearchRecents)
        }
        ItemRow(
            modifier = Modifier.settingAnchor("search.recents_skip_dock"),
            title = AnnotatedString(stringResource(R.string.settings_recents_skip_dock)),
            leadingIcon = R.drawable.ic_swap_horiz,
            subtitle = stringResource(R.string.settings_recents_skip_dock_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.recentsSkipDock.takeIf { prefs.searchRecents.showsApps },
            enabled = prefs.searchRecents.showsApps,
            onClick = { settings.toggleRecentsSkipDock() }
        )
    }

    // A dónde sale la barra cuando lo escrito no es de Alisio.
    SettingsGroup(stringResource(R.string.settings_section_search_out), id = "search.out") {
        ItemRow(
            modifier = Modifier.settingAnchor("search.assistant"),
            title = AnnotatedString(stringResource(R.string.settings_assistant)),
            icon = iconByPackage[prefs.assistantPackage],
            leadingIcon = R.drawable.ic_help,
            subtitle = assistantName ?: stringResource(R.string.settings_assistant_missing),
            subtitleLines = Int.MAX_VALUE,
            onClickLabel = stringResource(R.string.settings_change),
            onClick = { picking = SearchChoice.ASSISTANT }
        )
        ItemRow(
            modifier = Modifier.settingAnchor("search.web"),
            title = AnnotatedString(stringResource(R.string.settings_web_search)),
            icon = prefs.webSearchPackage?.let(iconByPackage::get),
            leadingIcon = R.drawable.ic_search,
            subtitle =
                prefs.webSearchPackage?.let { android.appLabel(it) }
                    ?: stringResource(R.string.settings_web_search_system),
            onClickLabel = stringResource(R.string.settings_change),
            onClick = { picking = SearchChoice.WEB_SEARCH }
        )
        SettingAnchor("search.outputs") {
            SubLabel(stringResource(R.string.settings_search_outputs_label))
            Note(
                if (assistantName != null) {
                    stringResource(R.string.settings_search_outputs, assistantName)
                } else {
                    stringResource(R.string.settings_search_outputs_no_assistant)
                }
            )
            OutputsChoices(prefs.searchOutputs, settings::setSearchOutputs)
        }
    }

    SettingsGroup(stringResource(R.string.settings_section_commands), id = "search.commands") {
        SettingAnchor("search.dial") { DialOption(context) }
        SettingAnchor("search.phone_commands") { PhoneCommandsOption(context) }
        SettingAnchor("search.natural_agenda") { AgendaOption(context) }
        SettingAnchor("search.music") { MusicSearchOption(context) }
    }

    SettingsGroup(stringResource(R.string.settings_section_answers), id = "search.answers") {
        SettingAnchor("search.inline_answers") { InlineAnswersOption(context) }
        ItemRow(
            modifier = Modifier.settingAnchor("search.clipboard"),
            title = AnnotatedString(stringResource(R.string.settings_clipboard)),
            leadingIcon = R.drawable.ic_paste,
            subtitle = stringResource(R.string.settings_clipboard_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.clipboardActions,
            onClick = { settings.toggleClipboardActions() }
        )
        ClipboardPreview(prefs.clipboardActions)
        // Encendido, el aviso del sistema, que es por lo que se apagaría; el secundario sigue diciendo para qué es.
        if (prefs.clipboardActions) Note(stringResource(R.string.settings_clipboard_on))
        GeminiLink(
            title = R.string.settings_gemini_link_bar,
            section = GeminiSection.BAR,
            features = listOf(GeminiFeature.COMMANDS),
            prefs = prefs,
            gemini = gemini,
            onOpen = onOpenGemini
        )
    }

    SettingsGroup(stringResource(R.string.settings_group_apps), id = "search.apps") {
        AppOptionsOption(context)
    }

    SettingsGroup(stringResource(R.string.settings_section_people), id = "search.people") {
        // Va primero porque la opción de debajo depende de ella.
        SettingReveal(visible = !access.contacts) {
            RequirementRow(R.string.settings_needs_contacts, access.onContacts)
        }
        SettingAnchor("search.contact_photos") {
            SubLabel(stringResource(R.string.settings_contact_photos), first = access.contacts)
            ContactPhotoChoices(
                photos = prefs.contactPhotos,
                enabled = access.contacts,
                onToggle = { settings.toggleContactPhotos() }
            )
        }
    }

    SettingsGroup(stringResource(R.string.settings_section_keyboard), id = "search.keyboard") {
        SettingAnchor("search.keyboard_open") {
            SubLabel(stringResource(R.string.settings_search_keyboard), first = true)
            KeyboardChoices(prefs.searchKeyboardOnOpen) { show ->
                if (show != prefs.searchKeyboardOnOpen) settings.toggleSearchKeyboardOnOpen()
            }
        }
        SettingAnchor("search.keyboard_scroll") {
            SubLabel(stringResource(R.string.settings_search_keyboard_scroll))
            ScrollKeyboardChoices(prefs.searchHideKeyboardOnScroll) { hide ->
                if (hide != prefs.searchHideKeyboardOnScroll) settings.toggleSearchHideKeyboardOnScroll()
            }
        }
    }

    when (picking) {
        SearchChoice.ASSISTANT -> {
            // Primero los asistentes conocidos que estén instalados; después, cualquier otra app.
            val candidates =
                remember(apps) {
                    (apps.filter { it.component.packageName in KNOWN_ASSISTANTS } + apps)
                        .distinctBy { it.component.packageName }
                }
            AppPickerSheet(
                title = stringResource(R.string.settings_assistant),
                items = candidates,
                key = { it.component.packageName },
                label = { it.label },
                icon = { it.icon },
                chosen = { it.component.packageName == prefs.assistantPackage },
                onPick = {
                    settings.setAssistant(it.component.packageName)
                    picking = null
                },
                onDismiss = { picking = null }
            )
        }

        SearchChoice.WEB_SEARCH ->
            AppPickerSheet(
                title = stringResource(R.string.settings_web_search),
                items = webApps,
                key = { it.packageName },
                label = { it.label },
                icon = { iconByPackage[it.packageName] },
                chosen = { it.packageName == prefs.webSearchPackage },
                onPick = {
                    settings.setWebSearch(it.packageName)
                    picking = null
                },
                onDismiss = { picking = null }
            ) {
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.settings_web_search_system)),
                    leadingIcon = R.drawable.ic_search,
                    selected = prefs.webSearchPackage == null,
                    onClick = {
                        settings.setWebSearch(null)
                        picking = null
                    }
                )
            }

        null -> Unit
    }
}

/** Cuándo salen las salidas de la barra: al escribir, siempre o solo si no se encuentra nada. */
@Composable
private fun OutputsChoices(current: SearchOutputs, onChoose: (SearchOutputs) -> Unit) {
    WordChoices(SearchOutputs.entries, current, onChoose) { mode ->
        stringResource(
            when (mode) {
                SearchOutputs.WHILE_TYPING -> R.string.search_outputs_typing
                SearchOutputs.ALWAYS -> R.string.search_outputs_always
                SearchOutputs.NO_RESULTS -> R.string.search_outputs_none
            }
        )
    }
}

/** Qué enseña la barra con el campo vacío. */
@Composable
private fun RecentsChoices(current: SearchRecents, onChoose: (SearchRecents) -> Unit) {
    WordChoices(SearchRecents.entries, current, onChoose) { mode ->
        stringResource(
            when (mode) {
                SearchRecents.APPS -> R.string.recents_apps
                SearchRecents.APPS_AND_PEOPLE -> R.string.recents_apps_people
                SearchRecents.PEOPLE -> R.string.recents_people
                SearchRecents.NONE -> R.string.recents_none
            }
        )
    }
}

/** Si la barra saca el teclado al abrirse o espera a que se toque el campo. */
@Composable
private fun KeyboardChoices(current: Boolean, onChoose: (Boolean) -> Unit) {
    WordChoices(listOf(true, false), current, onChoose) {
        stringResource(if (it) R.string.search_keyboard_open else R.string.search_keyboard_tap)
    }
}

/** Si desplazar los resultados esconde el teclado. */
@Composable
private fun ScrollKeyboardChoices(current: Boolean, onChoose: (Boolean) -> Unit) {
    WordChoices(listOf(false, true), current, onChoose) {
        stringResource(if (it) R.string.search_keyboard_scroll_hide else R.string.search_keyboard_scroll_stay)
    }
}

/** El fondo de la barra: opaco o con velo sobre el fondo de pantalla. */
@Composable
private fun BackdropChoices(current: Boolean, onChoose: (Boolean) -> Unit) {
    WordChoices(listOf(false, true), current, onChoose) {
        stringResource(if (it) R.string.search_backdrop_veil else R.string.search_backdrop_opaque)
    }
}

/** El avatar de una persona: su foto de la agenda o sus iniciales. Sin contactos no hay qué elegir. */
@Composable
private fun ContactPhotoChoices(photos: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    WordChoices(
        options = listOf(true, false),
        selected = photos,
        onSelect = { if (it != photos) onToggle() },
        enabled = enabled
    ) { stringResource(if (it) R.string.settings_photos_on else R.string.settings_photos_off) }
}

/** Acciones y accesos directos de apps en la barra. */
@Composable
private fun AppOptionsOption(context: SettingsContext) {
    val prefs = context.prefs
    ItemRow(
        modifier = Modifier.settingAnchor("search.app_options"),
        title = AnnotatedString(stringResource(R.string.settings_search_app_options)),
        leadingIcon = R.drawable.ic_more_vert,
        subtitle = stringResource(R.string.settings_search_app_options_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = prefs.searchAppOptions,
        onClick = { context.settings.toggleSearchAppOptions() }
    )
    ItemRow(
        modifier = Modifier.settingAnchor("search.app_shortcuts"),
        title = AnnotatedString(stringResource(R.string.settings_search_app_shortcuts)),
        leadingIcon = R.drawable.ic_open_in_new,
        subtitle = stringResource(R.string.settings_search_app_shortcuts_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = prefs.searchAppShortcuts,
        onClick = { context.settings.toggleSearchAppShortcuts() }
    )
}

/**
 * Teléfono escrito: un número tecleado sale como fila del marcador con Enter. El ejemplo enseña la
 * fila que lleva Enter al escribir un número con lo elegido: la del marcador, o la de buscar en la
 * web, que es la que queda con la opción apagada.
 */
@Composable
private fun DialOption(context: SettingsContext) {
    val dial = context.prefs.searchDial
    val number = stringResource(R.string.settings_search_dial_sample)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_search_dial)),
        leadingIcon = R.drawable.ic_channel_call,
        subtitle = "${stringResource(R.string.settings_search_dial_hint)} · «$number»",
        subtitleLines = Int.MAX_VALUE,
        checked = dial,
        onClick = { context.settings.toggleSearchDial() }
    )
}

/**
 * El ejemplo protagonista de lo que la barra ofrece al copiar algo. Encendido ([on]), tres filas
 * reales; apagado, la barra vacía sin tachar el texto.
 */
@Composable
private fun ClipboardPreview(on: Boolean) {
    SettingsExample(description = stringResource(R.string.settings_clipboard_preview_label)) {
        if (!on) {
            Note(stringResource(R.string.settings_clipboard_hint))
            SearchPill(
                hint = stringResource(R.string.search_hint_plain),
                onClick = {},
                modifier = Modifier.padding(horizontal = ExampleInset)
            )
            return@SettingsExample
        }
        ItemRow(
            title = AnnotatedString(stringResource(R.string.search_clip_url, "example.com")),
            leadingIcon = R.drawable.ic_link,
            subtitle = "https://example.com/",
            onClick = {}
        )
        ItemRow(
            title =
                AnnotatedString(
                    stringResource(R.string.search_clip_tracking, stringResource(R.string.carrier_ups))
                ),
            leadingIcon = R.drawable.ic_package,
            subtitle = stringResource(R.string.search_clip_tracking_sub, "1Z999AA10123456784"),
            onClick = {}
        )
        ItemRow(
            title = AnnotatedString(stringResource(R.string.search_clip_phone, "600 12 34 56")),
            leadingIcon = R.drawable.ic_channel_call,
            onClick = {}
        )
    }
}
