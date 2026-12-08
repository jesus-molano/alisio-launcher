package dev.jesusmolano.alisio.core.search

import kotlin.math.abs

/** Calidad de la coincidencia (§5.3 del plan) y posiciones del nombre que coinciden, para resaltarlas. */
class Match(val quality: Double, val positions: IntArray)

const val QUALITY_EXACT = 1.0
const val QUALITY_PREFIX = 0.9
const val QUALITY_WORD_START = 0.8
const val QUALITY_INITIALS = 0.7
const val QUALITY_SUBSEQUENCE = 0.5
const val QUALITY_TYPO = 0.4

private const val TYPO_MIN_LENGTH = 4

// Dentro de una palabra, las letras en orden caben en un tramo de como mucho 2,5 veces lo escrito:
// «wapp» encuentra «whatsapp», pero «spo» no encuentra «subscriptions» (s…p…o en 11 letras).
private const val MAX_SPAN_RATIO = 2.5

/**
 * Compara una consulta con un nombre, los dos ya normalizados con `normalize`. Devuelve la mejor
 * regla que se cumple, de más a menos estricta, o `null` si ninguna encaja.
 *
 * @param letters si valen las letras en orden; los sinónimos descriptivos no las usan
 *   (`IndexItem.synonymsAreNames`).
 * @param queryLetters las letras y cifras de [query]; `search` las calcula una vez por tecla para
 *   no repetirlo en cada elemento del índice.
 */
fun match(query: String, name: String, letters: Boolean = true, queryLetters: String = lettersOf(query)): Match? {
    if (query.isEmpty() || name.isEmpty()) return null
    if (name == query) return Match(QUALITY_EXACT, range(0, query.length))
    if (name.startsWith(query)) return Match(QUALITY_PREFIX, range(0, query.length))

    val starts = wordStarts(name)
    for (start in starts) {
        if (start > 0 && name.startsWith(query, start)) return Match(QUALITY_WORD_START, range(start, query.length))
    }
    if (query.length >= 2 && query.length <= starts.size) {
        val initials = starts.take(query.length)
        if (initials.indices.all { name[initials[it]] == query[it] }) {
            return Match(QUALITY_INITIALS, initials.toIntArray())
        }
    }
    if (letters) subsequence(queryLetters, name, starts)?.let { return Match(QUALITY_SUBSEQUENCE, it) }
    if (query.length >= TYPO_MIN_LENGTH && starts.any { hasTypoAt(query, name, it) }) {
        return Match(QUALITY_TYPO, IntArray(0))
    }
    return null
}

/** Lo que cuenta de la consulta para las letras en orden: los espacios y signos no. */
internal fun lettersOf(query: String): String = query.filter(Char::isLetterOrDigit)

private fun range(start: Int, length: Int) = IntArray(length) { start + it }

private fun wordStarts(name: String): List<Int> =
    name.indices.filter { name[it].isLetterOrDigit() && (it == 0 || !name[it - 1].isLetterOrDigit()) }

/**
 * Las letras de [query] en orden dentro de [name], con dos condiciones para no encontrar nombres
 * por casualidad: empiezan en un inicio de palabra, y solo pasan a otra palabra cayendo en su
 * inicio («ytm» → «YouTube Music»). Los espacios de la consulta no cuentan.
 *
 * Prueba todas las formas de colocar las letras (con memoria de las que fallan), porque la primera
 * letra que encaja no siempre es la buena: puede convenir saltar a la palabra siguiente.
 */
private fun subsequence(letters: String, name: String, starts: List<Int>): IntArray? {
    if (letters.isEmpty()) return null
    val maxSpan = letters.length * MAX_SPAN_RATIO
    val positions = IntArray(letters.length)
    val failed = HashSet<Long>()

    // [last] es la letra colocada antes y [wordFrom], dónde empezó el tramo de su palabra.
    fun place(index: Int, last: Int, wordFrom: Int): Boolean {
        if (index == letters.length) return true
        val state = (index.toLong() shl 40) or (last.toLong() shl 20) or wordFrom.toLong()
        if (state in failed) return false
        var next = last + 1
        while (next < name.length && name[next].isLetterOrDigit() && next - wordFrom + 1 <= maxSpan) {
            if (name[next] == letters[index]) {
                positions[index] = next
                if (place(index + 1, next, wordFrom)) return true
            }
            next++
        }
        for (start in starts) {
            if (start > last && name[start] == letters[index]) {
                positions[index] = start
                if (place(index + 1, start, start)) return true
            }
        }
        failed += state
        return false
    }

    for (start in starts) {
        if (name[start] == letters[0]) {
            positions[0] = start
            if (place(1, start, start)) return positions
        }
    }
    return null
}

/** ¿Empieza en [start] algo que está a una errata de [query]? Se prueban los tres largos posibles. */
private fun hasTypoAt(query: String, name: String, start: Int): Boolean =
    (query.length - 1..query.length + 1).any { length ->
        start + length <= name.length && withinOneEdit(query, name.substring(start, start + length))
    }

/** Una sustitución, una letra de más o de menos, o dos letras vecinas cambiadas de sitio. */
internal fun withinOneEdit(a: String, b: String): Boolean {
    if (abs(a.length - b.length) > 1) return false
    var i = 0
    while (i < a.length && i < b.length && a[i] == b[i]) i++
    if (i == a.length && i == b.length) return true
    return when {
        a.length == b.length ->
            a.regionMatches(i + 1, b, i + 1, a.length - i - 1) ||
                (
                    i + 1 < a.length &&
                        a[i] == b[i + 1] &&
                        a[i + 1] == b[i] &&
                        a.regionMatches(i + 2, b, i + 2, a.length - i - 2)
                    )

        a.length > b.length -> a.regionMatches(i + 1, b, i, b.length - i)

        else -> a.regionMatches(i, b, i + 1, a.length - i)
    }
}
