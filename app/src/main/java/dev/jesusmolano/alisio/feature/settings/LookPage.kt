package dev.jesusmolano.alisio.feature.settings

import android.graphics.Bitmap
import android.graphics.Typeface
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.dock.dockIconSize
import dev.jesusmolano.alisio.core.icons.APP_ICON_DP
import dev.jesusmolano.alisio.core.icons.CustomIcon
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.icons.PackFallback
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.theme.FontChoice
import dev.jesusmolano.alisio.core.theme.GRAPHITE_BACKGROUND
import dev.jesusmolano.alisio.core.theme.MonoTint
import dev.jesusmolano.alisio.core.theme.PlateDensity
import dev.jesusmolano.alisio.core.theme.PlateOpacity
import dev.jesusmolano.alisio.core.theme.SurfaceTone
import dev.jesusmolano.alisio.core.theme.hexOf
import dev.jesusmolano.alisio.core.wallpaper.veilStops
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppKey
import dev.jesusmolano.alisio.data.apps.IconPackInfo
import dev.jesusmolano.alisio.data.media.NowPlaying
import dev.jesusmolano.alisio.data.settings.WallpaperDim
import dev.jesusmolano.alisio.feature.appmenu.AppIconSheet
import dev.jesusmolano.alisio.feature.home.DockSlot
import dev.jesusmolano.alisio.feature.home.DockSlotIcon
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.NowPlate
import dev.jesusmolano.alisio.feature.home.PlayerBar
import dev.jesusmolano.alisio.feature.home.SAMPLE_UNREAD_COUNT
import dev.jesusmolano.alisio.feature.home.SearchPill
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.feature.home.dockCellWidth
import dev.jesusmolano.alisio.feature.home.rememberAppLook
import dev.jesusmolano.alisio.feature.home.rememberDockIconSize
import dev.jesusmolano.alisio.feature.search.searchPlayStore
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.formatClock
import dev.jesusmolano.alisio.ui.components.referenceOutline
import dev.jesusmolano.alisio.ui.components.rememberLightWallpaper
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.rememberWallpaperColors
import dev.jesusmolano.alisio.ui.components.wallpaperVeil
import dev.jesusmolano.alisio.ui.theme.AlisioSurfaces
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.HomePlate
import dev.jesusmolano.alisio.ui.theme.IconOutlineShape
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.LocalSurfaces
import dev.jesusmolano.alisio.ui.theme.fontsFor
import dev.jesusmolano.alisio.ui.theme.mattePlate
import kotlin.math.min
import kotlin.math.roundToInt

private val VeilPreviewHeight = 88.dp

// La píldora de muestra de la opacidad de las placas: cabe en la tesela y deja ver el fondo alrededor.
private val PlatePreviewHeight = 36.dp

// El asa de la hoja de muestra de las superficies: la de `AlisioSheet` (32 × 4 dp) a menor escala.
private val SampleHandleWidth = 24.dp
private val SampleHandleHeight = 3.dp

// El pie de muestra de cada densidad, a esta fracción de su tamaño: cabe entero en media fila.
private const val DENSITY_TILE_SCALE = 0.75f

// El pie de muestra de cada opacidad: en un tercio de fila, a la mitad de su tamaño.
private const val PLATE_TILE_SCALE = 0.5f

// Lo ancho que es el pie (Ahora, el reproductor y la píldora) en el Inicio del S26: 412 dp de pantalla
// menos sus márgenes. La muestra nunca se dibuja más ancha que su tesela.
private val FooterReferenceWidth = 360.dp
private val PlateFooterPreviewHeight = 112.dp

// La raya que marca lo alto que llega el pie Normal en las teselas de densidad.
private const val REFERENCE_MARK_ALPHA = 0.4f
private val ReferenceMark = 1.dp

private const val PERCENT = 100

// El dock de muestra con y sin placa: tres huecos y el aire de la placa caben en media fila.
private val DockPlateSampleIcon = 32.dp
private val DockPlateSampleCell = 44.dp
private val DockPlateSampleInset = 16.dp

// Una tesela de estilo de iconos: cuatro apps en 2 × 2 (docs/DISENO.md §6.9).
private val StyleIconSize = 40.dp
private val StyleIconGap = 8.dp
private const val STYLE_APPS = 4

/**
 * Aspecto: el fondo, el color y la letra de Alisio. Cada opción se elige tocando su resultado
 * dibujado, y el Inicio en miniatura de arriba lo enseña en su sitio en cuanto se toca.
 *
 * @param home calcula el color del día de muestra.
 * @param onWallpaper abre el selector de fondo de pantalla del sistema.
 */
@Composable
internal fun LookPage(
    context: SettingsContext,
    home: HomeViewModel,
    onWallpaper: () -> Unit,
    wallpaper: WallpaperActions
) {
    val prefs = context.prefs
    val settings = context.settings
    val openFocus = LocalOpenSettingFocus.current
    // Lo más usado arriba (docs/AJUSTES.md §3.1): los estilos guardados, el color y su tono de noche,
    // el fondo con los que rotan al lado, lo que va encima, la letra y la pantalla, que es del sistema.
    SettingsGroup(stringResource(R.string.settings_my_styles), first = true, id = "look.styles") {
        MyStyles(context, home)
    }

    SettingsGroup(stringResource(R.string.settings_accent), id = "look.accent") {
        AccentChoices(context)
    }

    SettingsGroup(stringResource(R.string.settings_night_accent_group), id = "look.night_accent") {
        DayAccentOptions(context, home)
    }

    SettingsGroup(stringResource(R.string.settings_section_wallpaper), id = "look.wallpaper") {
        val rotating = prefs.wallpaperRotation && prefs.wallpaperFolder != null
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_wallpaper)),
            leadingIcon = R.drawable.ic_wallpaper,
            titleMark = R.drawable.ic_open_in_new,
            // Con los fondos que rotan encendidos, el fondo puesto cambia solo: la fila lo dice.
            subtitle = stringResource(R.string.settings_wallpaper_rotating).takeIf { rotating },
            subtitleLines = Int.MAX_VALUE,
            onClick = onWallpaper,
            modifier = Modifier.settingAnchor("look.wallpaper_picker")
        )
        SettingAnchor("look.wallpaper_dim") {
            SubLabel(stringResource(R.string.settings_wallpaper_dim))
            VeilChoices(prefs.wallpaperDim, settings::setWallpaperDim)
        }
    }

    // Junto al fondo, que es lo que cambian.
    SettingsGroup(stringResource(R.string.settings_wallpaper_rotation), id = "look.rotation") {
        WallpaperRotationOptions(context, wallpaper)
    }

    // El tinte de las superficies es el acento de arriba. La propia página cambia al tocar.
    SettingsGroup(stringResource(R.string.settings_surfaces), id = "look.surfaces") {
        SettingAnchor("look.surface_tone") {
            SurfaceChoices(prefs.surfaceTone, prefs.surfaceTint, settings::setSurfaceTone)
        }
        SettingAnchor("look.surface_tint") {
            SubLabel(stringResource(R.string.settings_surface_tint))
            Note(stringResource(R.string.settings_surface_tint_hint))
            SurfaceTintChoices(prefs.surfaceTone, prefs.surfaceTint) { on ->
                if (on != prefs.surfaceTint) settings.toggleSurfaceTint()
            }
        }
    }

    // Cuánto tapan el fondo la barra, Ahora y el reproductor: la miniatura de arriba lo enseña
    // sobre el fondo de verdad, y cada tesela, sobre el velo elegido.
    SettingsGroup(stringResource(R.string.settings_plate_opacity), id = "look.plate") {
        SettingAnchor("look.plate_opacity") {
            Note(stringResource(R.string.settings_plate_opacity_hint))
            PlateChoices(prefs.plateOpacity, prefs.wallpaperDim, settings::setPlateOpacity)
        }
        SettingAnchor("look.plate_density") {
            SubLabel(stringResource(R.string.settings_plate_density))
            PlateDensityChoices(prefs.plateDensity, prefs.plateOpacity, settings::setPlateDensity)
        }
    }

    SettingsGroup(stringResource(R.string.settings_font), id = "look.font") {
        FontChoices(prefs.font, AlisioTokens.clockWeight(prefs.clockWeight), settings::setFont)
        // Las teselas dibujan la hora con su grosor, que se elige en Inicio: un enlace a esa fila, no
        // otra opción.
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_font_weight_link)),
            leadingIcon = R.drawable.ic_home,
            subtitle = stringResource(R.string.settings_font_weight_link_hint),
            trailing = stringResource(R.string.settings_open),
            onClick = { openFocus("home.clock_weight") }
        )
    }

    // Toda la app: hojas, barra, Zonas, ajustes y el pulsado de los iconos.
    SettingsGroup(stringResource(R.string.settings_motion), id = "look.motion") {
        SettingAnchor("look.motion_style") { MotionChoices(prefs.motion, settings::setMotion) }
    }

    SettingsGroup(stringResource(R.string.settings_section_display), id = "look.screen") {
        // Se ve el efecto al momento en la propia página: la barra de arriba se va o vuelve.
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_hide_status_bar)),
            subtitle = stringResource(R.string.settings_hide_status_bar_hint),
            subtitleLines = Int.MAX_VALUE,
            leadingIcon = R.drawable.ic_smartphone,
            checked = prefs.hideStatusBar,
            onClick = { settings.toggleHideStatusBar() }
        )
    }
}

/**
 * Iconos: cómo se dibujan las apps en el dock, en Zonas y en Trazo. Va aparte de Aspecto para que
 * ninguna de las dos páginas sea un listado largo; el dock de la miniatura enseña cada cambio. Los
 * nombres bajo los iconos están en Dock y en Zonas, junto a lo demás de cada sitio.
 *
 * @param home dibuja los iconos de muestra en cada estilo y cambia el icono de una app.
 */
@Composable
internal fun IconsPage(context: SettingsContext, home: HomeViewModel) {
    SettingsGroup(stringResource(R.string.settings_icon_style), first = true, id = "icons.style") {
        IconStyleChoices(context, home)
    }

    SettingsGroup(stringResource(R.string.settings_icon_shape), id = "icons.shape") {
        IconShapeChoices(context, home)
    }

    SettingsGroup(stringResource(R.string.settings_icon_size), id = "icons.size") {
        IconScaleChoices(context, home)
    }

    SettingsGroup(stringResource(R.string.settings_live_icons), id = "icons.live") {
        LiveIconChoices(context)
    }

    // Al final: un icono elegido a mano para una app concreta es lo menos habitual.
    SettingsGroup(stringResource(R.string.settings_app_icons), id = "icons.app") {
        AppIconChoices(context, home)
    }
}

/**
 * Los nombres bajo los iconos del dock, con tres huecos reales dibujados con nombre y sin él. Con
 * muchos huecos, cada uno es más estrecho en el Inicio y los nombres se cortan: la muestra usa ese
 * ancho real (nunca más del que cabe en la tesela), para que el corte se vea antes de elegir.
 */
@Composable
internal fun DockLabelChoices(context: SettingsContext) {
    val prefs = context.prefs
    val dockSample = remember(context.dock) { context.dock.filter { it != DockSlot.Empty }.take(LABEL_APPS) }
    val dockIcon = rememberDockIconSize(context.dock.size)
    val iconSize = minOf(dockIcon, LabelIconSize)
    val cellWidth = minOf(dockCellWidth(dockIcon), LabelCellWidth)
    LabelChoices(shown = prefs.dockLabels, onToggle = { context.settings.setDockLabels(!prefs.dockLabels) }) { labels ->
        dockSample.forEach { slot ->
            DockIcon(
                label = slot.name(),
                showLabel = labels,
                size = iconSize,
                modifier = Modifier.width(cellWidth)
            ) { DockSlotIcon(slot, iconSize) }
        }
    }
}

/**
 * Los nombres bajo los iconos de Zonas. En Zonas están las apps que no caben en el dock: se enseñan
 * esas, las de nombre más corto, para que la muestra «con nombres» se lea entera en celdas tan
 * estrechas.
 */
@Composable
internal fun ZonesLabelChoices(context: SettingsContext) {
    val prefs = context.prefs
    val zoneSample =
        remember(context.apps, context.dock) {
            val inDock = context.dock.dockApps().mapTo(HashSet()) { it.key }
            val outside = context.apps.filter { it.key !in inDock }.sortedBy { it.label.length }
            (outside + context.apps).distinctBy { it.key }.take(LABEL_APPS)
        }
    LabelChoices(shown = prefs.zonesLabels, onToggle = context.settings::toggleZonesLabels) { labels ->
        zoneSample.forEach { app ->
            DockIcon(
                label = app.label,
                showLabel = labels,
                size = LabelIconSize,
                modifier = Modifier.width(LabelCellWidth)
            ) { AppIcon(app.icon, LabelIconSize) }
        }
    }
}

/**
 * El dock sin placa y con ella: tres huecos reales sobre las franjas de muestra con el velo elegido,
 * con la placa de la opacidad elegida (como la barra). Con placa los nombres pierden la sombra,
 * como en el Inicio.
 */
@Composable
internal fun DockPlateChoices(context: SettingsContext) {
    val prefs = context.prefs
    val lightWallpaper = rememberLightWallpaper()
    val stripes = rememberSampleStripes()
    val dockSample = remember(context.dock) { context.dock.filter { it != DockSlot.Empty }.take(LABEL_APPS) }
    ChoiceRow(2) { tile ->
        listOf(false, true).forEach { plate ->
            PreviewChoice(
                label = stringResource(
                    if (plate) R.string.settings_dock_plate_on else R.string.settings_dock_plate_off
                ),
                selected = prefs.dockPlate == plate,
                onClick = { context.settings.setDockPlate(plate) },
                modifier = tile,
                previewHeight = VeilPreviewHeight,
                backdrop =
                    Modifier
                        .sampleStripes(stripes)
                        .wallpaperVeil(prefs.wallpaperDim.factor, lightWallpaper)
            ) {
                Row(
                    Modifier
                        .then(
                            if (plate) {
                                Modifier.mattePlate(
                                    AlisioTokens.CardShape,
                                    AlisioTokens.homePlate(prefs.plateOpacity, prefs.plateDensity).fill
                                )
                            } else {
                                Modifier
                            }
                        )
                        // El mismo aire con y sin placa: los iconos no se mueven al cambiar de tesela.
                        .padding(horizontal = DockPlateSampleInset, vertical = AlisioTokens.TightGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dockSample.forEach { slot ->
                        DockIcon(
                            label = slot.name(),
                            showLabel = prefs.dockLabels,
                            size = DockPlateSampleIcon,
                            onWallpaper = !plate,
                            modifier = Modifier.width(DockPlateSampleCell).padding(vertical = AlisioTokens.TightGap)
                        ) { DockSlotIcon(slot, DockPlateSampleIcon) }
                    }
                }
            }
        }
    }
}

// Los números de muestra del contador: el último pasa del máximo y sale como «9+».
private val UNREAD_SAMPLE_COUNTS = listOf(1, SAMPLE_UNREAD_COUNT, 10)

/**
 * Cómo marca el dock lo sin leer: tres huecos reales del dock, cada uno con su punto o con un número
 * de muestra. Enseña cómo es, no cuántos avisos hay ahora.
 */
@Composable
internal fun UnreadStyleChoices(context: SettingsContext) {
    val prefs = context.prefs
    val dockSample = remember(context.dock) { context.dock.filter { it != DockSlot.Empty }.take(LABEL_APPS) }
    ChoiceRow(UnreadStyle.entries.size) { tile ->
        UnreadStyle.entries.forEach { style ->
            PreviewChoice(
                label =
                    stringResource(
                        when (style) {
                            UnreadStyle.DOT -> R.string.settings_unread_style_dot
                            UnreadStyle.COUNT -> R.string.settings_unread_style_count
                        }
                    ),
                selected = prefs.unreadStyle == style,
                onClick = { context.settings.setUnreadStyle(style) },
                modifier = tile
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    dockSample.forEachIndexed { index, slot ->
                        DockIcon(
                            label = slot.name(),
                            showLabel = false,
                            size = LabelIconSize,
                            unread = true,
                            // Uno, unos pocos y muchos: el contador se ve crecer a lo ancho hasta «9+».
                            unreadCount = UNREAD_SAMPLE_COUNTS.getOrNull(index).takeIf { style == UnreadStyle.COUNT },
                            modifier = Modifier.width(LabelCellWidth)
                        ) { DockSlotIcon(slot, LabelIconSize) }
                    }
                }
            }
        }
    }
}

private fun DockSlot.name(): String = when (this) {
    DockSlot.Empty -> ""
    is DockSlot.App -> app.label
    is DockSlot.Stack -> name
}

/**
 * Las apps con un icono elegido a mano, cada una con su hoja, y la fila que elige otra app para
 * cambiar el suyo. Es la misma hoja «Icono» del Interior de app.
 */
@Composable
private fun AppIconChoices(context: SettingsContext, home: HomeViewModel) {
    val look = rememberAppLook(home)
    var picking by remember { mutableStateOf(false) }
    // Por clave: la hoja sigue a la app aunque cambie su icono (y con él, su entrada) mientras está abierta.
    var editing by remember { mutableStateOf<AppKey?>(null) }
    context.apps.filter { it.customIcon != null }.forEach { app ->
        ItemRow(
            title = AnnotatedString(app.label),
            icon = app.icon,
            subtitle =
                stringResource(
                    if (app.customIcon is CustomIcon.Image) R.string.icon_source_image else R.string.icon_source_pack
                ),
            trailing = stringResource(R.string.settings_change),
            onClick = { editing = app.key }
        )
    }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_app_icon_pick)),
        leadingIcon = R.drawable.ic_image,
        onClick = { picking = true }
    )
    if (picking) {
        AppPickerSheet(
            title = stringResource(R.string.settings_app_icon_pick),
            items = context.apps,
            key = { it.key.toString() },
            label = { it.label },
            icon = { it.icon },
            chosen = { false },
            onPick = {
                picking = false
                editing = it.key
            },
            onDismiss = { picking = false }
        )
    }
    editing?.let { key ->
        val app = context.apps.firstOrNull { it.key == key }
        if (app == null) {
            editing = null
        } else {
            AppIconSheet(app, look, onDismiss = { editing = null })
        }
    }
}

/**
 * Cuánto se oscurece el fondo. Las teselas no enseñan el fondo real (leer la imagen pide «Acceso a
 * todos los archivos», que solo se usa para el acento si el dueño lo da en Aspecto → Acento,
 * `wallpaperImageAccessIntent`): pintan el mismo velo del Inicio sobre franjas con los colores del fondo, y
 * el fondo de verdad se ve cambiar en la miniatura de arriba. Bajo el nombre, el velo de arriba que
 * da con este fondo ([veilStops]): con uno claro hay un suelo y dos opciones pueden quedar iguales.
 */
@Composable
private fun VeilChoices(current: WallpaperDim, onChoose: (WallpaperDim) -> Unit) {
    val time = formatClock(rememberNow())
    val lightWallpaper = rememberLightWallpaper()
    val stripes = rememberSampleStripes()
    val medium = veilStops(WallpaperDim.MEDIUM.factor, lightWallpaper)
    ChoiceRow(WallpaperDim.entries.size) { tile ->
        WallpaperDim.entries.forEach { dim ->
            val stops = veilStops(dim.factor, lightWallpaper)
            val sameAsMedium =
                dim != WallpaperDim.MEDIUM && stops.top == medium.top && stops.middle == medium.middle
            PreviewChoice(
                caption =
                    if (sameAsMedium) {
                        stringResource(R.string.settings_dim_same_as_medium)
                    } else {
                        stringResource(R.string.settings_percent, (stops.top * PERCENT).roundToInt())
                    },
                label =
                    stringResource(
                        when (dim) {
                            WallpaperDim.LIGHT -> R.string.settings_dim_light
                            WallpaperDim.MEDIUM -> R.string.settings_dim_medium
                            WallpaperDim.STRONG -> R.string.settings_dim_strong
                        }
                    ),
                selected = dim == current,
                onClick = { onChoose(dim) },
                modifier = tile,
                previewHeight = VeilPreviewHeight,
                backdrop =
                    Modifier
                        .sampleStripes(stripes)
                        .wallpaperVeil(dim.factor, lightWallpaper)
            ) {
                // Encoge en lugar de cortarse: la tesela de un tercio no cabe la hora de 40 sp.
                Text(
                    text = time,
                    style = AlisioTokens.Numeral,
                    color = AlisioTokens.Text,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(maxFontSize = AlisioTokens.Numeral.fontSize)
                )
            }
        }
    }
}

/**
 * Los tonos de las superficies: cada tesela se parte en dos mitades, a la izquierda el otro tono como
 * referencia y a la derecha el de la opción. Cada mitad pinta, sobre su fondo, una fila de ajustes y
 * el borde de una hoja con su asa, con el tinte del acento si está encendido: Grafito y Negro solo se
 * distinguen puestos uno junto al otro.
 */
@Composable
private fun SurfaceChoices(current: SurfaceTone, tint: Boolean, onChoose: (SurfaceTone) -> Unit) {
    val accent = AlisioTokens.Accent.takeIf { tint }
    ChoiceRow(SurfaceTone.entries.size) { tile ->
        SurfaceTone.entries.forEach { tone ->
            val other = SurfaceTone.entries.first { it != tone }
            val surfaces = remember(tone, accent) { AlisioSurfaces.of(tone, accent) }
            val reference = remember(other, accent) { AlisioSurfaces.of(other, accent) }
            PreviewChoice(
                label =
                    stringResource(
                        when (tone) {
                            SurfaceTone.GRAPHITE -> R.string.settings_surface_graphite
                            SurfaceTone.BLACK -> R.string.settings_surface_black
                        }
                    ),
                selected = tone == current,
                onClick = { onChoose(tone) },
                modifier = tile,
                previewHeight = VeilPreviewHeight,
                caption =
                    when (tone) {
                        SurfaceTone.GRAPHITE -> hexOf(GRAPHITE_BACKGROUND)
                        SurfaceTone.BLACK -> stringResource(R.string.settings_surface_black_caption)
                    }
            ) {
                Row(
                    Modifier.matchParentSize().clip(AlisioTokens.RowShape),
                    horizontalArrangement = Arrangement.spacedBy(SurfaceSampleGap)
                ) {
                    SurfaceHalf(reference, Modifier.weight(1f))
                    SurfaceHalf(surfaces, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Media tesela de tono: [SurfaceSample] con [surfaces], sobre su fondo. */
@Composable
private fun SurfaceHalf(surfaces: AlisioSurfaces, modifier: Modifier) {
    Box(
        modifier.fillMaxHeight().background(surfaces.background).padding(AlisioTokens.TightGap),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalSurfaces provides surfaces) { SurfaceSample() }
    }
}

// Aire entre las dos mitades de una tesela de tono, sin línea divisoria.
private val SurfaceSampleGap = 4.dp

// Lo más pequeño que se encoge el nombre de la fila de muestra de Superficies.
private val SampleLabelMinSize = 9.sp

/**
 * Teñir las superficies con el acento, como dos teselas: sin tinte y con él, cada una con la fila y la
 * hoja de muestra sobre el fondo del tono elegido. Con Negro el fondo no se tiñe (`surfaceColors`):
 * solo cambian la fila y la hoja, y el nombre lo dice.
 */
@Composable
private fun SurfaceTintChoices(tone: SurfaceTone, tint: Boolean, onChange: (Boolean) -> Unit) {
    val accent = AlisioTokens.Accent
    val blackCaption = stringResource(R.string.settings_surface_tint_black)
    SwitchChoices(
        checked = tint,
        onCheckedChange = onChange,
        offLabel = stringResource(R.string.settings_surface_tint_off),
        onLabel = stringResource(R.string.settings_surface_tint_on),
        previewHeight = VeilPreviewHeight,
        caption = { on -> blackCaption.takeIf { on && tone == SurfaceTone.BLACK } }
    ) { on ->
        val surfaces = remember(tone, on, accent) { AlisioSurfaces.of(tone, accent.takeIf { on }) }
        Box(Modifier.matchParentSize().clip(AlisioTokens.RowShape)) {
            SurfaceHalf(surfaces, Modifier.fillMaxWidth())
        }
    }
}

/** Una fila con su relleno y, debajo, el borde de una hoja: con las superficies de [LocalSurfaces]. */
@Composable
private fun SurfaceSample() {
    Column(verticalArrangement = Arrangement.spacedBy(StyleIconGap)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(PlatePreviewHeight)
                .background(AlisioTokens.Fill, AlisioTokens.PillShape)
                .padding(horizontal = AlisioTokens.Outset),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // En las medias teselas de Superficies no cabe a su tamaño: se encoge en lugar de quedar en «Surf…».
            Text(
                text = stringResource(R.string.settings_surfaces),
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize =
                    TextAutoSize.StepBased(
                        minFontSize = SampleLabelMinSize,
                        maxFontSize = MaterialTheme.typography.bodyMedium.fontSize
                    )
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(AlisioTokens.Surface, AlisioTokens.SheetShape)
                .padding(AlisioTokens.ControlPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(SampleHandleWidth, SampleHandleHeight).background(AlisioTokens.Handle, CircleShape))
            Text(
                text = stringResource(R.string.settings_surface_sheet),
                style = MaterialTheme.typography.bodySmall,
                color = AlisioTokens.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Las opacidades de las placas del Inicio, cada una con el pie entero (Ahora, el reproductor y la
 * píldora) dibujado con ella, abajo de la tesela y bajo el velo de abajo de verdad: se ve cuánto del
 * fondo deja pasar donde de verdad van. Detrás van franjas con los colores del fondo de pantalla (o
 * los acentos, sin ellos) alternadas con gris: sobre un fondo liso las tres se verían iguales.
 */
@Composable
private fun PlateChoices(current: PlateOpacity, dim: WallpaperDim, onChoose: (PlateOpacity) -> Unit) {
    val lightWallpaper = rememberLightWallpaper()
    val stripes = rememberSampleStripes()
    ChoiceRow(PlateOpacity.entries.size) { tile ->
        PlateOpacity.entries.forEach { opacity ->
            PreviewChoice(
                label =
                    stringResource(
                        when (opacity) {
                            PlateOpacity.SOLID -> R.string.settings_plate_solid
                            PlateOpacity.MEDIUM -> R.string.settings_plate_medium
                            PlateOpacity.LOW -> R.string.settings_plate_low
                        }
                    ),
                selected = opacity == current,
                onClick = { onChoose(opacity) },
                modifier = tile,
                previewHeight = PlateFooterPreviewHeight,
                caption = stringResource(R.string.settings_percent, (opacity.fillAlpha * PERCENT).roundToInt()),
                previewAlignment = Alignment.BottomCenter,
                backdrop =
                    Modifier
                        .sampleStripes(stripes)
                        .wallpaperVeil(dim.factor, lightWallpaper)
            ) { FooterSample(PLATE_TILE_SCALE, AlisioTokens.homePlate(opacity)) }
        }
    }
}

/**
 * Las densidades de las placas: cada tesela dibuja el pie entero (Ahora, el reproductor y la píldora)
 * a escala, con la opacidad elegida y esa densidad, sobre una línea de base común. Una raya marca lo
 * alto que llega la Normal: así se ve cuánto sitio ahorra la Compacta.
 */
@Composable
private fun PlateDensityChoices(current: PlateDensity, opacity: PlateOpacity, onChoose: (PlateDensity) -> Unit) {
    // Lo que mide el pie Normal en la tesela: lo mide su propia muestra y la raya lo sigue en las dos.
    var normalHeight by remember { mutableIntStateOf(0) }
    val markColor = AlisioTokens.TextSecondary.copy(alpha = REFERENCE_MARK_ALPHA)
    val normalHeightDp = with(LocalDensity.current) { normalHeight.toDp() }
    ChoiceRow(PlateDensity.entries.size) { tile ->
        PlateDensity.entries.forEach { choice ->
            PreviewChoice(
                label =
                    stringResource(
                        when (choice) {
                            PlateDensity.NORMAL -> R.string.settings_plate_density_normal
                            PlateDensity.COMPACT -> R.string.settings_plate_density_compact
                        }
                    ),
                selected = choice == current,
                onClick = { onChoose(choice) },
                modifier = tile,
                previewHeight = normalHeightDp,
                previewAlignment = Alignment.BottomCenter
            ) {
                Box(
                    Modifier.matchParentSize().drawBehind {
                        if (normalHeight > 0) {
                            val y = size.height - normalHeight
                            drawLine(markColor, Offset(0f, y), Offset(size.width, y), ReferenceMark.toPx())
                        }
                    }
                )
                FooterSample(
                    DENSITY_TILE_SCALE,
                    AlisioTokens.homePlate(opacity, choice),
                    if (choice == PlateDensity.NORMAL) Modifier.onSizeChanged { normalHeight = it.height } else Modifier
                )
            }
        }
    }
}

/**
 * El pie del Inicio a [scale]: Ahora, el reproductor y la píldora con [plate], como en el Inicio. Es un
 * dibujo: la capa de encima se queda los toques y TalkBack no lo lee.
 */
@Composable
private fun FooterSample(scale: Float, plate: HomePlate, modifier: Modifier = Modifier) = BoxWithConstraints(modifier) {
    // Como mucho [scale], y menos si la tesela es más estrecha que el pie del Inicio a esa escala: con
    // una escala fija, el título del reproductor no cabía y salía como «S…».
    val fitted = min(scale, maxWidth / FooterReferenceWidth)
    FooterSampleAt(fitted, plate)
}

@Composable
private fun FooterSampleAt(scale: Float, plate: HomePlate, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val miniature = remember(density, scale) { Density(density.density * scale, density.fontScale) }
    val player =
        NowPlaying(
            packageName = "",
            appLabel = stringResource(R.string.settings_preview_artist),
            title = stringResource(R.string.settings_preview_track),
            artist = null,
            art = null,
            playing = true,
            canSkip = true
        )
    CompositionLocalProvider(LocalDensity provides miniature, LocalHomePlate provides plate) {
        Box(modifier.fillMaxWidth().clearAndSetSemantics {}) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AlisioTokens.PlateGap)) {
                NowPlate(
                    icon = { VectorTileIcon(R.drawable.ic_event, size = AlisioTokens.IconSlot) },
                    title = stringResource(R.string.glance_sample_event),
                    reason = stringResource(R.string.now_reason_habit),
                    onOpen = {},
                    enabled = false
                )
                PlayerBar(player = player, appIcon = null, onOpen = {}, onToggle = {}, onNext = {}, onHide = {})
                SearchPill(hint = stringResource(R.string.search_hint_plain), onClick = {})
            }
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }
}

/**
 * Los colores de las franjas de muestra: los del fondo de pantalla (o los acentos, sin ellos)
 * alternados con gris. Sobre un fondo liso no se vería cuánto tapa una placa.
 */
@Composable
internal fun rememberSampleStripes(): List<Color> {
    val wallpaperColors = rememberWallpaperColors()
    return remember(wallpaperColors) {
        val colors = wallpaperColors.map { Color(it) }.ifEmpty { AlisioTokens.Accents }
        colors.flatMap { listOf(it, AlisioTokens.TextSecondary) }
    }
}

/** Franjas verticales de igual ancho con [colors], de izquierda a derecha: el fondo de muestra. */
internal fun Modifier.sampleStripes(colors: List<Color>): Modifier = drawBehind {
    val step = size.width / colors.size
    colors.forEachIndexed { index, color ->
        // Un píxel de más para que no quede una raya del fondo entre dos franjas al redondear.
        drawRect(color, topLeft = Offset(index * step, 0f), size = Size(step + 1f, size.height))
    }
}

/**
 * Los estilos de iconos y los paquetes instalados, cada uno con cuatro apps del dock dibujadas en
 * ese estilo. Con paquetes instalados las opciones pasan de tres y la fila se desplaza. La lista sale
 * de `HomeViewModel.iconPacks` (leída fuera del hilo principal) y se vuelve a pedir cuando cambian
 * las apps, que es cuando `AppsRepository.reload` la olvida.
 */
@Composable
private fun IconStyleChoices(context: SettingsContext, home: HomeViewModel) {
    val android = LocalContext.current
    // null mientras se lee: así no asoma «Conseguir paquetes» ni el aviso de paquete perdido.
    val packs by produceState<List<IconPackInfo>?>(null, context.apps) { value = home.iconPacks() }
    val installed = packs.orEmpty()
    val sample = rememberSampleApps(context)
    // «Del sistema» enseña las apps donde más cambia frente a «A color»; si en ninguna cambia, lo dice.
    val candidates =
        remember(context.apps, context.dock) {
            (context.dock.dockApps() + context.apps).distinctBy { it.key }.take(SYSTEM_SAMPLE_CANDIDATES)
        }
    val systemSample by produceState<List<AppEntry>?>(null, candidates, context.prefs.iconShape) {
        value = home.systemSampleApps(candidates, context.prefs.iconShape, STYLE_APPS)
    }
    val systemSame = systemSample?.isEmpty() == true
    val stored = context.prefs.iconStyle
    // Un paquete desinstalado deja el Inicio a color (`AppIcons` no encuentra sus dibujos): Ajustes
    // marca lo que se ve, no lo guardado. La preferencia se conserva por si el paquete vuelve.
    val packMissing =
        stored is IconStyle.Pack && packs != null && installed.none { it.packageName == stored.packageName }
    val effective = if (packMissing) IconStyle.Color else stored
    // La fila abre con el estilo elegido a la vista, aunque sea un paquete del final.
    val chosen =
        when (effective) {
            IconStyle.Color -> 0

            IconStyle.Monochrome -> 1

            IconStyle.System -> 2

            is IconStyle.Pack ->
                installed.indexOfFirst { it.packageName == effective.packageName }.let {
                    if (it < 0) 0 else BUILT_IN_ICON_STYLES + it
                }
        }
    // Cada parte es un sitio de llegada: si se busca el color del monocromo con otro estilo elegido,
    // se cae en esta fila y la nota del grupo dice qué elegir (`SettingDependencyNote`).
    SettingAnchor("icons.icon_style") {
        ChoiceRow(BUILT_IN_ICON_STYLES + installed.size, shown = chosen) { tile ->
            IconStyleChoice(
                stringResource(R.string.icons_color),
                IconStyle.Color,
                effective,
                sample,
                context,
                home,
                tile
            )
            IconStyleChoice(
                stringResource(R.string.icons_mono),
                IconStyle.Monochrome,
                effective,
                sample,
                context,
                home,
                tile
            )
            IconStyleChoice(
                stringResource(R.string.icons_system),
                IconStyle.System,
                effective,
                systemSample?.takeIf { it.isNotEmpty() } ?: sample,
                context,
                home,
                tile,
                caption = stringResource(R.string.icons_system_same).takeIf { systemSame }
            )
            installed.forEach { pack ->
                IconStyleChoice(pack.label, IconStyle.Pack(pack.packageName), effective, sample, context, home, tile)
            }
        }
    }
    if (packMissing) Note(stringResource(R.string.icons_pack_missing))
    if (effective == IconStyle.Monochrome) {
        SettingAnchor("icons.mono_tint") { MonoTintChoices(sample, candidates, context, home) }
    }
    if (effective is IconStyle.Pack) {
        SettingAnchor("icons.pack_fallback") { PackFallbackChoices(effective, context, home) }
    }
    // Sin ningún paquete, nada diría que Alisio los admite.
    if (packs?.isEmpty() == true) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.icons_get_packs)),
            leadingIcon = R.drawable.ic_download,
            titleMark = R.drawable.ic_open_in_new,
            subtitle = stringResource(R.string.icons_get_packs_hint),
            subtitleLines = Int.MAX_VALUE,
            onClick = { android.searchPlayStore(ICON_PACK_QUERY) }
        )
    }
}

// Lo que se busca en Play Store para conseguir paquetes: el nombre del tipo de app, igual en todos
// los idiomas.
private const val ICON_PACK_QUERY = "icon pack"

// Color, monocromo y los del sistema; los paquetes instalados se suman a estos.
private const val BUILT_IN_ICON_STYLES = 3

// Entre cuántas apps se buscan las de muestra de «Del sistema» y del Monocromo: comparar dibujos
// cuesta, y con estas ya suele haber cuatro que sirvan.
private const val SYSTEM_SAMPLE_CANDIDATES = 24

@Composable
private fun IconStyleChoice(
    label: String,
    style: IconStyle,
    effective: IconStyle,
    sample: List<AppEntry>,
    context: SettingsContext,
    home: HomeViewModel,
    modifier: Modifier = Modifier,
    caption: String? = null
) {
    // Con la forma elegida: cada tesela enseña el estilo tal como quedará, no con la forma de serie.
    val shape = context.prefs.iconShape
    PreviewChoice(
        label = label,
        selected = style == effective,
        onClick = { context.settings.setIconStyle(style) },
        modifier = modifier,
        previewHeight = StyleIconSize * 2 + StyleIconGap,
        caption = caption
    ) { SampleIcons(style, shape, sample, home, context.prefs.packFallback, context.prefs.monoTint) }
}

/**
 * El color del Monocromo, solo con ese estilo elegido: cada tesela dibuja las apps de muestra en
 * blanco o con el acento, tal como quedarán en el dock. Prefiere apps con capa monocroma propia,
 * que son las que mejor enseñan el tinte; las demás completan la muestra.
 */
@Composable
private fun MonoTintChoices(
    fallbackSample: List<AppEntry>,
    candidates: List<AppEntry>,
    context: SettingsContext,
    home: HomeViewModel
) {
    val sample by produceState(fallbackSample, fallbackSample, candidates) {
        val layered = home.monochromeLayerApps(candidates, STYLE_APPS)
        value = (layered + fallbackSample).distinctBy { it.key }.take(STYLE_APPS)
    }
    val shape = context.prefs.iconShape
    SubLabel(stringResource(R.string.icons_mono_tint))
    ChoiceRow(MonoTint.entries.size) { tile ->
        MonoTint.entries.forEach { tint ->
            PreviewChoice(
                label =
                    stringResource(
                        when (tint) {
                            MonoTint.LIGHT -> R.string.icons_mono_light
                            MonoTint.ACCENT -> R.string.icons_mono_accent
                        }
                    ),
                selected = tint == context.prefs.monoTint,
                onClick = { context.settings.setMonoTint(tint) },
                modifier = tile,
                previewHeight = StyleIconSize * 2 + StyleIconGap
            ) { SampleIcons(IconStyle.Monochrome, shape, sample, home, context.prefs.packFallback, tint) }
        }
    }
}

/**
 * «Apps fuera del paquete», solo con un paquete elegido: cada tesela dibuja con esa opción apps que
 * el paquete no trae. Si las trae todas, no hay nada que enseñar y no sale. Las apps se buscan entre
 * todas, no solo en el dock: lo normal es que el paquete cubra las del dock.
 */
@Composable
private fun PackFallbackChoices(pack: IconStyle.Pack, context: SettingsContext, home: HomeViewModel) {
    val sample = rememberSampleApps(context)
    val all = context.apps
    val uncovered by produceState(emptyList<AppEntry>(), pack, sample, all) {
        value = home.uncoveredApps(pack, (sample + all).distinctBy { it.key }, STYLE_APPS)
    }
    if (uncovered.isEmpty()) return
    val shape = context.prefs.iconShape
    SubLabel(stringResource(R.string.icons_pack_fallback))
    ChoiceRow(PackFallback.entries.size) { tile ->
        PackFallback.entries.forEach { fallback ->
            PreviewChoice(
                label = stringResource(fallback.label()),
                selected = fallback == context.prefs.packFallback,
                onClick = { context.settings.setPackFallback(fallback) },
                modifier = tile,
                previewHeight = StyleIconSize * 2 + StyleIconGap
            ) { SampleIcons(pack, shape, uncovered, home, fallback) }
        }
    }
}

private fun PackFallback.label(): Int = when (this) {
    PackFallback.PACK -> R.string.icons_pack_fallback_pack
    PackFallback.ORIGINAL -> R.string.icons_pack_fallback_original
}

/**
 * Las formas de icono, cada una con las apps de muestra dibujadas en el estilo elegido y esa forma.
 * Una forma por tesela, sin paquetes: los dibujos de un paquete traen su propia silueta y se pintan
 * sin recortar (`renderIcon`), así que con un paquete elegido todas las teselas saldrían iguales. Con
 * él, la muestra usa los colores de la app: la forma sí cambia las imágenes propias, las placas y la
 * carátula, y eso es lo que se ve.
 */
@Composable
private fun IconShapeChoices(context: SettingsContext, home: HomeViewModel) {
    val sample = rememberSampleApps(context).take(SHAPE_APPS)
    val style = context.prefs.iconStyle.takeUnless { it is IconStyle.Pack } ?: IconStyle.Color
    val accent = AlisioTokens.Accent
    // Con seis formas la fila se desplaza: abre con la elegida a la vista.
    ChoiceRow(IconShape.entries.size, shown = context.prefs.iconShape.ordinal) { tile ->
        IconShape.entries.forEach { shape ->
            PreviewChoice(
                label = stringResource(shape.label()),
                selected = shape == context.prefs.iconShape,
                onClick = { context.settings.setIconShape(shape) },
                modifier = tile,
                previewHeight = ShapeSilhouetteSize + StyleIconGap + StyleIconSize
            ) {
                // La silueta sola y grande arriba: en los iconos el dibujo de la app la disimula.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(StyleIconGap)
                ) {
                    Box(Modifier.size(ShapeSilhouetteSize).background(accent, IconOutlineShape.of(shape)))
                    SampleIcons(style, shape, sample, home, context.prefs.packFallback, context.prefs.monoTint)
                }
            }
        }
    }
}

// La silueta de cada forma, sola, y las apps que la acompañan debajo en una fila.
private val ShapeSilhouetteSize = 56.dp
private const val SHAPE_APPS = 2

/**
 * Los tamaños de icono, cada uno con un icono del dock al tamaño real que daría en el Inicio con los
 * huecos y el ancho de pantalla de verdad (`dockIconSize` con cada escala). Detrás va el contorno
 * del tamaño Normal ([referenceOutline]) y bajo el nombre
 * el lado real en dp: un icono algo mayor o menor no se distingue sin una medida al lado.
 */
@Composable
private fun IconScaleChoices(context: SettingsContext, home: HomeViewModel) {
    val sample = rememberSampleApps(context).take(SCALE_APPS)
    val style = context.prefs.iconStyle
    val shape = context.prefs.iconShape
    val fallback = context.prefs.packFallback
    val mono = context.prefs.monoTint
    val icons by produceState(emptyList<Bitmap>(), style, shape, sample, fallback, mono) {
        value = home.previewIcons(style, shape, sample, fallback, mono)
    }
    // Los huecos de verdad: con muchos, Grande apenas crece y la muestra debe decirlo.
    val slots = context.dock.size.coerceAtLeast(1)
    val metrics = LocalResources.current.displayMetrics
    val widthDp = metrics.widthPixels / metrics.density
    val normal = dockIconSize(slots, widthDp, IconScale.NORMAL)
    val outline = IconOutlineShape.of(shape)
    ChoiceRow(IconScale.entries.size) { tile ->
        IconScale.entries.forEach { scale ->
            val side = dockIconSize(slots, widthDp, scale)
            PreviewChoice(
                label = stringResource(scale.label()),
                selected = scale == context.prefs.iconScale,
                onClick = { context.settings.setIconScale(scale) },
                modifier = tile,
                previewHeight = IconScale.LARGEST.sizeDp(APP_ICON_DP).dp,
                caption = stringResource(R.string.settings_dp, side)
            ) {
                icons.firstOrNull()?.let { icon ->
                    Box(Modifier.referenceOutline(normal.dp, outline), contentAlignment = Alignment.Center) {
                        AppIcon(icon, side.dp)
                    }
                }
            }
        }
    }
}

// Un solo icono a su tamaño real: tres a media escala se solapaban y 32, 40 o 44 dp no se distinguían.
// Grande a 64 dp cabe en los unos 108 dp de una tesela.
private const val SCALE_APPS = 1

private fun IconScale.label(): Int = when (this) {
    IconScale.COMPACT -> R.string.icon_size_compact
    IconScale.NORMAL -> R.string.icon_size_normal
    IconScale.LARGE -> R.string.icon_size_large
}

private fun IconShape.label(): Int = when (this) {
    IconShape.ROUNDED -> R.string.icon_shape_rounded
    IconShape.SOFT -> R.string.icon_shape_soft
    IconShape.CIRCLE -> R.string.icon_shape_circle
    IconShape.SQUARE -> R.string.icon_shape_square
    IconShape.TEARDROP -> R.string.icon_shape_teardrop
    IconShape.COOKIE -> R.string.icon_shape_cookie
}

/** Las apps que el usuario ve a diario; si el dock tiene menos de cuatro, se completa con otras. */
@Composable
internal fun rememberSampleApps(context: SettingsContext): List<AppEntry> = remember(context.apps, context.dock) {
    (context.dock.dockApps() + context.apps).distinctBy { it.key }.take(STYLE_APPS)
}

/**
 * Las apps de muestra dibujadas con [style] y [shape], en dos filas de dos. [fallback] solo cuenta
 * con un paquete: cómo salen las apps que no trae.
 */
@Composable
private fun SampleIcons(
    style: IconStyle,
    shape: IconShape,
    sample: List<AppEntry>,
    home: HomeViewModel,
    fallback: PackFallback,
    mono: MonoTint? = null
) {
    // Mientras se dibujan (fuera del hilo principal) la tesela guarda su sitio vacía.
    val icons by produceState(emptyList<Bitmap>(), style, shape, sample, fallback, mono) {
        value = home.previewIcons(style, shape, sample, fallback, mono)
    }
    Column(verticalArrangement = Arrangement.spacedBy(StyleIconGap)) {
        icons.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(StyleIconGap)) {
                row.forEach { AppIcon(it, StyleIconSize) }
            }
        }
    }
}

/**
 * La tipografía se elige mirando: cada tesela enseña la hora en grande y una muestra corta con letras
 * y cifras que distinguen las familias (la «g», la «a», el «1» y el «7»), y debajo el nombre de cada
 * familia escrito en ella misma.
 */
@Composable
private fun FontChoices(current: FontChoice, clockWeight: FontWeight, onChoose: (FontChoice) -> Unit) {
    val time = formatClock(rememberNow())
    val systemName = remember { systemFontName() }
    val clockRole = stringResource(R.string.settings_font_role_clock)
    val textRole = stringResource(R.string.settings_font_role_text)
    val systemFallback = stringResource(R.string.settings_font_system_fallback)
    val grotesk = stringResource(R.string.font_grotesk)
    val inter = stringResource(R.string.font_inter)
    ChoiceRow(FontChoice.entries.size, shown = current.ordinal) { tile ->
        FontChoice.entries.forEach { choice ->
            val fonts = remember(choice) { fontsFor(choice) }
            PreviewChoice(
                label = stringResource(choice.label()),
                selected = choice == current,
                onClick = { onChoose(choice) },
                modifier = tile
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // En el grosor elegido para la hora del Inicio, como quedará.
                    Text(
                        text = time,
                        style =
                            MaterialTheme.typography.displaySmall.copy(
                                fontFamily = fonts.display,
                                fontWeight = clockWeight
                            ),
                        color = AlisioTokens.Text,
                        maxLines = 1,
                        // Inter es más ancha: sin encoger, la hora se corta en la tesela.
                        autoSize = TextAutoSize.StepBased(maxFontSize = MaterialTheme.typography.displaySmall.fontSize)
                    )
                    Text(
                        text = FONT_SAMPLE,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = fonts.text,
                            fontSize = FontSampleSize
                        ),
                        color = AlisioTokens.Text,
                        maxLines = 1
                    )
                    val (clockName, textName) =
                        when (choice) {
                            FontChoice.PAIR -> grotesk to inter
                            FontChoice.INTER -> inter to inter
                            FontChoice.GROTESK -> grotesk to grotesk
                            FontChoice.SYSTEM -> (systemName ?: systemFallback).let { it to it }
                        }
                    Text(
                        text =
                            buildAnnotatedString {
                                append("$clockRole: ")
                                withStyle(SpanStyle(fontFamily = fonts.display)) { append(clockName) }
                                append(" · $textRole: ")
                                withStyle(SpanStyle(fontFamily = fonts.text)) { append(textName) }
                            },
                        style = MaterialTheme.typography.labelSmall,
                        color = AlisioTokens.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// Letras y cifras donde más se separan las familias; es un dibujo, igual en todos los idiomas.
private const val FONT_SAMPLE = "Rag 147"
private val FontSampleSize = 18.sp

/** El nombre de la familia del sistema, si Android lo da (desde la API 34); si no, `null`. */
private fun systemFontName(): String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
    Typeface.DEFAULT.systemFontFamilyName
} else {
    null
}
