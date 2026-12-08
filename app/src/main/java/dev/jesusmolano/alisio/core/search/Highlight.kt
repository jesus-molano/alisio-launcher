package dev.jesusmolano.alisio.core.search

/**
 * Los tramos de [text] que se pintan en acento para las posiciones de una coincidencia. Se juntan
 * las posiciones seguidas; una letra suelta solo se pinta si abre una palabra. Así las iniciales
 * («gm» → **G**oogle **M**aps) se ven, y las letras sueltas en medio de una palabra, que parecen
 * confeti, no. Las posiciones que se salen de [text] se ignoran: son del nombre normalizado.
 */
fun highlightRuns(positions: IntArray, text: String): List<IntRange> {
    val runs = ArrayList<IntRange>()
    var from = -1
    var to = -1
    fun close() {
        if (from < 0) return
        if (to > from || isWordStart(text, from)) runs += from..to
    }
    for (position in positions.filter { it in text.indices }.distinct().sorted()) {
        if (from >= 0 && position == to + 1) {
            to = position
        } else {
            close()
            from = position
            to = position
        }
    }
    close()
    return runs
}

private fun isWordStart(text: String, index: Int): Boolean =
    text[index].isLetterOrDigit() && (index == 0 || !text[index - 1].isLetterOrDigit())
