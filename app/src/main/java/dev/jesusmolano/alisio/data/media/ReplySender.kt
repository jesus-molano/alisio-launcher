package dev.jesusmolano.alisio.data.media

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Envía una respuesta rápida por la acción de responder de la notificación, como si se escribiera
 * desde ella, tras un plazo para deshacer. Enviar no tiene vuelta atrás: el plazo es lo único que
 * lo deshace. Corre en el ámbito de la app, no en el de la pantalla: si el dueño sale del Inicio
 * durante el plazo, se envía al vencer (decisión D5 del dueño).
 *
 * Nada va a disco ni al registro: ni el texto ni a quién.
 */
class ReplySender(context: Context, private val scope: CoroutineScope) {
    private val appContext = context.applicationContext

    private class Pending(val message: PendingMessage, val text: String, val job: Job)

    private var pending: Pending? = null

    private val _failures = Channel<PendingMessage>(Channel.BUFFERED)

    /**
     * Los envíos que no han salido (la app ya no acepta esa respuesta). Se guardan hasta que alguien
     * los recoge: el aviso puede llegar con el Inicio ya fuera de la vista.
     */
    val failures: Flow<PendingMessage> = _failures.receiveAsFlow()

    /**
     * Envía [text] a [message] dentro de [delayMillis]. Si había otro esperando, sale ya: su barra
     * de deshacer la sustituye la nueva, así que ya no se podría deshacer.
     */
    fun schedule(message: PendingMessage, text: String, delayMillis: Long) {
        flush()
        lateinit var entry: Pending
        val job =
            scope.launch {
                delay(delayMillis)
                if (pending === entry) pending = null
                deliver(message, text)
            }
        entry = Pending(message, text, job)
        pending = entry
    }

    /** «Deshacer»: no se envía. Devuelve el mensaje que esperaba, o `null` si ya había salido. */
    fun cancel(): PendingMessage? {
        val current = pending ?: return null
        pending = null
        current.job.cancel()
        return current.message
    }

    /**
     * Lo que esperaba sale ahora, sin esperar al plazo. Con [only], solo si lo que espera es ese
     * mensaje: la barra de un envío ya sustituido no debe adelantar el siguiente.
     */
    fun flush(only: PendingMessage? = null) {
        val current = pending ?: return
        if (only != null && current.message !== only) return
        pending = null
        current.job.cancel()
        deliver(current.message, current.text)
    }

    private fun deliver(message: PendingMessage, text: String) {
        if (!send(message.reply, text)) _failures.trySend(message)
    }

    /**
     * Rellena la entrada de texto de la acción y la lanza. Se marca como respuesta elegida
     * (`SOURCE_CHOICE`), no escrita: es lo que es, y algunas apps lo tratan distinto.
     */
    private fun send(reply: ReplyAction, text: String): Boolean {
        val intent = Intent()
        RemoteInput.addResultsToIntent(
            reply.inputs,
            intent,
            Bundle().apply { putCharSequence(reply.resultKey, text) }
        )
        RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_CHOICE)
        return try {
            reply.intent.send(appContext, 0, intent)
            true
        } catch (e: PendingIntent.CanceledException) {
            // Solo el fallo: ni el texto ni el destinatario van al registro.
            Log.w(TAG, "La acción de responder ya no existe", e)
            false
        }
    }

    private companion object {
        const val TAG = "ReplySender"
    }
}
