package dev.jesusmolano.alisio.feature.zones

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.zones.ZoneKind

/**
 * El nombre de la isla de cada propósito, en el idioma del sistema. [ZoneKind.DEV] no tiene: es
 * siempre la isla Dev, que ya existe.
 */
@StringRes
fun ZoneKind.nameRes(): Int? = when (this) {
    ZoneKind.DEV -> null
    ZoneKind.AI -> R.string.zones_kind_ai
    ZoneKind.SOCIAL -> R.string.zones_kind_social
    ZoneKind.MESSAGING -> R.string.zones_kind_messaging
    ZoneKind.PHOTOS -> R.string.zones_kind_photos
    ZoneKind.MUSIC -> R.string.zones_kind_music
    ZoneKind.VIDEO -> R.string.zones_kind_video
    ZoneKind.GAMES -> R.string.zones_kind_games
    ZoneKind.HEALTH -> R.string.zones_kind_health
    ZoneKind.MONEY -> R.string.zones_kind_money
    ZoneKind.SHOPPING -> R.string.zones_kind_shopping
    ZoneKind.TRAVEL -> R.string.zones_kind_travel
    ZoneKind.NEWS -> R.string.zones_kind_news
    ZoneKind.WORK -> R.string.zones_kind_work
    ZoneKind.HOME -> R.string.zones_kind_home
    ZoneKind.PAPERWORK -> R.string.zones_kind_paperwork
    ZoneKind.SECURITY -> R.string.zones_kind_security
    ZoneKind.STYLE -> R.string.zones_kind_style
    ZoneKind.TOOLS -> R.string.zones_kind_tools
}

/** Los nombres de [nameRes] de todos los propósitos que tienen uno, para «Ordenar con Gemini». */
@Composable
fun zoneKindNames(): Map<ZoneKind, String> =
    ZoneKind.entries.mapNotNull { kind -> kind.nameRes()?.let { kind to stringResource(it) } }.toMap()
