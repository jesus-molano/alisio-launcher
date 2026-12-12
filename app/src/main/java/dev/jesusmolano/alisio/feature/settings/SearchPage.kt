package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.search.FallbackTarget
import dev.jesusmolano.alisio.core.search.SearchOutputs
import dev.jesusmolano.alisio.core.search.SearchRecents
import dev.jesusmolano.alisio.core.search.visibleOutputs
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.contacts.ContactsRepository
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.feature.search.AppOptionsButton
import dev.jesusmolano.alisio.feature.search.AppShortcutChips
import dev.jesusmolano.alisio.feature.search.appLabel
import dev.jesusmolano.alisio.feature.search.webSearchApps
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.Avatar
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

private val PhotoPreviewSize = 56.dp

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

    // Lo que se ve al abrir la barra, que es lo que se usa a diario, va primero.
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
            leadingIcon = R.drawable.ic_home,
            subtitle = stringResource(R.string.settings_recents_skip_dock_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.recentsSkipDock,
            // Sin apps en Recientes no hay nada que saltar.
            enabled = prefs.searchRecents.showsApps,
            onClick = { settings.toggleRecentsSkipDock() }
        )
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

    // A dónde sale la barra cuando lo escrito no es de Alisio.
    SettingsGroup(stringResource(R.string.settings_section_search_out), id = "search.out") {
        ItemRow(
            modifier = Modifier.settingAnchor("search.assistant"),
            title = AnnotatedString(stringResource(R.string.settings_assistant)),
            icon = iconByPackage[prefs.assistantPackage],
            leadingIcon = R.drawable.ic_help,
            subtitle = assistantName ?: stringResource(R.string.settings_assistant_missing),
            subtitleLines = Int.MAX_VALUE,
            trailing = stringResource(R.string.settings_change),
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
            trailing = stringResource(R.string.settings_change),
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

    SettingsGroup(stringResource(R.string.settings_section_people), id = "search.people") {
        // Va primero porque las dos opciones de debajo dependen de ella.
        if (!access.contacts) RequirementRow(R.string.settings_needs_contacts, access.onContacts)
        SettingAnchor("search.contact_photos") {
            SubLabel(stringResource(R.string.settings_contact_photos), first = access.contacts)
            ContactPhotoChoices(
                photos = prefs.contactPhotos,
                enabled = access.contacts,
                contacts = contacts,
                onToggle = { settings.toggleContactPhotos() }
            )
        }
        SettingAnchor("search.favorites") {
            SubLabel(stringResource(R.string.settings_favorites))
            FavoritesOptions(context, home)
        }
    }

    SettingsGroup(stringResource(R.string.settings_group_apps), id = "search.apps") {
        AppOptionsOption(context)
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
        ClipboardPreview()
        // Encendido, el aviso del sistema, que es por lo que se apagaría; el secundario sigue diciendo para qué es.
        if (prefs.clipboardActions) Note(stringResource(R.string.settings_clipboard_on))
        // Un solo enlace para todo lo de Gemini en la barra: lo copiado y las respuestas van al mismo panel.
        GeminiLink(
            R.string.settings_gemini_link_bar,
            GeminiSection.BAR,
            listOf(
                GeminiFeature.WEB,
                GeminiFeature.COMMANDS,
                GeminiFeature.FIND_APPS,
                GeminiFeature.CLIP_TOOLS,
                GeminiFeature.CLIP_IMAGES
            ),
            prefs,
            gemini,
            onOpenGemini
        )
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

private val OutputsPreviewHeight = 48.dp
private val MiniFieldHeight = 12.dp
private val MiniChipHeight = 6.dp
private val MiniRowHeight = 10.dp
private val MiniGap = 3.dp
private val MiniRowShape = RoundedCornerShape(3.dp)

// La fila de respaldo en miniatura: gris para que no se confunda con un resultado (AccentSoft) ni
// con el relleno de las salidas y el campo (Fill).
private val MiniFallbackColor = AlisioTokens.TextTertiary.copy(alpha = 0.22f)

/** Los tres casos que dibuja cada tesela de [OutputsChoices], de izquierda a derecha. */
private enum class MiniCase(val blank: Boolean, val fallback: Boolean) {
    EMPTY(blank = true, fallback = false),
    FOUND(blank = false, fallback = false),
    NOT_FOUND(blank = false, fallback = true)
}

/**
 * Cuándo salen las salidas de la barra. Cada tesela dibuja la barra a escala tres veces: vacía, con
 * algo escrito que encuentra un resultado y con algo escrito que no encuentra nada (la fila de
 * respaldo). Las salidas salen solo donde esta opción las enseña, y tantas como de verdad. Así las
 * tres teselas se distinguen sin leer.
 */
@Composable
private fun OutputsChoices(current: SearchOutputs, onChoose: (SearchOutputs) -> Unit) {
    ChoiceRow(SearchOutputs.entries.size, shown = current.ordinal) { tile ->
        SearchOutputs.entries.forEach { mode ->
            PreviewChoice(
                label =
                    stringResource(
                        when (mode) {
                            SearchOutputs.WHILE_TYPING -> R.string.search_outputs_typing
                            SearchOutputs.ALWAYS -> R.string.search_outputs_always
                            SearchOutputs.NO_RESULTS -> R.string.search_outputs_none
                        }
                    ),
                selected = mode == current,
                onClick = { onChoose(mode) },
                modifier = tile,
                previewHeight = OutputsPreviewHeight,
                // El fondo de la barra: sobre él, el campo y las salidas llevan su relleno de verdad.
                backdrop = Modifier.background(AlisioTokens.Background)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MiniCase.entries.forEach { case ->
                        val outputs = visibleOutputs(mode, case.blank, FallbackTarget.ASSISTANT, case.fallback)
                        val chips = listOf(outputs.assistant, outputs.web, outputs.play).count { it }
                        MiniBar(case, chips, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * La barra en miniatura: la fila de Enter si hay algo escrito (un resultado en acento o la fila de
 * respaldo, en gris), [chips] salidas y el campo.
 */
@Composable
private fun MiniBar(case: MiniCase, chips: Int, modifier: Modifier = Modifier) {
    val typed = !case.blank
    Column(
        modifier.height(OutputsPreviewHeight),
        verticalArrangement = Arrangement.spacedBy(MiniGap, Alignment.Bottom)
    ) {
        if (typed) {
            val row = if (case.fallback) MiniFallbackColor else AlisioTokens.AccentSoft
            Box(Modifier.fillMaxWidth().height(MiniRowHeight).background(row, MiniRowShape))
        }
        if (chips > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                // El hueco de las que no salen se queda vacío: las que se ven tienen el mismo ancho en todas.
                repeat(OUTPUT_COUNT) { index ->
                    if (index >= chips) {
                        Spacer(Modifier.weight(1f))
                        return@repeat
                    }
                    Box(
                        Modifier.weight(1f).height(MiniChipHeight).background(AlisioTokens.Fill, AlisioTokens.PillShape)
                    )
                }
            }
        }
        Box(
            Modifier.fillMaxWidth().height(MiniFieldHeight).background(AlisioTokens.Fill, AlisioTokens.PillShape),
            contentAlignment = Alignment.CenterStart
        ) {
            // Lo escrito: un trazo donde iría el texto.
            if (typed) {
                Box(
                    Modifier
                        .padding(start = 5.dp)
                        .fillMaxWidth(0.4f)
                        .height(2.dp)
                        .background(AlisioTokens.TextSecondary)
                )
            }
        }
    }
}

private const val OUTPUT_COUNT = 3

private val RecentsPreviewHeight = 64.dp
private val MiniIconSize = 8.dp
private val MiniKeyboardHeight = 22.dp
private const val MINI_ROWS = 2
private const val MINI_KEY_ROWS = 3
private const val MINI_KEYS = 6

/**
 * Qué enseña la barra con el campo vacío. Cada tesela la dibuja a escala, de arriba abajo como sale
 * (la lista va anclada al campo): personas (iconos redondos), apps (iconos cuadrados) y el campo.
 */
@Composable
private fun RecentsChoices(current: SearchRecents, onChoose: (SearchRecents) -> Unit) {
    ChoiceRow(SearchRecents.entries.size, shown = current.ordinal) { tile ->
        SearchRecents.entries.forEach { mode ->
            PreviewChoice(
                label =
                    stringResource(
                        when (mode) {
                            SearchRecents.APPS_AND_PEOPLE -> R.string.recents_apps_people
                            SearchRecents.PEOPLE -> R.string.recents_people
                            SearchRecents.NONE -> R.string.recents_none
                        }
                    ),
                selected = mode == current,
                onClick = { onChoose(mode) },
                modifier = tile,
                previewHeight = RecentsPreviewHeight,
                backdrop = Modifier.background(AlisioTokens.Background)
            ) {
                Column(
                    Modifier.fillMaxWidth().height(RecentsPreviewHeight),
                    verticalArrangement = Arrangement.spacedBy(MiniGap, Alignment.Bottom)
                ) {
                    if (mode.showsPeople) repeat(MINI_ROWS) { MiniRecentRow(CircleShape) }
                    if (mode.showsApps) repeat(MINI_ROWS) { MiniRecentRow(MiniRowShape) }
                    MiniField()
                }
            }
        }
    }
}

/** Una fila de Recientes en miniatura: el icono con [iconShape] y un trazo donde iría el nombre. */
@Composable
private fun MiniRecentRow(iconShape: Shape) {
    Row(
        Modifier.fillMaxWidth().height(MiniRowHeight).padding(horizontal = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(MiniIconSize).background(AlisioTokens.TextTertiary, iconShape))
        Box(Modifier.fillMaxWidth(0.6f).height(2.dp).background(AlisioTokens.TextSecondary))
    }
}

@Composable
private fun MiniField() {
    Box(Modifier.fillMaxWidth().height(MiniFieldHeight).background(AlisioTokens.Fill, AlisioTokens.PillShape))
}

/**
 * Si la barra saca el teclado al abrirse. Las dos teselas dibujan la barra vacía a escala: con el
 * teclado debajo o sin él, con la lista bajada hasta el pie.
 */
@Composable
private fun KeyboardChoices(current: Boolean, onChoose: (Boolean) -> Unit) {
    ChoiceRow(2) { tile ->
        listOf(true, false).forEach { show ->
            PreviewChoice(
                label =
                    stringResource(if (show) R.string.search_keyboard_open else R.string.search_keyboard_tap),
                selected = show == current,
                onClick = { onChoose(show) },
                modifier = tile,
                previewHeight = RecentsPreviewHeight,
                backdrop = Modifier.background(AlisioTokens.Background)
            ) {
                Column(
                    Modifier.fillMaxWidth().height(RecentsPreviewHeight),
                    verticalArrangement = Arrangement.spacedBy(MiniGap, Alignment.Bottom)
                ) {
                    repeat(MINI_ROWS) { MiniRecentRow(MiniRowShape) }
                    MiniField()
                    if (show) MiniKeyboard()
                }
            }
        }
    }
}

/**
 * Si desplazar los resultados esconde el teclado. Las teselas dibujan la barra con resultados: con el
 * teclado debajo y pocas filas a la vista, o sin él y la lista hasta el pie.
 */
@Composable
private fun ScrollKeyboardChoices(current: Boolean, onChoose: (Boolean) -> Unit) {
    ChoiceRow(2) { tile ->
        listOf(false, true).forEach { hide ->
            PreviewChoice(
                label =
                    stringResource(
                        if (hide) R.string.search_keyboard_scroll_hide else R.string.search_keyboard_scroll_stay
                    ),
                selected = hide == current,
                onClick = { onChoose(hide) },
                modifier = tile,
                previewHeight = RecentsPreviewHeight,
                backdrop = Modifier.background(AlisioTokens.Background)
            ) {
                Column(
                    Modifier.fillMaxWidth().height(RecentsPreviewHeight),
                    verticalArrangement = Arrangement.spacedBy(MiniGap, Alignment.Bottom)
                ) {
                    // Sin teclado caben el doble de filas: es lo que se gana al esconderlo.
                    repeat(if (hide) MINI_ROWS * 2 else MINI_ROWS) { MiniRecentRow(MiniRowShape) }
                    MiniField()
                    if (!hide) MiniKeyboard()
                }
            }
        }
    }
}

/**
 * El fondo de la barra: opaco o con velo. Las dos teselas dibujan la barra vacía a escala sobre las
 * franjas de muestra con los colores del fondo de pantalla ([rememberSampleStripes]), que el velo deja
 * entrever y el opaco tapa: pintar el fondo real pediría un permiso.
 */
@Composable
private fun BackdropChoices(current: Boolean, onChoose: (Boolean) -> Unit) {
    val stripes = rememberSampleStripes()
    ChoiceRow(2) { tile ->
        listOf(false, true).forEach { veil ->
            PreviewChoice(
                label = stringResource(if (veil) R.string.search_backdrop_veil else R.string.search_backdrop_opaque),
                selected = veil == current,
                onClick = { onChoose(veil) },
                modifier = tile,
                previewHeight = RecentsPreviewHeight,
                backdrop =
                    Modifier
                        .sampleStripes(stripes)
                        .background(if (veil) AlisioTokens.SearchVeil else AlisioTokens.Background)
            ) {
                Column(
                    Modifier.fillMaxWidth().height(RecentsPreviewHeight),
                    verticalArrangement = Arrangement.spacedBy(MiniGap, Alignment.Bottom)
                ) {
                    repeat(MINI_ROWS) { MiniRecentRow(MiniRowShape) }
                    MiniField()
                }
            }
        }
    }
}

/** El teclado en miniatura: unas filas de teclas. */
@Composable
private fun MiniKeyboard() {
    Column(
        Modifier.fillMaxWidth().height(MiniKeyboardHeight),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(MINI_KEY_ROWS) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(MINI_KEYS) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(AlisioTokens.Fill, MiniRowShape))
                }
            }
        }
    }
}

/**
 * El avatar de una persona: su foto de la agenda o sus iniciales. La tesela «Foto» enseña la de la
 * primera persona que tenga una; si nadie la tiene, el dibujo de una persona en su lugar. Sin el
 * permiso de contactos no hay fotos que leer y las dos teselas se atenúan.
 */
@Composable
private fun ContactPhotoChoices(photos: Boolean, enabled: Boolean, contacts: ContactsRepository, onToggle: () -> Unit) {
    val people by contacts.people.collectAsStateWithLifecycle()
    val sample = remember(people) { people.firstOrNull { it.photoUri != null } ?: people.firstOrNull() }
    val name = sample?.name ?: stringResource(R.string.settings_photos_sample)
    val photo = sample?.let { rememberContactPhoto(it, contacts.photos) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PreviewChoice(
            label = stringResource(R.string.settings_photos_on),
            selected = photos,
            onClick = { if (!photos) onToggle() },
            modifier = Modifier.weight(1f),
            enabled = enabled
        ) {
            if (photo != null) {
                Avatar(name, PhotoPreviewSize, photo = photo)
            } else {
                Box(Modifier.size(PhotoPreviewSize).background(AlisioTokens.Fill, CircleShape), Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_person),
                        contentDescription = null,
                        tint = AlisioTokens.TextSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
        PreviewChoice(
            label = stringResource(R.string.settings_photos_off),
            selected = !photos,
            onClick = { if (photos) onToggle() },
            modifier = Modifier.weight(1f),
            enabled = enabled
        ) { Avatar(name, PhotoPreviewSize) }
    }
}

/**
 * Acciones de app en la barra: el botón ⋮ con las órdenes sobre una app, y aparte los accesos propios
 * bajo la mejor app. El ejemplo es la mejor app tal como sale con lo elegido. Usa una app de verdad
 * (Chrome si está, si no la primera) para enseñar su icono; sin ninguna no hay fila que enseñar.
 */
@Composable
private fun AppOptionsOption(context: SettingsContext) {
    val prefs = context.prefs
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_search_app_options)),
        leadingIcon = R.drawable.ic_more_vert,
        subtitle = stringResource(R.string.settings_search_app_options_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = prefs.searchAppOptions,
        onClick = { context.settings.toggleSearchAppOptions() }
    )
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_search_app_shortcuts)),
        leadingIcon = R.drawable.ic_open_in_new,
        subtitle = stringResource(R.string.settings_search_app_shortcuts_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = prefs.searchAppShortcuts,
        onClick = { context.settings.toggleSearchAppShortcuts() }
    )
    val sample =
        remember(context.apps) {
            context.apps.firstOrNull { it.component.packageName == SAMPLE_PACKAGE } ?: context.apps.firstOrNull()
        }
    if (sample != null) {
        // Los chips de ejemplo son accesos de Chrome: bajo otra app enseñarían algo que nunca sale.
        val chips = prefs.searchAppShortcuts && sample.component.packageName == SAMPLE_PACKAGE
        SettingsExample(description = stringResource(R.string.settings_search_app_options_preview)) {
            Column {
                ItemRow(
                    title = AnnotatedString(sample.label),
                    icon = sample.icon,
                    enterTarget = true,
                    actions =
                        if (prefs.searchAppOptions) ({ AppOptionsButton(sample.label) {} }) else null,
                    onClick = {}
                )
                if (chips) {
                    AppShortcutChips(
                        labels =
                            listOf(
                                stringResource(R.string.settings_search_app_options_sample_tab),
                                stringResource(R.string.settings_search_app_options_sample_incognito)
                            ),
                        onOpen = {},
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
                    )
                }
            }
        }
    }
}

// La app del ejemplo de las acciones de app: sus accesos son los que enseñan los chips.
private const val SAMPLE_PACKAGE = "com.android.chrome"

/**
 * Teléfono escrito: un número tecleado sale como fila del marcador con Enter. El ejemplo enseña la
 * fila que lleva Enter al escribir un número con lo elegido: la del marcador, o la de buscar en la
 * web, que es la que queda con la opción apagada.
 */
@Composable
private fun DialOption(context: SettingsContext) {
    val dial = context.prefs.searchDial
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_search_dial)),
        leadingIcon = R.drawable.ic_channel_call,
        subtitle = stringResource(R.string.settings_search_dial_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = dial,
        onClick = { context.settings.toggleSearchDial() }
    )
    val number = stringResource(R.string.settings_search_dial_sample)
    SettingsExample(description = stringResource(R.string.settings_search_dial_preview, number)) {
        if (dial) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.search_clip_phone, number)),
                leadingIcon = R.drawable.ic_channel_call,
                enterTarget = true,
                onClick = {}
            )
        } else {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.search_ask_web, number)),
                leadingIcon = R.drawable.ic_search,
                enterTarget = true,
                onClick = {}
            )
        }
    }
}

/**
 * El ejemplo de lo que la barra ofrece al copiar algo: tres filas tal como salen en ella (un enlace,
 * un envío y un teléfono).
 */
@Composable
private fun ClipboardPreview() {
    SettingsExample(description = stringResource(R.string.settings_clipboard_preview_label)) {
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
