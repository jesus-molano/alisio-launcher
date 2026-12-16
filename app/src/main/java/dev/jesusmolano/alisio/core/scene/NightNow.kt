package dev.jesusmolano.alisio.core.scene

import java.util.Locale

/** Por debajo de este % de batería, y sin cargar, la placa de la noche propone ponerlo a cargar. */
const val NIGHT_CHARGE_BELOW = 40

/**
 * La alarma solo sale si suena en este plazo: una que suena dentro de tres días no es «la de esta
 * noche» y confundiría.
 */
const val NIGHT_ALARM_AHEAD_MILLIS = 24 * 60 * 60_000L

/**
 * La placa de Ahora en la escena Noche, sin textos (`feature/home` la escribe).
 *
 * @param alarmAt la próxima alarma del reloj, si sale.
 * @param chargePercent la batería, si hay que ponerlo a cargar.
 */
data class NightNow(val alarmAt: Long?, val chargePercent: Int?)

/**
 * La placa de la noche con lo leído al volver al Inicio, o `null` si no hay nada que contar. Cada
 * parte tiene su interruptor ([alarmOn], [chargeOn]): la alarma sale si suena en las próximas
 * [NIGHT_ALARM_AHEAD_MILLIS]; la carga, si [battery] baja de [below] y no está cargando. Se calcula
 * una vez por vuelta: la batería no se sigue con el Inicio a la vista, así nada cambia bajo el pulgar.
 *
 * @param battery el % de batería, o `null` si el sistema no lo dice.
 */
fun nightNow(
    alarmOn: Boolean,
    alarmAt: Long?,
    chargeOn: Boolean,
    battery: Int?,
    charging: Boolean,
    now: Long,
    below: Int = NIGHT_CHARGE_BELOW
): NightNow? {
    val alarm = alarmAt?.takeIf { alarmOn && it > now && it - now <= NIGHT_ALARM_AHEAD_MILLIS }
    val charge = battery?.takeIf { chargeOn && !charging && it < below }
    if (alarm == null && charge == null) return null
    return NightNow(alarm, charge)
}

/**
 * Retira la alarma de la placa de Noche cuando [coveredAlarmAt] ya se muestra en otra placa activa
 * (como el resumen nocturno de Tu día). Conserva la alerta de batería baja si existe; si no queda
 * nada que mostrar, devuelve `null`.
 */
fun NightNow.withoutRedundantAlarm(coveredAlarmAt: Long?): NightNow? {
    if (coveredAlarmAt == null || alarmAt != coveredAlarmAt) return this
    return chargePercent?.let { NightNow(alarmAt = null, chargePercent = it) }
}

/**
 * Si un mensaje con el título [title] es de una persona favorita, por su nombre ([favoriteNames]).
 * El aviso solo trae el nombre con el que llega; con varios mensajes sin leer, algunas apps lo
 * escriben como «Ana (2 mensajes)», y eso también cuenta. Un grupo nunca coincide: lleva el nombre
 * del grupo.
 */
fun fromFavorite(title: String, favoriteNames: Collection<String>): Boolean {
    val shown = normalizedName(title)
    if (shown.isEmpty()) return false
    return favoriteNames.map(::normalizedName).filter { it.isNotEmpty() }.any { name ->
        shown == name || shown.startsWith("$name (")
    }
}

private fun normalizedName(name: String): String = name.replace(Regex("""\s+"""), " ").trim().lowercase(Locale.ROOT)

/**
 * Qué hace la Noche con «No molestar».
 *
 * @param turnOn `true` lo enciende, `false` lo apaga y `null` no lo toca.
 * @param ours si, después, el «No molestar» de ahora es de la Noche.
 */
data class NightDndStep(val turnOn: Boolean?, val ours: Boolean)

/**
 * Al entrar en la Noche ([wanted]) enciende «No molestar» si estaba apagado ([off]); si ya estaba
 * encendido, es del dueño y no se apunta como de la Noche. Al salir lo apaga solo si lo encendió la
 * Noche ([ours]) y sigue como lo dejó ([asLeft]): uno que el dueño cambió a mano se queda.
 */
fun nightDndStep(wanted: Boolean, ours: Boolean, off: Boolean, asLeft: Boolean): NightDndStep = when {
    wanted && off -> NightDndStep(turnOn = true, ours = true)
    wanted -> NightDndStep(turnOn = null, ours = ours)
    ours && asLeft -> NightDndStep(turnOn = false, ours = false)
    else -> NightDndStep(turnOn = null, ours = false)
}

// Palabras de una app de linterna en su paquete o en su nombre (inglés y español).
private val FLASHLIGHT = Regex("""torch|flashlight|linterna""")

/**
 * Si una app parece una linterna por su paquete o su nombre. One UI la tiene en los ajustes rápidos y
 * no como app; esto solo encuentra una linterna instalada aparte, para proponerla en el dock de la noche.
 */
fun isFlashlightApp(packageName: String, label: String): Boolean =
    FLASHLIGHT.containsMatchIn(packageName.lowercase(Locale.ROOT)) ||
        FLASHLIGHT.containsMatchIn(label.lowercase(Locale.ROOT))
