package dev.jesusmolano.alisio.core.theme

/**
 * De qué color va la línea del Inicio, la hora incluida. [DARK] es para fondos claros: con ella (o con
 * un color propio igual de oscuro, [isDarkLine]) también se oscurece el texto que la acompaña. [id] es
 * lo que se guarda.
 */
enum class LineTint(val id: String) {
    WHITE("white"),
    DARK("dark"),
    ACCENT("accent"),
    CUSTOM("custom");

    companion object {
        fun parse(id: String?): LineTint = entries.firstOrNull { it.id == id } ?: WHITE
    }
}

/** El grosor de la línea. Las medidas viven en `AlisioTokens.lineWidth`. [id] es lo que se guarda. */
enum class LineWidth(val id: String) {
    FINE("fine"),
    MEDIUM("medium"),
    THICK("thick");

    companion object {
        fun parse(id: String?): LineWidth = entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

// Por debajo de esta luminancia una línea ya no se separa de un fondo oscuro, y pide un halo claro.
private const val DARK_LINE_LUMINANCE = 0.14

/** Si [argb] es un color para fondos claros. */
fun isDarkLine(argb: Int): Boolean = relativeLuminance(argb) < DARK_LINE_LUMINANCE

/**
 * El color de la línea en ARGB.
 *
 * @param custom el propio; `null` si nunca se eligió, y entonces vale el blanco.
 */
fun lineColor(tint: LineTint, custom: Int?, white: Int, dark: Int, accent: Int): Int = when (tint) {
    LineTint.WHITE -> white
    LineTint.DARK -> dark
    LineTint.ACCENT -> accent
    LineTint.CUSTOM -> custom ?: white
}
