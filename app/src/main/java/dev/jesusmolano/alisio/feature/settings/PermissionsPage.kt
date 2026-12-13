package dev.jesusmolano.alisio.feature.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.settings.Access
import dev.jesusmolano.alisio.core.settings.AccessReason
import dev.jesusmolano.alisio.core.settings.accessGroups
import dev.jesusmolano.alisio.core.settings.settingDestination
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Cómo se enseña un acceso, en Permisos y en la bienvenida: la única fuente de su nombre e icono.
 * Los títulos usan el nombre de Android para que el dueño encuentre lo mismo en la pantalla del
 * sistema.
 *
 * @param short el nombre dentro de una frase, como en el resumen de la portada («calendario»).
 * @param pending para qué hace falta, mientras no está concedido.
 * @param granted lo que da, una vez concedido.
 * @param leavesAlisio se concede en una pantalla del sistema, no en un diálogo sobre Alisio.
 */
internal class AccessRow(
    @StringRes val title: Int,
    @StringRes val short: Int,
    @DrawableRes val icon: Int,
    @StringRes val pending: Int,
    @StringRes val granted: Int,
    val leavesAlisio: Boolean
)

internal fun Access.row(): AccessRow = when (this) {
    Access.HOME_ROLE ->
        AccessRow(
            R.string.settings_home_role,
            R.string.access_short_home_role,
            R.drawable.ic_home,
            R.string.settings_home_role_hint,
            R.string.settings_home_role_on,
            leavesAlisio = false
        )

    Access.CONTACTS ->
        AccessRow(
            R.string.settings_contacts,
            R.string.access_short_contacts,
            R.drawable.ic_contacts,
            R.string.people_allow_hint,
            R.string.settings_contacts_on,
            leavesAlisio = false
        )

    Access.CALENDAR ->
        AccessRow(
            R.string.settings_calendar,
            R.string.access_short_calendar,
            R.drawable.ic_event,
            R.string.settings_calendar_hint,
            R.string.settings_calendar_on,
            leavesAlisio = false
        )

    Access.LOCATION ->
        AccessRow(
            R.string.settings_location,
            R.string.access_short_location,
            R.drawable.ic_place,
            R.string.settings_location_hint,
            R.string.settings_location_on,
            leavesAlisio = false
        )

    Access.PRECISE_LOCATION ->
        AccessRow(
            R.string.settings_precise_location,
            R.string.access_short_precise_location,
            // El mismo que la aproximada: es el mismo permiso de Android con más detalle.
            R.drawable.ic_place,
            R.string.settings_precise_location_hint,
            R.string.settings_precise_location_on,
            leavesAlisio = false
        )

    Access.CALL_LOG ->
        AccessRow(
            R.string.settings_call_log,
            R.string.access_short_call_log,
            R.drawable.ic_channel_call,
            R.string.settings_call_log_hint,
            R.string.settings_call_log_on,
            leavesAlisio = false
        )

    Access.BLUETOOTH ->
        AccessRow(
            R.string.settings_bluetooth,
            R.string.access_short_bluetooth,
            R.drawable.ic_bluetooth,
            R.string.settings_bluetooth_access_hint,
            R.string.settings_bluetooth_on,
            leavesAlisio = false
        )

    Access.NOTIFICATIONS ->
        AccessRow(
            R.string.settings_notification_access,
            R.string.access_short_notifications,
            R.drawable.ic_notifications,
            R.string.settings_notification_access_hint,
            R.string.settings_notification_access_on,
            leavesAlisio = true
        )

    Access.USAGE ->
        AccessRow(
            R.string.settings_usage,
            R.string.access_short_usage,
            R.drawable.ic_schedule,
            R.string.settings_usage_hint,
            R.string.settings_usage_on,
            leavesAlisio = true
        )

    Access.ACCESSIBILITY ->
        AccessRow(
            R.string.settings_accessibility,
            R.string.access_short_accessibility,
            R.drawable.ic_accessibility,
            R.string.settings_accessibility_hint,
            R.string.settings_accessibility_on,
            leavesAlisio = true
        )

    Access.SYSTEM_SETTINGS ->
        AccessRow(
            R.string.settings_write_settings,
            R.string.access_short_write_settings,
            R.drawable.ic_brightness,
            R.string.settings_write_settings_hint,
            R.string.settings_write_settings_on,
            leavesAlisio = true
        )

    Access.DO_NOT_DISTURB ->
        AccessRow(
            R.string.settings_dnd_access,
            R.string.access_short_dnd,
            R.drawable.ic_do_not_disturb,
            R.string.settings_dnd_access_hint,
            R.string.settings_dnd_access_on,
            leavesAlisio = true
        )

    Access.WALLPAPER_IMAGE ->
        AccessRow(
            R.string.settings_all_files_access,
            R.string.access_short_wallpaper_image,
            R.drawable.ic_wallpaper,
            R.string.settings_wallpaper_image_hint,
            R.string.settings_wallpaper_image_on,
            leavesAlisio = true
        )
}

/** El nombre de la opción que pide un acceso: el mismo título que tiene en su página. */
@StringRes
internal fun AccessReason.label(): Int = when (this) {
    AccessReason.PLAYER -> R.string.settings_player
    AccessReason.UNREAD_DOTS -> R.string.settings_unread
    AccessReason.HOME_GESTURES -> R.string.settings_gestures
    AccessReason.CONTACT_PHOTOS -> R.string.settings_contact_photos
    AccessReason.FAVORITE_PEOPLE -> R.string.settings_favorites_pick
    AccessReason.NEXT_EVENT -> R.string.settings_glance_event
    AccessReason.DAY_BRIEF -> R.string.settings_day_brief
    AccessReason.NOW_ROUTE -> R.string.settings_now_route
    AccessReason.DEVICE_LOCATION -> R.string.access_reason_weather
    AccessReason.SCREEN_TIME -> R.string.settings_glance_screen
    AccessReason.BLUETOOTH_SCENE -> R.string.settings_scenes
}

/**
 * Permisos: todo lo que Alisio le pide al sistema, junto y separado de las preferencias, en tres
 * grupos ([accessGroups]): lo que hace falta para algo encendido, lo demás sin permitir y lo
 * permitido. En «Hace falta», cada fila dice qué opciones encendidas la piden y debajo lleva una
 * fila «Abrir» por cada una, que lleva a esa opción ([AccessReason.settingId]): así se elige entre
 * permitir o apagar la opción. Tocar una fila permitida abre la pantalla del sistema donde se
 * retira. Un grupo vacío no sale.
 */
@Composable
internal fun PermissionsPage(context: SettingsContext) {
    val openFocus = LocalOpenSettingFocus.current
    val access = context.access
    val needs = context.accessNeeds()
    val groups = accessGroups(access.granted, needs.keys)
    val separator = stringResource(R.string.list_separator)
    listOf(
        R.string.settings_access_needed to groups.needed,
        R.string.settings_access_missing to groups.missing,
        R.string.settings_access_granted to groups.granted
    ).filter { it.second.isNotEmpty() }.forEachIndexed { index, (title, items) ->
        SettingsGroup(stringResource(title), first = index == 0) {
            items.forEach { item ->
                val reasons = needs[item].orEmpty()
                AccessItem(
                    access,
                    item,
                    why =
                        if (reasons.isEmpty()) {
                            null
                        } else {
                            stringResource(
                                R.string.settings_access_used_by,
                                reasons.map { stringResource(it.label()) }.joinToString(separator)
                            )
                        }
                )
                // Dos motivos pueden llevar al mismo sitio (el evento y el uso de hoy son «De un vistazo»).
                if (item !in access.granted) {
                    reasons.distinctBy { it.settingId }.forEach { reason ->
                        val page = settingDestination(reason.settingId) ?: return@forEach
                        ItemRow(
                            title = AnnotatedString(stringResource(reason.label())),
                            leadingIcon = R.drawable.ic_settings,
                            subtitle = stringResource(page.title()),
                            trailing = stringResource(R.string.settings_open),
                            onClick = { openFocus(reason.settingId) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Una fila de acceso: lo que falta lleva su acción «Permitir» y la marca si sale de Alisio; lo
 * concedido, una marca discreta y lo que da. La bienvenida usa la misma fila.
 *
 * @param why el para qué en lugar del de serie de [Access.row], mientras no está concedido.
 */
@Composable
internal fun AccessItem(access: SettingsAccess, item: Access, why: String? = null) {
    val row = item.row()
    val held = item in access.granted
    ItemRow(
        title = AnnotatedString(stringResource(row.title)),
        leadingIcon = row.icon,
        titleMark = R.drawable.ic_open_in_new.takeIf { row.leavesAlisio && !held },
        subtitle = if (held) stringResource(row.granted) else why ?: stringResource(row.pending),
        subtitleLines = Int.MAX_VALUE,
        trailing = if (held) null else stringResource(R.string.settings_allow),
        onClick = access.request(item),
        actions =
            if (held) {
                {
                    // Sin acento: concedido es lo normal, no algo elegido.
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.settings_granted),
                        tint = AlisioTokens.TextSecondary,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp).size(20.dp)
                    )
                }
            } else {
                null
            }
    )
}

// La ubicación precisa y el registro de llamadas se piden con el diálogo de su opción de Ahora, que
// enciende la opción al concederse; aquí solo se pide el permiso. Ya concedidos, se retiran en la
// ficha de Alisio.
private fun SettingsAccess.request(access: Access): () -> Unit = when (access) {
    Access.HOME_ROLE -> onHomeRole
    Access.CONTACTS -> onContacts
    Access.CALENDAR -> onCalendar
    Access.LOCATION -> onLocation
    Access.PRECISE_LOCATION -> if (preciseLocation) onAppDetails else ({ onPlaceLocation {} })
    Access.CALL_LOG -> if (callLog) onAppDetails else ({ onCallLog {} })
    Access.BLUETOOTH -> onBluetooth
    Access.NOTIFICATIONS -> onNotifications
    Access.USAGE -> onUsage
    Access.ACCESSIBILITY -> onAccessibility
    Access.SYSTEM_SETTINGS -> onWriteSettings
    Access.DO_NOT_DISTURB -> onDoNotDisturb
    Access.WALLPAPER_IMAGE -> onWallpaperImage
}
