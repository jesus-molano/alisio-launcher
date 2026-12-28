package dev.jesusmolano.alisio.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.icons.APP_ICON_DP
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.theme.PlateOpacity
import dev.jesusmolano.alisio.core.zones.ZoneOrder
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.WordChoices

@StringRes
private fun PlateOpacity.label(): Int = when (this) {
    PlateOpacity.SOLID -> R.string.settings_plate_solid
    PlateOpacity.MEDIUM -> R.string.settings_plate_medium
    PlateOpacity.LOW -> R.string.settings_plate_low
}

/**
 * Cuánto se oscurece el fondo en Zonas (`Prefs.zonesPlate`): las tres de siempre y «Como el Inicio», que
 * dice cuál sigue ahora.
 */
@Composable
internal fun ZonesPlateChoices(context: SettingsContext) {
    val prefs = context.prefs
    WordChoices(PlateOpacity.entries + null, prefs.zonesPlate, context.settings::setZonesPlate) { option ->
        stringResource(option?.label() ?: R.string.settings_zones_plate_home)
    }
    SettingReveal(visible = prefs.zonesPlate == null) {
        Note(stringResource(R.string.settings_follows, stringResource(prefs.plateOpacity.label())))
    }
}

/**
 * El tamaño de los iconos en Zonas (`Prefs.zonesIconScale`): «Como en Iconos», que dice cuánto mide
 * ahora, y las tres escalas de Ajustes → Iconos.
 */
@Composable
internal fun ZonesIconSizeChoices(context: SettingsContext) {
    val prefs = context.prefs
    WordChoices(
        listOf<IconScale?>(null) + IconScale.entries,
        prefs.zonesIconScale,
        context.settings::setZonesIconScale
    ) { option ->
        stringResource(
            when (option) {
                null -> R.string.settings_zones_icon_size_same
                IconScale.COMPACT -> R.string.icon_size_compact
                IconScale.NORMAL -> R.string.icon_size_normal
                IconScale.LARGE -> R.string.icon_size_large
            }
        )
    }
    SettingReveal(visible = prefs.zonesIconScale == null) {
        val size = stringResource(R.string.settings_dp, prefs.iconScale.sizeDp(APP_ICON_DP))
        Note(stringResource(R.string.settings_follows, size))
    }
}

/** El orden dentro de cada isla (`Prefs.zonesOrder`): por uso o de la A a la Z. */
@Composable
internal fun ZonesOrderChoices(context: SettingsContext) {
    WordChoices(ZoneOrder.entries, context.prefs.zonesOrder, context.settings::setZonesOrder) { order ->
        stringResource(
            when (order) {
                ZoneOrder.USAGE -> R.string.zones_order_usage
                ZoneOrder.ALPHABETICAL -> R.string.zones_order_alphabetical
            }
        )
    }
}

/** Si Dev sale vacía (`Prefs.zonesEmptyDev`). La nota dice que con apps dentro sale siempre. */
@Composable
internal fun ZonesEmptyDevChoices(context: SettingsContext) {
    WordChoices(listOf(true, false), context.prefs.zonesEmptyDev, context.settings::setZonesEmptyDev) {
        stringResource(if (it) R.string.settings_zones_empty_dev_shown else R.string.settings_zones_empty_dev_hidden)
    }
    Note(stringResource(R.string.settings_zones_empty_dev_note))
}
