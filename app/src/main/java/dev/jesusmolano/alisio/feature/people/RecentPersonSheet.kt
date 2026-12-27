package dev.jesusmolano.alisio.feature.people

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Lo que sale al mantener una persona de Recientes en la barra: lo mismo que su tarjeta sin
 * contactar (favorita, copiar el número, compartirla, abrir el contacto) y, aparte, quitarla de Recientes. Como
 * [FavoriteChannelsSheet], filas con su margen en una hoja.
 *
 * @param onCopyNumber `null` si no tiene teléfono.
 */
@Composable
internal fun RecentPersonSheet(
    person: Person,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onCopyNumber: (() -> Unit)?,
    onShare: () -> Unit,
    onOpenContact: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    visible: Boolean = true,
    onHidden: () -> Unit = {}
) {
    AlisioSheet(onDismiss = onDismiss, visible = visible, onHidden = onHidden) {
        SheetTitle(person.name)
        Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.person_favorite)),
                leadingIcon = R.drawable.ic_push_pin,
                checked = favorite,
                onClick = onToggleFavorite
            )
            onCopyNumber?.let { copy ->
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.person_copy_number)),
                    leadingIcon = R.drawable.ic_content_copy,
                    subtitle = person.phone,
                    onClick = copy
                )
            }
            ItemRow(
                title = AnnotatedString(stringResource(R.string.person_share)),
                leadingIcon = R.drawable.ic_share,
                onClick = onShare
            )
            ItemRow(
                title = AnnotatedString(stringResource(R.string.person_open_contact)),
                leadingIcon = R.drawable.ic_contacts,
                onClick = onOpenContact
            )
            // Aparte, como la zona de quitar del Interior: es lo único que cambia lo que enseña la barra.
            Spacer(Modifier.heightIn(min = AlisioTokens.GroupGap))
            ItemRow(
                title = AnnotatedString(stringResource(R.string.appmenu_remove_recent)),
                leadingIcon = R.drawable.ic_close,
                subtitle = stringResource(R.string.recent_person_remove_hint),
                onClick = onRemove
            )
        }
        Spacer(Modifier.heightIn(min = 16.dp))
    }
}
