package dev.jesusmolano.alisio.data.media

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.os.UserHandle
import dev.jesusmolano.alisio.core.ai.ChatLine
import dev.jesusmolano.alisio.core.ai.ReplyKey
import dev.jesusmolano.alisio.core.notify.Digest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Algo en curso para la placa de Ahora: un viaje, un temporizador, un pedido.
 *
 * @param countdownTo fin de la cuenta atrás (hora del reloj), si la notificación cuenta hacia abajo.
 * @param open lo que abre la notificación al tocarla; `null` si no abre nada.
 * @param user el perfil de la app que la publica: el candado distingue un clon de la app principal.
 */
class LiveNow(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String?,
    val countdownTo: Long?,
    val open: PendingIntent?,
    val user: UserHandle? = null
)

/**
 * Cómo contestar a un mensaje sin abrir su app: la acción de responder de la notificación y la
 * entrada de texto que hay que rellenar. Solo vive en memoria; nunca va a Room ni al registro.
 */
class ReplyAction(val intent: PendingIntent, val inputs: Array<android.app.RemoteInput>, val resultKey: String)

/**
 * Un mensaje sin contestar para la placa de Ahora, con las respuestas que se ofrecen (respuestas
 * rápidas, docs/PLAN.md §8, G4j). Se lee solo con la opción encendida y solo vive en memoria.
 *
 * @param title quién escribe, o el nombre del grupo.
 * @param avatar la foto del remitente si la notificación la trae ya cargada; si no, el icono de la app.
 * @param postedAt la hora del aviso: ocultarlo vale hasta que llegue uno más nuevo.
 * @param replies las respuestas de la app o de Android, ya limpias; vacía si no hay ninguna.
 * @param open lo que abre la conversación al tocar la placa; `null` si no abre nada.
 * @param user el perfil de la app: el candado distingue un clon de la app principal.
 * @param conversation los últimos mensajes, para que Gemini Nano sugiera respuestas (G4k). Vacía si
 *   «Sugerir con Gemini» está apagado: entonces no se lee más que el último texto.
 */
class PendingMessage(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String?,
    val avatar: Bitmap?,
    val postedAt: Long,
    val replies: List<String>,
    val reply: ReplyAction,
    val open: PendingIntent?,
    val user: UserHandle?,
    val conversation: List<ChatLine> = emptyList()
) {
    /** A qué mensaje se sugieren respuestas: un mensaje nuevo en la conversación pide otras. */
    val replyKey: ReplyKey get() = ReplyKey(key, postedAt, text.hashCode())
}

/**
 * El acceso a notificaciones (§7) y lo que da para los puntos de no leído: cuántas notificaciones sin
 * leer tiene cada paquete. Solo el recuento, y solo en memoria; lo rellena [AlisioNotificationListener].
 *
 * Sin el acceso, que se concede en los ajustes del sistema, no hay recuento ni reproductor.
 */
class NotificationAccess(context: Context) {
    private val appContext = context.applicationContext
    private val notificationManager = appContext.getSystemService(NotificationManager::class.java)

    /** El servicio de escucha: también identifica a Alisio al pedir las sesiones multimedia. */
    val component = ComponentName(appContext, AlisioNotificationListener::class.java)

    private val _granted = MutableStateFlow(isGranted())
    val granted: StateFlow<Boolean> = _granted.asStateFlow()

    private val _unread = MutableStateFlow<Map<String, Int>>(emptyMap())

    /** Notificaciones sin leer por paquete. Vacío sin acceso o mientras el sistema no enlaza el servicio. */
    val unread: StateFlow<Map<String, Int>> = _unread.asStateFlow()

    /** El acceso se da y se quita fuera de Alisio: se vuelve a mirar al volver al Inicio. */
    fun refresh() {
        val granted = isGranted()
        _granted.value = granted
        // Al retirar el acceso el servicio no siempre avisa: los puntos no pueden quedarse puestos.
        if (!granted) {
            _unread.value = emptyMap()
            // Tampoco el resumen: diría avisos que Alisio ya no tiene derecho a leer.
            _digest.value = null
        }
    }

    internal fun setUnread(counts: Map<String, Int>) {
        _unread.value = counts
    }

    private val _live = MutableStateFlow<LiveNow?>(null)

    /**
     * Lo que está en curso ahora (docs/IDEAS.md §2.7), o `null`. Solo se lee con «En curso» encendido
     * en los ajustes; apagado, el servicio no mira el texto de ninguna notificación.
     */
    val live: StateFlow<LiveNow?> = _live.asStateFlow()

    // Lo pone el servicio mientras está enlazado: vuelve a mirar las notificaciones activas.
    internal var liveScanner: (() -> Unit)? = null

    internal fun setLive(value: LiveNow?) {
        _live.value = value
    }

    private val _timers = MutableStateFlow<Map<String, Long>>(emptyMap())

    /**
     * Cuándo acaba cada cuenta atrás en curso, por paquete (el temporizador del reloj), para el icono
     * vivo del dock. De la notificación solo se mira que cuente hacia abajo y su hora de fin.
     */
    val timers: StateFlow<Map<String, Long>> = _timers.asStateFlow()

    internal fun setTimers(value: Map<String, Long>) {
        _timers.value = value
    }

    /** Al encender «En curso» o al volver al Inicio: lo que ya estaba en curso sale sin esperar a otro aviso. */
    fun refreshLive() {
        liveScanner?.invoke()
    }

    private val _message = MutableStateFlow<PendingMessage?>(null)

    /**
     * El mensaje al que ofrecer respuesta, o `null`. Solo se lee con «Respuestas rápidas» encendido;
     * apagado, el servicio no mira el texto de ningún mensaje.
     */
    val message: StateFlow<PendingMessage?> = _message.asStateFlow()

    // Lo pone el servicio mientras está enlazado: vuelve a leer los mensajes activos.
    internal var messageScanner: (() -> Unit)? = null

    internal fun setMessage(value: PendingMessage?) {
        _message.value = value
    }

    /**
     * Si Alisio está a la vista (de `onResume` a `onStop`). Solo entonces se leen los mensajes, y un
     * mensaje nuevo pone la placa al día sin esperar a otra vuelta al Inicio. Fuera de Alisio no se
     * lee nada: el texto solo hace falta para la placa a la vista.
     */
    @Volatile
    internal var messagesWatched: Boolean = false

    // Por clave, la hora del aviso ocultado (con la X o mientras corre el plazo de un envío). Solo en
    // memoria: ocultar es cosa del momento, y un mensaje más nuevo vuelve a salir.
    private val hiddenMessages = HashMap<String, Long>()

    internal fun hiddenMessages(): Map<String, Long> = synchronized(hiddenMessages) { HashMap(hiddenMessages) }

    /** Oculta ese mensaje hasta que llegue otro más nuevo de la misma conversación. */
    fun hideMessage(key: String, postedAt: Long) {
        synchronized(hiddenMessages) { hiddenMessages[key] = postedAt }
        if (_message.value?.key == key) _message.value = null
        refreshMessages()
    }

    /** Lo devuelve a la placa: se ha deshecho un envío. */
    fun unhideMessage(key: String) {
        synchronized(hiddenMessages) { hiddenMessages.remove(key) }
        refreshMessages()
    }

    /** Al volver al Inicio o al cambiar la opción: lee otra vez los mensajes activos. */
    fun refreshMessages() {
        val scanner = messageScanner
        if (scanner != null) scanner() else _message.value = null
    }

    private val _digest = MutableStateFlow<Digest?>(null)

    /**
     * Los avisos pendientes agrupados para el resumen bajo la hora (docs/PLAN.md §8, G4n), o `null`.
     * Solo se leen con «Resumen de avisos» encendido y con Alisio a la vista; apagado, el servicio no
     * mira el texto de ningún aviso para esto.
     */
    val digest: StateFlow<Digest?> = _digest.asStateFlow()

    // Lo pone el servicio mientras está enlazado: vuelve a leer los avisos activos para el resumen.
    internal var digestScanner: (() -> Unit)? = null

    internal fun setDigest(value: Digest?) {
        _digest.value = value
    }

    /** Al volver al Inicio o al cambiar la opción: lee otra vez los avisos para el resumen. */
    fun refreshDigest() {
        val scanner = digestScanner
        if (scanner != null) scanner() else _digest.value = null
    }

    internal fun onListenerDisconnected() {
        _unread.value = emptyMap()
        _live.value = null
        _timers.value = emptyMap()
        _message.value = null
        _digest.value = null
        liveScanner = null
        messageScanner = null
        digestScanner = null
        refresh()
    }

    private fun isGranted(): Boolean = notificationManager.isNotificationListenerAccessGranted(component)
}
