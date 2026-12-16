package dev.jesusmolano.alisio.core.notify

import dev.jesusmolano.alisio.core.lock.LockTarget

/** Un mensaje sin contestar deja de ofrecerse pasado este tiempo: ya no es «ahora». */
const val REPLY_MAX_AGE_MILLIS = 2L * 60 * 60 * 1000

/**
 * Lo que la tarjeta de mensaje mira de una notificación ya leída. Lo rellena el servicio de
 * escucha solo cuando está encendido y solo para las apps que [mayReadMessages] permite.
 *
 * @param userSerial el perfil de la app, para el candado ([LockTarget]).
 * @param isMessage es de categoría mensaje o trae `MessagingStyle`.
 * @param lastFromOwner el último mensaje de la conversación lo escribió el dueño: ya contestó.
 * @param secret la app marcó el aviso como secreto (`VISIBILITY_SECRET`).
 * @param canReply trae una acción con `RemoteInput` (identifica conversaciones respondibles).
 */
data class MessageSignals(
    val key: String,
    val packageName: String,
    val userSerial: Long,
    val postedAt: Long,
    val ongoing: Boolean = false,
    val groupSummary: Boolean = false,
    val isMessage: Boolean = true,
    val group: Boolean = false,
    val lastFromOwner: Boolean = false,
    val secret: Boolean = false,
    val canReply: Boolean = true,
    val lastText: String? = null
)

/** La conversación elegida para enseñar en Ahora. */
data class ReplyTarget(val key: String, val postedAt: Long)

/**
 * Si se puede leer el texto de los avisos de una app. Nunca las excluidas por el dueño ni las que
 * protege el candado: con él encendido, una app oculta no se lee ni con el candado abierto, porque
 * lo leído seguiría a la vista al volver a bloquear y su texto no debe salir en el Inicio.
 *
 * @param lockKnown ya se sabe qué apps están ocultas. En el arranque en frío las apps aún no han
 *   cargado y [locked] sale vacío: con el candado encendido no se lee nada hasta saberlo.
 */
fun mayReadMessages(
    target: LockTarget,
    excluded: Set<String>,
    lockEnabled: Boolean,
    locked: Set<LockTarget>,
    lockKnown: Boolean
): Boolean = target.packageName !in excluded && !(lockEnabled && (!lockKnown || target in locked))

/**
 * Si una conversación cuenta como grupo para [replyCandidate]. [styleGroup] es lo que dice su
 * `MessagingStyle`, o `null` si el aviso no lo trae (algunas apps de SMS o RCS solo marcan la
 * categoría mensaje). Sin él no se sabe si es de una persona: cuenta como grupo, porque contestar
 * a un grupo por error sale caro.
 */
fun isGroupConversation(styleGroup: Boolean?): Boolean = styleGroup ?: true

// 4 a 8 cifras seguidas, o dos grupos de 3 («123 456», «123-456»), sin más cifras alrededor.
private val CODE = Regex("""(?<!\d)(\d{4,8}|\d{3}[ -]\d{3})(?!\d)""")

/**
 * Si el texto parece llevar un código de un solo uso. Esa conversación no se ofrece: el código
 * quedaría a la vista en el Inicio. Peca de prudente: un año («2026») también cuenta.
 */
fun looksLikeCode(text: String): Boolean = CODE.containsMatchIn(text)

/**
 * La conversación a la que ofrecer acceso directo: la más reciente que sea un mensaje con acción de
 * responder, de menos de [REPLY_MAX_AGE_MILLIS], cuyo último mensaje no sea del dueño, que no sea
 * secreta ni parezca un código, que no sea un grupo (salvo con [groups]: contestar a un grupo por
 * error sale caro) y que el dueño no haya ocultado. `null` si ninguna cumple.
 *
 * @param dismissed por clave, la hora del aviso que se ocultó: sale otra vez cuando llega uno más nuevo.
 */
fun replyCandidate(
    items: List<MessageSignals>,
    now: Long,
    excluded: Set<String>,
    lockEnabled: Boolean,
    locked: Set<LockTarget>,
    lockKnown: Boolean,
    dismissed: Map<String, Long>,
    groups: Boolean
): ReplyTarget? = items
    .asSequence()
    .filter { mayReadMessages(LockTarget(it.packageName, it.userSerial), excluded, lockEnabled, locked, lockKnown) }
    .filter { !it.ongoing && !it.groupSummary && it.isMessage && it.canReply && !it.secret }
    .filter { now - it.postedAt <= REPLY_MAX_AGE_MILLIS }
    .filter { !it.lastFromOwner && (groups || !it.group) }
    .filter { item -> dismissed[item.key]?.let { it >= item.postedAt } != true }
    .filter { it.lastText == null || !looksLikeCode(it.lastText) }
    .maxByOrNull { it.postedAt }
    ?.let { ReplyTarget(it.key, it.postedAt) }
