package dev.jesusmolano.alisio.feature.search

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.data.ai.GeminiReply
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/** El paquete de la app de Gemini: «Seguir en Gemini» lleva la pregunta allí. */
internal const val GEMINI_PACKAGE = "com.google.android.apps.bard"

/**
 * La oferta de la barra: «Responder aquí con Gemini». Nunca es la fila de Enter: Nano gasta batería
 * y, con la búsqueda en internet, lo escrito sale del teléfono, así que solo con un toque.
 */
@Composable
internal fun GeminiOfferRow(geminiIcon: Bitmap?, onAsk: () -> Unit) {
    ItemRow(
        title = AnnotatedString(stringResource(R.string.search_gemini_ask)),
        icon = geminiIcon,
        leadingIcon = R.drawable.ic_auto_awesome,
        subtitle = stringResource(R.string.search_gemini_ask_sub),
        onClickLabel = stringResource(R.string.search_do_ask),
        onClick = onAsk
    )
}

private val ProgressSize = 20.dp

/**
 * La respuesta de Gemini dentro de la barra: mientras piensa, una línea con su rueda; respondida, el
 * texto entero y de dónde ha leído (si ha buscado en internet), con «Copiar» y «Seguir en Gemini»;
 * si falla, el motivo y «Reintentar».
 * TalkBack la anuncia al cambiar (región viva), porque llega sin que se toque nada.
 *
 * @param title encima de la respuesta: lo preguntado, o «Resumen de lo copiado».
 * @param continueLabel el nombre de la app de Gemini; `null` si no está instalada, y no hay botón.
 */
@Composable
internal fun GeminiAnswerCard(
    reply: GeminiReply,
    title: String,
    continueLabel: String?,
    onRetry: () -> Unit,
    onCopy: (GeminiAnswer) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(AlisioTokens.Fill, AlisioTokens.CardShape)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_auto_awesome),
                contentDescription = null,
                tint = AlisioTokens.Accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.size(8.dp))
        when (reply) {
            is GeminiReply.Loading ->
                Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(ProgressSize),
                        color = AlisioTokens.Accent,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(R.string.search_gemini_thinking),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AlisioTokens.Text
                    )
                }

            is GeminiReply.Done -> {
                Text(reply.answer.text, style = MaterialTheme.typography.bodyLarge, color = AlisioTokens.Text)
                if (reply.answer.sources.isNotEmpty()) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        stringResource(R.string.search_gemini_sources, reply.answer.sources.joinToString(" · ")),
                        style = MaterialTheme.typography.bodySmall,
                        color = AlisioTokens.TextTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.search_gemini_copy), icon = R.drawable.ic_content_copy) {
                        onCopy(reply.answer)
                    }
                    if (continueLabel != null) {
                        Chip(
                            stringResource(R.string.search_gemini_continue, continueLabel),
                            icon = R.drawable.ic_open_in_new,
                            onClick = onContinue
                        )
                    }
                }
            }

            is GeminiReply.Failed -> {
                Text(
                    stringResource(R.string.search_gemini_failed),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AlisioTokens.Text
                )
                // Por qué, en lo que le sirve al dueño: esperar, probar luego o recortar lo copiado.
                Text(
                    stringResource(
                        when (reply.reason) {
                            NanoFailure.BUSY -> R.string.search_gemini_busy
                            NanoFailure.QUOTA -> R.string.search_gemini_quota
                            NanoFailure.NOT_READY -> R.string.search_gemini_not_ready
                            NanoFailure.TOO_LARGE -> R.string.search_gemini_too_large
                            NanoFailure.NO_ANSWER -> R.string.search_gemini_no_answer
                            NanoFailure.OTHER -> R.string.search_gemini_other
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = AlisioTokens.TextTertiary
                )
                Chip(stringResource(R.string.search_gemini_retry), icon = R.drawable.ic_refresh, onClick = onRetry)
            }
        }
    }
}
