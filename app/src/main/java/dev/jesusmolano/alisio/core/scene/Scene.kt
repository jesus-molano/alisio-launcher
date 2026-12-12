package dev.jesusmolano.alisio.core.scene

import dev.jesusmolano.alisio.core.zones.Zone
import dev.jesusmolano.alisio.core.zones.ZoneId
import java.time.LocalDate

/** Minutos de un día: `minuteOfDay` va de 0 a 1439. */
const val MINUTES_PER_DAY = 24 * 60

/** Cuántas apps caben, como mucho, en el dock del coche. */
const val CAR_DOCK_MAX = 4

/**
 * Cuántas apps caben en el dock de la noche: las mismas que en el del coche, porque se guardan igual
 * (`parseCarApps`).
 */
const val NIGHT_DOCK_MAX = CAR_DOCK_MAX

/** Las escenas. Solo manda una a la vez, con la prioridad de [activeScene]. */
enum class SceneKind { CAR, NIGHT, HEADPHONES }

/**
 * Un dispositivo de audio Bluetooth conectado. El coche se reconoce por [address] y no por el nombre,
 * porque el nombre cambia si se renombra el dispositivo; [name] solo se enseña.
 *
 * @param since cuándo se conectó (o cuándo lo vio Alisio por primera vez).
 */
data class SceneAudio(val address: String, val name: String, val since: Long)

/**
 * Lo que decide la escena en un momento. Cada escena tiene su interruptor y todas vienen apagadas,
 * porque cambiar el Inicio por el contexto choca con «Nada cambia de sitio solo» (PLAN §1).
 *
 * @param audio todos los dispositivos de audio conectados, no solo el último: el coche cuenta aunque
 *   después se conecten los auriculares.
 * @param carAddress la dirección del coche elegido; sin ella no hay escena Coche.
 * @param date y [minuteOfDay] dicen la hora local en la que se calcula.
 * @param nightFrom y [nightUntil] son el rango de la noche en minutos del día; puede cruzar la medianoche.
 */
data class SceneInput(
    val audio: List<SceneAudio> = emptyList(),
    val carAddress: String? = null,
    val carOn: Boolean = false,
    val nightOn: Boolean = false,
    val headphonesOn: Boolean = false,
    val date: LocalDate,
    val minuteOfDay: Int,
    val nightFrom: Int = 23 * 60,
    val nightUntil: Int = 7 * 60
)

/**
 * La escena que manda.
 *
 * @param trigger identifica esta vez concreta de la escena. «Salir hasta la próxima vez» guarda el
 *   trigger: la misma conexión (o la misma noche) no vuelve, pero la siguiente sí.
 * @param device el nombre del dispositivo que la ha activado, para la pieza del motivo; null de noche.
 */
data class ActiveScene(val kind: SceneKind, val trigger: String, val device: String?)

/**
 * La escena activa con la prioridad fija Coche > Noche > Auriculares: en el coche lo que importa es
 * conducir aunque sea de noche, y de noche la calma gana a la música. Una escena de la que el usuario
 * ha salido ([dismissed], por su trigger) se salta y deja paso a la siguiente que aplique; salir del
 * coche no debe apagar también la noche.
 */
fun activeScene(input: SceneInput, dismissed: Set<String> = emptySet()): ActiveScene? =
    sequenceOf(carScene(input), nightScene(input), headphonesScene(input))
        .filterNotNull()
        .firstOrNull { it.trigger !in dismissed }

private fun carScene(input: SceneInput): ActiveScene? {
    if (!input.carOn) return null
    val car = carAudio(input.audio, input.carAddress) ?: return null
    return ActiveScene(SceneKind.CAR, "${SceneKind.CAR}:${car.since}", car.name)
}

private fun nightScene(input: SceneInput): ActiveScene? {
    if (!input.nightOn) return null
    val start = nightStart(input.date, input.minuteOfDay, input.nightFrom, input.nightUntil) ?: return null
    return ActiveScene(SceneKind.NIGHT, "${SceneKind.NIGHT}:$start", null)
}

private fun headphonesScene(input: SceneInput): ActiveScene? {
    if (!input.headphonesOn) return null
    val headphones = headphonesAudio(input.audio, input.carAddress) ?: return null
    return ActiveScene(SceneKind.HEADPHONES, "${SceneKind.HEADPHONES}:${headphones.since}", headphones.name)
}

private fun carAudio(audio: List<SceneAudio>, carAddress: String?): SceneAudio? =
    carAddress?.let { address -> audio.filter { it.address == address }.maxByOrNull { it.since } }

/**
 * Auriculares es cualquier audio conectado que no sea el coche: no se adivina por la clase del
 * dispositivo, que es poco fiable. Con varios cuenta el último en conectarse, igual que
 * `currentAudio` (core/now/BluetoothWindow.kt), y en empate el nombre para que no baile.
 */
private fun headphonesAudio(audio: List<SceneAudio>, carAddress: String?): SceneAudio? = audio
    .filter { it.address != carAddress }
    .maxWithOrNull(compareBy<SceneAudio> { it.since }.thenByDescending { it.name })

/**
 * Desde cuándo están conectados los auriculares (el audio más reciente que no es el coche), o null si
 * no hay ninguno. Lo usa la regla de música de Ahora para proponer «Reanudar» sin costumbre previa.
 */
fun headphonesSince(audio: List<SceneAudio>, carAddress: String?): Long? = headphonesAudio(audio, carAddress)?.since

/**
 * Si [minute] cae en la noche que va de [from] (incluido) a [until] (excluido). Un rango con
 * `from > until` cruza la medianoche. `from == until` es «nunca»: un rango vacío, no el día entero,
 * para que un ajuste a medio mover no deje el Inicio en calma todo el día.
 */
fun inNight(minute: Int, from: Int, until: Int): Boolean = when {
    from == until -> false
    from < until -> minute in from until until
    else -> minute >= from || minute < until
}

/**
 * El día en que empezó la noche en curso, o null si ahora no es de noche. De madrugada es el día
 * anterior: así la noche del lunes sigue siendo la misma a las 00:30 del martes, y salir de ella el
 * lunes a las 23:30 no la quita la noche del martes.
 */
fun nightStart(date: LocalDate, minute: Int, from: Int, until: Int): LocalDate? = when {
    !inNight(minute, from, until) -> null
    from > until && minute < until -> date.minusDays(1)
    else -> date
}

/**
 * Las apps del dock del coche, como mucho [max]. Lo elegido manda, en su orden, sin repetidas y sin
 * lo que ya no está instalado. Si no queda nada (no se eligió nada, o se desinstaló todo) salen Maps y
 * la app de música, porque un dock vacío en el coche no sirve.
 */
fun carDockKeys(
    chosen: List<String>,
    installed: Set<String>,
    mapsKey: String?,
    musicKey: String?,
    max: Int = CAR_DOCK_MAX
): List<String> = sceneDockKeys(chosen, installed, listOf(mapsKey, musicKey), max)

/**
 * El dock de una escena, como mucho [max] apps: lo elegido manda, en su orden, sin repetidas y sin lo
 * que ya no está instalado; si no queda nada, las de [fallback] que estén instaladas. Lo comparten el
 * dock del coche ([carDockKeys]) y el de la noche, que solo cambian lo que proponen sin elegir.
 */
fun sceneDockKeys(chosen: List<String>, installed: Set<String>, fallback: List<String?>, max: Int): List<String> {
    fun usable(keys: List<String?>) = keys.filterNotNull().filter { it in installed }.distinct().take(max)
    return usable(chosen).ifEmpty { usable(fallback) }
}

/**
 * Si una isla se puede ocultar de noche. Diario, Sistema y Resto nunca: son el camino a todas las
 * apps fuera de la barra, y ocultar no es bloquear (para eso está la pausa).
 */
fun hideableAtNight(id: ZoneId): Boolean = id is ZoneId.Dev || id is ZoneId.Custom || id is ZoneId.Stack

/**
 * Las islas que se ven de noche: quita las de [hidden] que se pueden ocultar y respeta el orden fijo
 * de `buildZones` (core/zones/Zones.kt). Una isla de [hidden] que no se puede ocultar se queda.
 */
fun hiddenAtNight(zones: List<Zone>, hidden: Set<ZoneId>): List<Zone> =
    zones.filterNot { it.id in hidden && hideableAtNight(it.id) }
