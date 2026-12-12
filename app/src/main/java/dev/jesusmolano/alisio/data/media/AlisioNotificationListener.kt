package dev.jesusmolano.alisio.data.media

import android.app.Notification
import android.app.RemoteInput
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.UserHandle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import dev.jesusmolano.alisio.AlisioApp
import dev.jesusmolano.alisio.core.ai.ChatLine
import dev.jesusmolano.alisio.core.ai.REPLY_PROMPT_MESSAGES
import dev.jesusmolano.alisio.core.lock.LockTarget
import dev.jesusmolano.alisio.core.notify.DigestSignals
import dev.jesusmolano.alisio.core.notify.MessageSignals
import dev.jesusmolano.alisio.core.notify.NotificationFacts
import dev.jesusmolano.alisio.core.notify.countsAsUnread
import dev.jesusmolano.alisio.core.notify.digestItems
import dev.jesusmolano.alisio.core.notify.isGroupConversation
import dev.jesusmolano.alisio.core.notify.looksLikeCode
import dev.jesusmolano.alisio.core.notify.mayReadMessages
import dev.jesusmolano.alisio.core.notify.replyCandidate
import dev.jesusmolano.alisio.core.notify.unreadByPackage
import dev.jesusmolano.alisio.core.now.LiveSignals
import dev.jesusmolano.alisio.core.now.chooseLive

/**
 * La única pieza de Alisio que el sistema mantiene viva (§5): la enlaza él mientras el usuario tenga
 * concedido el acceso a notificaciones. Sirve para dos cosas: contar las notificaciones sin leer de
 * cada app y dar derecho a leer las sesiones multimedia ([MediaSessions]).
 *
 * Privacidad: de cada notificación solo se guarda, en memoria, de qué paquete es y de qué clase
 * ([NotificationFacts]) y, si cuenta hacia abajo, a qué hora acaba (el icono vivo del reloj). Su
 * contenido no se lee, no se guarda y no se escribe en el registro. Hay dos excepciones, las dos
 * apagadas de serie y solo en memoria:
 * - «En curso»: de lo que está en curso, el título y el texto corto que la placa de Ahora enseña.
 * - «Respuestas rápidas»: de los mensajes, quién escribe, el último texto y las respuestas que dan
 *   la app y Android. Solo al volver al Inicio o, con Alisio a la vista, al llegar un mensaje; nunca
 *   de las apps excluidas ni de las que protege el candado (`mayReadMessages`). Con «Sugerir con
 *   Gemini» encendido, del mensaje elegido también los últimos mensajes, que solo lee Gemini Nano en
 *   el teléfono.
 * - «Resumen de avisos»: de lo pendiente, la app, el título y el texto corto, para el renglón bajo la
 *   hora. Solo con Alisio a la vista y con las mismas exclusiones (`digestItems`); con «Resumir con
 *   Gemini», eso mismo lo lee Gemini Nano en el teléfono.
 */
class AlisioNotificationListener : NotificationListenerService() {
    // Por clave de notificación: así cada aviso cuesta una entrada del mapa, en vez de pedirle al
    // sistema la lista entera (con sus textos e imágenes) cada vez que llega o se va una.
    private val active = HashMap<String, NotificationFacts>()

    private val access: NotificationAccess
        get() = (application as AlisioApp).container.notificationAccess

    override fun onListenerConnected() {
        access.refresh()
        active.clear()
        countdowns.clear()
        try {
            activeNotifications?.forEach {
                active[it.key] = it.facts()
                it.countdownEnd()?.let { end -> countdowns[it.key] = it.packageName to end }
            }
        } catch (e: RuntimeException) {
            // El acceso puede retirarse entre el enlace y esta lectura: se empieza sin recuento.
            Log.w(TAG, "No se han podido leer las notificaciones activas", e)
        }
        access.liveScanner = ::scanLive
        access.messageScanner = ::scanMessages
        access.digestScanner = ::scanDigest
        publish()
        scanLive()
        scanMessages()
        scanDigest()
    }

    // «En curso» encendido en los ajustes; apagado no se mira el texto de ninguna notificación.
    private val liveEnabled: Boolean
        get() = (application as AlisioApp).container.settings.prefs.value?.liveNow == true

    /**
     * Busca algo en curso entre las notificaciones activas (docs/IDEAS.md §2.7). Solo se recorre la
     * lista cuando llega o se va un aviso que podría serlo, no con cada mensaje de chat.
     */
    private fun scanLive() {
        if (!liveEnabled) {
            access.setLive(null)
            return
        }
        val notifications =
            try {
                activeNotifications.orEmpty().filter { it.packageName != packageName }
            } catch (e: RuntimeException) {
                Log.w(TAG, "No se han podido leer las notificaciones en curso", e)
                return
            }
        access.setLive(chooseLive(notifications) { it.liveSignals() }?.toLive())
    }

    private fun StatusBarNotification.liveSignals(): LiveSignals {
        val extras = notification.extras
        val promoted =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
                notification.flags and Notification.FLAG_PROMOTED_ONGOING != 0
        return LiveSignals(
            key = key,
            packageName = packageName,
            ongoing = isOngoing,
            promoted = promoted,
            category = notification.category,
            hasProgress =
                (extras?.getInt(Notification.EXTRA_PROGRESS_MAX) ?: 0) > 0 ||
                    extras?.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE) == true,
            usesChronometer = extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) == true,
            isMedia = facts().media,
            postedAt = postTime
        )
    }

    private fun StatusBarNotification.toLive(): LiveNow? {
        val extras = notification.extras ?: return null
        val title = (extras.getCharSequence(Notification.EXTRA_TITLE) ?: return null).toString()
        val countdown =
            extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) &&
                extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        return LiveNow(
            key = key,
            packageName = packageName,
            title = title,
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() },
            countdownTo = notification.`when`.takeIf { countdown },
            open = notification.contentIntent,
            user = user
        )
    }

    // Lo que podría ser algo en curso: así un chat que escribe cada segundo no recorre la lista entera.
    private fun StatusBarNotification.mayBeLive(): Boolean = isOngoing || access.live.value?.key == key

    override fun onListenerDisconnected() {
        active.clear()
        access.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        active[sbn.key] = sbn.facts()
        val end = sbn.countdownEnd()
        if (end != null) countdowns[sbn.key] = sbn.packageName to end else countdowns.remove(sbn.key)
        publish()
        if (sbn.mayBeLive()) scanLive()
        if (sbn.mayBeMessage()) scanMessages()
        if (sbn.mayChangeDigest()) scanDigest()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val counted = active.remove(sbn.key)?.countsAsUnread() == true
        countdowns.remove(sbn.key)
        publish()
        if (sbn.mayBeLive()) scanLive()
        // Contestado o retirado desde otro sitio: la placa no puede seguir ofreciendo responder.
        if (access.message.value?.key == sbn.key) scanMessages()
        // Leído o retirado: el resumen no puede seguir nombrándolo. Fuera de la vista basta con olvidarlo.
        if (counted) {
            if (access.messagesWatched) scanDigest() else access.setDigest(null)
        }
    }

    // Con Alisio a la vista, un aviso que cuenta como sin leer cambia el resumen; fuera de ella no se lee
    // nada, y onResume vuelve a leer al volver.
    private fun StatusBarNotification.mayChangeDigest(): Boolean = access.messagesWatched && facts().countsAsUnread()

    // El nombre de cada app, por paquete: el resumen agrupa por él y no cambia mientras el servicio vive.
    private val labels = HashMap<String, String>()

    // Por LauncherApps y con el perfil del aviso: una app solo del perfil de trabajo no está en el
    // PackageManager del principal y saldría con el nombre del paquete.
    private fun appLabel(pkg: String, user: UserHandle): String = labels.getOrPut("$pkg@${user.hashCode()}") {
        try {
            val info = getSystemService(LauncherApps::class.java).getApplicationInfo(pkg, 0, user)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        } catch (_: SecurityException) {
            // Un perfil que no es del dueño (o ya no existe): no hay nombre que leer.
            pkg
        }
    }

    /**
     * Lee los avisos pendientes para el resumen bajo la hora. Con la opción apagada o con Alisio fuera
     * de la vista no lee nada. Primero descarta las apps excluidas y las del candado, sin mirar su
     * texto; del resto lee el título y el texto corto, que se quedan en memoria ([digestItems]).
     */
    private fun scanDigest() {
        val prefs = container.settings.prefs.value
        if (prefs == null || !prefs.notificationDigest || !access.messagesWatched) {
            access.setDigest(null)
            return
        }
        val notifications =
            try {
                activeNotifications.orEmpty()
            } catch (e: RuntimeException) {
                Log.w(TAG, "No se han podido leer los avisos", e)
                return
            }
        val lock = container.appLock.state.value
        val excluded = prefs.notificationAiExcluded
        val read =
            notifications.mapNotNull { sbn ->
                if (sbn.packageName == packageName) return@mapNotNull null
                val facts = sbn.facts()
                if (!facts.countsAsUnread()) return@mapNotNull null
                val target = container.appLock.target(sbn.packageName, sbn.user)
                if (!mayReadMessages(target, excluded, lock.enabled, lock.locked, lock.known)) return@mapNotNull null
                sbn.digestSignals(target, facts)
            }
        // La conversación de la placa de respuesta ya se ve entera: el resumen no la repite.
        val shown = access.message.value?.key
        access.setDigest(
            digestItems(read, excluded, lock.enabled, lock.locked, lock.known, shown).takeUnless {
                it.isEmpty
            }
        )
    }

    private fun StatusBarNotification.digestSignals(target: LockTarget, facts: NotificationFacts): DigestSignals {
        val n = notification
        val extras = n.extras
        val style =
            if (n.category == Notification.CATEGORY_MESSAGE ||
                extras?.getString(Notification.EXTRA_TEMPLATE) == Notification.MessagingStyle::class.java.name
            ) {
                NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
            } else {
                null
            }
        val isMessage = style != null || n.category == Notification.CATEGORY_MESSAGE
        val last = style?.messages?.lastOrNull()
        // En un grupo, el nombre del grupo; en un chat, quién escribe; si no, el título del aviso.
        val title =
            (if (style?.isGroupConversation == true) style.conversationTitle else last?.person?.name)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = (last?.text ?: extras?.getCharSequence(Notification.EXTRA_TEXT))?.toString()
        return DigestSignals(
            key = key,
            target = target,
            appLabel = appLabel(packageName, user),
            title = title?.takeIf { it.isNotBlank() },
            text = text?.takeIf { it.isNotBlank() },
            postedAt = postTime,
            facts = facts,
            isMessage = isMessage,
            secret = n.visibility == Notification.VISIBILITY_SECRET
        )
    }

    private val container
        get() = (application as AlisioApp).container

    /**
     * Busca un mensaje al que ofrecer respuesta (respuestas rápidas). Con la opción apagada no lee
     * nada. Primero descarta las apps excluidas y las del candado, sin mirar su texto; del resto
     * solo lee los mensajes con acción de responder, y lo leído se queda en memoria.
     */
    private fun scanMessages() {
        val prefs = container.settings.prefs.value
        // Con Alisio fuera de la vista no se lee nada (al enlazarse tras reiniciar, por ejemplo): la
        // placa no se ve, y onResume vuelve a leer al volver.
        if (prefs == null || !prefs.quickRepliesOn() || !access.messagesWatched) {
            access.setMessage(null)
            return
        }
        val notifications =
            try {
                activeNotifications.orEmpty()
            } catch (e: RuntimeException) {
                Log.w(TAG, "No se han podido leer los mensajes", e)
                return
            }
        val ranking =
            try {
                currentRanking
            } catch (_: RuntimeException) {
                null
            }
        val lock = container.appLock.state.value
        val excluded = prefs.notificationAiExcluded
        val read =
            notifications.mapNotNull { sbn ->
                if (sbn.packageName == packageName) return@mapNotNull null
                val target = container.appLock.target(sbn.packageName, sbn.user)
                if (!mayReadMessages(target, excluded, lock.enabled, lock.locked, lock.known)) return@mapNotNull null
                sbn.readMessage(target.userSerial, ranking)
            }
        val chosen =
            replyCandidate(
                read.map { it.signals },
                System.currentTimeMillis(),
                excluded,
                lock.enabled,
                lock.locked,
                lock.known,
                access.hiddenMessages(),
                prefs.quickRepliesGroups
            )
        // Los mensajes de antes solo se leen del elegido y solo si Gemini va a sugerir respuestas.
        access.setMessage(
            chosen?.let { target ->
                read.first { it.signals.key == target.key }.toPending(target.replies, prefs.quickRepliesNano())
            }
        )
    }

    /**
     * Lo que podría cambiar la placa del mensaje: el mismo aviso puesto al día o, con Alisio a la
     * vista, un mensaje nuevo. Así no se lee nada con cada aviso mientras el dueño está en otra app.
     */
    private fun StatusBarNotification.mayBeMessage(): Boolean {
        if (access.message.value?.key == key) return true
        if (!access.messagesWatched) return false
        return notification.category == Notification.CATEGORY_MESSAGE ||
            notification.extras?.getString(Notification.EXTRA_TEMPLATE) == Notification.MessagingStyle::class.java.name
    }

    /** Un mensaje leído, con lo que hace falta para enseñarlo y contestarlo si sale elegido. */
    private class ReadMessage(
        val signals: MessageSignals,
        val sbn: StatusBarNotification,
        val title: String,
        val avatar: IconCompat?,
        val reply: ReplyAction,
        val style: NotificationCompat.MessagingStyle?,
        // La entrada admite texto libre: solo entonces cabe una respuesta escrita por Gemini.
        val freeForm: Boolean
    )

    private fun StatusBarNotification.readMessage(userSerial: Long, ranking: RankingMap?): ReadMessage? {
        val n = notification
        if (isOngoing || n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        if (style == null && n.category != Notification.CATEGORY_MESSAGE) return null
        val (action, input) = n.replyAction() ?: return null
        val extras = n.extras
        val last = style?.messages?.lastOrNull()
        val sender = last?.person?.name?.toString()
        val owner = style?.user
        val lastFromOwner = last != null && last.isFromOwner(owner)
        val group = isGroupConversation(style?.isGroupConversation)
        val title =
            (if (style?.isGroupConversation == true) style.conversationTitle else sender)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: return null
        val text = (last?.text ?: extras?.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.takeIf {
            it.isNotBlank()
        }
        val smartReplies =
            ranking?.let { map ->
                val entry = Ranking()
                if (map.getRanking(key, entry)) entry.smartReplies.map { it.toString() } else null
            }.orEmpty()
        val signals =
            MessageSignals(
                key = key,
                packageName = packageName,
                userSerial = userSerial,
                postedAt = postTime,
                group = group,
                lastFromOwner = lastFromOwner,
                secret = n.visibility == Notification.VISIBILITY_SECRET,
                lastText = text,
                choices = action.remoteInputs.flatMap { it.choices.orEmpty().map(CharSequence::toString) },
                smartReplies = smartReplies
            )
        return ReadMessage(
            signals = signals,
            sbn = this,
            title = title,
            avatar = last?.person?.icon.takeUnless { group },
            reply = ReplyAction(action.actionIntent, action.remoteInputs, input.resultKey),
            style = style,
            freeForm = input.allowFreeFormInput
        )
    }

    // En MessagingStyle, un mensaje sin remitente es del dueño; algunas apps ponen al dueño a mano.
    private fun NotificationCompat.MessagingStyle.Message.isFromOwner(owner: Person?): Boolean {
        val sender = person?.name?.toString()
        return person == null ||
            (owner?.key != null && person?.key == owner.key) ||
            (sender != null && sender == owner?.name?.toString())
    }

    /**
     * Los últimos mensajes de la conversación para Gemini (G4k), con quién los escribió. Sin
     * `MessagingStyle`, el último texto con el título como remitente. Vacía si la entrada no admite
     * texto libre: la app solo aceptaría sus respuestas fijas.
     */
    private fun ReadMessage.conversation(): List<ChatLine> {
        if (!freeForm) return emptyList()
        val owner = style?.user
        val lines =
            style?.messages.orEmpty().takeLast(REPLY_PROMPT_MESSAGES).mapNotNull { message ->
                val text = message.text?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                // Un código de un mensaje anterior no llega a Nano: podría devolverlo en un chip.
                if (looksLikeCode(text)) return@mapNotNull null
                val fromOwner = message.isFromOwner(owner)
                ChatLine(if (fromOwner) null else message.person?.name?.toString(), text, fromOwner)
            }
        if (lines.isNotEmpty()) return lines
        return listOfNotNull(signals.lastText?.let { ChatLine(title, it) })
    }

    /**
     * La acción de responder y la entrada que se rellena: la marcada como respuesta o, si no, la
     * primera con texto libre o respuestas fijas. Algunas apps solo la ponen para el reloj.
     */
    private fun Notification.replyAction(): Pair<Notification.Action, RemoteInput>? {
        val actions = actions.orEmpty().toList() + Notification.WearableExtender(this).actions
        val usable =
            actions.filter { action ->
                action.actionIntent != null &&
                    action.remoteInputs.orEmpty().any { it.allowFreeFormInput || !it.choices.isNullOrEmpty() }
            }
        val action =
            usable.firstOrNull { it.semanticAction == Notification.Action.SEMANTIC_ACTION_REPLY }
                ?: usable.firstOrNull()
                ?: return null
        val inputs = action.remoteInputs
        val input = inputs.firstOrNull { it.allowFreeFormInput } ?: inputs.first { !it.choices.isNullOrEmpty() }
        return action to input
    }

    private fun ReadMessage.toPending(replies: List<String>, withConversation: Boolean): PendingMessage =
        PendingMessage(
            key = signals.key,
            packageName = signals.packageName,
            title = title,
            text = signals.lastText,
            avatar = avatar?.loadedBitmap(),
            postedAt = signals.postedAt,
            replies = replies,
            reply = reply,
            open = sbn.notification.contentIntent,
            user = sbn.user,
            conversation = if (withConversation) conversation() else emptyList()
        )

    /**
     * La foto del remitente si ya viene cargada en la notificación. Una que va por URI se dejaría
     * leer de disco en el hilo principal: entonces la placa lleva el icono de la app.
     */
    private fun IconCompat.loadedBitmap(): Bitmap? = try {
        if (type == IconCompat.TYPE_BITMAP || type == IconCompat.TYPE_ADAPTIVE_BITMAP) {
            loadDrawable(this@AlisioNotificationListener)?.toBitmap(AVATAR_PX, AVATAR_PX)
        } else {
            null
        }
    } catch (_: RuntimeException) {
        null
    }

    // Por clave de notificación: el paquete y la hora a la que acaba su cuenta atrás.
    private val countdowns = HashMap<String, Pair<String, Long>>()

    private fun publish() {
        access.setUnread(unreadByPackage(active.values))
        // La que acabe antes de cada app: es la que el icono del reloj enseña.
        access.setTimers(
            countdowns.values.groupBy({ it.first }, { it.second }).mapValues { (_, ends) -> ends.min() }
        )
    }

    /**
     * Cuándo acaba la cuenta atrás que enseña la notificación, si cuenta hacia abajo y aún no ha
     * acabado. No lee ningún texto: solo dos marcas y su hora.
     */
    private fun StatusBarNotification.countdownEnd(): Long? {
        val extras = notification.extras ?: return null
        val countdown =
            extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) &&
                extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        return notification.`when`.takeIf { countdown && it > System.currentTimeMillis() }
    }

    private fun StatusBarNotification.facts(): NotificationFacts {
        val flags = notification.flags
        return NotificationFacts(
            packageName = packageName,
            ongoing = isOngoing,
            foregroundService = flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
            groupSummary = flags and Notification.FLAG_GROUP_SUMMARY != 0,
            media =
                notification.category == Notification.CATEGORY_TRANSPORT ||
                    notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
        )
    }

    private companion object {
        const val TAG = "NotificationListener"

        // La foto del remitente, de sobra para el hueco de 44 dp de la placa.
        const val AVATAR_PX = 144
    }
}
