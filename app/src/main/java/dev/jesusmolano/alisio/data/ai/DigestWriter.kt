package dev.jesusmolano.alisio.data.ai

import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.notify.Digest
import dev.jesusmolano.alisio.core.notify.digestDue
import dev.jesusmolano.alisio.core.notify.digestPrompt
import dev.jesusmolano.alisio.core.notify.validDigest
import dev.jesusmolano.alisio.core.time.Clock
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * La frase de Gemini Nano para un conjunto de avisos, por su firma ([Digest.signature]).
 *
 * @param line la frase validada; `null` si Nano no dio ninguna que valga (entonces sale la de sin Nano).
 */
class DigestLine(val signature: Set<String>, val line: String?)

// Al volver al Inicio en frío el estado del modelo aún no se sabe: se espera esto a que AICore conteste.
private const val STATUS_WAIT_MILLIS = 3_000L

/**
 * Pide a Gemini Nano el resumen de avisos en frases (docs/PLAN.md §8, G4n). Solo al volver al Inicio
 * con «Resumir con Gemini» encendido (decisión D1), nunca en segundo plano: si los avisos no han
 * cambiado vale la frase de antes, y si han cambiado se pide como mucho cada dos minutos
 * ([digestDue]). La petición cede ante la barra ([GeminiTask.DIGEST] es `yields`) y respeta la cuota
 * de `GeminiNano.generate`. Solo en memoria. Esta clase no sabe de ajustes: quien llama comprueba
 * antes los interruptores.
 */
class DigestWriter(private val gemini: GeminiNano, private val clock: Clock, private val scope: CoroutineScope) {
    private val current = MutableStateFlow<DigestLine?>(null)
    private var job: Job? = null

    // Cuándo se pidió la última frase: el enfriamiento cuenta también los fallos, que gastan igual.
    private var lastAt: Long? = null

    /** La última frase pedida, con los avisos que resume; `null` sin ninguna. */
    val state: StateFlow<DigestLine?> = current.asStateFlow()

    /**
     * Al volver al Inicio: pide la frase de [digest] si hace falta. Espera un momento a saber el estado
     * del modelo (`onResume` acaba de mirarlo) y no llama si Alisio ya no se ve ([visible]).
     */
    fun refresh(digest: Digest?, visible: () -> Boolean) {
        if (digest == null || digest.isEmpty) return
        if (current.value?.signature == digest.signature) return
        if (job?.isActive == true) return
        if (!digestDue(lastAt, clock.now(), digest.items.size)) return
        job =
            scope.launch {
                val status =
                    withTimeoutOrNull(STATUS_WAIT_MILLIS) {
                        gemini.status.first { it.availability != NanoAvailability.UNKNOWN }
                    }
                if (status?.availability != NanoAvailability.AVAILABLE || !visible()) return@launch
                lastAt = clock.now()
                val prompt = digestPrompt(digest.items, Locale.getDefault().language)
                when (val result = gemini.generate(prompt, specOf(GeminiTask.DIGEST))) {
                    is NanoResult.Ok ->
                        current.value =
                            DigestLine(digest.signature, validDigest(result.text, digest.items))

                    // Lo que no saldrá mejor con los mismos avisos se apunta para no repetirlo. Con la
                    // cuota agotada GeminiNano ya no llama hasta que pase; el resto se intenta en otra
                    // vuelta, pasado el enfriamiento. Mientras, sale la versión sin Nano.
                    is NanoResult.Failed ->
                        if (result.reason == NanoFailure.NO_ANSWER || result.reason == NanoFailure.TOO_LARGE) {
                            current.value = DigestLine(digest.signature, null)
                        }

                    // La barra se ha llevado el turno: no gasta el enfriamiento.
                    NanoResult.Yielded -> lastAt = null
                }
            }
    }

    /** Al salir del Inicio: lo que estaba a medias se cancela (AICore no atiende en segundo plano). */
    fun cancel() {
        if (job?.isActive != true) return
        // El enfriamiento sigue contando: la petición pudo llegar a AICore antes de cancelarse.
        job?.cancel()
    }

    /** Resumen apagado: no queda nada de los avisos en memoria. */
    fun clear() {
        job?.cancel()
        current.value = null
        lastAt = null
    }
}
