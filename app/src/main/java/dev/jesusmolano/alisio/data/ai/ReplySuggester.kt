package dev.jesusmolano.alisio.data.ai

import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.ReplyCache
import dev.jesusmolano.alisio.core.ai.ReplyKey
import dev.jesusmolano.alisio.core.ai.parseReplies
import dev.jesusmolano.alisio.core.ai.replyPrompt
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.media.PendingMessage
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** En qué está la sugerencia de respuestas de Gemini para un mensaje. */
sealed interface ReplySuggestion {
    data object Loading : ReplySuggestion

    /** Las respuestas ya validadas; vacía si Nano no dio ninguna que valga. */
    data class Done(val replies: List<String>) : ReplySuggestion

    data class Failed(val reason: NanoFailure) : ReplySuggestion
}

// Al volver al Inicio en frío el estado del modelo aún no se sabe: se espera esto a que AICore conteste.
private const val STATUS_WAIT_MILLIS = 3_000L

/**
 * Pide a Gemini Nano respuestas para el mensaje de la placa de Ahora (docs/PLAN.md §8, G4k). Solo con
 * un toque en «Sugerir respuestas» ([suggest]) o, con su opción, al volver al Inicio ([autoSuggest],
 * decisión D1); nunca en segundo plano. La petición cede ante la barra ([GeminiTask.REPLY] es
 * `yields`) y respeta la cuota de `GeminiNano.generate`. Lo validado se guarda en memoria
 * ([ReplyCache]): el mismo mensaje no vuelve a llamar a Nano. Esta clase no sabe de ajustes: quien
 * llama comprueba antes los interruptores.
 */
class ReplySuggester(private val gemini: GeminiNano, private val clock: Clock, private val scope: CoroutineScope) {
    private val cache = ReplyCache()
    private val current = MutableStateFlow<Pair<ReplyKey, ReplySuggestion>?>(null)
    private var job: Job? = null
    private var waiting: Job? = null

    /** La última petición y en qué está, con el mensaje al que responde; `null` sin ninguna. */
    val state: StateFlow<Pair<ReplyKey, ReplySuggestion>?> = current.asStateFlow()

    /** Lo que hay para [key]: lo guardado o, si es la petición en curso, en qué está. */
    fun suggestionFor(key: ReplyKey): ReplySuggestion? = cache.get(key, clock.now())?.let { ReplySuggestion.Done(it) }
        ?: current.value?.takeIf { it.first == key }?.second

    /** «Sugerir respuestas»: pide a Nano, salvo que ya haya respuestas guardadas o en camino. */
    fun suggest(message: PendingMessage) {
        val key = message.replyKey
        cache.get(key, clock.now())?.let {
            current.value = key to ReplySuggestion.Done(it)
            return
        }
        if (job?.isActive == true && current.value?.first == key) return
        if (message.conversation.isEmpty()) return
        job?.cancel()
        current.value = key to ReplySuggestion.Loading
        job = scope.launch { current.value = key to ask(message) }
    }

    /**
     * Al volver al Inicio con «Al volver al Inicio» encendido: pide respuestas si el mensaje no trae
     * las de la app ni las de Android, no hay nada guardado y el modelo está. Espera un momento a saber
     * el estado del modelo (`onResume` acaba de mirarlo) y no llama si Alisio ya no se ve ([visible]).
     */
    fun autoSuggest(message: PendingMessage?, visible: () -> Boolean) {
        if (message == null || message.replies.isNotEmpty() || message.conversation.isEmpty()) return
        if (suggestionFor(message.replyKey) != null) return
        waiting?.cancel()
        // Se guarda para que cancel() (al salir del Inicio) corte también la espera del estado.
        waiting = scope.launch {
            val status =
                withTimeoutOrNull(STATUS_WAIT_MILLIS) {
                    gemini.status.first { it.availability != NanoAvailability.UNKNOWN }
                }
            if (status?.availability == NanoAvailability.AVAILABLE && visible()) suggest(message)
        }
    }

    /** Al salir del Inicio: lo que estaba a medias se cancela (AICore no atiende en segundo plano). */
    fun cancel() {
        waiting?.cancel()
        if (job?.isActive != true) return
        job?.cancel()
        current.value = null
    }

    private suspend fun ask(message: PendingMessage): ReplySuggestion {
        val prompt = replyPrompt(message.conversation, Locale.getDefault().language)
        return when (val result = gemini.generate(prompt, specOf(GeminiTask.REPLY))) {
            is NanoResult.Ok ->
                parseReplies(result.text, message.conversation).let { replies ->
                    cache.put(message.replyKey, replies, clock.now())
                    ReplySuggestion.Done(replies)
                }

            is NanoResult.Failed -> ReplySuggestion.Failed(result.reason)

            // La barra se ha llevado el turno: se puede pedir otra vez con un toque.
            NanoResult.Yielded -> ReplySuggestion.Failed(NanoFailure.BUSY)
        }
    }
}
