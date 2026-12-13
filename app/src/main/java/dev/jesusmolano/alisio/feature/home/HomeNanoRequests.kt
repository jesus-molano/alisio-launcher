package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.intentPrompt
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.notes.noteNanoAgenda
import dev.jesusmolano.alisio.core.now.WhySubject
import dev.jesusmolano.alisio.core.now.validWhy
import dev.jesusmolano.alisio.core.now.whyFacts
import dev.jesusmolano.alisio.core.now.whyPrompt
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Las frases del porqué que se recuerdan: una por placa mantenida, en memoria.
private const val WHY_CACHE_SIZE = 8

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

/** La frase de Gemini Nano con el porqué de una placa de Ahora, para [HomeViewModel]. */
internal class WhyExplainer(
    private val settings: AlisioSettings,
    private val gemini: GeminiNano,
    private val clock: Clock,
    private val scope: CoroutineScope
) {
    private val whyFlow = MutableStateFlow<WhyLine?>(null)

    /** Ver [HomeViewModel.why]. */
    val why: StateFlow<WhyLine?> = whyFlow.asStateFlow()

    private var whyJob: Job? = null

    // Las frases ya dichas por hechos: volver a mantener la misma placa no vuelve a llamar a Nano.
    private val whyCache = object : LinkedHashMap<String, String?>(WHY_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String?>?) = size > WHY_CACHE_SIZE
    }

    /** Ver [HomeViewModel.explain]. */
    fun explain(subject: WhySubject) {
        whyJob?.cancel()
        whyFlow.value = null
        if (settings.prefs.value?.nowWhyNano() != true) return
        val facts = whyFacts(subject, clock.now(), ZoneId.systemDefault())
        val key = facts.joinToString("\n")
        if (whyCache.containsKey(key)) {
            whyFlow.value = whyCache[key]?.let { WhyLine.Said(it) } ?: WhyLine.Unsaid
            return
        }
        whyJob =
            scope.launch {
                val status =
                    withTimeoutOrNull(NANO_STATUS_WAIT_MILLIS) {
                        gemini.status.first { it.availability != NanoAvailability.UNKNOWN }
                    }
                if (status?.availability != NanoAvailability.AVAILABLE) return@launch
                whyFlow.value = WhyLine.Asking
                val result = gemini.generate(whyPrompt(facts, Locale.getDefault().language), specOf(GeminiTask.NOW_WHY))
                whyFlow.value =
                    when (result) {
                        is NanoResult.Ok -> {
                            val line = validWhy(result.text, facts)
                            whyCache[key] = line
                            line?.let { WhyLine.Said(it) } ?: WhyLine.Unsaid
                        }

                        // Un fallo o ceder no se guarda: la próxima vez se vuelve a pedir.
                        else -> WhyLine.Unsaid
                    }
            }
    }

    /** Ver [HomeViewModel.closeWhy]. */
    fun closeWhy() {
        whyJob?.cancel()
        whyFlow.value = null
    }

    // AICore no atiende fuera de primer plano: el porqué a medias se deja (HomeViewModel.onHomeStopped).
    fun cancel() {
        whyJob?.cancel()
    }
}
