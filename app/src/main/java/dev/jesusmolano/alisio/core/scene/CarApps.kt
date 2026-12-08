package dev.jesusmolano.alisio.core.scene

// Las claves de app no llevan saltos de línea: separa sin ambigüedad, como en las favoritas.
private const val SEPARATOR = '\n'

/** Las apps elegidas para el dock del coche, en su orden; lo vacío o repetido se descarta. */
fun parseCarApps(stored: String?): List<String> =
    stored.orEmpty().split(SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(CAR_DOCK_MAX)

fun formatCarApps(keys: List<String>): String = keys.joinToString(SEPARATOR.toString())

/**
 * Pone o quita [key] del dock del coche: la nueva va al final. Devuelve `null` si ya hay [max] y se
 * pide otra: hay que quitar una antes, porque en el coche cuatro iconos grandes se aciertan mejor.
 */
fun toggleCarApp(current: List<String>, key: String, max: Int = CAR_DOCK_MAX): List<String>? = when {
    key in current -> current - key
    current.size >= max -> null
    else -> current + key
}
