package dev.jesusmolano.alisio.feature.people

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.data.contacts.ContactPhotos
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.Avatar
import dev.jesusmolano.alisio.ui.components.IconLabel
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn

private val CardAvatarSize = 52.dp
private val ChannelIconSize = 20.dp

/** Nombre de cada canal: lo que se escribe en su botón de la tarjeta. */
@StringRes
fun channelLabel(channel: Channel): Int = when (channel) {
    Channel.WHATSAPP_CHAT -> R.string.channel_whatsapp
    Channel.WHATSAPP_CALL -> R.string.channel_whatsapp_call
    Channel.WHATSAPP_VIDEO -> R.string.channel_whatsapp_video
    Channel.CALL -> R.string.channel_call
    Channel.SMS -> R.string.channel_sms
}

/**
 * La foto de [person] para su avatar, o `null` mientras se lee, si no tiene o si [photos] es `null`
 * (fotos apagadas en los ajustes): quien la pinta enseña entonces las iniciales. La lectura no
 * bloquea; una foto ya leída sale desde el primer fotograma.
 */
@Composable
fun rememberContactPhoto(person: Person, photos: ContactPhotos?): Bitmap? {
    // El estado se rehace con la persona: una fila que pasa a ser de otra no enseña la foto anterior.
    val photo = remember(person, photos) { mutableStateOf(photos?.cached(person)) }
    LaunchedEffect(person, photos) { if (photo.value == null) photo.value = photos?.load(person) }
    return photo.value
}

/**
 * Persona elegida en la barra: tres zonas claras sin cajas anidadas ni divisores (identidad, canales
 * de contacto y utilidades del contacto). El canal principal es el botón relleno, que coincide con
 * Enter; lo aprendido se explica justo debajo de él con «Olvidar».
 *
 * @param channels en orden de uso; el primero es el principal.
 * @param learned el canal principal sale del historial: ofrece olvidarlo bajo el botón principal.
 * @param onForget olvida el canal aprendido; solo se ofrece cuando [learned].
 * @param onBack vuelve a los resultados sin contactar.
 * @param onOpenContact abre su ficha en la app de Contactos.
 * @param photo su foto para el avatar; sin ella van las iniciales.
 * @param phone teléfono principal para mostrarlo bajo el nombre en la cabecera.
 * @param whatsappIcon icono real de WhatsApp para reconocer el chat en la rejilla de canales.
 * @param favorite si ya es una de las favoritas de la barra; con [onToggleFavorite] la tarjeta lo cambia.
 * @param onCopyNumber copia su teléfono; `null` si no tiene.
 * @param onShare comparte su ficha como vCard con otra app.
 */
@Composable
fun PersonCard(
    name: String,
    channels: List<Channel>,
    learned: Boolean,
    onForget: () -> Unit,
    onContact: (Channel) -> Unit,
    onBack: () -> Unit,
    onOpenContact: () -> Unit,
    modifier: Modifier = Modifier,
    photo: Bitmap? = null,
    phone: String? = null,
    whatsappIcon: Bitmap? = null,
    favorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onCopyNumber: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null
) {
    val main = channels.firstOrNull()
    val others = channels.drop(1)
    Column(modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(
                R.drawable.ic_arrow_back,
                stringResource(R.string.person_back),
                AlisioTokens.TextSecondary,
                onBack
            )
            Spacer(Modifier.width(4.dp))
            Avatar(name, CardAvatarSize, photo = photo)
            Spacer(Modifier.width(AlisioTokens.IconGap))
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = AlisioTokens.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                if (!phone.isNullOrBlank()) {
                    Text(
                        text = phone,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = AlisioTokens.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (main != null) {
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = stringResource(channelLabel(main)),
                onClick = { onContact(main) },
                modifier = Modifier.fillMaxWidth(),
                icon = channelGlyph(main),
                // Enter hace lo mismo que este botón.
                trailingIcon = R.drawable.ic_keyboard_return
            )
            AnimatedVisibility(
                visible = learned,
                enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
                exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
            ) {
                val forgetLabel = stringResource(R.string.person_forget_description, name)
                Column {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.person_usual_channel),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlisioTokens.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextAction(
                            text = stringResource(R.string.learned_forget),
                            onClick = onForget,
                            secondary = true,
                            modifier = Modifier.semantics { contentDescription = forgetLabel }
                        )
                    }
                }
            }
        }
        val othersGap by animateDpAsState(
            targetValue = if (learned) 8.dp else 12.dp,
            animationSpec = AlisioMotion.standard(),
            label = "person-others-gap"
        )
        if (others.isNotEmpty()) {
            Spacer(Modifier.height(othersGap))
            if (others.size == 1) {
                ChannelTile(
                    channel = others.first(),
                    whatsappIcon = whatsappIcon,
                    onClick = { onContact(others.first()) },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    others.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { channel ->
                                ChannelTile(
                                    channel = channel,
                                    whatsappIcon = whatsappIcon,
                                    onClick = { onContact(channel) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        // Acciones que no contactan, alineadas con el mismo patrón de botones rápidos de AppMenuSheet.
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            onToggleFavorite?.let { toggle ->
                PersonQuickAction(
                    icon = R.drawable.ic_push_pin,
                    label = stringResource(R.string.person_quick_favorite),
                    description =
                        stringResource(
                            if (favorite) R.string.person_favorite_remove else R.string.person_favorite_add
                        ),
                    active = favorite,
                    onClick = toggle,
                    modifier = Modifier.weight(1f)
                )
            }
            onCopyNumber?.let { copy ->
                PersonQuickAction(
                    icon = R.drawable.ic_content_copy,
                    label = stringResource(R.string.person_quick_copy),
                    description = stringResource(R.string.person_copy_number),
                    onClick = copy,
                    modifier = Modifier.weight(1f)
                )
            }
            onShare?.let { share ->
                PersonQuickAction(
                    icon = R.drawable.ic_share,
                    label = stringResource(R.string.person_quick_share),
                    description = stringResource(R.string.person_share),
                    onClick = share,
                    modifier = Modifier.weight(1f)
                )
            }
            PersonQuickAction(
                icon = R.drawable.ic_contacts,
                label = stringResource(R.string.person_quick_contact),
                description = stringResource(R.string.person_open_contact),
                onClick = onOpenContact,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ChannelTile(channel: Channel, whatsappIcon: Bitmap?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val whatsapp =
        channel == Channel.WHATSAPP_CHAT || channel == Channel.WHATSAPP_CALL || channel == Channel.WHATSAPP_VIDEO
    Row(
        modifier
            .heightIn(min = AlisioTokens.MinTouch)
            .clip(AlisioTokens.RowShape)
            .background(AlisioTokens.Fill, AlisioTokens.RowShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (channel == Channel.WHATSAPP_CHAT && whatsappIcon != null) {
            AppIcon(whatsappIcon, ChannelIconSize)
        } else {
            Icon(
                painter = painterResource(channelGlyph(channel)),
                contentDescription = null,
                tint = if (whatsapp) AlisioTokens.WhatsAppGreen else AlisioTokens.Text,
                modifier = Modifier.size(ChannelIconSize)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(channelLabel(channel)),
            style = MaterialTheme.typography.labelLarge,
            color = AlisioTokens.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Un botón redondo con su etiqueta corta debajo; TalkBack lee solo el botón, con [description]. */
@Composable
private fun PersonQuickAction(
    @DrawableRes icon: Int,
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    val colorSpec = if (LocalAnimationsOn.current) AlisioMotion.fast<Color>() else snap()
    val tint by animateColorAsState(
        if (active) AlisioTokens.Accent else AlisioTokens.Text,
        colorSpec,
        label = "pq-tint"
    )
    val container by animateColorAsState(
        if (active) AlisioTokens.AccentSoft else AlisioTokens.Fill,
        colorSpec,
        label = "pq-bg"
    )
    val labelColor by animateColorAsState(
        if (active) AlisioTokens.Accent else AlisioTokens.TextSecondary,
        colorSpec,
        label = "pq-label"
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        RoundIconButton(
            icon = icon,
            description = description,
            tint = tint,
            onClick = onClick,
            container = container
        )
        IconLabel(
            label = label,
            modifier = Modifier.clearAndSetSemantics {},
            color = labelColor,
            maxLines = 1
        )
    }
}
