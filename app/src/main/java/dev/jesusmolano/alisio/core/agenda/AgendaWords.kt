package dev.jesusmolano.alisio.core.agenda

import dev.jesusmolano.alisio.core.text.normalize

private val SPACES = Regex("""\s+""")

// Signos que pegan a una palabra al escribir deprisa («dentista,», «¿mañana»). El punto se trata
// aparte porque forma parte de «a.m.» y «p.m.».
private val EDGE_PUNCTUATION = charArrayOf(',', ';', '!', '?', '¿', '¡', '"', '«', '»', '(', ')', '“', '”')
private val MERIDIEM_WITH_DOTS = setOf("a.m.", "p.m.")

/** La palabra tal como se escribió, sin los signos de los bordes: sirve para el título. */
internal fun trimEdges(word: String): String = word.trim(*EDGE_PUNCTUATION)

/** Palabras del texto tal como se escribieron, sin espacios de más. */
internal fun splitWords(text: String): List<String> = text.trim().split(SPACES).filter { it.isNotEmpty() }

/**
 * Forma de comparar una palabra: minúsculas, sin tildes (así «manana» y «mañana» son iguales) y sin
 * los signos de los bordes. Puede quedar vacía si la palabra era solo un signo.
 */
internal fun cleanWord(word: String): String {
    val clean = normalize(word).trim(*EDGE_PUNCTUATION)
    return if (clean in MERIDIEM_WITH_DOTS) clean else clean.trimEnd('.')
}

/** Palabras ya normalizadas para comparar, sin las que solo eran signos. */
internal fun agendaWords(text: String): List<String> = splitWords(text).map(::cleanWord).filter { it.isNotEmpty() }

/** Si las palabras desde [at] empiezan por [phrase], palabra a palabra. */
internal fun List<String>.startsWith(phrase: List<String>, at: Int): Boolean =
    at >= 0 && at + phrase.size <= size && phrase.indices.all { this[at + it] == phrase[it] }
