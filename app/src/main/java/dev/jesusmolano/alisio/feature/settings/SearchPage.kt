package dev.jesusmolano.alisio.feature.settings

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.search.FallbackTarget
import dev.jesusmolano.alisio.core.search.SearchOutputs
import dev.jesusmolano.alisio.core.search.SearchRecents
import dev.jesusmolano.alisio.core.search.visibleOutputs
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.settings.PreviewAnchor
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.contacts.ContactsRepository
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.SearchPill
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.feature.search.AppOptionsButton
import dev.jesusmolano.alisio.feature.search.AppShortcutChips
import dev.jesusmolano.alisio.feature.search.appLabel
import dev.jesusmolano.alisio.feature.search.webSearchApps
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.Avatar
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.cristalPlate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Tres caben en media tesela, con hueco entre ellas.
private val PhotoPreviewSize = 36.dp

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
        SettingAnchor("search.home_pill") {
            SubLabel(stringResource(R.string.settings_home_search_pill))
            SwitchChoices(
                checked = prefs.showSearchPill,
                onCheckedChange = { show ->
                    settings.setShowSearchPill(show)
                    context.revealPreview(PreviewAnchor.BOTTOM)
                },
                offLabel = stringResource(R.string.settings_home_search_pill_hidden),
                onLabel = stringResource(R.string.settings_home_search_pill_visible)
            ) { on ->
                Box(
                    Modifier
                        .matchParentSize()
                        .clip(AlisioTokens.RowShape)
                        .exampleHomeBackdrop(prefs.wallpaperDim)
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    if (on) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(16.dp)
                                .cristalPlate(AlisioTokens.PillShape, AlisioTokens.Plate)
                        )
                    }
                }
            }
        }
        SettingAnchor("search.recents") {
            SubLabel(stringResource(R.string.settings_search_recents))
            RecentsChoices(
                current = prefs.searchRecents,
                apps = rememberSampleApps(context).take(MINI_ROWS),
                names = rememberSampleNames(contacts),
                onChoose = settings::setSearchRecents
            )
        }
        SettingAnchor("search.recents_skip_dock") {
            SubLabel(stringResource(R.string.settings_recents_skip_dock))
            SkipDockChoices(context)
            Note(stringResource(R.string.settings_recents_skip_dock_hint))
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
        ClipboardPreview(prefs.clipboardActions)
        // Encendido, el aviso del sistema, que es por lo que se apagaría; el secundario sigue diciendo para qué es.
        if (prefs.clipboardActions) Note(stringResource(R.string.settings_clipboard_on))
        // Enlace a las órdenes con Gemini en la barra.
        GeminiLink(
            R.string.settings_gemini_link_bar,
            GeminiSection.BAR,
            listOf(GeminiFeature.COMMANDS),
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

private val OutputsPreviewHeight = 64.dp
private val MiniFieldHeight = 12.dp
private val MiniChipHeight = 8.dp
private val MiniChipIcon = 6.dp
private val MiniRowHeight = 14.dp
private val MiniResultHeight = 10.dp
private val MiniGap = 3.dp
private val MiniRowShape = RoundedCornerShape(3.dp)
private val MiniAvatarSize = 14.dp
private val MiniAppIconSize = 12.dp
private val MiniRing = 1.5.dp

// El campo en miniatura: la píldora del pie del Inicio (`SearchPill`) a escala, en gris claro para
// que destaque sobre el fondo de la barra.
private val MiniFieldColor = AlisioTokens.TextSecondary.copy(alpha = 0.25f)

// La fila de un resultado en miniatura: el acento del destino de Enter, más fuerte que AccentSoft
// para que se vea a esta escala.
private const val MINI_RESULT_ALPHA = 0.35f

// La fila de respaldo en miniatura: gris para que no se confunda con un resultado ni con las salidas.
private val MiniFallbackColor = AlisioTokens.TextTertiary.copy(alpha = 0.4f)

/** Los casos que dibujan las teselas de [OutputsChoices], con el rótulo que llevan encima. */
private enum class MiniCase(val blank: Boolean, val fallback: Boolean, val mark: String) {
    EMPTY(blank = true, fallback = false, mark = "∅"),
    FOUND(blank = false, fallback = false, mark = "a"),
    NOT_FOUND(blank = false, fallback = true, mark = "?")
}

// Las salidas en el orden en que salen: el asistente, la web y Play Store.
private val OutputIcons = listOf(R.drawable.ic_auto_awesome, R.drawable.ic_search, R.drawable.ic_play)

/**
 * Cuándo salen las salidas de la barra. Cada tesela dibuja la barra a escala dos veces: vacía (∅) y
 * con algo escrito, que encuentra un resultado (a) o, en «Sin resultados», no encuentra nada (?). Las
 * salidas, en acento y con su icono, salen solo donde esta opción las enseña. Así las tres teselas se
 * distinguen sin leer.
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
                // «Sin resultados» solo se distingue cuando no se encuentra nada: su segundo caso es ese.
                val typed = if (mode == SearchOutputs.NO_RESULTS) MiniCase.NOT_FOUND else MiniCase.FOUND
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(MiniCase.EMPTY, typed).forEach { case ->
                        val outputs = visibleOutputs(mode, case.blank, FallbackTarget.ASSISTANT, case.fallback)
                        val shown = listOf(outputs.assistant, outputs.web, outputs.play)
                        MiniBar(case, shown, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * La barra en miniatura bajo el rótulo de su caso: la fila de Enter si hay algo escrito (un resultado
 * en acento o la fila de respaldo, en gris), las salidas que se ven ([shown], en el orden de
 * [OutputIcons]) y el campo.
 */
@Composable
private fun MiniBar(case: MiniCase, shown: List<Boolean>, modifier: Modifier = Modifier) {
    val typed = !case.blank
    val accent = AlisioTokens.Accent
    Column(
        modifier.height(OutputsPreviewHeight),
        verticalArrangement = Arrangement.spacedBy(MiniGap, Alignment.Bottom)
    ) {
        Text(
            text = case.mark,
            style = MaterialTheme.typography.labelSmall,
            color = AlisioTokens.TextSecondary,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(Modifier.weight(1f))
        if (typed) {
            val row = if (case.fallback) MiniFallbackColor else accent.copy(alpha = MINI_RESULT_ALPHA)
            Box(Modifier.fillMaxWidth().height(MiniResultHeight).background(row, MiniRowShape))
        }
        if (shown.any { it }) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                // El hueco de las que no salen se queda vacío: las que se ven tienen el mismo ancho en todas.
                shown.forEachIndexed { index, visible ->
                    if (!visible) {
                        Spacer(Modifier.weight(1f))
                        return@forEachIndexed
                    }
                    Box(
                        Modifier.weight(1f).height(MiniChipHeight).background(accent, AlisioTokens.PillShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(OutputIcons[index]),
                            contentDescription = null,
                            tint = AlisioTokens.OnAccent,
                            modifier = Modifier.size(MiniChipIcon)
                        )
                    }
                }
            }
        }
        MiniField(typed = typed)
    }
}

private val RecentsPreviewHeight = 80.dp

// El teclado ocupa media tesela, como en el teléfono ocupa media pantalla.
private val MiniKeyboardHeight = RecentsPreviewHeight / 2
private const val MINI_ROWS = 2
private const val MINI_KEY_ROWS = 4
private const val MINI_KEYS = 6
private const val MINI_KEYBOARD_ALPHA = 0.18f
private const val MINI_KEY_ALPHA = 0.35f

// El teclado que se va: a medias y desvaído bajo la flecha.
private const val MINI_HIDING_ALPHA = 0.3f
private val MiniArrowSize = 16.dp
private val MiniTouchSize = 6.dp
private val MiniCursorHeight = 7.dp

/**
 * Qué enseña la barra con el campo vacío. Cada tesela la dibuja a escala, de arriba abajo como sale
 * (la lista va anclada al campo): personas con sus iniciales, apps con su icono real y el campo. Con
 * «Nada» solo queda el campo, con el cursor esperando.
 *
 * @param apps las apps de muestra (`rememberSampleApps`); [names], las personas.
 */
@Composable
private fun RecentsChoices(
    current: SearchRecents,
    apps: List<AppEntry>,
    names: List<String>,
    onChoose: (SearchRecents) -> Unit
) {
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
                    if (mode.showsPeople) names.take(MINI_ROWS).forEach { MiniRecentRow { MiniAvatar(it) } }
                    if (mode.showsApps) apps.forEach { MiniAppRow(it) }
                    MiniField(cursor = mode == SearchRecents.NONE)
                }
            }
        }
    }
}

/** Una fila de Recientes en miniatura: [icon] y un trazo donde iría el nombre. */
@Composable
private fun MiniRecentRow(icon: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(MiniRowHeight).padding(horizontal = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Box(Modifier.fillMaxWidth(0.6f).height(2.dp).background(AlisioTokens.TextSecondary))
    }
}

/** Una app de Recientes en miniatura, con su icono real; [ring] la marca con un aro de acento. */
@Composable
private fun MiniAppRow(app: AppEntry, ring: Boolean = false) {
    MiniRecentRow {
        if (ring) {
            // El aro va por fuera del icono, que encoge lo justo para que la fila no crezca.
            Box(Modifier.border(MiniRing, AlisioTokens.Accent, MiniRowShape).padding(MiniRing)) {
                AppIcon(app.icon, MiniAppIconSize - MiniRing * 2)
            }
        } else {
            AppIcon(app.icon, MiniAppIconSize)
        }
    }
}

/**
 * Las iniciales de una persona con el [Avatar] de verdad, dibujado a su tamaño de fila y reducido:
 * a [MiniAvatarSize] el texto del avatar no cabría en el círculo.
 */
@Composable
private fun MiniAvatar(name: String) {
    Box(Modifier.size(MiniAvatarSize), contentAlignment = Alignment.Center) {
        Avatar(
            name,
            AlisioTokens.IconSlot,
            Modifier.requiredSize(AlisioTokens.IconSlot).graphicsLayer {
                val scale = MiniAvatarSize / AlisioTokens.IconSlot
                scaleX = scale
                scaleY = scale
            }
        )
    }
}

/**
 * El campo de la barra en miniatura, como la píldora del Inicio (`SearchPill`): la lupa y, si hay
 * algo escrito ([typed]), un trazo donde iría el texto; con [cursor], el cursor en acento esperando.
 * [touch] marca en acento el punto donde se toca para sacar el teclado.
 */
@Composable
private fun MiniField(typed: Boolean = false, cursor: Boolean = false, touch: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(MiniFieldHeight)
            .cristalPlate(AlisioTokens.PillShape, MiniFieldColor)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = AlisioTokens.TextSecondary,
            modifier = Modifier.size(MiniChipIcon)
        )
        if (typed) Box(Modifier.fillMaxWidth(0.4f).height(2.dp).background(AlisioTokens.Text))
        if (cursor) Box(Modifier.size(1.5.dp, MiniCursorHeight).background(AlisioTokens.Accent))
        if (touch) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(MiniTouchSize).background(AlisioTokens.Accent, CircleShape))
            Spacer(Modifier.weight(1f))
        }
    }
}

/**
 * Las personas de muestra para las miniaturas de la barra: las primeras de la agenda o, sin ella, los
 * nombres de ejemplo.
 */
@Composable
private fun rememberSampleNames(contacts: ContactsRepository): List<String> {
    val people by contacts.people.collectAsStateWithLifecycle()
    val samples =
        listOf(
            stringResource(R.string.settings_photos_sample),
            stringResource(R.string.settings_photos_sample_2),
            stringResource(R.string.settings_photos_sample_3)
        )
    return remember(people, samples) { (people.map { it.name } + samples).take(samples.size) }
}

/**
 * Saltar en Recientes las apps que ya están en el dock. Las dos teselas dibujan el dock en miniatura
 * con sus cuatro apps reales y, debajo, Recientes: con ellas, las del dock salen con un aro de acento
 * (las repetidas); sin ellas, su sitio lo ocupan las siguientes. Sin apps en Recientes no hay nada
 * que saltar y las teselas se atenúan.
 */
@Composable
private fun SkipDockChoices(context: SettingsContext) {
    val dock = remember(context.dock) { context.dock.dockApps().take(MINI_DOCK_APPS) }
    val others =
        remember(context.apps, dock) {
            val keys = dock.map { it.key }.toSet()
            context.apps.filterNot { it.hidden || it.key in keys }.take(MINI_RECENTS)
        }
    SwitchChoices(
        // La opción es «sin las del dock»: encendida es la tesela «Sin ellas».
        checked = !context.prefs.recentsSkipDock,
        onCheckedChange = { context.settings.toggleRecentsSkipDock() },
        offLabel = stringResource(R.string.settings_recents_skip_dock_without),
        onLabel = stringResource(R.string.settings_recents_skip_dock_with),
        enabled = context.prefs.searchRecents.showsApps,
        previewHeight = RecentsPreviewHeight,
        backdrop = Modifier.background(AlisioTokens.Background)
    ) { withDock ->
        // Recientes de muestra: con las del dock, dos de ellas se cuelan entre las demás.
        val recents =
            if (withDock) {
                listOfNotNull(dock.getOrNull(0), others.getOrNull(0), dock.getOrNull(1))
            } else {
                others
            }
        Column(
            Modifier.fillMaxWidth().height(RecentsPreviewHeight),
            verticalArrangement = Arrangement.spacedBy(MiniGap, Alignment.Bottom)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) { dock.forEach { AppIcon(it.icon, MiniDockIconSize) } }
            recents.forEach { app -> MiniAppRow(app, ring = withDock && app in dock) }
        }
    }
}

private const val MINI_DOCK_APPS = 4
private const val MINI_RECENTS = 3
private val MiniDockIconSize = 16.dp

/**
 * Si la barra saca el teclado al abrirse. Las dos teselas dibujan la barra vacía a escala: con el
 * cursor en el campo y el teclado ocupando media pantalla, o sin teclado y con el punto donde se toca
 * el campo para sacarlo.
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
                    MiniResults(if (show) 1 else MINI_ROWS + 1)
                    MiniField(cursor = show, touch = !show)
                    if (show) MiniKeyboard()
                }
            }
        }
    }
}

/** [count] filas de resultados en miniatura: un trazo largo cada una, sin icono que distraiga. */
@Composable
private fun MiniResults(count: Int, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MiniGap)) {
        repeat(count) {
            MiniRecentRow { Box(Modifier.size(MiniAppIconSize).background(MiniFieldColor, MiniRowShape)) }
        }
    }
}

/**
 * Si desplazar los resultados esconde el teclado. Las teselas dibujan la barra con resultados y una
 * flecha sobre la lista, que es el gesto: con el teclado que se queda debajo, o con medio teclado
 * desvaído que se va bajo la flecha.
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
                    Box(contentAlignment = Alignment.Center) {
                        // Sin teclado caben más filas: es lo que se gana al esconderlo.
                        MiniResults(if (hide) MINI_ROWS else 1, Modifier.fillMaxWidth())
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_downward),
                            contentDescription = null,
                            tint = AlisioTokens.TextSecondary,
                            modifier = Modifier.size(MiniArrowSize)
                        )
                    }
                    MiniField(typed = true)
                    if (hide) {
                        MiniKeyboard(Modifier.height(MiniKeyboardHeight / 2).alpha(MINI_HIDING_ALPHA))
                    } else {
                        MiniKeyboard()
                    }
                }
            }
        }
    }
}

/**
 * El fondo de la barra: opaco o con velo. Las dos teselas dibujan la barra vacía a escala sobre
 * franjas de los acentos, de color vivo para que se vea cuánto deja pasar cada una: pintar el fondo
 * real pediría un permiso. El velo las desenfoca, como hace la barra con el fondo de pantalla
 * (`WallpaperBlur` en SearchScreen); el opaco las tapa.
 */
@Composable
private fun BackdropChoices(current: Boolean, onChoose: (Boolean) -> Unit) {
    val stripes = AlisioTokens.Accents
    val blur = with(LocalDensity.current) { SampleBlur.toPx() }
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
                        .blurredStripes(stripes, if (veil) blur else 0f)
                        .background(if (veil) AlisioTokens.SearchVeil else AlisioTokens.Background)
            ) {
                Column(
                    Modifier.fillMaxWidth().height(RecentsPreviewHeight),
                    verticalArrangement = Arrangement.spacedBy(MiniGap, Alignment.Bottom)
                ) {
                    MiniResults(MINI_ROWS)
                    MiniField()
                }
            }
        }
    }
}

private val SampleBlur = 6.dp

/**
 * Las franjas de muestra ([sampleStripes]) desenfocadas [radius] píxeles, solo ellas: la capa propia
 * deja nítido lo que la tesela pinta encima. Con radio 0 son las franjas tal cual.
 */
private fun Modifier.blurredStripes(colors: List<Color>, radius: Float): Modifier = drawWithCache {
    val layer = obtainGraphicsLayer()
    layer.renderEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Clamp) else null
    layer.record {
        val step = size.width / colors.size
        colors.forEachIndexed { index, color ->
            drawRect(color, topLeft = Offset(index * step, 0f), size = Size(step + 1f, size.height))
        }
    }
    onDrawBehind { drawLayer(layer) }
}

/**
 * El teclado en miniatura: un bloque gris con filas de teclas, del alto de media tesela salvo que
 * [modifier] diga otro.
 */
@Composable
private fun MiniKeyboard(modifier: Modifier = Modifier.height(MiniKeyboardHeight)) {
    Column(
        modifier
            .fillMaxWidth()
            .background(AlisioTokens.TextSecondary.copy(alpha = MINI_KEYBOARD_ALPHA), MiniRowShape)
            .padding(3.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val key = AlisioTokens.TextSecondary.copy(alpha = MINI_KEY_ALPHA)
        repeat(MINI_KEY_ROWS) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(MINI_KEYS) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(key, MiniRowShape))
                }
            }
        }
    }
}

/**
 * El avatar de una persona: su foto de la agenda o sus iniciales. Las teselas, sobre el fondo de la
 * barra para que se vea el círculo, enseñan tres personas: primero las que tienen foto. A quien no
 * la tiene, la tesela «Foto» le pone el retrato de muestra, para que se vea qué cambia. Sin el
 * permiso de contactos no hay fotos que leer y las dos teselas se atenúan.
 */
@Composable
private fun ContactPhotoChoices(photos: Boolean, enabled: Boolean, contacts: ContactsRepository, onToggle: () -> Unit) {
    val people by contacts.people.collectAsStateWithLifecycle()
    val sample = remember(people) { people.sortedBy { it.photoUri == null }.take(PHOTO_SAMPLES) }
    val names = rememberSampleNames(contacts)
    val portrait = rememberSamplePortrait()
    // Las fotos se leen aquí, una vez por persona, para las dos teselas.
    val shown = sample.map { it.name to rememberContactPhoto(it, contacts.photos) }
    val rows = (shown + names.drop(shown.size).map { it to null }).take(PHOTO_SAMPLES)
    ChoiceRow(2) { tile ->
        listOf(true, false).forEach { on ->
            PreviewChoice(
                label = stringResource(if (on) R.string.settings_photos_on else R.string.settings_photos_off),
                selected = photos == on,
                onClick = { if (photos != on) onToggle() },
                modifier = tile,
                enabled = enabled,
                backdrop = Modifier.background(AlisioTokens.Background)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rows.forEach { (name, photo) ->
                        Avatar(name, PhotoPreviewSize, photo = if (on) photo ?: portrait else null)
                    }
                }
            }
        }
    }
}

private const val PHOTO_SAMPLES = 3

/** El retrato de muestra (`R.drawable.sample_portrait`) como imagen, para ponerlo en un [Avatar]. */
@Composable
private fun rememberSamplePortrait(): Bitmap? {
    val android = LocalContext.current
    val side = with(LocalDensity.current) { PhotoPreviewSize.roundToPx() }
    return remember(side) { ContextCompat.getDrawable(android, R.drawable.sample_portrait)?.toBitmap(side, side) }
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
        val shortcuts = rememberSampleShortcuts(sample)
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
                if (prefs.searchAppShortcuts) {
                    AppShortcutChips(
                        labels = shortcuts,
                        onOpen = {},
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
                    )
                }
            }
        }
    }
}

// La app preferida para el ejemplo de las acciones de app: sus accesos se conocen sin preguntar.
private const val SAMPLE_PACKAGE = "com.android.chrome"
private const val SAMPLE_SHORTCUTS = 2

/**
 * Los accesos que enseñan los chips del ejemplo: los de Chrome, conocidos; los de otra app, pedidos a
 * `LauncherApps`, que solo responde a la app de inicio activa. Si no hay ninguno que leer, dos chips
 * genéricos, para que se vea dónde salen.
 */
@Composable
private fun rememberSampleShortcuts(app: AppEntry): List<String> {
    val android = LocalContext.current
    val chrome =
        listOf(
            stringResource(R.string.settings_search_app_options_sample_tab),
            stringResource(R.string.settings_search_app_options_sample_incognito)
        )
    val generic = (1..SAMPLE_SHORTCUTS).map { stringResource(R.string.settings_search_app_options_sample_generic, it) }
    val chromeSample = app.component.packageName == SAMPLE_PACKAGE
    val real by produceState(emptyList<String>(), app) {
        if (!chromeSample) value = withContext(Dispatchers.IO) { android.shortcutLabels(app) }
    }
    return when {
        chromeSample -> chrome
        real.isNotEmpty() -> real
        else -> generic
    }
}

/** Los nombres de los primeros accesos propios de [app], o ninguno si Alisio no puede leerlos. */
private fun Context.shortcutLabels(app: AppEntry): List<String> {
    val launcher = getSystemService(LauncherApps::class.java) ?: return emptyList()
    if (!launcher.hasShortcutHostPermission()) return emptyList()
    val query =
        LauncherApps.ShortcutQuery()
            .setPackage(app.component.packageName)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
            )
    val infos =
        try {
            launcher.getShortcuts(query, app.user).orEmpty()
        } catch (e: RuntimeException) {
            // Perfil bloqueado o permiso retirado entre la comprobación y la consulta: el ejemplo usa los genéricos.
            emptyList()
        }
    return infos
        .filter { it.isEnabled }
        .mapNotNull { (it.shortLabel ?: it.longLabel)?.toString()?.takeIf(String::isNotBlank) }
        .take(SAMPLE_SHORTCUTS)
}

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
        EnterOutcomeExample(on = dial, query = number) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.search_clip_phone, number)),
                leadingIcon = R.drawable.ic_channel_call,
                enterTarget = true,
                onClick = {}
            )
        }
    }
}

/**
 * El ejemplo de lo que la barra ofrece al copiar algo. Encendido ([on]), tres filas tal como salen en
 * ella (un enlace, un envío y un teléfono); apagado, la barra vacía con lo copiado tachado encima.
 */
@Composable
private fun ClipboardPreview(on: Boolean) {
    SettingsExample(description = stringResource(R.string.settings_clipboard_preview_label)) {
        if (!on) {
            Row(
                Modifier.padding(horizontal = ExampleInset, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_paste),
                    contentDescription = null,
                    tint = AlisioTokens.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.settings_clipboard),
                    style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.LineThrough),
                    color = AlisioTokens.TextSecondary
                )
            }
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
