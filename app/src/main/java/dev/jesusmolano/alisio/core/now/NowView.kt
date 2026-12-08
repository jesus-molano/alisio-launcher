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
 * o quitarla movería el pie, y el cálculo nuevo podría deshacerlo al momento. Sin [input] (en frío,
 * sin apps o sin saber qué suena) también se espera: aún no se sabe qué proponer.
 *
 * El primer cálculo con la lectura al día pone la placa. Después, lo que llegue tarde (una ubicación
 * lenta, una respuesta de Overpass, el tic de minuto) solo retira la placa ([stillSuggested]) o rehace
 * la misma (regla y clave), nunca pone otra bajo el pulgar. Lo que hace el dueño ([owner]: descartar,
 * olvidar, deshacer, cambiar el dock) sí puede poner otra: es la respuesta a su toque.
 */
fun <T> nextNowView(
    previous: NowView<T>,
    computed: Pair<NowSuggestion, T>?,
    input: NowInput?,
    generation: Int,
    freshFrom: Int,
    at: Long,
    owner: Boolean = false
): NowView<T> {
    if (generation < freshFrom || input == null) return NowView(previous.shown, fresh = false)
    val shown = computed?.takeIf { (suggestion, _) -> stillSuggested(input, suggestion, at) }
    if (!previous.fresh || owner) return NowView(shown, fresh = true)
    val before = previous.shown?.first ?: return NowView(null, fresh = true)
    val same = shown?.takeIf { (suggestion, _) -> suggestion.rule == before.rule && suggestion.appKey == before.appKey }
    return NowView(same, fresh = true)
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
