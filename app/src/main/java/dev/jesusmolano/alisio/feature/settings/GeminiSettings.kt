package dev.jesusmolano.alisio.feature.settings

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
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

/*
 * Las piezas del panel de Gemini (GeminiPage): los ejemplos de cada función de la barra y de lo
 * copiado, «Traducir a» y el estado del modelo. Cada ejemplo son las filas reales de la barra dentro
 * de un SettingsExample.
 */

/**
 * El ejemplo de una imagen copiada: su fila con sus chips, la descripción de ejemplo y una fila de
 * «En la imagen», tal como salen en la barra.
 */
@Composable
internal fun ClipImagesPreview() {
    val description = stringResource(R.string.settings_gemini_clip_images_preview)
    val phone = stringResource(R.string.settings_gemini_clip_images_preview_phone)
    SettingsExample(description = description) {
        GeminiImageCard(
            reply = GeminiReply.Done(GeminiRequest(GeminiTask.IMAGE_DESCRIBE, ""), GeminiAnswer(description)),
            onRetry = {},
            onCopy = {},
            framed = false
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

/** El ejemplo de una frase copiada: su fila con sus chips, tal como sale en la barra. */
@Composable
internal fun ClipToolsPreview() {
    val text = stringResource(R.string.settings_gemini_clip_tools_preview)
    SettingsExample(description = text) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.search_clip_sentence)),
            leadingIcon = R.drawable.ic_text_fields,
            subtitle = text,
            onClick = {},
            readOnly = true
        )
        ClipTools(
            text = text,
            // Como en la barra: una frase nunca lleva Resumir, y todos sus chips van a la vista.
            summarize = false,
            onTask = {},
            modifier = Modifier.padding(horizontal = ExampleInset)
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
 * cada uno con su saludo. Automático enseña dos renglones, del idioma de `translateTarget` al del
 * sistema y al revés, porque traduce en los dos sentidos (`rewritePrompt`); un idioma fijo
 * enseña solo a cuál llega.
 */
@Composable
internal fun TranslateToChoice(chosen: String, onChoose: (String) -> Unit) {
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
            val to = Greetings[target].orEmpty()
            val from = Greetings[system]
            val lines =
                if (code.isEmpty() && from != null) listOf("$to → $from", "$from → $to") else listOf("→ $to")
            PreviewChoice(label, selected == code, { onChoose(code) }, tile) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    lines.forEach {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlisioTokens.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// El ejemplo no ejecuta nada: sus filas no se tocan (SettingsExample y sin acciones).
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
 * El ejemplo de las órdenes: las filas de la barra con la oferta y, debajo, lo entendido con su aviso
 * de revisarlo.
 */
@Composable
internal fun GeminiCommandsPreview() {
    val title = stringResource(R.string.settings_gemini_commands_preview)
    val agenda =
        remember(title) {
            val now = ZonedDateTime.now()
            val friday = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.FRIDAY))
            Quick.Agenda(AgendaCommand.Event(friday, LocalTime.of(19, 0), title, strong = true), now)
        }
    SettingsExample(description = title) {
        ExampleTyped(stringResource(R.string.settings_gemini_commands_typed))
        GeminiUnderstandRow(geminiIcon = null, onUnderstand = {})
        GeminiIntentRow(
            reply = IntentReply.Done(title, IntentAction.Agenda(agenda)),
            handlers = PreviewIntentHandlers,
            onRetry = {},
            onAnswer = null
        )
    }
}

/**
 * Lo escrito en la barra, encima de un ejemplo que sale de ello: sin esta línea, «Buscar apps» o
 * «Entender con Gemini» no dicen sobre qué trabajan. Lleva la lupa de la barra y el estilo de la
 * pregunta de una respuesta de Gemini, sin marco.
 */
@Composable
private fun ExampleTyped(text: String) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = AlisioTokens.TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = AlisioTokens.TextSecondary)
    }
}

// Las filas de ejemplo de «Buscar apps»: las mismas que propondría una sección de la barra.
private const val FIND_APPS_PREVIEW_ROWS = 3

/**
 * La oferta «Buscar apps que sirvan» y, debajo, la sección «Apps que sirven» con apps del teléfono:
 * primero las de imagen, que es lo que pide el ejemplo «algo para editar fotos». Nunca enseña una
 * oculta, en pausa o que no se sugiere, igual que la barra. No pregunta a Nano.
 */
@Composable
internal fun FindAppsPreview(apps: List<AppEntry>) {
    val query = stringResource(R.string.settings_gemini_find_apps_preview)
    val sample =
        remember(apps) {
            val shown = apps.filter { !it.hidden && !it.suspended && !it.hideFromSuggestions }
            // Solo las de imagen: una app cualquiera (un gestor de contraseñas) para «editar fotos» haría
            // creer que Gemini elige mal. Sin ninguna, las primeras, para que el ejemplo no salga vacío.
            shown.filter { it.category == AppCategory.IMAGE }.ifEmpty { shown }.take(FIND_APPS_PREVIEW_ROWS)
        }
    SettingsExample(description = query) {
        ExampleTyped(query)
        GeminiFindAppsRow(geminiIcon = null, onFind = {})
        // Sin apps que enseñar (la lista aún no ha cargado) sale la tarjeta de «ninguna sirve».
        GeminiAppsResult(AppsReply.Done(query, sample), onOpen = {}, onAppMenu = {}, onRetry = {}, framed = false)
    }
}

/**
 * Si Gemini Nano está en el teléfono y, si no, por qué (con el código de ML Kit). Se mira al entrar y
 * cada vez que se vuelve a la página (por ejemplo, tras actualizar AICore en Play); nunca baja nada
 * solo. Es la fila de arriba del panel de Gemini, la única con «Bajar»: tocarla baja el modelo o
 * vuelve a mirar. Las demás páginas dicen el estado en pocas palabras en su enlace ([GeminiLink]).
 */
@Composable
internal fun GeminiModelRow(gemini: GeminiNano) {
    val status by gemini.status.collectAsStateWithLifecycle()
    val quotaUntil by gemini.quotaUntil.collectAsStateWithLifecycle()
    LifecycleResumeEffect(gemini) {
        gemini.refresh()
        onPauseOrDispose {}
    }
    val downloadable = status.availability == NanoAvailability.DOWNLOADABLE
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_gemini_status)),
        leadingIcon = R.drawable.ic_smartphone,
        subtitle = statusText(status, quotaUntil),
        // El motivo y el código son lo que hay que saber para arreglarlo: no se cortan.
        subtitleLines = Int.MAX_VALUE,
        trailing = stringResource(R.string.settings_gemini_download).takeIf { downloadable },
        onClick = { if (downloadable) gemini.download() else gemini.refresh() }
    )
}

/**
 * El estado del modelo en pocas palabras, para el secundario de un enlace al panel de Gemini; el
 * motivo entero lo dice [GeminiModelRow] en el panel.
 */
@Composable
internal fun geminiShortStatus(status: NanoStatus): String = stringResource(
    when (status.availability) {
        NanoAvailability.UNKNOWN -> R.string.settings_gemini_unknown
        NanoAvailability.AVAILABLE -> R.string.settings_gemini_available
        NanoAvailability.DOWNLOADABLE -> R.string.settings_gemini_short_download
        NanoAvailability.DOWNLOADING -> R.string.settings_gemini_downloading
        NanoAvailability.UNAVAILABLE -> R.string.settings_gemini_short_unavailable
    }
)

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

/**
 * El ejemplo de una respuesta: la tarjeta de la barra con una pregunta y su respuesta.
 *
 * @param web con lo leído en internet debajo, como sale con «Buscar antes en internet».
 */
@Composable
internal fun GeminiPreview(web: Boolean) {
    val question = stringResource(R.string.settings_gemini_preview_question)
    val text = stringResource(R.string.settings_gemini_preview_answer)
    val answer = GeminiAnswer(text, if (web) listOf("Google News", "Wikipedia · Torre Eiffel") else emptyList())
    SettingsExample(description = "$question: $text") {
        GeminiAnswerCard(
            reply = GeminiReply.Done(GeminiRequest(GeminiTask.ANSWER, question), answer),
            title = question,
            continueLabel = stringResource(R.string.gemini_name),
            onRetry = {},
            onCopy = {},
            onContinue = {},
            framed = false
        )
    }
}
