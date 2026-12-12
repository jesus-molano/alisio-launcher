package dev.jesusmolano.alisio.feature.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.GeminiModel
import dev.jesusmolano.alisio.core.ai.GeminiSource
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.data.ai.GeminiReply
import dev.jesusmolano.alisio.data.ai.GeminiRequest
import dev.jesusmolano.alisio.data.ai.GeminiService
import dev.jesusmolano.alisio.feature.search.GeminiAnswerCard
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// Donde se crea la clave: AI Studio, con la misma cuenta de Google que la suscripción.
private const val AI_STUDIO_KEYS = "https://aistudio.google.com/apikey"

// Lo que se enseña de la clave guardada: lo justo para reconocerla.
private const val KEY_TAIL = 4

/**
 * Gemini en la barra (docs/PLAN.md §8, fase 7, G1–G2): el interruptor, la clave, el modelo y la
 * búsqueda en Google. La vista previa es la tarjeta de respuesta tal como sale en la barra, con
 * fuentes solo si la búsqueda está encendida.
 */
@Composable
internal fun GeminiOption(context: SettingsContext, gemini: GeminiService) {
    val prefs = context.prefs
    val settings = context.settings
    val key by gemini.key.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_gemini)),
        leadingIcon = R.drawable.ic_auto_awesome,
        // Es el aviso de privacidad: qué sale del teléfono y cuándo. No se corta.
        subtitle = stringResource(R.string.settings_gemini_hint),
        subtitleLines = 4,
        checked = prefs.geminiAnswers,
        onClick = { settings.toggleGeminiAnswers() }
    )
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_gemini_key)),
        leadingIcon = R.drawable.ic_lock,
        subtitle =
            key?.let { stringResource(R.string.settings_gemini_key_set, it.takeLast(KEY_TAIL)) }
                ?: stringResource(R.string.settings_gemini_key_missing),
        subtitleLines = 3,
        trailing = stringResource(if (key == null) R.string.settings_gemini_key_add else R.string.settings_change),
        onClick = { editing = true }
    )
    if (prefs.geminiAnswers) {
        SubLabel(stringResource(R.string.settings_gemini_model))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GeminiModel.entries.forEach { model ->
                Chip(
                    stringResource(
                        when (model) {
                            GeminiModel.FLASH -> R.string.settings_gemini_flash
                            GeminiModel.PRO -> R.string.settings_gemini_pro
                        }
                    ),
                    selected = model == prefs.geminiModel,
                    onClick = { settings.setGeminiModel(model) }
                )
            }
        }
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_gemini_search)),
            leadingIcon = R.drawable.ic_search,
            subtitle = stringResource(R.string.settings_gemini_search_hint),
            subtitleLines = 2,
            checked = prefs.geminiSearch,
            onClick = { settings.toggleGeminiSearch() }
        )
        GeminiPreview(prefs.geminiSearch)
    }
    if (editing) {
        GeminiKeySheet(
            hasKey = key != null,
            onSave = {
                gemini.setKey(it)
                // Con una clave nueva, lo natural es querer usarla.
                if (!prefs.geminiAnswers && it.isNotBlank()) settings.toggleGeminiAnswers()
                editing = false
            },
            onRemove = {
                gemini.setKey(null)
                editing = false
            },
            onDismiss = { editing = false }
        )
    }
}

/** La tarjeta de la barra con una respuesta de ejemplo. Solo se mira: ni se toca ni la lee TalkBack. */
@Composable
private fun GeminiPreview(search: Boolean) {
    val question = stringResource(R.string.settings_gemini_preview_question)
    val answer =
        GeminiAnswer(
            stringResource(R.string.settings_gemini_preview_answer),
            if (search) listOf(GeminiSource("toureiffel.paris", ""), GeminiSource("wikipedia.org", "")) else emptyList()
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

/**
 * Pegar o quitar la clave. Se guarda en este teléfono, fuera de los ajustes, y no viaja en la copia
 * de Alisio. «Conseguir una clave» abre AI Studio, donde se crea con la cuenta de la suscripción.
 */
@Composable
private fun GeminiKeySheet(hasKey: Boolean, onSave: (String) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val android = LocalContext.current
    var value by remember { mutableStateOf("") }
    AlisioSheet(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.settings_gemini_key_title))
        Note(stringResource(R.string.settings_gemini_key_note))
        PillTextField(
            value = value,
            onValueChange = { value = it },
            placeholder = stringResource(R.string.settings_gemini_key_field),
            leadingIcon = R.drawable.ic_lock,
            onEnter = { if (value.isNotBlank()) onSave(value) },
            modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
        )
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            stringResource(R.string.settings_gemini_key_save),
            onClick = { onSave(value) },
            enabled = value.isNotBlank(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset)
        )
        TextAction(
            stringResource(R.string.settings_gemini_key_studio),
            onClick = {
                try {
                    android.startActivity(
                        Intent(Intent.ACTION_VIEW, AI_STUDIO_KEYS.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (e: ActivityNotFoundException) {
                    // Sin navegador no hay a dónde ir: la hoja sigue abierta.
                }
            },
            modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
        )
        if (hasKey) {
            TextAction(
                stringResource(R.string.settings_gemini_key_remove),
                onClick = onRemove,
                secondary = true,
                modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
            )
        }
        Spacer(Modifier.height(16.dp).imePadding())
    }
}
