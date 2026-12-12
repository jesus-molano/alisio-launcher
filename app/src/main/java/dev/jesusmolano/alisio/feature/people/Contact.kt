package dev.jesusmolano.alisio.feature.people

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.ContactsContract
import android.util.Log
import androidx.core.net.toUri
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.contacts.whatsappMimeType

private const val TAG = "Contact"
const val WHATSAPP_PACKAGE = "com.whatsapp"

/**
 * Si el canal abre WhatsApp. Quien llama a [contact] lo pasa entonces por la puerta de las apps
 * (`LaunchPause.open`): con WhatsApp oculta y el candado encendido, pide la huella como abrirla.
 */
internal val Channel.opensWhatsApp: Boolean
    get() = this == Channel.WHATSAPP_CHAT || this == Channel.WHATSAPP_CALL || this == Channel.WHATSAPP_VIDEO

/** El nombre de la pausa si WhatsApp no está entre las apps leídas: es una marca, no se traduce. */
internal const val WHATSAPP_FALLBACK_LABEL = "WhatsApp"

/** WhatsApp del perfil principal, donde se abren los intents de [contact]; `null` si no está. */
internal fun whatsappApp(apps: List<AppEntry>?): AppEntry? = apps?.firstOrNull {
    it.component.packageName == WHATSAPP_PACKAGE && it.user == Process.myUserHandle()
}

/**
 * Contacta con la persona por ese canal (§5.4). Devuelve `false` si no hay quien atienda el intent.
 *
 * - Llamada: marca directamente con el permiso `CALL_PHONE`; sin él, o si [direct] es `false`,
 *   abre el marcador con el número puesto.
 * - WhatsApp: abre la fila que WhatsApp dejó en el contacto. Si no hay fila de chat, usa `wa.me`.
 *
 * @param text el mensaje ya escrito (una orden de la barra). El SMS lo lleva en `sms_body`. WhatsApp
 *   solo lo lleva con `wa.me` (sin fila de chat, [carriesText]): la fila del contacto abre el chat vacío.
 */
internal fun Context.contact(person: Person, channel: Channel, direct: Boolean = true, text: String? = null): Boolean {
    val phone = person.phone
    return when (channel) {
        Channel.CALL -> {
            if (phone == null) return false
            val canCall =
                direct && checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
            start(Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
        }

        Channel.SMS -> {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", phone ?: return false, null))
            if (!text.isNullOrBlank()) intent.putExtra(SMS_BODY, text)
            start(intent)
        }

        Channel.WHATSAPP_CHAT, Channel.WHATSAPP_CALL, Channel.WHATSAPP_VIDEO -> {
            // Con texto y sin fila de chat, `wa.me` lo lleva; con fila, el chat se abre vacío (la barra lo avisa).
            val withText = channel == Channel.WHATSAPP_CHAT && !text.isNullOrBlank() && person.carriesText(channel)
            if (withText && phone != null) return start(waMe(phone, text))
            val row = person.whatsappRows[channel]
            val opened =
                row != null &&
                    start(
                        Intent(Intent.ACTION_VIEW)
                            .setDataAndType(
                                Uri.withAppendedPath(ContactsContract.Data.CONTENT_URI, row.toString()),
                                whatsappMimeType(channel)
                            )
                            .setPackage(WHATSAPP_PACKAGE)
                    )
            opened || (channel == Channel.WHATSAPP_CHAT && phone != null && start(waMe(phone)))
        }
    }
}

/** Abre la ficha de la persona en la app de Contactos: ahí están sus datos y se edita. */
internal fun Context.openContact(person: Person): Boolean = start(
    Intent(
        Intent.ACTION_VIEW,
        Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_LOOKUP_URI, person.lookupKey)
    )
)

/**
 * Comparte la persona como vCard con el selector del sistema. Va la URI del proveedor de Contactos
 * con permiso de lectura de un solo uso, no los datos: la app que la recibe lee la ficha entera.
 */
internal fun Context.shareContact(person: Person, title: String): Boolean {
    val vcard = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_VCARD_URI, person.lookupKey)
    val send =
        Intent(Intent.ACTION_SEND)
            .setType(ContactsContract.Contacts.CONTENT_VCARD_TYPE)
            .putExtra(Intent.EXTRA_STREAM, vcard)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // Con ClipData el selector pasa el permiso a la app elegida; solo con el extra podría no hacerlo.
    send.clipData = ClipData.newRawUri(null, vcard)
    return start(Intent.createChooser(send, title))
}

/**
 * Si [contact] lleva el texto del mensaje por ese canal. El SMS siempre. El chat de WhatsApp solo sin
 * fila de chat en el contacto, porque esa fila no admite texto y entonces el chat se abre vacío.
 */
internal fun Person.carriesText(channel: Channel): Boolean = when (channel) {
    Channel.SMS -> true
    Channel.WHATSAPP_CHAT -> whatsappRows[Channel.WHATSAPP_CHAT] == null
    else -> false
}

/**
 * `wa.me` solo admite cifras; un número guardado sin prefijo de país puede no encontrar el chat.
 * Con [text], WhatsApp abre el chat con el mensaje escrito, sin enviarlo.
 */
internal fun waMe(phone: String, text: String? = null): Intent {
    val base = "https://wa.me/${phone.filter(Char::isDigit)}"
    val uri = if (text.isNullOrBlank()) base else "$base?text=${Uri.encode(text)}"
    return Intent(Intent.ACTION_VIEW, uri.toUri()).setPackage(WHATSAPP_PACKAGE)
}

/** El extra que las apps de SMS leen como cuerpo del mensaje con `smsto:`; no tiene constante pública. */
private const val SMS_BODY = "sms_body"

private fun Context.start(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: RuntimeException) {
    // ActivityNotFoundException o SecurityException: no hay quien lo abra o falta el permiso.
    Log.w(TAG, "No se ha podido contactar: ${intent.action}", e)
    false
}
