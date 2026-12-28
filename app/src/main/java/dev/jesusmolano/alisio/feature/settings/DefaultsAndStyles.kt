package dev.jesusmolano.alisio.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.settings.STYLE_DEFAULTS
import dev.jesusmolano.alisio.core.settings.STYLE_KEYS
import dev.jesusmolano.alisio.core.settings.STYLE_LARGE
import dev.jesusmolano.alisio.core.settings.STYLE_PURE_BLACK
import dev.jesusmolano.alisio.core.settings.SavedStyle
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.settings.defaultsKeys
import dev.jesusmolano.alisio.core.settings.nextStyleName
import dev.jesusmolano.alisio.core.settings.styleName
import dev.jesusmolano.alisio.core.theme.MonoTint
import dev.jesusmolano.alisio.core.theme.isDarkLine
import dev.jesusmolano.alisio.core.theme.lineColor
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.PageDefaults
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.ui.components.AlisioSheetHost
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.ThreadClock
import dev.jesusmolano.alisio.ui.components.TitleTextField
import dev.jesusmolano.alisio.ui.components.WordChoices
import dev.jesusmolano.alisio.ui.components.clockLook
import dev.jesusmolano.alisio.ui.components.formatClock
import dev.jesusmolano.alisio.ui.components.formatClockParts
import dev.jesusmolano.alisio.ui.components.rememberAccentColor
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioSurfaces
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.IconOutlineShape
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// La muestra de un aspecto: la hora y tres iconos sobre su superficie.
private val StylePreviewHeight = 72.dp
private val StyleIconBase = 18.dp
private val StyleIconGap = 6.dp
private const val STYLE_SAMPLE_ICONS = 3

/**
 * La acción «De serie» de la cabecera de una página (docs/AJUSTES.md §3.13): vuelve sus opciones a lo
 * de serie tras confirmarlo en una hoja, con Deshacer. Solo responde si algo difiere, y lo que dice a
 * TalkBack cuenta cuántas cosas cambian. Las páginas sin opciones guardadas (portada, Permisos) no la
 * llevan.
 */
@Composable
internal fun DefaultsAction(page: SettingsDestination, settings: AlisioSettings) {
    if (defaultsKeys(page).isEmpty()) return
    val defaults by remember(page) { settings.pageDefaults(page) }.collectAsStateWithLifecycle(null)
    val changes = defaults?.changed?.size ?: 0
    var confirming by remember(page) { mutableStateOf(false) }
    // La escritura y su Deshacer siguen tras cerrar la hoja: van en el ámbito de la cabecera.
    val scope = rememberCoroutineScope()
    RoundIconButton(
        icon = R.drawable.ic_restart,
        description =
            if (changes == 0) {
                stringResource(R.string.settings_defaults_none)
            } else {
                pluralStringResource(R.plurals.settings_defaults_description, changes, changes)
            },
        tint = if (changes == 0) AlisioTokens.Text.copy(alpha = AlisioTokens.DISABLED_ALPHA) else AlisioTokens.Text,
        onClick = { confirming = true },
        enabled = changes > 0
    )
    AlisioSheetHost(
        value = defaults.takeIf { confirming },
        onDismiss = { confirming = false },
        expanded = { false }
    ) { shown ->
        DefaultsContent(page, shown, settings, scope) { confirming = false }
    }
}

/**
 * Contenido que confirma «De serie»: qué cambia y, si se ve, el aspecto de antes y de después. Las
 * listas personales y lo de Room no se tocan (`PERSONAL_PREFS_KEYS`), y la hoja lo dice.
 */
@Composable
private fun DefaultsContent(
    page: SettingsDestination,
    defaults: PageDefaults,
    settings: AlisioSettings,
    scope: CoroutineScope,
    onDismiss: () -> Unit
) {
    val undo = LocalUndo.current
    val pageTitle = stringResource(page.title())
    val message = stringResource(R.string.undo_defaults, pageTitle)
    val separator = stringResource(R.string.list_separator)
    val titles = defaults.changed.mapNotNull { SETTING_OPTION_TITLES[it] }.map { stringResource(it) }
    SheetTitle(stringResource(R.string.settings_defaults_title))
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AlisioTokens.Outset)
    ) {
        Note(stringResource(R.string.settings_defaults_note))
        // Antes y después solo cuando la muestra cambia: en Ahora o en Búsqueda serían iguales.
        if (LookSample.of(defaults.before) != LookSample.of(defaults.after)) {
            Spacer(Modifier.height(AlisioTokens.LabelGap))
            Row(horizontalArrangement = Arrangement.spacedBy(AlisioTokens.Outset)) {
                StyleCompare(stringResource(R.string.settings_defaults_before), defaults.before, Modifier.weight(1f))
                StyleCompare(stringResource(R.string.settings_defaults_after), defaults.after, Modifier.weight(1f))
            }
        }
        SubLabel(pluralStringResource(R.plurals.settings_defaults_changes, titles.size, titles.size))
        Note(titles.joinToString(separator))
        Spacer(Modifier.height(AlisioTokens.GroupGap))
        PrimaryButton(
            text = stringResource(R.string.settings_defaults_confirm),
            icon = R.drawable.ic_restart,
            onClick = {
                scope.launch {
                    val before = settings.resetPage(page)
                    onDismiss()
                    if (before != null) {
                        val keys = defaultsKeys(page)
                        undo.show(message) { settings.restoreKeys(keys, before) }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset)
        )
        Spacer(Modifier.height(16.dp))
    }
}

/** El nombre de un estilo: el de la interfaz para los de serie y el suyo para los propios. */
@Composable
private fun styleLabel(style: SavedStyle): String = builtInStyleName(style.id)?.let { stringResource(it) } ?: style.name

@StringRes
private fun builtInStyleName(id: String): Int? = when (id) {
    STYLE_DEFAULTS -> R.string.style_defaults
    STYLE_PURE_BLACK -> R.string.style_pure_black
    STYLE_LARGE -> R.string.style_large
    else -> null
}

/**
 * La fila «Mis estilos» de la portada, bajo la miniatura: dice con qué estilo coincide el aspecto de
 * ahora o que es uno a mano sin guardar, y lleva a Mis estilos para guardarlo o elegir otro. Una
 * línea suelta con solo «Estilo propio» se leía como un título más. Se calcula en
 * `AlisioSettings.styles`, no en cada composición.
 */
@Composable
internal fun CoverStyleRow(settings: AlisioSettings) {
    val choices by settings.styles.collectAsStateWithLifecycle()
    val loaded = choices ?: return
    val openFocus = LocalOpenSettingFocus.current
    SettingsBlock {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_my_styles)),
            leadingIcon = R.drawable.ic_palette,
            subtitle =
                loaded.current?.let { stringResource(R.string.settings_style_line, styleLabel(it)) }
                    ?: stringResource(R.string.settings_style_custom),
            onClick = { openFocus("look.my_styles") }
        )
    }
}

/**
 * Aspecto › Mis estilos: los tres de serie y los propios, por su nombre. Tocar uno lo aplica, la
 * miniatura lo enseña y se puede deshacer; con uno propio puesto sale cómo cambiarle el nombre o
 * borrarlo. Debajo, «Guardar este aspecto».
 */
@Composable
internal fun MyStyles(context: SettingsContext) {
    val settings = context.settings
    val choices by settings.styles.collectAsStateWithLifecycle()
    val undo = LocalUndo.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var naming by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SavedStyle?>(null) }
    val options = choices?.options.orEmpty()
    val current = choices?.current
    SettingAnchor("look.my_styles") {
        WordChoices(
            options = options.map { it.first },
            selected = options.firstOrNull { it.first.id == current?.id }?.first,
            onSelect = { style ->
                if (style != null && style.id != current?.id) {
                    scope.launch {
                        val before = settings.applyStyle(style) ?: return@launch
                        val name = builtInStyleName(style.id)?.let(resources::getString) ?: style.name
                        undo.show(resources.getString(R.string.undo_style_applied, name)) {
                            settings.restoreKeys(STYLE_KEYS, before)
                        }
                    }
                }
            }
        ) { style -> style?.let { styleLabel(it) }.orEmpty() }
    }
    var ownStyle by remember { mutableStateOf<SavedStyle?>(null) }
    val own = current?.takeUnless { it.builtIn }
    if (own != null) ownStyle = own
    SettingReveal(visible = own != null) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_style_edit)),
            leadingIcon = R.drawable.ic_edit,
            onClick = { editing = ownStyle }
        )
    }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_save_style)),
        leadingIcon = R.drawable.ic_add,
        subtitle = stringResource(R.string.settings_save_style_hint),
        subtitleLines = Int.MAX_VALUE,
        onClick = { naming = true },
        modifier = Modifier.settingAnchor("look.save_style")
    )
    val suggested =
        nextStyleName(context.prefs.savedStyles) { resources.getString(R.string.settings_style_new_name, it) }
    AlisioSheetHost(
        value = if (naming) suggested else null,
        onDismiss = { naming = false },
        expanded = { false }
    ) { targetSuggested ->
        SaveStyleContent(
            suggested = targetSuggested,
            onSave = { typed ->
                val name = styleName(typed).ifEmpty { targetSuggested }
                settings.saveStyle(name)
                naming = false
                undo.inform(resources.getString(R.string.settings_style_saved, name))
            }
        )
    }
    AlisioSheetHost(
        value = editing,
        onDismiss = { editing = null },
        expanded = { false }
    ) { style ->
        EditStyleContent(
            style = style,
            onRename = { settings.renameStyle(style.id, it) },
            onDelete = {
                val before = context.prefs.savedStyles
                settings.deleteStyle(style.id)
                editing = null
                undo.show(resources.getString(R.string.undo_style_deleted, style.name)) { settings.setStyles(before) }
            }
        )
    }
}

/** Pide el nombre del estilo nuevo; en blanco vale [suggested]. */
@Composable
private fun SaveStyleContent(suggested: String, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    SheetTitle(stringResource(R.string.settings_save_style))
    TitleTextField(
        value = name,
        onValueChange = { name = it },
        placeholder = suggested,
        onEnter = { onSave(name) }
    )
    Note(stringResource(R.string.settings_save_style_hint), Modifier.padding(horizontal = AlisioTokens.Outset))
    Spacer(Modifier.height(AlisioTokens.GroupGap))
    PrimaryButton(
        text = stringResource(R.string.settings_style_save),
        onClick = { onSave(name) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Edge)
    )
    Spacer(Modifier.height(16.dp))
}

/**
 * La hoja de un estilo propio: su nombre como título editable, que se guarda al cerrar, y «Borrar el
 * estilo», que se puede deshacer.
 */
@Composable
private fun EditStyleContent(style: SavedStyle, onRename: (String) -> Unit, onDelete: () -> Unit) {
    var name by remember(style.id) { mutableStateOf(style.name) }
    var deleted by remember(style.id) { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(style.id) {
        onDispose {
            if (!deleted && styleName(name).isNotEmpty() && name != style.name) onRename(name)
        }
    }
    val focusManager = LocalFocusManager.current
    TitleTextField(
        value = name,
        onValueChange = { name = it },
        placeholder = stringResource(R.string.settings_style_name_hint),
        onEnter = { focusManager.clearFocus() }
    )
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_style_delete)),
        leadingIcon = R.drawable.ic_delete,
        secondary = true,
        onClick = {
            deleted = true
            onDelete()
        }
    )
    Spacer(Modifier.height(16.dp))
}

/**
 * Lo que dibuja la muestra de un estilo. Dos aspectos con la misma muestra se ven igual en la hoja de
 * «De serie», y entonces no se enseña el antes y el después.
 */
private data class LookSample(val values: List<Any?>) {
    companion object {
        fun of(prefs: Prefs) = LookSample(
            listOf(
                prefs.accent,
                prefs.customAccent,
                prefs.surfaceTone,
                prefs.surfaceTint,
                prefs.font,
                prefs.clockSize,
                prefs.clockWeight,
                prefs.clockFormat,
                prefs.clockAlign,
                prefs.clockLayout,
                prefs.lineTint,
                prefs.lineCustom,
                prefs.lineWidth,
                prefs.showSearchPill,
                prefs.iconStyle,
                prefs.monoTint,
                prefs.iconShape,
                prefs.iconScale
            )
        )
    }
}

/** Como [StyleTile], pero solo para mirar: el antes y el después de la hoja de «De serie». */
@Composable
private fun StyleCompare(label: String, look: Prefs, modifier: Modifier) {
    val accent = rememberAccentColor(look.accent, look.customAccent)
    val surfaces = remember(look.surfaceTone, look.surfaceTint, accent) {
        AlisioSurfaces.of(look.surfaceTone, accent.takeIf { look.surfaceTint })
    }
    Column(
        modifier
            .background(surfaces.background, AlisioTokens.CardShape)
            .padding(horizontal = AlisioTokens.ControlPadding, vertical = AlisioTokens.Outset),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().height(StylePreviewHeight), contentAlignment = Alignment.Center) {
            StyleSample(look, accent)
        }
        Spacer(Modifier.height(AlisioTokens.ControlPadding))
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = AlisioTokens.Text, maxLines = 1)
    }
}

/** La hora de [look] con su hilo y tres iconos con su forma, su tamaño y su color. */
@Composable
private fun StyleSample(look: Prefs, accent: Color) {
    val now = rememberNow()
    val center = look.clockAlign == ClockAlign.CENTER
    val iconColors =
        when {
            look.iconStyle == IconStyle.Monochrome && look.monoTint == MonoTint.ACCENT ->
                List(STYLE_SAMPLE_ICONS) { accent }

            look.iconStyle == IconStyle.Monochrome -> List(STYLE_SAMPLE_ICONS) { AlisioTokens.Text }

            else -> AlisioTokens.Accents.take(STYLE_SAMPLE_ICONS)
        }
    val iconSize = (StyleIconBase.value * look.iconScale.factor).roundToInt().dp
    val shape = IconOutlineShape.of(look.iconShape)
    val (hour, minute) = formatClockParts(now, look.clockFormat)
    val white = AlisioTokens.Text.toArgb()
    val line = lineColor(look.lineTint, look.lineCustom, white, dark = white, accent = accent.toArgb())
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(StyleIconGap)
    ) {
        ThreadClock(
            hour = hour,
            minute = minute,
            spoken = formatClock(now, look.clockFormat),
            look = look.clockLook(),
            scale = STYLE_CLOCK_SCALE,
            center = if (center) ({ width -> width / 2 }) else null,
            animate = false,
            // La muestra va sobre un tono oscuro: una línea para fondos claros se pinta clara.
            color = if (isDarkLine(line)) AlisioTokens.Text else Color(line)
        )
        // Solo los iconos que caben enteros: con Grande el tercero salía encogido al borde.
        BoxWithConstraints(
            Modifier.fillMaxWidth(),
            contentAlignment = if (center) Alignment.Center else Alignment.CenterStart
        ) {
            val fits = ((maxWidth + StyleIconGap) / (iconSize + StyleIconGap)).toInt().coerceAtLeast(1)
            Row(horizontalArrangement = Arrangement.spacedBy(StyleIconGap)) {
                iconColors.take(fits).forEach { color -> Box(Modifier.size(iconSize).background(color, shape)) }
            }
        }
    }
}

// La hora de la muestra, frente a la del Inicio: también la grande y la apilada caben en su alto.
private const val STYLE_CLOCK_SCALE = 0.3f
