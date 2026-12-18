package dev.jesusmolano.alisio.feature.search

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.clip.Carrier
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.feature.people.ChannelButton
import dev.jesusmolano.alisio.ui.components.ItemRow

/**
 * La fila de lo copiado, con la barra vacía. Es la de Enter salvo con un texto largo, que solo se
 * manda al asistente con un toque en ella. Un teléfono lleva además el botón de WhatsApp si hay
 * [whatsappDigits].
 */
@Composable
internal fun ClipRow(
    content: ClipContent,
    assistant: String?,
    assistantIcon: Bitmap?,
    whatsappDigits: String?,
    whatsappIcon: Bitmap?,
    onClick: (() -> Unit)?,
    onWhatsapp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val enter = content.enterSafe
    ItemRow(
        modifier = modifier,
        readOnly = onClick == null,
        // Un enlace dice a qué sitio lleva: Enter lo abre sin haberlo escrito.
        title = AnnotatedString(clipTitle(content, assistant.orEmpty())),
        icon = assistantIcon.takeIf { content is ClipContent.LongText },
        leadingIcon = content.icon,
        subtitle = clipSubtitle(content, assistant),
        enterTarget = enter,
        stateDescription = enterState(enter),
        // TalkBack anuncia la acción real: con un texto largo, que se manda al asistente.
        onClickLabel =
            stringResource(
                when (content) {
                    is ClipContent.LongText -> R.string.search_do_ask
                    is ClipContent.Email -> R.string.search_do_write
                    is ClipContent.Phone -> R.string.search_do_call
                    else -> R.string.search_do_open
                }
            ),
        onClick = onClick ?: {},
        actions =
            whatsappDigits?.let { digits ->
                {
                    ChannelButton(
                        channel = Channel.WHATSAPP_CHAT,
                        personName = content.text,
                        onClick = { onWhatsapp(digits) },
                        whatsappIcon = whatsappIcon
                    )
                }
            }
    )
}

/** Lo que hará la fila del portapapeles. Un enlace nombra su sitio, para verlo antes de abrirlo. */
@Composable
private fun clipTitle(content: ClipContent, assistant: String): String = when (content) {
    is ClipContent.Url -> stringResource(R.string.search_clip_url, content.host)

    is ClipContent.Email -> stringResource(R.string.search_clip_email, content.address)

    is ClipContent.Tracking -> stringResource(R.string.search_clip_tracking, stringResource(content.carrier.label))

    is ClipContent.Phone -> stringResource(R.string.search_clip_phone, content.text)

    is ClipContent.Address -> stringResource(R.string.search_clip_address)

    // Sin asistente, la fila solo enseña lo copiado, como la de una frase: lo hacen sus chips.
    is ClipContent.LongText ->
        if (assistant.isEmpty()) {
            stringResource(R.string.search_clip_sentence)
        } else {
            stringResource(R.string.search_clip_ask, assistant)
        }

    is ClipContent.Sentence -> stringResource(R.string.search_clip_sentence)
}

/** El segundo renglón: lo copiado, salvo donde el título ya lo dice o no cabe (un texto largo). */
@Composable
private fun clipSubtitle(content: ClipContent, assistant: String? = null): String? = when (content) {
    is ClipContent.Url -> content.text

    is ClipContent.Email -> null

    is ClipContent.Tracking -> stringResource(R.string.search_clip_tracking_sub, content.code)

    is ClipContent.Phone -> null

    is ClipContent.Address -> content.text

    // Sin asistente no se envía nada al tocar: se enseña lo copiado, como en una frase.
    is ClipContent.LongText ->
        if (assistant == null) {
            content.text
        } else {
            pluralStringResource(R.plurals.search_clip_ask_sub, content.words, content.words)
        }

    is ClipContent.Sentence -> content.text
}

private val ClipContent.icon: Int
    @DrawableRes get() =
        when (this) {
            is ClipContent.Url -> R.drawable.ic_link
            is ClipContent.Email -> R.drawable.ic_mail
            is ClipContent.Tracking -> R.drawable.ic_package
            is ClipContent.Phone -> R.drawable.ic_channel_call
            is ClipContent.Address -> R.drawable.ic_place
            is ClipContent.LongText -> R.drawable.ic_article
            is ClipContent.Sentence -> R.drawable.ic_text_fields
        }

/** El nombre que se enseña de cada transportista. Un S10 se sigue en Correos (`trackingUrl`). */
internal val Carrier.label: Int
    @StringRes get() =
        when (this) {
            Carrier.UPS -> R.string.carrier_ups
            Carrier.CORREOS, Carrier.UPU_S10 -> R.string.carrier_correos
            Carrier.DHL -> R.string.carrier_dhl
            Carrier.SEUR -> R.string.carrier_seur
            Carrier.AMAZON -> R.string.carrier_amazon
        }

/** Lo que la barra vacía enseña del portapapeles. */
internal fun LazyListScope.clipboardItems(
    clip: ClipContent?,
    assistant: String?,
    assistantIcon: Bitmap?,
    whatsappDigits: String?,
    whatsappIcon: Bitmap?,
    onOpen: (ClipContent) -> Unit,
    onWhatsapp: (String) -> Unit
) {
    clip?.let { content ->
        item(key = "clipboard") {
            ClipRow(
                content = content,
                assistant = assistant,
                assistantIcon = assistantIcon,
                whatsappDigits = whatsappDigits,
                whatsappIcon = whatsappIcon,
                onClick =
                    if (content is ClipContent.LongText && assistant == null) {
                        null
                    } else {
                        { onOpen(content) }
                    },
                onWhatsapp = onWhatsapp,
                modifier = Modifier.animateItem()
            )
        }
    }
}
