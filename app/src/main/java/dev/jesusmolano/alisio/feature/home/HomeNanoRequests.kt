package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.intentPrompt
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.notes.noteNanoAgenda
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.db.HomeNote
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// Al volver en frío el estado del modelo aún no se sabe: se espera esto a que AICore conteste.
internal const val NANO_STATUS_WAIT_MILLIS = 3_000L

/**
 * Lo que Gemini Nano entiende de una nota del Inicio y el tachado de la nota convertida, para
 * [HomeViewModel]. [onHomeStarted] y [onHomeStopped] van en los del ViewModel.
 */
internal class NoteGeminiState(
    private val gemini: GeminiNano,
    private val clock: Clock,
    private val scope: CoroutineScope
) {
    // «Tachar la nota al convertirla» (G4e): la UndoBar cuenta en reloj real y seguiría contando con
    // el editor delante, así que la nota se tacha al volver (onHomeStopped arma, onHomeStarted publica).
    private var strikePending: HomeNote? = null
    private var strikeArmed = false
    private val strikeReady = MutableStateFlow<HomeNote?>(null)

    /** Ver [HomeViewModel.noteToStrike]. */
    val noteToStrike: StateFlow<HomeNote?> = strikeReady.asStateFlow()

    /** Ver [HomeViewModel.strikeOnReturn]. */
    fun strikeOnReturn(note: HomeNote) {
        strikePending = note
        strikeArmed = false
    }

    /** Ver [HomeViewModel.takeNoteToStrike]. */
    fun takeNoteToStrike(): HomeNote? = strikeReady.value.also { strikeReady.value = null }

    private val noteGeminiFlow = MutableStateFlow<NoteGemini?>(null)
    private var noteGeminiJob: Job? = null

    // La salida de Nano por nota y texto, solo mientras vive el Inicio: tocar otra vez la misma nota
    // no vuelve a gastar batería ni cuota. Un fallo no se guarda, así «Reintentar» sí pregunta.
    private val noteGeminiCache = mutableMapOf<Pair<Long, String>, String>()

    /** Ver [HomeViewModel.noteGemini]. */
    val noteGemini: StateFlow<NoteGemini?> = noteGeminiFlow

    /** Ver [HomeViewModel.understandNote]. */
    fun understandNote(note: HomeNote) {
        noteGeminiJob?.cancel()
        val key = note.id to note.text
        noteGeminiCache[key]?.let {
            noteGeminiFlow.value = noteGeminiDone(note, it)
            return
        }
        noteGeminiFlow.value = NoteGemini.Loading(note)
        noteGeminiJob =
            scope.launch {
                val result = gemini.generate(intentPrompt(note.text), specOf(GeminiTask.INTENT))
                noteGeminiFlow.value =
                    when (result) {
                        is NanoResult.Ok -> {
                            noteGeminiCache[key] = result.text
                            noteGeminiDone(note, result.text)
                        }

                        is NanoResult.Failed -> NoteGemini.Failed(note, result.reason)

                        // INTENT no cede (specOf); si pasara, es como si estuviera ocupado.
                        NanoResult.Yielded -> NoteGemini.Failed(note, NanoFailure.BUSY)
                    }
            }
    }

    /** Ver [HomeViewModel.closeNoteGemini]. */
    fun closeNoteGemini() {
        noteGeminiJob?.cancel()
        noteGeminiFlow.value = null
    }

    // La fecha se lee al llegar la respuesta: con la caché, la misma salida puede llegar ya pasada.
    private fun noteGeminiDone(note: HomeNote, raw: String): NoteGemini.Done {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(clock.now()), zone)
        val written = Instant.ofEpochMilli(note.createdAt).atZone(zone)
        return NoteGemini.Done(note, noteNanoAgenda(raw, note.text, written, now), now)
    }

    fun onHomeStarted() {
        // Se vuelve del editor tras convertir una nota: ahora sí se tacha, con su deshacer a la vista.
        if (strikeArmed) {
            strikeReady.value = strikePending
            strikePending = null
            strikeArmed = false
        }
    }

    fun onHomeStopped() {
        if (strikePending != null) strikeArmed = true
    }
}
