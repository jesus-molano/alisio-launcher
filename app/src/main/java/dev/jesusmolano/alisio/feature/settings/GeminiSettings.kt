package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.ai.GeminiReply
import dev.jesusmolano.alisio.data.ai.GeminiRequest
import dev.jesusmolano.alisio.data.ai.NanoStatus
import dev.jesusmolano.alisio.feature.search.GeminiAnswerCard
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

private const val PERCENT = 100

/**
 * Gemini Nano en la barra (docs/PLAN.md §8, fase 7, G1–G2): el interruptor, si el modelo está en el
 * teléfono (con «Bajar» si falta) y la búsqueda en internet. La vista previa es la tarjeta de
 * respuesta tal como sale en la barra, con lo leído solo si la búsqueda está encendida.
 */
@Composable
internal fun GeminiOption(context: SettingsContext, gemini: GeminiNano) {
    val prefs = context.prefs
    val settings = context.settings
    val status by gemini.status.collectAsStateWithLifecycle()
    // Al entrar se mira si el modelo está; no se baja nada sin tocar «Bajar».
    LaunchedEffect(Unit) { gemini.refresh() }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_gemini)),
        leadingIcon = R.drawable.ic_auto_awesome,
        // Dice qué hace, que no sale del teléfono y cuándo trabaja: no se corta.
        subtitle = stringResource(R.string.settings_gemini_hint),
        subtitleLines = 4,
        checked = prefs.geminiAnswers,
        onClick = { settings.toggleGeminiAnswers() }
    )
    val downloadable = status.availability == NanoAvailability.DOWNLOADABLE
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_gemini_status)),
        leadingIcon = R.drawable.ic_smartphone,
        subtitle = statusText(status),
        subtitleLines = 3,
        trailing = stringResource(R.string.settings_gemini_download).takeIf { downloadable },
        enabled = status.availability != NanoAvailability.UNAVAILABLE,
        onClick = { if (downloadable) gemini.download() else gemini.refresh() }
    )
    if (prefs.geminiAnswers) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_gemini_web)),
            leadingIcon = R.drawable.ic_search,
            // Es el aviso de privacidad de lo único que usa la red: no se corta.
            subtitle = stringResource(R.string.settings_gemini_web_hint),
            subtitleLines = 5,
            checked = prefs.geminiWeb,
            onClick = { settings.toggleGeminiWeb() }
        )
        GeminiPreview(prefs.geminiWeb)
    }
}

@Composable
private fun statusText(status: NanoStatus): String = when (status.availability) {
    NanoAvailability.UNKNOWN -> stringResource(R.string.settings_gemini_unknown)

    NanoAvailability.AVAILABLE -> stringResource(R.string.settings_gemini_available)

    NanoAvailability.DOWNLOADABLE -> stringResource(R.string.settings_gemini_downloadable)

    NanoAvailability.DOWNLOADING -> {
        val done = status.downloaded
        val total = status.total
        if (done != null && total != null && total > 0) {
            stringResource(R.string.settings_gemini_downloading_progress, (done * PERCENT / total).toInt())
        } else {
            stringResource(R.string.settings_gemini_downloading)
        }
    }

    NanoAvailability.UNAVAILABLE -> stringResource(R.string.settings_gemini_unavailable)
}

/** La tarjeta de la barra con una respuesta de ejemplo. Solo se mira: ni se toca ni la lee TalkBack. */
@Composable
private fun GeminiPreview(web: Boolean) {
    val question = stringResource(R.string.settings_gemini_preview_question)
    val answer =
        GeminiAnswer(
            stringResource(R.string.settings_gemini_preview_answer),
            if (web) listOf("Google News", "Wikipedia · Torre Eiffel") else emptyList()
        )
    Box(Modifier.padding(horizontal = AlisioTokens.Outset).clearAndSetSemantics {}) {
        GeminiAnswerCard(
            reply = GeminiReply.Done(GeminiRequest(GeminiTask.ANSWER, question), answer),
            title = question,
            continueLabel = stringResource(R.string.gemini_name),
            onRetry = {},
            onCopy = {},
            onContinue = {}
        )
    }
}
