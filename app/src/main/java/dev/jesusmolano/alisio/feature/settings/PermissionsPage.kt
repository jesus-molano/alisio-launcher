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
import dev.jesusmolano.alisio.core.settings.accessGroups
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Cómo se enseña un acceso.
 *
 * @param pending para qué hace falta, mientras no está concedido.
 * @param granted lo que da, una vez concedido.
 * @param leavesAlisio se concede en una pantalla del sistema, no en un diálogo sobre Alisio.
 */
private class AccessRow(
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    @StringRes val pending: Int,
    @StringRes val granted: Int,
    val leavesAlisio: Boolean
)

private fun Access.row(): AccessRow = when (this) {
    Access.HOME_ROLE ->
        AccessRow(
            R.string.settings_home_role,
            R.drawable.ic_home,
            R.string.settings_home_role_hint,
            R.string.settings_home_role_on,
            leavesAlisio = false
        )

    Access.CONTACTS ->
        AccessRow(
            R.string.settings_contacts,
            R.drawable.ic_contacts,
            R.string.people_allow_hint,
            R.string.settings_contacts_on,
            leavesAlisio = false
        )

    Access.CALENDAR ->
        AccessRow(
            R.string.settings_calendar,
            R.drawable.ic_event,
            R.string.settings_calendar_hint,
            R.string.settings_calendar_on,
            leavesAlisio = false
        )

    Access.LOCATION ->
        AccessRow(
            R.string.settings_location,
            R.drawable.ic_place,
            R.string.settings_location_hint,
            R.string.settings_location_on,
            leavesAlisio = false
        )

    Access.BLUETOOTH ->
        AccessRow(
            R.string.settings_bluetooth,
            R.drawable.ic_bluetooth,
            R.string.settings_bluetooth_hint,
            R.string.settings_bluetooth_on,
            leavesAlisio = false
        )

    Access.NOTIFICATIONS ->
        AccessRow(
            R.string.settings_notification_access,
            R.drawable.ic_notifications,
            R.string.settings_notification_access_hint,
            R.string.settings_notification_access_on,
            leavesAlisio = true
        )

    Access.USAGE ->
        AccessRow(
            R.string.settings_usage,
            R.drawable.ic_schedule,
            R.string.settings_usage_hint,
            R.string.settings_usage_on,
            leavesAlisio = true
        )

    Access.ACCESSIBILITY ->
        AccessRow(
            R.string.settings_accessibility,
            R.drawable.ic_accessibility,
            R.string.settings_accessibility_hint,
            R.string.settings_accessibility_on,
            leavesAlisio = true
        )

    Access.SYSTEM_SETTINGS ->
        AccessRow(
            R.string.settings_write_settings,
            R.drawable.ic_brightness,
            R.string.settings_write_settings_hint,
            R.string.settings_write_settings_on,
            leavesAlisio = true
        )

    Access.DO_NOT_DISTURB ->
        AccessRow(
            R.string.settings_dnd_access,
            R.drawable.ic_do_not_disturb,
            R.string.settings_dnd_access_hint,
            R.string.settings_dnd_access_on,
            leavesAlisio = true
        )
}

/**
 * Permisos: todo lo que Alisio le pide al sistema, junto y separado de las preferencias, en tres
 * grupos ([accessGroups]): lo que hace falta para algo encendido, lo demás sin conceder y lo
 * concedido. Lo que falta lleva su acción «Permitir»; lo concedido, una marca discreta y lo que da.
 * Tocar una fila concedida abre la pantalla del sistema donde se retira. Un grupo vacío no sale.
 */
@Composable
internal fun PermissionsPage(context: SettingsContext) {
    val access = context.access
    val groups = accessGroups(access.granted, context.blockingAccess())
    listOf(
        R.string.settings_access_needed to groups.needed,
        R.string.settings_access_missing to groups.missing,
        R.string.settings_access_granted to groups.granted
    ).filter { it.second.isNotEmpty() }.forEachIndexed { index, (title, items) ->
        SettingsGroup(stringResource(title), first = index == 0) {
            items.forEach { AccessItem(access, it) }
        }
    }
}

@Composable
private fun AccessItem(access: SettingsAccess, item: Access) {
    val row = item.row()
    val held = item in access.granted
    ItemRow(
        title = AnnotatedString(stringResource(row.title)),
        leadingIcon = row.icon,
        titleMark = R.drawable.ic_open_in_new.takeIf { row.leavesAlisio && !held },
        subtitle = stringResource(if (held) row.granted else row.pending),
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

private fun SettingsAccess.request(access: Access): () -> Unit = when (access) {
    Access.HOME_ROLE -> onHomeRole
    Access.CONTACTS -> onContacts
    Access.CALENDAR -> onCalendar
    Access.LOCATION -> onLocation
    Access.BLUETOOTH -> onBluetooth
    Access.NOTIFICATIONS -> onNotifications
    Access.USAGE -> onUsage
    Access.ACCESSIBILITY -> onAccessibility
    Access.SYSTEM_SETTINGS -> onWriteSettings
    Access.DO_NOT_DISTURB -> onDoNotDisturb
}
