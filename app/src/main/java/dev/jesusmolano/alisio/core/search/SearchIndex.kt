package dev.jesusmolano.alisio.core.search

import dev.jesusmolano.alisio.core.text.normalize
import java.time.ZoneId

/**
 * Algo que la barra puede encontrar. [key] es su clave en el historial de aperturas.
 *
 * @param synonyms otras formas de llamarlo (los ajustes los usan); cuentan para encontrar, no para
 *   resaltar. Por defecto no valen por letras sueltas en orden: son frases descriptivas («pull down
 *   notifications») donde casi cualquier consulta corta encuentra sus letras.
 * @param weight multiplica la calidad: por debajo de 1 deja pasar delante a una app que coincide igual.
 * @param exactOnly solo sale si la consulta es su nombre o un sinónimo entero (una app oculta: no
 *   debe aparecer por casualidad, pero quien escribe su nombre la encuentra).
 * @param synonymsAreNames los sinónimos son otro nombre de lo mismo (el de siempre de una app
 *   renombrada) y valen con todas las reglas, como la etiqueta: «wapp» sigue encontrando «WhatsApp».
 */
class IndexItem<T>(
    val key: String,
    val label: String,
    val payload: T,
    val synonyms: List<String> = emptyList(),
    val weight: Double = 1.0,
    val exactOnly: Boolean = false,
    val synonymsAreNames: Boolean = false
) {
    val normalized: String = normalize(label)
    val normalizedSynonyms: List<String> = synonyms.map(::normalize)
}

private fun synonymQuality(query: String, queryLetters: String, synonym: String, letters: Boolean): Double =
    match(query, synonym, letters, queryLetters)?.quality ?: 0.0

/**
 * @param tier nivel de la coincidencia ([matchTier]): ordena antes que [score], así que la
 *   frecencia solo reordena dentro de un mismo nivel.
 * @param matched el sinónimo, tal como se escribió, que coincidió mejor que la etiqueta; `null` si
 *   ganó la etiqueta. Sirve para decir por qué sale un resultado cuyo nombre no se parece a lo escrito.
 */
class SearchHit<T>(
    val item: IndexItem<T>,
    val score: Double,
    val positions: IntArray,
    val tier: Int = 0,
    val matched: String? = null
)

/**
 * Nivel de una calidad de coincidencia, de mejor (0) a peor: el nombre entero, después prefijo,
 * inicio de palabra e iniciales, y al final letras en orden y erratas. Existe para que una errata o
 * unas letras sueltas de una app muy usada nunca ganen a lo que se ha escrito entero, y Enter abra
 * siempre lo escrito (§5.3).
 */
fun matchTier(quality: Double): Int = when {
    quality >= QUALITY_EXACT -> 0
    quality >= QUALITY_INITIALS -> 1
    else -> 2
}

/** Frecencia y extra horario por clave, ya calculados para el momento en que se abre la barra. */
class Usage(val frecency: Map<String, Double>, val hourBonus: Map<String, Double>) {
    companion object {
        val NONE = Usage(emptyMap(), emptyMap())

        fun from(openings: Map<String, List<Long>>, now: Long, zone: ZoneId): Usage = Usage(
            frecency = openings.mapValues { frecency(it.value, now) },
            hourBonus = openings.mapValues { hourBonus(it.value, now, zone) }.filterValues { it > 0 }
        )
    }
}

/**
 * Recorre el índice entero en cada tecla (§5.3) y devuelve lo que coincide por nivel de
 * coincidencia ([matchTier]) y, dentro de cada nivel, de mayor a menor puntuación. En empate gana el
 * nombre más corto y después el orden alfabético.
 */
fun <T> search(items: List<IndexItem<T>>, query: String, usage: Usage): List<SearchHit<T>> {
    val normalizedQuery = normalize(query)
    if (normalizedQuery.isEmpty()) return emptyList()
    val queryLetters = lettersOf(normalizedQuery)
    val hits = ArrayList<SearchHit<T>>()
    for (item in items) {
        if (item.exactOnly && item.normalized != normalizedQuery &&
            normalizedQuery !in item.normalizedSynonyms
        ) {
            continue
        }
        val onLabel = match(normalizedQuery, item.normalized, queryLetters = queryLetters)
        var onSynonym = 0.0
        var bestSynonym = -1
        item.normalizedSynonyms.forEachIndexed { index, synonym ->
            val synonymQuality = synonymQuality(normalizedQuery, queryLetters, synonym, item.synonymsAreNames)
            if (synonymQuality > onSynonym) {
                onSynonym = synonymQuality
                bestSynonym = index
            }
        }
        val quality = maxOf(onLabel?.quality ?: 0.0, onSynonym)
        if (quality == 0.0) continue
        val total =
            score(quality * item.weight, usage.frecency[item.key] ?: 0.0, usage.hourBonus[item.key] ?: 0.0)
        // El nivel 0 es solo para un nombre escrito entero: un sinónimo descriptivo («notas» en la
        // página de Inicio) queda como mucho en el nivel 1, para no quitarle Enter a la app «Keep
        // Notas». Dentro del nivel, el peso y la frecencia deciden.
        val synonymTierQuality = if (item.synonymsAreNames) onSynonym else minOf(onSynonym, QUALITY_PREFIX)
        val tierQuality = maxOf(onLabel?.quality ?: 0.0, synonymTierQuality)
        val matched = item.synonyms.getOrNull(bestSynonym)?.takeIf { onSynonym > (onLabel?.quality ?: 0.0) }
        hits += SearchHit(item, total, onLabel?.positions ?: IntArray(0), matchTier(tierQuality), matched)
    }
    hits.sortWith(
        compareBy<SearchHit<T>> { it.tier }
            .thenByDescending { it.score }
            .thenBy { it.item.normalized.length }
            .thenBy { it.item.normalized }
    )
    return hits
}
