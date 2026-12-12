package dev.jesusmolano.alisio.core.theme

/**
 * Cuánto aire llevan dentro las placas de Ahora (Ahora, Tu día, la ruta, lo copiado y la respuesta).
 * Las medidas de cada una viven en los tokens (`AlisioTokens.homePlate`): [NORMAL] es la de siempre.
 * [id] es lo que se guarda.
 */
enum class PlateDensity(val id: String) {
    NORMAL("normal"),
    COMPACT("compact");

    companion object {
        fun parse(id: String?): PlateDensity = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}
