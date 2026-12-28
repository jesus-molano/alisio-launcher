package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.icons.CustomIcon
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.icons.PackFallback
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.theme.FontChoice
import dev.jesusmolano.alisio.core.theme.MonoTint
import dev.jesusmolano.alisio.core.theme.PlateDensity
import dev.jesusmolano.alisio.core.theme.PlateOpacity
import dev.jesusmolano.alisio.core.theme.SurfaceTone
import dev.jesusmolano.alisio.core.wallpaper.veilStops
import dev.jesusmolano.alisio.data.apps.AppKey
import dev.jesusmolano.alisio.data.apps.IconPackInfo
import dev.jesusmolano.alisio.data.settings.WallpaperDim
import dev.jesusmolano.alisio.feature.appmenu.AppIconSheet
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.feature.home.rememberAppLook
import dev.jesusmolano.alisio.feature.search.searchPlayStore
import dev.jesusmolano.alisio.ui.components.AlisioSheetHost
import dev.jesusmolano.alisio.ui.components.AppPicker
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.WordChoices
import dev.jesusmolano.alisio.ui.components.rememberLightWallpaper
import dev.jesusmolano.alisio.ui.theme.fontsFor

/**
 * Aspecto: el fondo, el color y la letra de Alisio. Cada opción se elige tocando su resultado
 * dibujado, y el Inicio en miniatura de arriba lo enseña en su sitio en cuanto se toca.
 *
 * @param home calcula el color del día de muestra.
 * @param onWallpaper abre el selector de fotos y pone la elegida de fondo.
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
        MyStyles(context)
    }

    SettingsGroup(stringResource(R.string.settings_accent), id = "look.accent") {
        AccentChoices(context)
    }

    SettingsGroup(stringResource(R.string.settings_night_accent_group), id = "look.night_accent") {
        DayAccentOptions(context, home)
    }

    SettingsGroup(stringResource(R.string.settings_line), id = "look.line") {
        LineChoices(context)
    }

    SettingsGroup(stringResource(R.string.settings_section_wallpaper), id = "look.wallpaper") {
        val rotating = prefs.wallpaperRotation && prefs.wallpaperFolder != null
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_wallpaper)),
            leadingIcon = R.drawable.ic_wallpaper,
            // Con los fondos que rotan encendidos, el fondo puesto cambia solo: la fila lo dice.
            subtitle = stringResource(R.string.settings_wallpaper_rotating).takeIf { rotating },
            subtitleLines = Int.MAX_VALUE,
            onClick = onWallpaper,
            modifier = Modifier.settingAnchor("look.wallpaper_picker")
        )
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_wallpaper_apps)),
            leadingIcon = R.drawable.ic_apps,
            titleMark = R.drawable.ic_open_in_new,
            subtitle = stringResource(R.string.settings_wallpaper_apps_hint),
            onClick = wallpaper.openApps,
            modifier = Modifier.settingAnchor("look.wallpaper_apps")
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
            SurfaceChoices(prefs.surfaceTone, settings::setSurfaceTone)
        }
        SettingAnchor("look.surface_tint") {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_surface_tint)),
                leadingIcon = R.drawable.ic_palette,
                subtitle =
                    stringResource(
                        if (prefs.surfaceTone == SurfaceTone.BLACK) {
                            R.string.settings_surface_tint_black
                        } else {
                            R.string.settings_surface_tint_hint
                        }
                    ),
                subtitleLines = Int.MAX_VALUE,
                checked = prefs.surfaceTint,
                onClick = { settings.toggleSurfaceTint() }
            )
        }
    }

    // Cuánto tapan el fondo la barra, Ahora y el reproductor: la miniatura de arriba lo enseña
    // sobre el fondo de verdad.
    SettingsGroup(stringResource(R.string.settings_plate_opacity), id = "look.plate") {
        SettingAnchor("look.plate_opacity") {
            Note(stringResource(R.string.settings_plate_opacity_hint))
            PlateChoices(prefs.plateOpacity, settings::setPlateOpacity)
        }
        SettingAnchor("look.plate_density") {
            SubLabel(stringResource(R.string.settings_plate_density))
            PlateDensityChoices(prefs.plateDensity, settings::setPlateDensity)
        }
    }

    SettingsGroup(stringResource(R.string.settings_font), id = "look.font") {
        FontChoices(prefs.font, settings::setFont)
        // El grosor de la hora se elige en Inicio: un enlace a esa fila, no otra opción.
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_font_weight_link)),
            leadingIcon = R.drawable.ic_home,
            subtitle = stringResource(R.string.settings_font_weight_link_hint),
            onClickLabel = stringResource(R.string.settings_open),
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
        IconShapeChoices(context)
    }

    SettingsGroup(stringResource(R.string.settings_icon_size), id = "icons.size") {
        IconScaleChoices(context)
    }

    SettingsGroup(stringResource(R.string.settings_live_icons), id = "icons.live") {
        LiveIconChoices(context)
    }

    // Al final: un icono elegido a mano para una app concreta es lo menos habitual.
    SettingsGroup(stringResource(R.string.settings_app_icons), id = "icons.app") {
        AppIconChoices(context, home)
    }
}

/** Los nombres bajo los iconos de Zonas. */
@Composable
internal fun ZonesLabelChoices(context: SettingsContext) {
    val shown = context.prefs.zonesLabels
    WordChoices(
        options = listOf(true, false),
        selected = shown,
        onSelect = { if (it != shown) context.settings.toggleZonesLabels() }
    ) { stringResource(if (it) R.string.settings_labels_on else R.string.settings_labels_off) }
}

/** Cómo marca el dock lo sin leer. Al elegir, la miniatura pone avisos de muestra aunque no haya. */
@Composable
internal fun UnreadStyleChoices(context: SettingsContext) {
    WordChoices(
        options = UnreadStyle.entries,
        selected = context.prefs.unreadStyle,
        onSelect = {
            context.hint(PreviewHint.UnreadSample)
            context.settings.setUnreadStyle(it)
        }
    ) { style ->
        stringResource(
            when (style) {
                UnreadStyle.DOT -> R.string.settings_unread_style_dot
                UnreadStyle.COUNT -> R.string.settings_unread_style_count
            }
        )
    }
}

/**
 * Las apps con un icono elegido a mano, cada una con su hoja, y la fila que elige otra app para
 * cambiar el suyo. Es la misma hoja «Icono» del Interior de app.
 */
@Composable
private fun AppIconChoices(context: SettingsContext, home: HomeViewModel) {
    val look = rememberAppLook(home)
    var picking by remember { mutableStateOf(false) }
    var pendingEdit by remember { mutableStateOf<AppKey?>(null) }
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
            onClickLabel = stringResource(R.string.settings_change),
            onClick = { editing = app.key }
        )
    }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_app_icon_pick)),
        leadingIcon = R.drawable.ic_image,
        onClick = { picking = true }
    )
    AlisioSheetHost(
        value = if (picking) Unit else null,
        onDismiss = { picking = false },
        header = { SheetTitle(stringResource(R.string.settings_app_icon_pick)) },
        onHidden = {
            pendingEdit?.let {
                editing = it
                pendingEdit = null
            }
        }
    ) {
        AppPicker(
            items = context.apps,
            key = { it.key.toString() },
            label = { it.label },
            icon = { it.icon },
            chosen = { false },
            onPick = {
                pendingEdit = it.key
                picking = false
            },
            modifier = Modifier.weight(1f)
        )
    }
    RetainedSheet(
        value = editing?.let { key -> context.apps.firstOrNull { it.key == key } }
    ) { app, visible, onHidden ->
        AppIconSheet(app, look, onDismiss = { editing = null }, visible = visible, onHidden = onHidden)
    }
}

/**
 * Cuánto se oscurece el fondo. Con un fondo claro hay un suelo ([veilStops]) y dos velos pueden quedar
 * iguales: la nota lo dice, o parecería que tocar no hace nada.
 */
@Composable
private fun VeilChoices(current: WallpaperDim, onChoose: (WallpaperDim) -> Unit) {
    val lightWallpaper = rememberLightWallpaper()
    val stops = veilStops(current.factor, lightWallpaper)
    val medium = veilStops(WallpaperDim.MEDIUM.factor, lightWallpaper)
    WordChoices(WallpaperDim.entries, current, onChoose) { dim ->
        stringResource(
            when (dim) {
                WallpaperDim.LIGHT -> R.string.settings_dim_light
                WallpaperDim.MEDIUM -> R.string.settings_dim_medium
                WallpaperDim.STRONG -> R.string.settings_dim_strong
            }
        )
    }
    SettingReveal(
        visible = current != WallpaperDim.MEDIUM && stops.top == medium.top && stops.middle == medium.middle
    ) { Note(stringResource(R.string.settings_dim_same_as_medium)) }
}

/** El tono de las superficies: lo enseña la propia página, que cambia al tocar. */
@Composable
private fun SurfaceChoices(current: SurfaceTone, onChoose: (SurfaceTone) -> Unit) {
    WordChoices(SurfaceTone.entries, current, onChoose) { tone ->
        stringResource(
            when (tone) {
                SurfaceTone.GRAPHITE -> R.string.settings_surface_graphite
                SurfaceTone.BLACK -> R.string.settings_surface_black
            }
        )
    }
}

/** Cuánto se oscurece el pie del Inicio, bajo Ahora, el reproductor y la búsqueda. */
@Composable
private fun PlateChoices(current: PlateOpacity, onChoose: (PlateOpacity) -> Unit) {
    WordChoices(PlateOpacity.entries, current, onChoose) { opacity ->
        stringResource(
            when (opacity) {
                PlateOpacity.SOLID -> R.string.settings_plate_solid
                PlateOpacity.MEDIUM -> R.string.settings_plate_medium
                PlateOpacity.LOW -> R.string.settings_plate_low
            }
        )
    }
}

/** Cuánto aire llevan las piezas del pie. */
@Composable
private fun PlateDensityChoices(current: PlateDensity, onChoose: (PlateDensity) -> Unit) {
    WordChoices(PlateDensity.entries, current, onChoose) { density ->
        stringResource(
            when (density) {
                PlateDensity.NORMAL -> R.string.settings_plate_density_normal
                PlateDensity.COMPACT -> R.string.settings_plate_density_compact
            }
        )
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
    // «Del sistema» puede no cambiar ninguna app frente a «A color»: si pasa, lo dice.
    val candidates =
        remember(context.apps, context.dock) {
            (context.dock.dockApps() + context.apps).distinctBy { it.key }.take(SYSTEM_SAMPLE_CANDIDATES)
        }
    val systemSame by produceState(false, candidates, context.prefs.iconShape) {
        value = home.systemSampleApps(candidates, context.prefs.iconShape, 1).isEmpty()
    }
    val stored = context.prefs.iconStyle
    // Un paquete desinstalado deja el Inicio a color (`AppIcons` no encuentra sus dibujos): Ajustes
    // marca lo que se ve, no lo guardado. La preferencia se conserva por si el paquete vuelve.
    val packMissing =
        stored is IconStyle.Pack && packs != null && installed.none { it.packageName == stored.packageName }
    val effective = if (packMissing) IconStyle.Color else stored
    val styles =
        listOf(IconStyle.Color, IconStyle.Monochrome, IconStyle.System) +
            installed.map { IconStyle.Pack(it.packageName) }
    // Cada parte es un sitio de llegada: si se busca el color del monocromo con otro estilo elegido,
    // se cae en esta fila y la nota del grupo dice qué elegir (`SettingDependencyNote`).
    SettingAnchor("icons.icon_style") {
        WordChoices(styles, effective, context.settings::setIconStyle) { style ->
            when (style) {
                IconStyle.Color -> stringResource(R.string.icons_color)
                IconStyle.Monochrome -> stringResource(R.string.icons_mono)
                IconStyle.System -> stringResource(R.string.icons_system)
                is IconStyle.Pack -> installed.firstOrNull { it.packageName == style.packageName }?.label.orEmpty()
            }
        }
    }
    SettingReveal(visible = effective == IconStyle.System && systemSame) {
        Note(stringResource(R.string.icons_system_same))
    }
    SettingReveal(visible = packMissing) { Note(stringResource(R.string.icons_pack_missing)) }
    SettingReveal(visible = effective == IconStyle.Monochrome) {
        SettingAnchor("icons.mono_tint") { MonoTintChoices(context) }
    }
    var heldPack by remember { mutableStateOf(effective as? IconStyle.Pack) }
    if (effective is IconStyle.Pack) heldPack = effective
    SettingReveal(visible = effective is IconStyle.Pack) {
        heldPack?.let { pack ->
            SettingAnchor("icons.pack_fallback") { PackFallbackChoices(pack, context, home) }
        }
    }
    // Sin ningún paquete, nada diría que Alisio los admite.
    SettingReveal(visible = packs?.isEmpty() == true) {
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

// Entre cuántas apps se buscan las de muestra de «Del sistema» y del Monocromo: comparar dibujos
// cuesta, y con estas ya suele haber cuatro que sirvan.
private const val SYSTEM_SAMPLE_CANDIDATES = 24

/** El color del Monocromo, solo con ese estilo elegido. */
@Composable
private fun MonoTintChoices(context: SettingsContext) {
    SubLabel(stringResource(R.string.icons_mono_tint))
    WordChoices(MonoTint.entries, context.prefs.monoTint, context.settings::setMonoTint) { tint ->
        stringResource(
            when (tint) {
                MonoTint.LIGHT -> R.string.icons_mono_light
                MonoTint.ACCENT -> R.string.icons_mono_accent
            }
        )
    }
}

/**
 * «Apps fuera del paquete», solo con un paquete elegido y si deja alguna fuera: si las trae todas, no
 * hay nada que elegir. Se buscan entre todas las apps: lo normal es que el paquete cubra las del dock.
 */
@Composable
private fun PackFallbackChoices(pack: IconStyle.Pack, context: SettingsContext, home: HomeViewModel) {
    val apps = context.apps
    val uncovered by produceState(false, pack, apps) { value = home.uncoveredApps(pack, apps, 1).isNotEmpty() }
    SettingReveal(visible = uncovered) {
        SubLabel(stringResource(R.string.icons_pack_fallback))
        WordChoices(PackFallback.entries, context.prefs.packFallback, context.settings::setPackFallback) {
            stringResource(it.label())
        }
    }
}

private fun PackFallback.label(): Int = when (this) {
    PackFallback.PACK -> R.string.icons_pack_fallback_pack
    PackFallback.ORIGINAL -> R.string.icons_pack_fallback_original
}

/** La forma de los iconos. Un paquete trae su propia silueta: con él cambia solo lo que Alisio dibuja. */
@Composable
private fun IconShapeChoices(context: SettingsContext) {
    WordChoices(IconShape.entries, context.prefs.iconShape, context.settings::setIconShape) {
        stringResource(it.label())
    }
}

/** El tamaño de los iconos: el dock de la miniatura crece o mengua al elegir. */
@Composable
private fun IconScaleChoices(context: SettingsContext) {
    WordChoices(IconScale.entries, context.prefs.iconScale, context.settings::setIconScale) {
        stringResource(it.label())
    }
}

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

/**
 * La letra de Alisio: cada nombre va escrito en la suya. Las cifras de la hora no dependen de ella, son
 * el trazo del hilo.
 */
@Composable
private fun FontChoices(current: FontChoice, onChoose: (FontChoice) -> Unit) {
    val base = MaterialTheme.typography.titleMedium
    WordChoices(
        options = FontChoice.entries,
        selected = current,
        onSelect = onChoose,
        style = { choice -> remember(choice, base) { base.copy(fontFamily = fontsFor(choice).display) } }
    ) { stringResource(it.label()) }
}
