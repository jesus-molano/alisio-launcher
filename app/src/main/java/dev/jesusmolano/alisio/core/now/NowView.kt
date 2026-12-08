package dev.jesusmolano.alisio.core.now

/**
 * Lo que enseña la placa de Ahora.
 *
 * @param shown la sugerencia con lo que la acompaña en el Inicio (su app); `null` sin ninguna.
 * @param fresh si ya está calculada con lo visto fuera de Alisio desde la última salida del Inicio.
 *   Mientras no, la placa se pinta invisible en su sitio: la sugerencia es la de antes de salir.
 */
data class NowView<T>(val shown: Pair<NowSuggestion, T>?, val fresh: Boolean)

/**
 * La placa de Ahora tras un cálculo nuevo ([computed], hecho con [input] y la lectura [generation]
 * de lo visto fuera de Alisio) o un tic de minuto ([at]).
 *
 * Mientras la lectura no llegue a [freshFrom] se conserva la placa de [previous] tal cual, aunque
 * otra entrada (el historial, las sesiones multimedia) dé otra cosa con lo visto de antes: cambiarla
 * o quitarla movería el pie, y el cálculo nuevo podría deshacerlo al momento. Con la lectura al día,
 * el tic solo retira lo caducado ([stillSuggested]), nunca pone otra placa.
 */
fun <T> nextNowView(
    previous: NowView<T>,
    computed: Pair<NowSuggestion, T>?,
    input: NowInput?,
    generation: Int,
    freshFrom: Int,
    at: Long
): NowView<T> {
    if (generation < freshFrom) return NowView(previous.shown, fresh = false)
    val shown = computed?.takeIf { (suggestion, _) -> input == null || stillSuggested(input, suggestion, at) }
    return NowView(shown, fresh = true)
}

/**
 * Una lectura de lo visto fuera de Alisio.
 *
 * @param at por clave de app, la última vez en primer plano.
 * @param generation el número de la lectura, en el orden en que se pidió.
 */
class SeenApps(val at: Map<String, Long>, val generation: Int)

/**
 * La lectura que vale entre [current] y la que acaba de llegar ([read]): una que acaba tarde no pisa
 * a otra pedida después, porque traería lo visto de antes con un número de lectura más viejo.
 */
fun latestSeen(current: SeenApps, read: SeenApps): SeenApps {
    val newer = current.generation > read.generation
    return if (newer) current else read
}
