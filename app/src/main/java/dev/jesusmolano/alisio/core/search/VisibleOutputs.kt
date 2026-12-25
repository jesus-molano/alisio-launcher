package dev.jesusmolano.alisio.core.search

/** Cuándo enseña la barra sus salidas (el asistente, Web, Maps y Play Store) encima del campo. */
enum class SearchOutputs(val id: String) {
    /** Solo con algo escrito: con el campo vacío no hay nada que mandar fuera. */
    WHILE_TYPING("typing"),

    /** También con el campo vacío. */
    ALWAYS("always"),

    /** Solo si lo escrito no encuentra nada en el teléfono. */
    NO_RESULTS("no_results");

    companion object {
        /** Un valor que no se reconoce (preferencia de otra versión, archivo dañado) cae en [WHILE_TYPING]. */
        fun parse(id: String?): SearchOutputs = entries.firstOrNull { it.id == id } ?: WHILE_TYPING
    }
}

/** A dónde manda la fila de respaldo («Preguntar a…»): al asistente o, sin él, a la web. */
enum class FallbackTarget { ASSISTANT, WEB }

/** Qué salidas se pintan. Sin asistente instalado, [assistant] es siempre falso. */
data class VisibleOutputs(val assistant: Boolean, val web: Boolean, val maps: Boolean, val play: Boolean) {
    val any: Boolean get() = assistant || web || maps || play
}

/**
 * Las salidas que se ven según [mode]. Una salida que repite la fila de respaldo ya pintada no
 * sale: Enter y la fila ya mandan allí lo escrito, y dos caminos iguales confunden. Si un extra
 * (una alarma, una nota) se queda Enter, no hay fila de respaldo ([fallbackShown] falso) y la
 * salida del asistente vuelve.
 *
 * @param fallbackTarget a dónde iría la fila de respaldo; [FallbackTarget.WEB] también dice que no
 *   hay asistente instalado, y entonces no hay salida suya.
 */
fun visibleOutputs(
    mode: SearchOutputs,
    queryBlank: Boolean,
    fallbackTarget: FallbackTarget,
    fallbackShown: Boolean
): VisibleOutputs {
    val shown =
        when (mode) {
            SearchOutputs.WHILE_TYPING -> !queryBlank
            SearchOutputs.ALWAYS -> true
            SearchOutputs.NO_RESULTS -> !queryBlank && fallbackShown
        }
    if (!shown) return VisibleOutputs(assistant = false, web = false, maps = false, play = false)
    return VisibleOutputs(
        assistant = fallbackTarget == FallbackTarget.ASSISTANT && !fallbackShown,
        web = !(fallbackTarget == FallbackTarget.WEB && fallbackShown),
        maps = true,
        play = true
    )
}
