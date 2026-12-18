package dev.jesusmolano.alisio.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.icons.APP_ICON_DP
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.theme.PlateOpacity
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.core.zones.ZoneOrder
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.feature.zones.islandPlate
import dev.jesusmolano.alisio.feature.zones.zoneName
import dev.jesusmolano.alisio.feature.zones.zonesColumns
import dev.jesusmolano.alisio.feature.zones.zonesRowWidth
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.referenceOutline
import dev.jesusmolano.alisio.ui.components.rememberWallpaperColors
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

private const val SAMPLE_APPS = 3
private val SampleIcon = 32.dp
private val SampleInset = 8.dp
private val SampleShape = AlisioTokens.CardShape

// La isla de la opacidad: dos iconos (unos 64 dp de fila) caben en la tesela más estrecha (104 dp).
private const val PLATE_SAMPLE_APPS = 2
private val PlateSampleIcon = 30.dp

// La franja clara que cruza la isla de la opacidad: lo que se ve a través de la placa.
private val PlateBandHeight = 20.dp

// La fila de una isla de Zonas a media escala: con las columnas de verdad no cabe en 104 dp, así que
// estas teselas son más anchas y la fila se desplaza.
private const val SIZE_SAMPLE_SCALE = 0.5f
private val SizeTilePadding = 16.dp

// Las barritas de «Por uso», de la más usada a la menos.
private val UsageBars = listOf(1f, 0.6f, 0.3f)
private val UsageBarMax = 14.dp
private val UsageBarWidth = 8.dp

/**
 * Las apps de muestra de las teselas de Zonas: las de la primera isla con tres o más, que es lo que
 * el dueño ve al abrir Zonas; sin ninguna, las primeras apps.
 */
@Composable
private fun rememberIslandSample(context: SettingsContext, zones: ZoneSettings): Pair<ZoneId?, List<AppEntry>> {
    val state by zones.editor.state.collectAsStateWithLifecycle()
    return remember(state, context.apps) {
        val island = state?.zones?.firstOrNull { it.id != ZoneId.Rest && it.apps.size >= SAMPLE_APPS }
        if (island != null) island.id to island.apps else null to context.apps.take(SAMPLE_APPS)
    }
}

/**
 * Una isla de Zonas en pequeño sobre las franjas de muestra con el velo de Zonas: su nombre en el
 * gris de la placa y una fila de iconos. Es la misma placa (`islandPlate`) con el relleno de [fill].
 *
 * @param below lo que va bajo cada icono (la inicial o la barrita del orden), o nada.
 */
@Composable
private fun MiniIsland(
    title: String,
    apps: List<AppEntry>,
    fill: Color,
    secondary: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = SampleIcon,
    below: (@Composable (index: Int, app: AppEntry) -> Unit)? = null
) {
    Column(modifier.islandPlate(SampleShape, fill).padding(SampleInset)) {
        Text(
            text = title,
            style = AlisioTokens.SectionLabel,
            color = secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Top) {
            apps.forEachIndexed { index, app ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppIcon(app.icon, iconSize)
                    below?.invoke(index, app)
                }
            }
        }
    }
}

/** El fondo de cada tesela de Zonas: franjas con los colores del fondo de pantalla bajo el velo de Zonas. */
@Composable
private fun Modifier.zonesBackdrop(): Modifier {
    val stripes = rememberSampleStripes()
    return this.sampleStripes(stripes).background(AlisioTokens.ZonesVeil)
}

/**
 * El color más claro del fondo de pantalla, o blanco sin datos: el caso en que más se nota lo que
 * deja pasar una isla translúcida.
 */
@Composable
private fun rememberLightestWallpaper(): Color {
    val colors = rememberWallpaperColors()
    return remember(colors) { colors.map { Color(it) }.maxByOrNull { it.luminance() } ?: Color.White }
}

@StringRes
private fun PlateOpacity.label(): Int = when (this) {
    PlateOpacity.SOLID -> R.string.settings_plate_solid
    PlateOpacity.MEDIUM -> R.string.settings_plate_medium
    PlateOpacity.LOW -> R.string.settings_plate_low
}

/**
 * La opacidad de las islas (`Prefs.zonesPlate`): las tres de las placas y «Como el Inicio», cada una
 * con una isla real en miniatura. Una franja del color más claro del fondo cruza la isla: así se ve
 * cuánto deja pasar cada una. La placa y su gris salen de `zonesPlate`, como en Zonas.
 */
@Composable
internal fun ZonesPlateChoices(context: SettingsContext, zones: ZoneSettings) {
    val prefs = context.prefs
    val state by zones.editor.state.collectAsStateWithLifecycle()
    val (id, apps) = rememberIslandSample(context, zones)
    val title = zoneName(id ?: ZoneId.Rest, state?.zones?.firstOrNull { it.id == id }?.name)
    val backdrop = Modifier.zonesBackdrop()
    val band = rememberLightestWallpaper()
    val options: List<PlateOpacity?> = PlateOpacity.entries + null
    ChoiceRow(options.size, shown = options.indexOf(prefs.zonesPlate).coerceAtLeast(0)) { tile ->
        options.forEach { option ->
            val plate = AlisioTokens.zonesPlate(option ?: prefs.plateOpacity)
            PreviewChoice(
                label = stringResource(option?.label() ?: R.string.settings_zones_plate_home),
                selected = prefs.zonesPlate == option,
                onClick = { context.settings.setZonesPlate(option) },
                modifier = tile,
                backdrop = backdrop,
                // «Como el Inicio» dice qué opacidad sigue ahora.
                caption =
                    if (option == null) {
                        stringResource(R.string.settings_follows, stringResource(prefs.plateOpacity.label()))
                    } else {
                        null
                    }
            ) {
                // La franja va bajo el velo, como lo estaría el fondo de pantalla.
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .height(PlateBandHeight)
                        .background(band)
                        .background(AlisioTokens.ZonesVeil)
                )
                MiniIsland(title, apps.take(PLATE_SAMPLE_APPS), plate.fill, plate.secondary, iconSize = PlateSampleIcon)
            }
        }
    }
}

/**
 * El tamaño de los iconos en Zonas (`Prefs.zonesIconScale`): «Como en Iconos» y las tres escalas de
 * Ajustes → Iconos. Cada tesela dibuja una fila de isla a media escala con las columnas que le da
 * ese tamaño en esta pantalla (`zonesColumns`), y el contorno discontinuo del tamaño de serie.
 */
@Composable
internal fun ZonesIconSizeChoices(context: SettingsContext, zones: ZoneSettings) {
    val prefs = context.prefs
    val (_, island) = rememberIslandSample(context, zones)
    val sample = remember(island, context.apps) { (island + context.apps).distinctBy { it.key } }
    val options: List<IconScale?> = listOf<IconScale?>(null) + IconScale.entries
    val density = LocalDensity.current
    val screen = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val rowWidth = zonesRowWidth(screen) * SIZE_SAMPLE_SCALE
    val largest = IconScale.LARGEST.sizeDp(APP_ICON_DP).dp * SIZE_SAMPLE_SCALE
    val normal = APP_ICON_DP.dp * SIZE_SAMPLE_SCALE
    ChoiceRow(options.size, shown = options.indexOf(prefs.zonesIconScale).coerceAtLeast(0)) { _ ->
        options.forEach { option ->
            val scale = option ?: prefs.iconScale
            val size = scale.sizeDp(APP_ICON_DP)
            val columns = zonesColumns(screen, size.dp)
            PreviewChoice(
                label =
                    stringResource(
                        when (option) {
                            null -> R.string.settings_zones_icon_size_same
                            IconScale.COMPACT -> R.string.icon_size_compact
                            IconScale.NORMAL -> R.string.icon_size_normal
                            IconScale.LARGE -> R.string.icon_size_large
                        }
                    ),
                selected = prefs.zonesIconScale == option,
                onClick = { context.settings.setZonesIconScale(option) },
                // Más ancha que las de siempre: la fila a media escala no cabe en 104 dp.
                modifier = Modifier.width(rowWidth + SizeTilePadding),
                previewHeight = largest,
                caption =
                    if (option == null) {
                        stringResource(R.string.settings_follows, stringResource(R.string.settings_dp, size))
                    } else {
                        stringResource(R.string.settings_dp, size)
                    }
            ) {
                Row(Modifier.width(rowWidth), horizontalArrangement = Arrangement.SpaceBetween) {
                    repeat(columns) { column ->
                        // Cada celda lleva detrás el contorno del tamaño de serie: con él se mide.
                        Box(Modifier.size(largest).referenceOutline(normal), contentAlignment = Alignment.Center) {
                            sample.getOrNull(column)?.let { AppIcon(it.icon, size.dp * SIZE_SAMPLE_SCALE) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * El orden dentro de cada isla (`Prefs.zonesOrder`): la misma isla ordenada por uso y de la A a la Z,
 * con la frecencia de la última vez que se abrió Zonas (`ZonesState.ordered`). Bajo cada icono, lo
 * que manda en ese orden: la inicial en A–Z y una barrita de uso, de más a menos, en «Por uso».
 */
@Composable
internal fun ZonesOrderChoices(context: SettingsContext, zones: ZoneSettings) {
    val prefs = context.prefs
    val state by zones.editor.state.collectAsStateWithLifecycle()
    val (id, apps) = rememberIslandSample(context, zones)
    val title = zoneName(id ?: ZoneId.Rest, state?.zones?.firstOrNull { it.id == id }?.name)
    val backdrop = Modifier.zonesBackdrop()
    val plate = AlisioTokens.zonesPlate(prefs.zonesPlateOpacity())
    val accent = AlisioTokens.Accent
    val (byUsage, byName) =
        remember(state, apps) {
            val usage = (state?.ordered(apps, ZoneOrder.USAGE) ?: apps).take(SAMPLE_APPS)
            val name = (state?.ordered(apps, ZoneOrder.ALPHABETICAL) ?: apps.sortedBy { it.label }).take(SAMPLE_APPS)
            // Con la frecencia en el mismo orden que el alfabeto las dos teselas serían iguales: la de
            // uso pasa a una muestra en otro orden, que es lo que se quiere enseñar.
            val shownUsage = if (usage.map { it.key } == name.map { it.key }) name.reversed() else usage
            shownUsage to name
        }
    ChoiceRow(ZoneOrder.entries.size) { tile ->
        ZoneOrder.entries.forEach { order ->
            PreviewChoice(
                label =
                    stringResource(
                        when (order) {
                            ZoneOrder.USAGE -> R.string.zones_order_usage
                            ZoneOrder.ALPHABETICAL -> R.string.zones_order_alphabetical
                        }
                    ),
                selected = prefs.zonesOrder == order,
                onClick = { context.settings.setZonesOrder(order) },
                modifier = tile,
                backdrop = backdrop
            ) {
                when (order) {
                    ZoneOrder.USAGE ->
                        MiniIsland(title, byUsage, plate.fill, plate.secondary) { index, _ ->
                            Box(Modifier.height(UsageBarMax + 4.dp), contentAlignment = Alignment.BottomCenter) {
                                Spacer(
                                    Modifier
                                        .width(UsageBarWidth)
                                        .height(UsageBarMax * UsageBars[index.coerceAtMost(UsageBars.lastIndex)])
                                        .background(accent, AlisioTokens.PillShape)
                                )
                            }
                        }

                    ZoneOrder.ALPHABETICAL ->
                        MiniIsland(title, byName, plate.fill, plate.secondary) { _, app ->
                            Text(
                                text = app.label.take(1).uppercase(),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = plate.secondary,
                                maxLines = 1
                            )
                        }
                }
            }
        }
    }
}

/**
 * Si Dev sale vacía (`Prefs.zonesEmptyDev`): con ella, la isla Dev vacía como se ve en Zonas; sin
 * ella, solo la isla siguiente. Debajo, que con apps dentro sale siempre.
 */
@Composable
internal fun ZonesEmptyDevChoices(context: SettingsContext, zones: ZoneSettings) {
    val prefs = context.prefs
    val state by zones.editor.state.collectAsStateWithLifecycle()
    val (id, _) = rememberIslandSample(context, zones)
    val devName = zoneName(ZoneId.Dev, state?.fixedName(ZoneId.Dev))
    val otherName = zoneName(id ?: ZoneId.Rest, state?.zones?.firstOrNull { it.id == id }?.name)
    val backdrop = Modifier.zonesBackdrop()
    val plate = AlisioTokens.zonesPlate(prefs.zonesPlateOpacity())
    ChoiceRow(2) { tile ->
        listOf(true, false).forEach { shown ->
            PreviewChoice(
                label =
                    stringResource(
                        if (shown) R.string.settings_zones_empty_dev_shown else R.string.settings_zones_empty_dev_hidden
                    ),
                selected = prefs.zonesEmptyDev == shown,
                onClick = { context.settings.setZonesEmptyDev(shown) },
                modifier = tile,
                backdrop = backdrop
            ) {
                Column(
                    Modifier.fillMaxSize().padding(SampleInset),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (shown) {
                        Text(
                            text = devName,
                            style = AlisioTokens.SectionLabel,
                            color = plate.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.islandPlate(SampleShape, plate.fill).padding(SampleInset)
                        )
                    }
                    Text(
                        text = otherName,
                        style = AlisioTokens.SectionLabel,
                        color = plate.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.islandPlate(SampleShape, plate.fill).padding(SampleInset)
                    )
                }
            }
        }
    }
    Note(stringResource(R.string.settings_zones_empty_dev_note))
}
