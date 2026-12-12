package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// Una isla en miniatura: tres iconos pequeños que caben en la tesela más estrecha (104 dp).
private const val SAMPLE_APPS = 3
private val SampleIcon = 22.dp
private val SampleInset = 8.dp
private val SampleShape = AlisioTokens.CardShape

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
 */
@Composable
private fun MiniIsland(title: String, apps: List<AppEntry>, fill: Color, secondary: Color) {
    Column(Modifier.islandPlate(SampleShape, fill).padding(SampleInset)) {
        Text(
            text = title,
            style = AlisioTokens.SectionLabel,
            color = secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            apps.take(SAMPLE_APPS).forEach { AppIcon(it.icon, SampleIcon) }
        }
    }
}

/** El fondo de cada tesela de Zonas: franjas con los colores del fondo de pantalla bajo el velo de Zonas. */
@Composable
private fun zonesBackdrop(): Modifier {
    val stripes = rememberSampleStripes()
    return Modifier.sampleStripes(stripes).background(AlisioTokens.ZonesVeil)
}

/**
 * La opacidad de las islas (`Prefs.zonesPlate`): las tres de las placas del Inicio y «Como el Inicio»,
 * cada una con una isla real en miniatura. La placa y su gris salen de `homePlate`, como en Zonas.
 */
@Composable
internal fun ZonesPlateChoices(context: SettingsContext, zones: ZoneSettings) {
    val prefs = context.prefs
    val state by zones.editor.state.collectAsStateWithLifecycle()
    val (id, apps) = rememberIslandSample(context, zones)
    val title = zoneName(id ?: ZoneId.Rest, state?.zones?.firstOrNull { it.id == id }?.name)
    val backdrop = zonesBackdrop()
    val options: List<PlateOpacity?> = PlateOpacity.entries + null
    ChoiceRow(options.size, shown = options.indexOf(prefs.zonesPlate).coerceAtLeast(0)) { tile ->
        options.forEach { option ->
            val plate = AlisioTokens.homePlate(option ?: prefs.plateOpacity)
            PreviewChoice(
                label =
                    stringResource(
                        when (option) {
                            PlateOpacity.SOLID -> R.string.settings_plate_solid
                            PlateOpacity.MEDIUM -> R.string.settings_plate_medium
                            PlateOpacity.LOW -> R.string.settings_plate_low
                            null -> R.string.settings_zones_plate_home
                        }
                    ),
                selected = prefs.zonesPlate == option,
                onClick = { context.settings.setZonesPlate(option) },
                modifier = tile,
                backdrop = backdrop
            ) {
                MiniIsland(title, apps, plate.fill, plate.secondary)
            }
        }
    }
}

/**
 * El tamaño de los iconos en Zonas (`Prefs.zonesIconScale`): «Como en Iconos» y las tres escalas de
 * Ajustes → Iconos, con una app a su tamaño real en cada tesela.
 */
@Composable
internal fun ZonesIconSizeChoices(context: SettingsContext, zones: ZoneSettings) {
    val prefs = context.prefs
    val (_, apps) = rememberIslandSample(context, zones)
    val options: List<IconScale?> = listOf<IconScale?>(null) + IconScale.entries
    val largest = IconScale.LARGEST.sizeDp(APP_ICON_DP).dp
    ChoiceRow(options.size, shown = options.indexOf(prefs.zonesIconScale).coerceAtLeast(0)) { tile ->
        options.forEach { option ->
            val scale = option ?: prefs.iconScale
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
                modifier = tile,
                previewHeight = largest
            ) { apps.firstOrNull()?.let { AppIcon(it.icon, scale.sizeDp(APP_ICON_DP).dp) } }
        }
    }
}

/**
 * El orden dentro de cada isla (`Prefs.zonesOrder`): la misma isla ordenada por uso y de la A a la Z,
 * con la frecencia de la última vez que se abrió Zonas (`ZonesState.ordered`).
 */
@Composable
internal fun ZonesOrderChoices(context: SettingsContext, zones: ZoneSettings) {
    val prefs = context.prefs
    val state by zones.editor.state.collectAsStateWithLifecycle()
    val (id, apps) = rememberIslandSample(context, zones)
    val title = zoneName(id ?: ZoneId.Rest, state?.zones?.firstOrNull { it.id == id }?.name)
    val backdrop = zonesBackdrop()
    val plate = AlisioTokens.homePlate(prefs.zonesPlateOpacity())
    ChoiceRow(ZoneOrder.entries.size) { tile ->
        ZoneOrder.entries.forEach { order ->
            val ordered = remember(state, apps, order) { state?.ordered(apps, order) ?: apps }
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
            ) { MiniIsland(title, ordered, plate.fill, plate.secondary) }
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
    val backdrop = zonesBackdrop()
    val plate = AlisioTokens.homePlate(prefs.zonesPlateOpacity())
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
