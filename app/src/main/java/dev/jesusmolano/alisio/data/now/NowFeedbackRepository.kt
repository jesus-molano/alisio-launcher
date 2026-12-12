package dev.jesusmolano.alisio.data.now

import dev.jesusmolano.alisio.core.now.NowFeedback
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.SILENCED_DISMISSALS
import dev.jesusmolano.alisio.data.db.SuggestionFeedbackDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Lo que el dueño dice de las sugerencias de Ahora: con ello el motor las oculta o las silencia (§5.5). */
class NowFeedbackRepository(private val dao: SuggestionFeedbackDao, private val scope: CoroutineScope) {
    val feedback: StateFlow<Map<Pair<NowRule, String>, NowFeedback>> =
        dao.all()
            .map { rows ->
                rows.mapNotNull { row ->
                    // Una regla que ya no exista (versión anterior) se ignora en vez de romper la lectura.
                    val rule = NowRule.parse(row.rule) ?: return@mapNotNull null
                    (rule to row.key) to NowFeedback(row.dismissals, row.lastDismissedAt)
                }.toMap()
            }
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /**
     * La X: esa sugerencia ya se ha visto a la hora [at] y no vuelve hasta la próxima vez que toque
     * (`seenThisTime`, core/now). Devuelve cómo deshacerlo.
     */
    fun dismiss(rule: NowRule, key: String, at: Long): () -> Unit {
        val undo = undoFor(rule, key)
        scope.launch { dao.markSeen(rule.id, key, at) }
        return undo
    }

    /** «No volver a sugerirla»: no sale más hasta devolverla en los ajustes ([restore]). */
    fun silence(rule: NowRule, key: String, at: Long): () -> Unit {
        val undo = undoFor(rule, key)
        scope.launch { dao.silence(rule.id, key, SILENCED_DISMISSALS, at) }
        return undo
    }

    // Deshacer deja la fila como estaba antes, o la borra si no había.
    private fun undoFor(rule: NowRule, key: String): () -> Unit {
        val before = feedback.value[rule to key]
        return {
            scope.launch {
                if (before == null) {
                    dao.forget(rule.id, key)
                } else {
                    dao.restore(rule.id, key, before.dismissals, before.lastDismissedAt)
                }
            }
        }
    }

    /**
     * Olvida todo lo dicho de [key], con cualquier regla: la app puede volver a sugerirse. Es la salida
     * de una sugerencia silenciada, que de otro modo no volvería nunca.
     */
    fun restore(key: String) {
        val rules = feedback.value.keys.filter { it.second == key }.map { it.first }
        scope.launch { rules.forEach { dao.forget(it.id, key) } }
    }
}
