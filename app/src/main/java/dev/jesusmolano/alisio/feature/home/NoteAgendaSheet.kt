package dev.jesusmolano.alisio.feature.home

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.notes.noteDisplay
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.feature.search.GeminiFailure
import dev.jesusmolano.alisio.feature.search.GeminiThinking
import dev.jesusmolano.alisio.feature.search.LocalOpenGeminiSettings
import dev.jesusmolano.alisio.feature.search.agendaIcon
import dev.jesusmolano.alisio.feature.search.agendaSubtitle
import dev.jesusmolano.alisio.feature.search.insertEvent
import dev.jesusmolano.alisio.feature.search.openCalendar
import dev.jesusmolano.alisio.feature.search.setAlarm
import dev.jesusmolano.alisio.feature.search.timeText
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import java.time.ZoneId

/**
 * Abre el editor de calendario o la pantalla del reloj para confirmar [command] y programa el
 * tachado de [note] al volver si está activo en preferencias.
 */
internal fun Context.runNoteAgendaCommand(
    note: HomeNote,
    command: AgendaCommand,
    strikeOnConvert: Boolean,
    strikeOnReturn: (HomeNote) -> Unit,
    onFailed: (String) -> Unit
) {
    val opened =
        when (command) {
            is AgendaCommand.Event -> {
                insertEvent(command, ZoneId.systemDefault()).also { inserted ->
                    if (inserted) return@also
                    if (openCalendar()) {
                        Toast.makeText(
                            this,
                            getString(R.string.search_event_failed),
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        onFailed(getString(R.string.search_calendar_app))
                    }
                }
            }

            is AgendaCommand.Alarm -> {
                val label = command.label.ifEmpty { null }
                setAlarm(command.hour, command.minute, label, skipUi = false).also { set ->
                    if (!set) onFailed(getString(R.string.search_clock_app))
                }
            }
        }
    if (opened && strikeOnConvert) strikeOnReturn(note)
}

/**
 * La hoja de «Entender con Gemini» de una nota del Inicio: mientras piensa, la rueda; con algo
 * entendido, qué y cuándo antes de tocar, y «Crear evento» o «Poner alarma», que abren el editor del
 * calendario o el reloj ([onRun]), donde el dueño confirma; sin nada, lo dice; si falla, el motivo y
 * «Reintentar» ([onRetry]). Esos dos finales llevan «Vale» para cerrar. TalkBack anuncia el cambio
 * porque llega sin tocar nada.
 */
@Composable
internal fun NoteAgendaSheet(
    state: NoteGemini,
    onRun: (HomeNote, AgendaCommand) -> Unit,
    onRetry: (HomeNote) -> Unit,
    onDismiss: () -> Unit,
    visible: Boolean = true,
    onHidden: () -> Unit = {}
) {
    val note = state.note
    val title = remember(note.text) { noteDisplay(note.text) }
    AlisioSheet(onDismiss = onDismiss, expanded = false, visible = visible, onHidden = onHidden) {
        SheetTitle(title)
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = {
                AlisioMotion.contentChange() using SizeTransform(clip = false) { _, _ -> AlisioMotion.standard() }
            },
            label = "note-gemini-state"
        ) { shown ->
            Column(
                Modifier
                    .padding(horizontal = AlisioTokens.Outset)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                when (shown) {
                    is NoteGemini.Loading -> Column(Modifier.padding(horizontal = 12.dp)) { GeminiThinking() }

                    is NoteGemini.Failed -> {
                        // La hoja se cierra antes de abrir los ajustes: si no, quedaría encima de ellos.
                        val openSettings = LocalOpenGeminiSettings.current
                        Column(Modifier.padding(horizontal = 12.dp)) {
                            GeminiFailure(
                                reason = shown.reason,
                                onRetry = { onRetry(note) },
                                onOpenSettings = openSettings?.let { open ->
                                    {
                                        onDismiss()
                                        open()
                                    }
                                }
                            )
                        }
                        CloseAction(onDismiss)
                    }

                    is NoteGemini.Done -> {
                        val command = shown.command
                        if (command == null) {
                            Note(stringResource(R.string.note_gemini_none))
                            CloseAction(onDismiss)
                        } else {
                            Understood(command, shown)
                            Spacer(Modifier.height(16.dp))
                            PrimaryButton(
                                text =
                                    stringResource(
                                        when (command) {
                                            is AgendaCommand.Event -> R.string.note_gemini_create_event
                                            is AgendaCommand.Alarm -> R.string.note_gemini_set_alarm
                                        }
                                    ),
                                onClick = { onRun(note, command) },
                                icon = agendaIcon(command),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                            )
                            TextAction(
                                text = stringResource(R.string.note_gemini_not_now),
                                onClick = onDismiss,
                                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * «Vale», abajo a la derecha, como en la hoja de Zonas (`ZoneSortSheet`): sin nada que crear, la hoja
 * se cierra con un toque y no solo deslizándola.
 */
@Composable
private fun ColumnScope.CloseAction(onClose: () -> Unit) {
    TextAction(
        text = stringResource(R.string.zones_gemini_close),
        onClick = onClose,
        modifier = Modifier.align(Alignment.End).padding(top = 8.dp)
    )
}

/**
 * Lo entendido: el icono, el título (o la hora de una alarma sin etiqueta) y cuándo, con el aviso de
 * revisarlo, como la fila de la barra (`GeminiIntentRow`).
 */
@Composable
private fun Understood(command: AgendaCommand, state: NoteGemini.Done) {
    val context = LocalContext.current
    val name =
        when (command) {
            is AgendaCommand.Event -> command.title
            is AgendaCommand.Alarm -> command.label.ifEmpty { context.timeText(command.hour, command.minute) }
        }
    val whenText = remember(command, state.now) { context.agendaSubtitle(command, state.now) }
    // La fila común, sin toque: lo que se hace es el botón de debajo.
    ItemRow(
        title = AnnotatedString(name),
        onClick = {},
        leadingIcon = agendaIcon(command),
        subtitle = whenText,
        subtitleLines = 2,
        readOnly = true
    )
    Note(stringResource(R.string.search_gemini_understood), Modifier.padding(top = 8.dp))
}
