package dev.jesusmolano.alisio.data.now

import dev.jesusmolano.alisio.core.now.DISMISSALS_FORGET_MILLIS
import dev.jesusmolano.alisio.core.now.NowFeedback
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.db.SuggestionFeedbackDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Descartes de las sugerencias de Ahora: con ellos el motor oculta o silencia cada una (§5.5). */
class NowFeedbackRepository(
    private val dao: SuggestionFeedbackDao,
    private val clock: Clock,
    private val scope: CoroutineScope
) {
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
     * Apunta un descarte más de esa sugerencia, con la hora de ahora; si el anterior es de hace más
     * de un mes, cuenta como el primero (`nextDismissals`). Devuelve cómo deshacerlo: el
     * contador y la hora vuelven a lo que había, y la sugerencia puede salir otra vez.
     */
    fun dismiss(rule: NowRule, key: String): () -> Unit {
        val before = feedback.value[rule to key]
        scope.launch { dao.addDismissal(rule.id, key, clock.now(), DISMISSALS_FORGET_MILLIS) }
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
     * Olvida todos los descartes de [key], con cualquier regla: la app puede volver a sugerirse.
     * Es la salida de una sugerencia silenciada, que de otro modo no volvería nunca.
     */
    fun restore(key: String) {
        val rules = feedback.value.keys.filter { it.second == key }.map { it.first }
        scope.launch { rules.forEach { dao.forget(it.id, key) } }
    }
}
