package dev.jesusmolano.alisio.feature.settings

import android.text.format.DateFormat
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoReason
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.ai.NanoStatus
import dev.jesusmolano.alisio.feature.search.GeminiIntentRow
import dev.jesusmolano.alisio.feature.search.GeminiUnderstandRow
import dev.jesusmolano.alisio.feature.search.IntentAction
import dev.jesusmolano.alisio.feature.search.IntentHandlers
import dev.jesusmolano.alisio.feature.search.IntentReply
import dev.jesusmolano.alisio.feature.search.Quick
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.Date

private const val PERCENT = 100

/*
 * Las piezas del panel de Gemini (GeminiPage): el ejemplo de órdenes y el estado del modelo.
 */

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
            onRetry = {}
        )
    }
}

/** Lo escrito en la barra, encima de un ejemplo que sale de ello. */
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
