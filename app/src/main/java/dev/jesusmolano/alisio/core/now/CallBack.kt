package dev.jesusmolano.alisio.core.now

/**
 * Tipo de una llamada del registro, ya traducido desde `CallLog.Calls.TYPE` por la integración.
 * [OTHER] reúne lo que no dice nada de si hay que devolverla (bloqueadas, buzón de voz…).
 */
enum class CallKind { INCOMING, OUTGOING, MISSED, REJECTED, OTHER }

/**
 * Una llamada del registro.
 *
 * @param number el número tal como lo da el registro; vacío si era oculto.
 * @param contactKey el `LOOKUP_KEY` del contacto, o `null` si el número no está en la agenda.
 */
class CallRecord(val number: String, val contactKey: String?, val kind: CallKind, val at: Long)

/**
 * Candidata de «Devolver la llamada».
 *
 * @param at la última perdida o rechazada; el motivo dice hace cuánto.
 * @param count cuántas perdidas o rechazadas lleva desde la última conversación o intento propio,
 *   dentro de la ventana: «3 llamadas perdidas».
 */
data class CallBack(val contactKey: String, val number: String, val at: Long, val count: Int)

/** Pasadas dos horas, la llamada ya no es urgente y la placa tapaba otras reglas. */
const val CALL_BACK_WINDOW_MILLIS = 2 * 60 * 60 * 1000L

/**
 * Cifras finales que se comparan: las de un móvil español sin prefijo. Así `+34 600 11 22 33`,
 * `0034600112233` y `600112233` son el mismo número.
 */
private const val NUMBER_SUFFIX_DIGITS = 9

/**
 * La llamada perdida o rechazada más reciente de un contacto en las últimas dos horas, si después no
 * ha habido ninguna llamada con esa persona: ni una entrante contestada ni una saliente (llamar y no
 * dar con ella ya es haberlo intentado). Otra perdida suya no la resuelve: la renueva.
 *
 * Solo cuentan los contactos de la agenda: la placa dice a quién llamar por su nombre. Las llamadas
 * con hora futura (reloj cambiado) se ignoran.
 *
 * @param skip contactos que la integración descarta antes de elegir (descartados en la placa).
 */
fun callBack(now: Long, calls: List<CallRecord>, skip: (String) -> Boolean = { false }): CallBack? {
    val past = calls.filter { it.at <= now }
    return past
        .asSequence()
        .filter { it.kind == CallKind.MISSED || it.kind == CallKind.REJECTED }
        .filter { now - it.at < CALL_BACK_WINDOW_MILLIS }
        .mapNotNull { call -> call.contactKey?.let { key -> key to call } }
        .filter { (key, _) -> !skip(key) }
        .groupBy({ it.first }, { it.second })
        .mapNotNull { (key, unanswered) ->
            val person = past.filter { it.samePerson(key, unanswered) }
            val lastTalk = person
                .filter { it.kind == CallKind.INCOMING || it.kind == CallKind.OUTGOING }
                .maxOfOrNull { it.at }
            val pending = unanswered.filter { lastTalk == null || it.at > lastTalk }
            val last = pending.maxByOrNull { it.at } ?: return@mapNotNull null
            CallBack(key, last.number, last.at, pending.size)
        }
        // La más reciente primero; en empate, la clave, para que la placa no baile.
        .maxWithOrNull(compareBy<CallBack> { it.at }.thenByDescending { it.contactKey })
}

/**
 * Si la llamada es con la persona de [contactKey]. Por la clave y, si no la trae (el registro guarda
 * la saliente marcada a mano sin contacto), por el número de alguna de sus perdidas.
 */
private fun CallRecord.samePerson(contactKey: String, unanswered: List<CallRecord>): Boolean =
    this.contactKey == contactKey || unanswered.any { sameNumber(it.number, number) }

/** Dos números son el mismo si coinciden sus últimas nueve cifras. Un número oculto no casa con nada. */
internal fun sameNumber(a: String, b: String): Boolean {
    val left = a.filter { it.isDigit() }
    val right = b.filter { it.isDigit() }
    if (left.isEmpty() || right.isEmpty()) return false
    return if (left.length >= NUMBER_SUFFIX_DIGITS && right.length >= NUMBER_SUFFIX_DIGITS) {
        left.takeLast(NUMBER_SUFFIX_DIGITS) == right.takeLast(NUMBER_SUFFIX_DIGITS)
    } else {
        left == right
    }
}
