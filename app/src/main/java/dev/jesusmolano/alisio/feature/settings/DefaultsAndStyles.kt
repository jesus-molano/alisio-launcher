package dev.jesusmolano.alisio.feature.settings

import android.graphics.Bitmap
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.icons.APP_ICON_DP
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
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.core.time.ClockLayout
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.PageDefaults
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.STACKED_CLOCK_SCALE
import dev.jesusmolano.alisio.feature.home.STACKED_LINE_HEIGHT_RATIO
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.TitleTextField
import dev.jesusmolano.alisio.ui.components.formatClock
import dev.jesusmolano.alisio.ui.components.formatClockParts
import dev.jesusmolano.alisio.ui.components.rememberAccentColor
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioSurfaces
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.IconOutlineShape
import dev.jesusmolano.alisio.ui.theme.LocalSurfaces
import dev.jesusmolano.alisio.ui.theme.fontsFor
import dev.jesusmolano.alisio.ui.theme.mattePlate
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// La tesela de un estilo: la hora y tres iconos sobre su superficie.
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
    val shown = defaults
    if (confirming && shown != null) {
        DefaultsSheet(page, shown, settings, scope) { confirming = false }
    }
}

/**
 * La hoja que confirma «De serie»: qué cambia y, si se ve, el aspecto de antes y de después. Las
 * listas personales y lo de Room no se tocan (`PERSONAL_PREFS_KEYS`), y la hoja lo dice.
 */
@Composable
private fun DefaultsSheet(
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
    AlisioSheet(onDismiss = onDismiss, expanded = false) {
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
                ChoiceRow(2) { tile ->
                    listOf(
                        R.string.settings_defaults_before to defaults.before,
                        R.string.settings_defaults_after to defaults.after
                    ).forEach { (label, look) -> StyleCompare(stringResource(label), look, tile) }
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
}

/** El nombre de un estilo: el de la interfaz para los de serie y el suyo para los propios. */
@Composable
private fun styleLabel(style: SavedStyle): String = when (style.id) {
    STYLE_DEFAULTS -> stringResource(R.string.style_defaults)
    STYLE_PURE_BLACK -> stringResource(R.string.style_pure_black)
    STYLE_LARGE -> stringResource(R.string.style_large)
    else -> style.name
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
 * Aspecto › Mis estilos: una tesela por estilo (los tres de serie y los propios), con su aspecto
 * dibujado. Tocar una lo aplica con Deshacer; mantener una propia la renombra o la borra. Debajo,
 * «Guardar este aspecto».
 */
@Composable
internal fun MyStyles(context: SettingsContext, home: HomeViewModel) {
    val settings = context.settings
    // Las mismas apps en todas las teselas: así solo cambia lo que cambia el estilo.
    val sampleApps =
        remember(context.apps, context.dock) {
            (context.dock.dockApps() + context.apps).distinctBy { it.key }.take(STYLE_SAMPLE_ICONS)
        }
    val choices by settings.styles.collectAsStateWithLifecycle()
    val undo = LocalUndo.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var naming by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SavedStyle?>(null) }
    val options = choices?.options.orEmpty()
    val current = choices?.current
    SettingAnchor("look.my_styles") {
        val chosen = options.indexOfFirst { it.first.id == current?.id }.coerceAtLeast(0)
        ChoiceRow(options.size, shown = chosen) { tile ->
            options.forEach { (style, look) ->
                val label = styleLabel(style)
                val applied = stringResource(R.string.undo_style_applied, label)
                StyleTile(
                    label = label,
                    look = look,
                    sampleApps = sampleApps,
                    home = home,
                    selected = style.id == current?.id,
                    onClick = {
                        if (style.id != current?.id) {
                            scope.launch {
                                val before = settings.applyStyle(style) ?: return@launch
                                undo.show(applied) { settings.restoreKeys(STYLE_KEYS, before) }
                            }
                        }
                    },
                    modifier = tile,
                    onLongClick = { editing = style }.takeUnless { style.builtIn },
                    onLongClickLabel = stringResource(R.string.settings_style_edit)
                )
            }
        }
    }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_save_style)),
        leadingIcon = R.drawable.ic_add,
        subtitle = stringResource(R.string.settings_save_style_hint),
        subtitleLines = Int.MAX_VALUE,
        onClick = { naming = true },
        modifier = Modifier.settingAnchor("look.save_style")
    )
    if (naming) {
        val suggested =
            nextStyleName(context.prefs.savedStyles) { resources.getString(R.string.settings_style_new_name, it) }
        SaveStyleSheet(
            suggested = suggested,
            onSave = { typed ->
                val name = styleName(typed).ifEmpty { suggested }
                settings.saveStyle(name)
                naming = false
                undo.inform(resources.getString(R.string.settings_style_saved, name))
            },
            onDismiss = { naming = false }
        )
    }
    editing?.let { style ->
        EditStyleSheet(
            style = style,
            onRename = { settings.renameStyle(style.id, it) },
            onDelete = {
                val before = context.prefs.savedStyles
                settings.deleteStyle(style.id)
                editing = null
                undo.show(resources.getString(R.string.undo_style_deleted, style.name)) { settings.setStyles(before) }
            },
            onDismiss = { editing = null }
        )
    }
}

/** Pide el nombre del estilo nuevo; en blanco vale [suggested]. */
@Composable
private fun SaveStyleSheet(suggested: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlisioSheet(onDismiss = onDismiss, expanded = false) {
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
}

/**
 * La hoja de un estilo propio: su nombre como título editable, que se guarda al cerrar, y «Borrar el
 * estilo», que se puede deshacer.
 */
@Composable
private fun EditStyleSheet(style: SavedStyle, onRename: (String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var name by remember(style.id) { mutableStateOf(style.name) }
    // Un nombre en blanco no se guarda: el estilo se queda con el que tenía.
    val close = {
        if (styleName(name).isNotEmpty() && name != style.name) onRename(name)
        onDismiss()
    }
    AlisioSheet(onDismiss = close, expanded = false) {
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
            onClick = onDelete
        )
        Spacer(Modifier.height(16.dp))
    }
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
                prefs.showSearchPill,
                prefs.iconStyle,
                prefs.monoTint,
                prefs.iconShape,
                prefs.iconScale
            )
        )
    }
}

/**
 * Una tesela con el pie del Inicio de [look] reducido: su superficie de fondo, la hora con su letra,
 * tamaño y grosor, tres apps reales ([sampleApps]) dibujadas con su estilo, forma y tamaño, y la
 * píldora con su placa. Bajo el nombre, lo que el estilo cambia frente a lo de serie. TalkBack lee
 * solo [label] y ese resumen.
 */
@Composable
private fun StyleTile(
    label: String,
    look: Prefs,
    sampleApps: List<AppEntry>,
    home: HomeViewModel,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null
) {
    val accent = rememberAccentColor(look.accent, look.customAccent)
    val surfaces = remember(look.surfaceTone, look.surfaceTint, accent) {
        AlisioSurfaces.of(look.surfaceTone, accent.takeIf { look.surfaceTint })
    }
    val icons by produceState(
        emptyList<Bitmap>(),
        look.iconStyle,
        look.iconShape,
        sampleApps,
        look.packFallback,
        look.monoTint
    ) {
        value = home.previewIcons(look.iconStyle, look.iconShape, sampleApps, look.packFallback, look.monoTint)
    }
    PreviewChoice(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        previewHeight = StyleFooterHeight,
        backdrop = Modifier.background(surfaces.background),
        onLongClick = onLongClick,
        onLongClickLabel = onLongClickLabel,
        caption = styleChanges(look),
        previewAlignment = Alignment.BottomCenter
    ) {
        CompositionLocalProvider(LocalSurfaces provides surfaces) { StyleFooter(look, icons) }
    }
}

// El pie reducido de una tesela de estilo: la hora, los iconos a la mitad de su lado y la píldora.
private val StyleFooterHeight = 112.dp
private const val STYLE_ICON_FACTOR = 0.5f
private val StylePillHeight = 18.dp

/** El pie de [look] a escala, con las superficies de [LocalSurfaces]: la hora, [icons] y la píldora. */
@Composable
private fun StyleFooter(look: Prefs, icons: List<Bitmap>) {
    val fonts = remember(look.font) { fontsFor(look.font) }
    val now = rememberNow()
    val headline = MaterialTheme.typography.headlineSmall
    val center = look.clockAlign == ClockAlign.CENTER
    val iconSize = (look.iconScale.sizeDp(APP_ICON_DP) * STYLE_ICON_FACTOR).dp
    val clockStyle =
        headline.copy(
            fontFamily = fonts.display,
            fontWeight = AlisioTokens.clockWeight(look.clockWeight),
            fontSize = headline.fontSize * AlisioTokens.clockScale(look.clockSize)
        )
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(StyleIconGap)
    ) {
        SampleMiniClock(now, look, clockStyle, center)
        // Solo los iconos que caben enteros: con Grande el tercero salía encogido al borde de la tesela.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fits = ((maxWidth + StyleIconGap) / (iconSize + StyleIconGap)).toInt().coerceAtLeast(1)
            Row(horizontalArrangement = Arrangement.spacedBy(StyleIconGap)) {
                icons.take(fits).forEach { AppIcon(it, iconSize) }
            }
        }
        if (look.showSearchPill) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(StylePillHeight)
                    .mattePlate(
                        AlisioTokens.PillShape,
                        AlisioTokens.homePlate(look.plateOpacity, look.plateDensity).fill
                    )
            )
        }
    }
}

@Composable
private fun SampleMiniClock(
    now: java.time.ZonedDateTime,
    look: Prefs,
    base: androidx.compose.ui.text.TextStyle,
    center: Boolean
) {
    if (look.clockLayout == ClockLayout.STACKED) {
        val (hourWeight, minuteWeight) = AlisioTokens.stackedWeights(look.clockWeight)
        val stackedSize = base.fontSize * STACKED_CLOCK_SCALE
        val stacked = base.copy(fontSize = stackedSize, lineHeight = stackedSize * STACKED_LINE_HEIGHT_RATIO)
        val (hour, minute) = formatClockParts(now, look.clockFormat)
        Column(horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
            Text(text = hour, style = stacked.copy(fontWeight = hourWeight), color = AlisioTokens.Text, maxLines = 1)
            Text(
                text = minute,
                style = stacked.copy(fontWeight = minuteWeight),
                color = AlisioTokens.Text,
                maxLines = 1
            )
        }
    } else {
        Text(
            text = formatClock(now, look.clockFormat),
            style = base,
            color = AlisioTokens.Text,
            maxLines = 1
        )
    }
}

/**
 * Lo que [look] cambia frente a lo de serie y más se nota en el pie: el tono, el estilo y el tamaño de
 * los iconos y la placa («Negro · Mono · Placa 25 %»). `null` si no cambia nada de eso.
 */
@Composable
private fun styleChanges(look: Prefs): String? {
    val defaults = Prefs()
    val parts =
        buildList {
            if (look.surfaceTone != defaults.surfaceTone) add(stringResource(R.string.settings_surface_black))
            when (look.iconStyle) {
                IconStyle.Monochrome -> add(stringResource(R.string.icons_mono))
                IconStyle.System -> add(stringResource(R.string.icons_system))
                else -> Unit
            }
            if (look.iconScale != defaults.iconScale) {
                add(stringResource(R.string.settings_style_icons, look.iconScale.sizeDp(APP_ICON_DP)))
            }
            if (look.plateOpacity != defaults.plateOpacity) {
                add(stringResource(R.string.settings_style_plate, (look.plateOpacity.fillAlpha * PERCENT).roundToInt()))
            }
        }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private const val PERCENT = 100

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

@Composable
private fun StyleSample(look: Prefs, accent: Color) {
    val fonts = remember(look.font) { fontsFor(look.font) }
    val now = rememberNow()
    val headline = MaterialTheme.typography.headlineSmall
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
    val clockStyle =
        headline.copy(
            fontFamily = fonts.display,
            fontWeight = AlisioTokens.clockWeight(look.clockWeight),
            fontSize = headline.fontSize * AlisioTokens.clockScale(look.clockSize)
        )
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(StyleIconGap)
    ) {
        SampleMiniClock(now, look, clockStyle, center)
        // Como en StyleFooter: solo los iconos que caben enteros.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fits = ((maxWidth + StyleIconGap) / (iconSize + StyleIconGap)).toInt().coerceAtLeast(1)
            Row(horizontalArrangement = Arrangement.spacedBy(StyleIconGap)) {
                iconColors.take(fits).forEach { color -> Box(Modifier.size(iconSize).background(color, shape)) }
            }
        }
    }
}
