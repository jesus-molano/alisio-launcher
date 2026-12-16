package dev.jesusmolano.alisio.core.now

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * Las reglas del hueco Ahora, de mayor a menor prioridad (§5.5). [id] es lo que se guarda en
 * `suggestion_feedback.rule`: cambiar el nombre de una entrada no debe perder sus descartes.
 */
enum class NowRule(val id: String) {
    /** App de la isla Dev instalada o actualizada hace menos de 24 h y sin abrir desde entonces. */
    NEW_VERSION("new-version"),

    /** La app que más se abre al poco de conectar el dispositivo de audio que se acaba de conectar. */
    BLUETOOTH("bluetooth"),

    /**
     * Reanudar la app de música por defecto: no suena nada y a esta hora, en días como hoy, se
     * suele poner música (Música siempre a mano).
     */
    MUSIC("music"),

    /** App que se suele abrir a esta hora en días como hoy y que hoy aún no se ha abierto. */
    HABIT("habit"),

    /** App que se suele abrir en la celda aproximada donde está ahora el teléfono ([placeHabit]). */
    PLACE("place"),

    /**
     * Un sitio cercano ([NearbyKind]): dónde comer en la franja de comida o de cena, o una gasolinera
     * con el coche conectado. [NowSuggestion.appKey] es el [NearbyKind.id], no una app.
     */
    NEARBY("nearby"),

    /**
     * Devolver una llamada perdida o rechazada de un contacto ([callBack]). [NowSuggestion.appKey] es
     * el `LOOKUP_KEY` del contacto, no una app.
     */
    CALL_BACK("call-back");

    /** Lo aprende del historial y, por eso, se puede olvidar en el sitio (docs/IDEAS.md §2.6). */
    val learned: Boolean get() = this == BLUETOOTH || this == MUSIC || this == HABIT || this == PLACE

    /** Si [NowSuggestion.appKey] es una app; si no, la placa abre otra cosa (el mapa). */
    val opensApp: Boolean get() = this != NEARBY && this != CALL_BACK

    /**
     * Si se puede silenciar con «No volver a sugerirla». Un sitio o una persona no: no son una app que
     * se pueda devolver desde los ajustes, y el sitio cercano tiene su interruptor.
     */
    val silenceable: Boolean get() = opensApp

    companion object {
        fun parse(id: String): NowRule? = entries.firstOrNull { it.id == id }
    }
}

/**
 * La sugerencia de Ahora: una sola, siempre con su motivo.
 *
 * @param since para [NowRule.NEW_VERSION], cuándo se instaló o actualizó; el motivo dice hace cuánto.
 * @param device para [NowRule.BLUETOOTH], el nombre del dispositivo conectado.
 * @param evidence en qué se basa una regla aprendida: los días de los últimos cinco del mismo tipo
 *   con apertura a esta hora ([NowRule.HABIT]), las conexiones con apertura ([NowRule.BLUETOOTH]) o
 *   los días de los últimos [PLACE_HABIT_DAYS] con apertura en esta celda ([NowRule.PLACE]).
 * @param spot para [NowRule.NEARBY], el sitio más cercano; `null` si no se conoce y la placa busca
 *   en el mapa.
 * @param number para [NowRule.CALL_BACK], el número al que llamar; [since] es la última perdida y
 *   [evidence], cuántas lleva sin devolver.
 */
data class NowSuggestion(
    val rule: NowRule,
    val appKey: String,
    val since: Long = 0,
    val device: String? = null,
    val evidence: Int = 0,
    val spot: NowSpot? = null,
    val number: String? = null
)

/** App con icono de inicio y la hora de su última instalación o actualización. */
class NowApp(val key: String, val updatedAt: Long)

/**
 * La app de música por defecto, para [NowRule.MUSIC].
 *
 * @param appKey la clave de la app, la misma de las aperturas y los descartes.
 * @param starts cuándo empezó a sonar (desde los auriculares, la notificación o Alisio).
 * @param playing si suena algo ahora, de cualquier app: entonces no hay nada que reanudar.
 * @param lastPlayedAt la última vez que se la vio sonar; con ella, una pausa de hace un momento no
 *   se toma por «aún no ha sonado».
 * @param watching si se escuchan las sesiones. Sin ello [playing] y [lastPlayedAt] no dicen nada:
 *   la regla callaría la costumbre de días anteriores y propondría reanudar lo que ya suena.
 * @param headphonesSince con la escena Auriculares, cuándo se conectaron ([headphones] es su nombre):
 *   al poco de conectarlos se propone reanudar sin costumbre previa (`core/scene`).
 */
class NowMusic(
    val appKey: String,
    val starts: List<Long>,
    val playing: Boolean,
    val lastPlayedAt: Long? = null,
    val watching: Boolean = true,
    val headphonesSince: Long? = null,
    val headphones: String? = null
)

/**
 * Lo que el dueño ha dicho de una sugerencia concreta (regla y app): cuándo le dio a la X por última
 * vez y si la silenció ([silenced]).
 */
class NowFeedback(val dismissals: Int, val lastDismissedAt: Long) {
    val silenced: Boolean get() = dismissals >= SILENCED_DISMISSALS
}

/**
 * Todo lo que el motor necesita, ya leído: no toca Android ni el reloj.
 *
 * @param openings horas de apertura por clave de app.
 * @param dockKeys apps del dock (también dentro de sus pilas): ya están a un toque y la regla de
 *   costumbre no las sugiere.
 * @param bluetooth dispositivo de audio conectado ahora, si lo hay, con su hora de conexión.
 * @param bluetoothOpenings por dispositivo, cuántas veces se abrió cada app al poco de conectarlo.
 * @param newVersionKeys las apps a las que se aplica «versión nueva» (las de la isla Dev); `null`
 *   las admite todas. Sin límite, las actualizaciones automáticas de Play tapaban la costumbre.
 * @param seenAt por app, la última vez que estuvo en primer plano según el sistema, también abierta
 *   fuera de Alisio (desde recientes o una notificación). Solo en memoria.
 * @param forgotten por regla y app, desde cuándo cuenta lo aprendido: lo anterior se ha olvidado.
 * @param music la app de música por defecto y cuándo sonó; `null` sin ninguna.
 * @param inUse las apps que suenan ahora y la que enseña el reproductor a la vista, aunque esté en
 *   pausa: ya están a un toque y ninguna regla las propone. Una app que deja su sesión en pausa
 *   durante horas (Stremio) sigue tapada mientras el reproductor la enseñe; apartarlo la devuelve.
 *   Va por clave, así que tapa todas las copias del paquete (también la del perfil de trabajo).
 *   Vacío sin escuchar las sesiones: entonces no se sabe qué suena.
 * @param playerShown si el reproductor está a la vista (encendido, con sesión y sin apartar).
 * @param playerIsMusic si lo que enseña el reproductor es de una app de música (`countsAsMusic`): con
 *   música a la vista, «Reanudar» sería una segunda placa para lo mismo; con un vídeo, no.
 * @param playedAt por app, la última vez que se la vio sonar o dejar de sonar. Solo en memoria. Cuenta
 *   como uso: lo que sonaba hace un momento no se propone al apartar el reproductor.
 * @param here la celda aproximada donde está ahora el teléfono; `null` sin «Sueles abrirla aquí»,
 *   sin permiso o sin ubicación reciente.
 * @param placedOpenings por app, las aperturas que llevan la celda donde se hicieron.
 * @param nearby el sitio cercano que toca proponer ([nearbyKind], [nowNearby]); `null` si ninguno o
 *   con «Sitios cercanos» apagado.
 * @param calls el registro de llamadas de las últimas horas; vacío con «Devolver llamadas» apagado.
 * @param audioKeys las apps que cuentan como de música o audio (`countsAsMusic`), al menos entre las
 *   aprendidas con el dispositivo conectado. Con uno que no es el coche, la regla de Bluetooth solo
 *   propone la app de música por defecto ([music]) o, sin ella, una de estas.
 * @param habitEnabled si está activa la costumbre horaria («Apps a esta hora»). Apagada por defecto.
 */
data class NowInput(
    val now: Long,
    val zone: ZoneId,
    val apps: List<NowApp>,
    val openings: Map<String, List<Long>>,
    val dockKeys: Set<String>,
    val bluetooth: ConnectedAudio? = null,
    val bluetoothOpenings: Map<String, Map<String, Int>> = emptyMap(),
    val feedback: Map<Pair<NowRule, String>, NowFeedback> = emptyMap(),
    val newVersionKeys: Set<String>? = null,
    val seenAt: Map<String, Long> = emptyMap(),
    val forgotten: Map<Pair<NowRule, String>, Long> = emptyMap(),
    val music: NowMusic? = null,
    val inUse: Set<String> = emptySet(),
    val playerShown: Boolean = false,
    val playerIsMusic: Boolean = false,
    val playedAt: Map<String, Long> = emptyMap(),
    val here: PlaceCell? = null,
    val placedOpenings: Map<String, List<PlacedOpening>> = emptyMap(),
    val nearby: NowNearby? = null,
    val calls: List<CallRecord> = emptyList(),
    val audioKeys: Set<String> = emptySet(),
    val habitEnabled: Boolean = true
) {
    /** Abierta desde Alisio, vista por el sistema o sonando en [from] o después. */
    fun usedSince(key: String, from: Long): Boolean = openings[key].orEmpty().any { it >= from } ||
        (seenAt[key] ?: Long.MIN_VALUE) >= from ||
        (playedAt[key] ?: Long.MIN_VALUE) >= from

    /**
     * Suena o la enseña el reproductor: proponerla repetiría lo que ya está a la vista. Se mira en el
     * filtro de cada regla, antes de elegir, para que pase la siguiente candidata con su mínimo.
     */
    fun covered(key: String): Boolean = key in inUse

    /**
     * Abierta o sonando hoy o en las últimas seis horas, desde Alisio o desde fuera. «Hoy» incluye las
     * últimas horas: a las 00:10 no se sugiere lo que se abrió a las 23:50.
     */
    fun usedToday(key: String): Boolean {
        val today = dateOf(now, zone)
        val seen = openings[key].orEmpty() + listOfNotNull(seenAt[key], playedAt[key])
        return seen.any { dateOf(it, zone) == today || now - it in 0 until RECENT_USE_MILLIS }
    }
}

private const val HOUR_MILLIS = 60L * 60 * 1000
const val NEW_VERSION_WINDOW_MILLIS = 24 * HOUR_MILLIS

/**
 * Lo mínimo que oculta la X ([seenThisTime]), y lo que dura en la costumbre y la música: salen a ±30 min
 * de su hora, así que en una hora suele haber pasado (con aperturas a varias horas seguidas puede volver
 * antes de acabar la mañana). También oculta la app con las demás reglas.
 */
const val DISMISS_HIDE_MILLIS = HOUR_MILLIS

/**
 * El contador de `suggestion_feedback` de una sugerencia silenciada con «No volver a sugerirla». Es
 * el que dejaban los tres descartes de antes, así que lo silenciado así sigue silenciado.
 */
const val SILENCED_DISMISSALS = 3
private const val BLUETOOTH_MIN_CASES = 3

/**
 * Cuánto dura la sugerencia de Bluetooth tras conectar. Más que [BLUETOOTH_WINDOW_MILLIS], la ventana
 * en la que una apertura cuenta como caso: el teléfono no siempre se mira nada más conectar.
 */
const val BLUETOOTH_SUGGEST_MILLIS = 15 * 60 * 1000L
private const val RECENT_USE_MILLIS = 6 * HOUR_MILLIS
private const val HABIT_WINDOW_MINUTES = 30

/** Cuántos días del mismo tipo mira la costumbre; el motivo largo dice «N de los últimos 5». */
const val HABIT_DAYS = 5
private const val HABIT_MIN_DAYS = 3
private const val MINUTES_PER_DAY = 24 * 60

/**
 * Tras sonar, cuánto tarda en volver a proponerse la música. Una hora: más que la ventana de la
 * costumbre (±30 min), así la pausa de las 8:05 no trae «Reanudar» a las 8:10.
 */
const val MUSIC_RECENT_MILLIS = HOUR_MILLIS

/**
 * La primera regla que tenga algo que proponer; `null` si ninguna (el hueco se queda vacío). Recién
 * puestos los auriculares de la escena, «Reanudar» va antes que Bluetooth: lo que se espera es la
 * música de siempre, no la app que más se abrió con ellos. Las dos van antes que devolver la llamada
 * porque solo duran los minutos de conectar ([BLUETOOTH_SUGGEST_MILLIS]); la llamada sigue después.
 */
fun suggest(input: NowInput): NowSuggestion? =
    newVersion(input) ?: headphonesMusic(input) ?: bluetooth(input) ?: returnCall(input)
        ?: nearby(input) ?: music(input) ?: place(input) ?: habit(input)

/** [music] solo en la ventana de recién conectados los auriculares de la escena Auriculares. */
private fun headphonesMusic(input: NowInput): NowSuggestion? = if (input.headphonesFresh()) music(input) else null

/** Están puestos los auriculares de la escena Auriculares desde hace menos de [BLUETOOTH_SUGGEST_MILLIS]. */
private fun NowInput.headphonesFresh(): Boolean {
    val since = music?.headphonesSince ?: return false
    return now - since in 0 until BLUETOOTH_SUGGEST_MILLIS
}

/**
 * Devolver una llamada: tras Bluetooth y «Reanudar» con los auriculares, que solo duran los minutos
 * de conectar, y antes de todo lo aprendido, porque es lo único urgente. Descartarla da por vista esa llamada: no vuelve hasta otra
 * perdida posterior de esa persona, y nunca se silencia a alguien para siempre.
 */
private fun returnCall(input: NowInput): NowSuggestion? {
    if (input.calls.isEmpty()) return null
    val calls =
        input.calls.filterNot { call ->
            val missed = call.kind == CallKind.MISSED || call.kind == CallKind.REJECTED
            val dismissedAt = call.contactKey?.let { input.feedback[NowRule.CALL_BACK to it]?.lastDismissedAt }
            missed && dismissedAt != null && call.at <= dismissedAt
        }
    return callBack(input.now, calls)?.let {
        NowSuggestion(NowRule.CALL_BACK, it.contactKey, since = it.at, evidence = it.count, number = it.number)
    }
}

/**
 * Un sitio cercano (comer o gasolinera). Descartarlo lo oculta solo esta vez ([seenThisTime]): la
 * comida no tapa la cena. Nunca se silencia: no es una app que se pueda devolver desde los ajustes,
 * y para no verlo está su interruptor.
 */
private fun nearby(input: NowInput): NowSuggestion? {
    val nearby = input.nearby ?: return null
    // El tipo se decidió con la hora del cálculo; el tic de minuto ([stillSuggested]) vuelve a mirar
    // la hora para retirar «Comer cerca» al acabar la franja con el Inicio a la vista.
    if (nearby.kind == NearbyKind.FOOD && mealTimeAt(input.now, input.zone) == null) return null
    val key = nearby.kind.id
    if (input.seenThisTime(NowRule.NEARBY, key)) return null
    return NowSuggestion(NowRule.NEARBY, key, spot = nearby.spot)
}

/**
 * «Sueles abrirla aquí» ([placeHabit]): va tras Bluetooth y antes de la música y la costumbre
 * horaria, porque el sitio dice más que la hora. Deja fuera, antes de elegir, lo que no se puede
 * sugerir: lo que no está instalado o a la vista, el dock, lo descartado y lo ya usado hoy.
 */
private fun place(input: NowInput): NowSuggestion? {
    if (input.here == null) return null
    val installed = input.apps.mapTo(HashSet()) { it.key }
    // Lo olvidado en el sitio deja de contar hasta que se vuelva a aprender, como en la costumbre.
    val openings =
        input.placedOpenings.mapValues { (key, all) ->
            val since = input.forgotten[NowRule.PLACE to key]
            if (since == null) all else all.filter { it.at >= since }
        }
    return placeHabit(input.now, input.zone, input.here, openings) { key ->
        key !in installed ||
            key in input.dockKeys ||
            input.covered(key) ||
            input.suppressed(NowRule.PLACE, key) ||
            input.usedToday(key)
    }?.let { NowSuggestion(NowRule.PLACE, it.appKey, evidence = it.evidence) }
}

/**
 * Si [shown], calculada con [input], seguiría saliendo a la hora [at] con todo lo demás igual. Sirve
 * para retirar lo caducado con el Inicio a la vista (Bluetooth pasados 15 min, la costumbre fuera de
 * su ventana) sin poner otra placa bajo el dedo: si a esa hora saldría otra cosa, también se retira.
 */
fun stillSuggested(input: NowInput, shown: NowSuggestion, at: Long): Boolean {
    if (at <= input.now) return true
    val again = suggest(input.copy(now = at)) ?: return false
    return again.rule == shown.rule && again.appKey == shown.appKey
}

/**
 * La costumbre de poner música a esta hora, con la misma cuenta que [habit] (días del mismo tipo con
 * algo a ±30 min), pero sobre las veces que empezó a sonar. A diferencia de [habit], vale aunque la
 * app esté en el dock: lo que propone es reanudarla de un toque, no encontrarla.
 */
private fun music(input: NowInput): NowSuggestion? {
    val music = input.music ?: return null
    val key = music.appKey
    // Con música a la vista, aunque sea de otra app, el reproductor ya ofrece reanudar.
    val musicShown = input.playerShown && input.playerIsMusic
    if (!music.watching || music.playing || musicShown || input.covered(key) ||
        input.apps.none { it.key == key } || input.suppressed(NowRule.MUSIC, key)
    ) {
        return null
    }
    val since = input.forgotten[NowRule.MUSIC to key]
    val starts = if (since == null) music.starts else music.starts.filter { it >= since }
    val recent = listOfNotNull(music.lastPlayedAt) + starts
    if (recent.any { input.now - it in 0 until MUSIC_RECENT_MILLIS }) return null
    // Recién puestos los auriculares, lo esperable es la música: no hace falta costumbre. La misma
    // ventana que la regla de Bluetooth, para no proponerlo durante horas con ellos puestos.
    if (input.headphonesFresh()) {
        return NowSuggestion(NowRule.MUSIC, key, device = music.headphones)
    }
    val days = matchingDays(starts, input)
    return if (days >= HABIT_MIN_DAYS) NowSuggestion(NowRule.MUSIC, key, evidence = days) else null
}

private fun newVersion(input: NowInput): NowSuggestion? = input.apps
    .filter { app ->
        val age = input.now - app.updatedAt
        (input.newVersionKeys == null || app.key in input.newVersionKeys) &&
            age in 0 until NEW_VERSION_WINDOW_MILLIS &&
            // Una vez abierta la versión nueva, desde Alisio o desde fuera, ya no hay nada que avisar.
            !input.usedSince(app.key, app.updatedAt) &&
            !input.covered(app.key) &&
            !input.suppressed(NowRule.NEW_VERSION, app.key)
    }
    .maxByOrNull { it.updatedAt }
    ?.let { NowSuggestion(NowRule.NEW_VERSION, it.key, since = it.updatedAt) }

private fun bluetooth(input: NowInput): NowSuggestion? {
    val connected = input.bluetooth ?: return null
    // La regla habla del momento de conectar. Con el dispositivo puesto durante horas, seguir
    // proponiendo su app taparía la regla de costumbre todo ese tiempo.
    if (input.now - connected.since !in 0 until BLUETOOTH_SUGGEST_MILLIS) return null
    val installed = input.apps.mapTo(HashSet()) { it.key }
    return input.bluetoothOpenings[connected.name].orEmpty()
        .filter { (key, cases) ->
            cases >= BLUETOOTH_MIN_CASES &&
                key in installed &&
                // Con unos cascos, lo abierto al conectar puede ser casualidad (un WhatsApp que entró
                // a la vez): solo la música tiene que ver con ellos, y si hay app de música por defecto,
                // solo esa; otra de audio abierta más veces (Spotify) no la sustituye. En el coche vale
                // todo, también Maps.
                (connected.car || input.music?.let { key == it.appKey } ?: (key in input.audioKeys)) &&
                // Abierta ya en esta conexión, desde Alisio o desde fuera, no hay nada que proponer.
                !input.usedSince(key, connected.since) &&
                // El coche suele poner la música él solo al conectar, sin abrir la app.
                !input.covered(key) &&
                !input.suppressed(NowRule.BLUETOOTH, key) &&
                // Con los auriculares de la escena, su app de música es la placa de «Reanudar»: si
                // está silenciada, Bluetooth no la vuelve a traer con otro motivo.
                !(key == input.music?.appKey && input.headphonesFresh() && input.suppressed(NowRule.MUSIC, key))
        }
        .maxWithOrNull(compareBy<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key })
        ?.let { NowSuggestion(NowRule.BLUETOOTH, it.key, device = connected.name, evidence = it.value) }
}

/** De los cinco días anteriores como hoy, en cuántos hay alguna hora de [times] a ±30 min de ahora. */
private fun matchingDays(times: List<Long>, input: NowInput): Int {
    val days = previousDaysLike(dateOf(input.now, input.zone))
    val nowMinute = minuteOfDay(input.now, input.zone)
    return times
        .filter { nearMinute(minuteOfDay(it, input.zone), nowMinute) }
        .mapTo(HashSet()) { dateOf(it, input.zone) }
        .count { it in days }
}

private fun habit(input: NowInput): NowSuggestion? {
    if (!input.habitEnabled) return null
    val installed = input.apps.mapTo(HashSet()) { it.key }
    return input.openings
        .filter { (key, _) ->
            key in installed && key !in input.dockKeys && !input.covered(key) && !input.suppressed(NowRule.HABIT, key)
        }
        .mapNotNull { (key, all) ->
            // Lo abierto fuera de Alisio y lo que ha sonado también cuentan como usado hoy.
            if (input.usedToday(key)) return@mapNotNull null
            // Lo olvidado no cuenta para la costumbre: se vuelve a aprender con las aperturas de después.
            val since = input.forgotten[NowRule.HABIT to key]
            val openings = if (since == null) all else all.filter { it >= since }
            val matchingDays = matchingDays(openings, input)
            if (matchingDays >= HABIT_MIN_DAYS) key to matchingDays else null
        }
        // En empate, la clave: el resultado no debe bailar entre dos apps igual de habituales.
        .maxWithOrNull(compareBy<Pair<String, Int>> { it.second }.thenByDescending { it.first })
        ?.let { NowSuggestion(NowRule.HABIT, it.first, evidence = it.second) }
}

/**
 * Silenciada con esta regla, vista ya esta vez ([seenThisTime]) o descartada hace menos de
 * [DISMISS_HIDE_MILLIS] con otra regla: desde la placa se ve la misma app, sea costumbre o
 * «Reanudar», y no debe volver al momento con otro motivo. El silencio va por regla para que callar
 * una costumbre no mate «Reanudar».
 */
private fun NowInput.suppressed(rule: NowRule, key: String): Boolean {
    if (feedback[rule to key]?.silenced == true || seenThisTime(rule, key)) return true
    return feedback.any { (id, given) ->
        id.second == key && id.first != rule && id.first.opensApp &&
            now - given.lastDismissedAt in 0 until DISMISS_HIDE_MILLIS
    }
}

/**
 * Si la X de [rule] y [key] fue en esta misma vez: la X dice «ya lo he visto», no «no me interesa»,
 * así que solo oculta hasta que la sugerencia vuelva a tocar por su cuenta. Esta vez es esta versión
 * de la app, esta conexión del dispositivo, esta franja de comida o cena, hoy en este sitio (la regla
 * sale una vez al día) o, en la costumbre y la música, [DISMISS_HIDE_MILLIS].
 *
 * Siempre al menos [DISMISS_HIDE_MILLIS]: la hora de conexión (`ConnectedAudio.since`) solo vive en
 * memoria y vuelve a empezar si Alisio se reinicia, y el dispositivo es el último conectado (unos
 * cascos tras el coche). Sin ese mínimo, la placa volvería justo después de la X, o a medianoche.
 */
private fun NowInput.seenThisTime(rule: NowRule, key: String): Boolean {
    val at = feedback[rule to key]?.lastDismissedAt ?: return false
    if (at > now) return false
    if (rule != NowRule.CALL_BACK && now - at < DISMISS_HIDE_MILLIS) return true
    val connectedSince = bluetooth?.since
    return when (rule) {
        NowRule.NEW_VERSION -> apps.any { it.key == key && it.updatedAt <= at }

        NowRule.BLUETOOTH -> connectedSince != null && connectedSince <= at

        // La costumbre y la música sin auriculares no tienen otro final: solo el mínimo de arriba.
        NowRule.MUSIC -> {
            val headphones = music?.headphonesSince
            headphonesFresh() && headphones != null && headphones <= at
        }

        NowRule.HABIT -> false

        NowRule.PLACE -> dateOf(at, zone) == dateOf(now, zone)

        NowRule.NEARBY ->
            if (key == NearbyKind.FUEL.id) {
                connectedSince != null && connectedSince <= at
            } else {
                val meal = mealTimeAt(now, zone)
                meal != null && meal == mealTimeAt(at, zone) && dateOf(at, zone) == dateOf(now, zone)
            }

        // returnCall lo mira llamada a llamada: vuelve con la siguiente perdida de esa persona.
        NowRule.CALL_BACK -> false
    }
}

/** Los cinco días anteriores del mismo tipo que [today]: laborables si lo es, fin de semana si no. */
private fun previousDaysLike(today: LocalDate): Set<LocalDate> {
    val weekend = today.isWeekend()
    return generateSequence(today.minusDays(1)) { it.minusDays(1) }
        .filter { it.isWeekend() == weekend }
        .take(HABIT_DAYS)
        .toSet()
}

private fun LocalDate.isWeekend() = dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY

private fun dateOf(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

private fun minuteOfDay(millis: Long, zone: ZoneId): Int {
    val time = Instant.ofEpochMilli(millis).atZone(zone)
    return time.hour * 60 + time.minute
}

/** A ±30 minutos, contando que las 23:50 y las 00:10 están a 20 minutos. */
private fun nearMinute(a: Int, b: Int): Boolean {
    val distance = abs(a - b)
    return minOf(distance, MINUTES_PER_DAY - distance) <= HABIT_WINDOW_MINUTES
}
