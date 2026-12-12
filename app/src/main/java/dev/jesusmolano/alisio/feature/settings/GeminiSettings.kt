package dev.jesusmolano.alisio.feature.settings

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoReason
import dev.jesusmolano.alisio.core.ai.TRANSLATE_LANGUAGES
import dev.jesusmolano.alisio.core.ai.translateTarget
import dev.jesusmolano.alisio.core.search.AppCategory
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.ai.GeminiReply
import dev.jesusmolano.alisio.data.ai.GeminiRequest
import dev.jesusmolano.alisio.data.ai.NanoStatus
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.feature.search.AppsReply
import dev.jesusmolano.alisio.feature.search.ClipImageRow
import dev.jesusmolano.alisio.feature.search.ClipTools
import dev.jesusmolano.alisio.feature.search.GeminiAnswerCard
import dev.jesusmolano.alisio.feature.search.GeminiAppsResult
import dev.jesusmolano.alisio.feature.search.GeminiFindAppsRow
import dev.jesusmolano.alisio.feature.search.GeminiImageCard
import dev.jesusmolano.alisio.feature.search.GeminiIntentRow
import dev.jesusmolano.alisio.feature.search.GeminiUnderstandRow
import dev.jesusmolano.alisio.feature.search.IntentAction
import dev.jesusmolano.alisio.feature.search.IntentHandlers
import dev.jesusmolano.alisio.feature.search.IntentReply
import dev.jesusmolano.alisio.feature.search.Quick
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Date
import java.util.Locale

private const val PERCENT = 100

/**
 * Gemini Nano en la barra (docs/PLAN.md §8, fase 7, G1–G2): el interruptor, si el modelo está en el
 * teléfono (con «Bajar» si falta), la búsqueda en internet, entender órdenes (G4d), buscar apps por lo
 * que hacen, arreglar lo copiado con «Traducir a» (G4g) y las imágenes copiadas (G4o). Sale una vista
 * previa a la vez, bajo la última opción tocada: la tarjeta de respuesta (con lo leído solo si la
 * búsqueda está encendida), las filas de una orden entendida, la sección «Apps que sirven», los chips
 * de lo copiado o la fila de una imagen con su descripción.
 */
@Composable
internal fun GeminiOption(context: SettingsContext, gemini: GeminiNano) {
    val prefs = context.prefs
    val settings = context.settings
    // Una sola vista previa a la vez, bajo la última opción tocada: con las cinco a la vista la página
    // no cabía. Al entrar, la de la respuesta, que es la función principal.
    var focus by rememberSaveable { mutableStateOf(GeminiPreviewFocus.ANSWER) }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_gemini)),
        leadingIcon = R.drawable.ic_auto_awesome,
        // Dice qué hace, que no sale del teléfono y cuándo trabaja: no se corta.
        subtitle = stringResource(R.string.settings_gemini_hint),
        subtitleLines = 4,
        checked = prefs.geminiAnswers,
        onClick = { settings.toggleGeminiAnswers() }
    )
    GeminiModelRow(gemini)
    if (prefs.geminiAnswers) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_gemini_web)),
            leadingIcon = R.drawable.ic_search,
            // Es el aviso de privacidad de lo único que usa la red: no se corta.
            subtitle = stringResource(R.string.settings_gemini_web_hint),
            subtitleLines = 5,
            checked = prefs.geminiWeb,
            onClick = {
                focus = GeminiPreviewFocus.ANSWER
                settings.toggleGeminiWeb()
            }
        )
        if (focus == GeminiPreviewFocus.ANSWER) GeminiPreview(prefs.geminiWeb)
    }
    // Cuelga del general: sin él no hace nada, pero se ve qué ofrece al encenderlo.
    DependentSwitch(
        title = R.string.settings_gemini_commands,
        icon = R.drawable.ic_event,
        on = prefs.geminiCommands,
        met = prefs.geminiAnswers,
        onToggle = {
            focus = GeminiPreviewFocus.COMMANDS
            settings.toggleGeminiCommands()
        },
        subtitle = stringResource(R.string.settings_gemini_commands_hint)
    )
    if (focus == GeminiPreviewFocus.COMMANDS && prefs.geminiAnswers && prefs.geminiCommands) GeminiCommandsPreview()
    DependentSwitch(
        title = R.string.settings_gemini_find_apps,
        icon = R.drawable.ic_apps,
        on = prefs.geminiFindApps,
        met = prefs.geminiAnswers,
        onToggle = {
            focus = GeminiPreviewFocus.FIND_APPS
            settings.toggleGeminiFindApps()
        },
        subtitle = stringResource(R.string.settings_gemini_find_apps_hint)
    )
    if (focus == GeminiPreviewFocus.FIND_APPS && prefs.findApps()) FindAppsPreview(context.apps)
    DependentSwitch(
        title = R.string.settings_gemini_clip_tools,
        icon = R.drawable.ic_text_fields,
        on = prefs.geminiClipTools,
        met = prefs.geminiAnswers,
        onToggle = {
            focus = GeminiPreviewFocus.CLIP_TOOLS
            settings.toggleGeminiClipTools()
        },
        subtitle = stringResource(R.string.settings_gemini_clip_tools_hint)
    )
    if (prefs.clipTools()) {
        if (focus == GeminiPreviewFocus.CLIP_TOOLS) ClipToolsPreview()
        // Es una elección con su propia muestra (el saludo de cada idioma): se queda a la vista.
        TranslateToChoice(prefs.geminiTranslateTo) { settings.setGeminiTranslateTo(it) }
    }
    // Lee imágenes del dueño: apagado de serie y, además del general, pide mirar el portapapeles.
    DependentSwitch(
        title = R.string.settings_gemini_clip_images,
        icon = R.drawable.ic_image,
        on = prefs.geminiClipImages,
        met = prefs.geminiAnswers && prefs.clipboardActions,
        onToggle = {
            focus = GeminiPreviewFocus.CLIP_IMAGES
            settings.toggleGeminiClipImages()
        },
        subtitle = stringResource(R.string.settings_gemini_clip_images_hint)
    )
    if (focus == GeminiPreviewFocus.CLIP_IMAGES && prefs.clipImages()) ClipImagesPreview()
}

/** Qué vista previa enseña la página de Gemini: la de la última opción tocada. */
private enum class GeminiPreviewFocus { ANSWER, COMMANDS, FIND_APPS, CLIP_TOOLS, CLIP_IMAGES }

/**
 * La fila de una imagen copiada con sus chips, la descripción de ejemplo y una fila de «En la imagen»,
 * tal como salen en la barra. Solo se mira: ni se toca ni la lee TalkBack.
 */
@Composable
private fun ClipImagesPreview() {
    val description = stringResource(R.string.settings_gemini_clip_images_preview)
    val phone = stringResource(R.string.settings_gemini_clip_images_preview_phone)
    Column(Modifier.padding(horizontal = AlisioTokens.Outset).clearAndSetSemantics {}) {
        GeminiImageCard(
            reply = GeminiReply.Done(GeminiRequest(GeminiTask.IMAGE_DESCRIBE, ""), GeminiAnswer(description)),
            onRetry = {},
            onCopy = {}
        )
        SectionLabel(stringResource(R.string.search_gemini_in_image))
        ItemRow(
            title = AnnotatedString(stringResource(R.string.search_clip_phone, phone)),
            leadingIcon = R.drawable.ic_channel_call,
            onClick = {}
        )
        ClipImageRow(onTask = {})
    }
}

/**
 * La fila de una frase copiada con sus chips, tal como sale en la barra. Solo se mira: ni se toca ni
 * la lee TalkBack.
 */
@Composable
private fun ClipToolsPreview() {
    Column(Modifier.padding(horizontal = AlisioTokens.Outset).clearAndSetSemantics {}) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.search_clip_sentence)),
            leadingIcon = R.drawable.ic_text_fields,
            subtitle = stringResource(R.string.settings_gemini_clip_tools_preview),
            onClick = {}
        )
        ClipTools(
            text = stringResource(R.string.settings_gemini_clip_tools_preview),
            // Como en la barra: una frase nunca lleva Resumir y su fila ya corrige.
            summarize = false,
            fixOnRow = true,
            onTask = {},
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

// «Hola» en cada idioma de «Traducir a»: la tesela enseña a qué idioma llega, sin leer una descripción.
private val Greetings = mapOf(
    "es" to "Hola",
    "en" to "Hello",
    "fr" to "Bonjour",
    "de" to "Hallo",
    "it" to "Ciao",
    "pt" to "Olá"
)

/**
 * «Traducir a» (DISENO §4.5): Automático y los idiomas de [TRANSLATE_LANGUAGES] menos el del sistema,
 * cada uno con su saludo. Automático enseña el de `translateTarget`, que es a donde iría.
 */
@Composable
private fun TranslateToChoice(chosen: String, onChoose: (String) -> Unit) {
    val locale = LocalResources.current.configuration.locales[0]
    val system = locale.language
    val options = remember(system) { listOf("") + TRANSLATE_LANGUAGES.filter { it != system } }
    // Un idioma guardado que ya no se ofrece (el sistema ha pasado a ser ese) cuenta como Automático.
    val selected = chosen.takeIf { it in options }.orEmpty()
    SubLabel(stringResource(R.string.settings_gemini_translate_to))
    ChoiceRow(options.size, shown = options.indexOf(selected)) { tile ->
        options.forEach { code ->
            val target = translateTarget(system, code)
            val label =
                if (code.isEmpty()) {
                    stringResource(R.string.settings_gemini_translate_auto)
                } else {
                    Locale.forLanguageTag(code).getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
                }
            PreviewChoice(label, selected == code, { onChoose(code) }, tile) {
                Text(
                    Greetings[target].orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = AlisioTokens.Text
                )
            }
        }
    }
}

// La vista previa no ejecuta nada: sus filas no se tocan (clearAndSetSemantics y sin acciones).
private val PreviewIntentHandlers =
    IntentHandlers(
        contactsGranted = true,
        photos = null,
        callChannel = { _, _ -> null },
        messageChannel = { _, _ -> null },
        onAgenda = {},
        onContact = { _, _, _ -> },
        onOpenApp = {},
        onAskContacts = {}
    )

/**
 * Las filas de la barra con una orden de ejemplo: la oferta y, debajo, lo entendido con su aviso de
 * revisarlo. Solo se mira: ni se toca ni la lee TalkBack.
 */
@Composable
private fun GeminiCommandsPreview() {
    val title = stringResource(R.string.settings_gemini_commands_preview)
    val agenda =
        remember(title) {
            val now = ZonedDateTime.now()
            val friday = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.FRIDAY))
            Quick.Agenda(AgendaCommand.Event(friday, LocalTime.of(19, 0), title, strong = true), now)
        }
    Column(Modifier.padding(horizontal = AlisioTokens.Outset).clearAndSetSemantics {}) {
        GeminiUnderstandRow(geminiIcon = null, onUnderstand = {})
        GeminiIntentRow(
            reply = IntentReply.Done(title, IntentAction.Agenda(agenda)),
            handlers = PreviewIntentHandlers,
            onRetry = {},
            onAnswer = null
        )
    }
}

// Las filas de ejemplo de «Buscar apps»: las mismas que propondría una sección de la barra.
private const val FIND_APPS_PREVIEW_ROWS = 3

/**
 * La oferta «Buscar apps que sirvan» y, debajo, la sección «Apps que sirven» con apps del teléfono:
 * primero las de imagen, que es lo que pide el ejemplo «algo para editar fotos». Nunca enseña una
 * oculta, en pausa o que no se sugiere, igual que la barra. No pregunta a Nano y solo se mira: ni se
 * toca ni la lee TalkBack.
 */
@Composable
private fun FindAppsPreview(apps: List<AppEntry>) {
    val query = stringResource(R.string.settings_gemini_find_apps_preview)
    val sample =
        remember(apps) {
            apps.filter { !it.hidden && !it.suspended && !it.hideFromSuggestions }
                .sortedBy { if (it.category == AppCategory.IMAGE) 0 else 1 }
                .take(FIND_APPS_PREVIEW_ROWS)
        }
    Column(Modifier.padding(horizontal = AlisioTokens.Outset).clearAndSetSemantics {}) {
        GeminiFindAppsRow(geminiIcon = null, onFind = {})
        // Sin apps que enseñar (la lista aún no ha cargado) sale la tarjeta de «ninguna sirve».
        GeminiAppsResult(AppsReply.Done(query, sample), onOpen = {}, onAppMenu = {}, onRetry = {})
    }
}

/**
 * Si Gemini Nano está en el teléfono y, si no, por qué (con el código de ML Kit). Se mira al entrar y
 * cada vez que se vuelve a la página (por ejemplo, tras actualizar AICore en Play); nunca baja nada
 * solo.
 *
 * @param onOpen sin él es la fila de Búsqueda → Gemini Nano, la única con «Bajar»: tocarla baja el
 *   modelo o vuelve a mirar. Con él es el enlace que repiten las páginas con opciones de Nano: no sale
 *   con el modelo listo y lleva a esa fila en vez de bajar nada.
 */
@Composable
internal fun GeminiModelRow(gemini: GeminiNano, onOpen: (() -> Unit)? = null) {
    val status by gemini.status.collectAsStateWithLifecycle()
    val quotaUntil by gemini.quotaUntil.collectAsStateWithLifecycle()
    LifecycleResumeEffect(gemini) {
        gemini.refresh()
        onPauseOrDispose {}
    }
    if (onOpen != null && status.availability == NanoAvailability.AVAILABLE) return
    val downloadable = onOpen == null && status.availability == NanoAvailability.DOWNLOADABLE
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_gemini_status)),
        leadingIcon = R.drawable.ic_smartphone,
        subtitle = statusText(status, quotaUntil),
        // El motivo y el código son lo que hay que saber para arreglarlo: no se cortan.
        subtitleLines = 4,
        trailing = stringResource(R.string.settings_gemini_download).takeIf { downloadable },
        onClickLabel = stringResource(R.string.settings_gemini_open).takeIf { onOpen != null },
        onClick = {
            when {
                onOpen != null -> onOpen()
                downloadable -> gemini.download()
                else -> gemini.refresh()
            }
        }
    )
}

@Composable
private fun statusText(status: NanoStatus, quotaUntil: Long): String {
    val reason = status.reason?.let { reasonText(it, status.code) }
    return when (status.availability) {
        NanoAvailability.UNKNOWN -> stringResource(R.string.settings_gemini_unknown)

        NanoAvailability.AVAILABLE -> {
            // La cuota es lo único que para a Nano con el modelo listo: se dice hasta cuándo.
            if (quotaUntil > System.currentTimeMillis()) {
                val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(quotaUntil))
                stringResource(R.string.settings_gemini_quota_until, time)
            } else {
                stringResource(R.string.settings_gemini_available)
            }
        }

        NanoAvailability.DOWNLOADABLE -> {
            val base = stringResource(R.string.settings_gemini_downloadable)
            if (reason != null) "$base ${stringResource(R.string.settings_gemini_download_failed, reason)}" else base
        }

        NanoAvailability.DOWNLOADING -> {
            val done = status.downloaded
            val total = status.total
            if (done != null && total != null && total > 0) {
                stringResource(R.string.settings_gemini_downloading_progress, (done * PERCENT / total).toInt())
            } else {
                stringResource(R.string.settings_gemini_downloading)
            }
        }

        NanoAvailability.UNAVAILABLE -> reason ?: stringResource(R.string.settings_gemini_unavailable)
    }
}

/** El motivo en palabras y, si AICore lo dio, su código, para buscarlo o contarlo. */
@Composable
private fun reasonText(reason: NanoReason, code: Int?): String {
    val text =
        stringResource(
            when (reason) {
                NanoReason.NO_AICORE -> R.string.settings_gemini_reason_no_aicore
                NanoReason.UPDATE_NEEDED -> R.string.settings_gemini_reason_update
                NanoReason.NOT_SUPPORTED -> R.string.settings_gemini_reason_not_supported
                NanoReason.NOT_NOW -> R.string.settings_gemini_unavailable
                NanoReason.NO_SPACE -> R.string.settings_gemini_reason_no_space
                NanoReason.QUOTA -> R.string.settings_gemini_reason_quota
                NanoReason.BUSY -> R.string.settings_gemini_reason_busy
                NanoReason.BACKGROUND -> R.string.settings_gemini_reason_background
                NanoReason.OTHER -> R.string.settings_gemini_reason_other
            }
        )
    return if (code != null) "$text ${stringResource(R.string.settings_gemini_code, code)}" else text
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
