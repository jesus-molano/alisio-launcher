package dev.jesusmolano.alisio.feature.search

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.feature.people.ChannelButton
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * La fila de lo copiado, con la barra vacía. Es la de Enter salvo con un texto largo, que solo se
 * manda al asistente con un toque en ella. Un teléfono lleva además el botón de WhatsApp si hay
 * [whatsappDigits].
 *
 * @param assistant nombre del asistente; con un texto largo puede ser `null` solo con los chips de
 *   Nano a la vista (SearchScreen): entonces la fila solo enseña lo copiado.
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
    onSummarize: (() -> Unit)? = null
) {
    val enter = content.enterSafe
    ItemRow(
        // Sin toque propio (una frase), la fila solo enseña lo copiado: sus chips dicen qué se puede hacer.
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
            } ?: onSummarize?.let { summarize ->
                {
                    // Resumir aquí, sin salir de la barra; el toque en la fila sigue preguntando al asistente.
                    RoundIconButton(
                        R.drawable.ic_auto_awesome,
                        stringResource(R.string.search_gemini_summarize),
                        AlisioTokens.Text,
                        summarize
                    )
                }
            }
    )
}

/**
 * «En la imagen»: lo que tiene acción en el texto que Nano ha sacado de una imagen copiada
 * (`findAllInText`), con las filas de lo copiado (llamar, escribir, abrir, mapa) y un botón de copiar.
 * Ninguna es la fila de Enter: lo ha leído Nano y una cifra puede estar mal; por eso la tarjeta de
 * debajo lo avisa.
 */
@Composable
internal fun FoundInImage(found: List<ClipContent>, onOpen: (ClipContent) -> Unit, onCopy: (ClipContent) -> Unit) {
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        SectionLabel(stringResource(R.string.search_gemini_in_image))
        found.forEach { content ->
            ItemRow(
                title = AnnotatedString(clipTitle(content, assistant = "")),
                leadingIcon = content.icon,
                subtitle = clipSubtitle(content),
                onClickLabel =
                    stringResource(
                        when (content) {
                            is ClipContent.Email -> R.string.search_do_write
                            is ClipContent.Phone -> R.string.search_do_call
                            else -> R.string.search_do_open
                        }
                    ),
                onClick = { onOpen(content) },
                actions = {
                    RoundIconButton(
                        R.drawable.ic_content_copy,
                        stringResource(R.string.search_copy_item, content.text),
                        AlisioTokens.TextSecondary,
                        { onCopy(content) }
                    )
                }
            )
        }
    }
}

/** Lo copiado que solo usan los chips de Nano: una frase corta, o un texto largo sin asistente al que preguntar. */
internal fun ClipContent.nanoOnly(assistant: String?): Boolean =
    this is ClipContent.Sentence || (this is ClipContent.LongText && assistant == null)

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
