package dev.jesusmolano.alisio.feature.search

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.net.toUri
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.agenda.begin
import dev.jesusmolano.alisio.core.agenda.end
import dev.jesusmolano.alisio.core.ai.imageTarget
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.clip.detectClip
import dev.jesusmolano.alisio.core.extras.ClockCommand
import dev.jesusmolano.alisio.core.media.MusicSearchTarget
import dev.jesusmolano.alisio.core.media.searchUrl
import dev.jesusmolano.alisio.data.settings.SystemSetting
import dev.jesusmolano.alisio.feature.people.waMe
import java.io.IOException
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "Outbound"

/** Nombre de una app instalada, o `null` si no lo está. Sirve para saber si el asistente elegido existe. */
internal fun Context.appLabel(packageName: String): String? = try {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
} catch (_: PackageManager.NameNotFoundException) {
    null
}

/**
 * Comparte el texto con el asistente de IA elegido en los ajustes; con el texto vacío solo abre la
 * app. Como todas las salidas de la barra (§5.3), devuelve `false` si nadie atiende el intent.
 */
internal fun Context.askAssistant(packageName: String, text: String): Boolean {
    val launch = packageManager.getLaunchIntentForPackage(packageName)
    if (text.isBlank()) return launch != null && open(launch)
    val share =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .setPackage(packageName)
            .putExtra(Intent.EXTRA_TEXT, text)
    // Si la app no acepta texto compartido, al menos se abre.
    return open(share) || (launch != null && open(launch))
}

/**
 * Busca en la web con la app elegida en los ajustes, o con la del sistema si [packageName] es `null`.
 * Un navegador que no atiende `ACTION_WEB_SEARCH` recibe la búsqueda como dirección de Google.
 */
internal fun Context.searchWeb(packageName: String?, text: String): Boolean {
    if (packageName == null) return open(webSearch(text))
    return open(webSearch(text).setPackage(packageName)) ||
        // Lo escrito va en la URI: con `secret`, para que un fallo no lo lleve al registro.
        open(Intent(Intent.ACTION_VIEW, googleSearch(text)).setPackage(packageName), secret = true) ||
        // La app elegida ya no está: se usa la del sistema.
        open(webSearch(text))
}

private fun webSearch(text: String) = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text)

private fun googleSearch(text: String): Uri = "https://www.google.com/search?q=${Uri.encode(text)}".toUri()

/**
 * Busca en Play Store; si no hay quien abra `market://`, en la web de Play. Lo escrito va en la URI:
 * con `secret`.
 */
internal fun Context.searchPlayStore(text: String): Boolean {
    val query = Uri.encode(text)
    return open(Intent(Intent.ACTION_VIEW, "market://search?q=$query&c=apps".toUri()), secret = true) ||
        open(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/search?q=$query&c=apps".toUri()), secret = true)
}

/** La ficha de una app en Play Store, para instalar la que falta tras cargar una copia. */
internal fun Context.openPlayStoreApp(packageName: String): Boolean {
    val id = Uri.encode(packageName)
    return open(Intent(Intent.ACTION_VIEW, "market://details?id=$id".toUri())) ||
        open(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$id".toUri()))
}

/** Abre el ajuste; si este teléfono no atiende su acción, prueba la de respaldo ([SystemSetting.fallback]). */
internal fun Context.openSetting(setting: SystemSetting): Boolean =
    open(Intent(setting.action)) || setting.fallback?.let { open(Intent(it)) } == true

internal fun Context.copyToClipboard(text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
}

/** App que puede hacer la búsqueda web: su paquete y su nombre. */
internal class WebSearchApp(val packageName: String, val label: String)

/** Las que atienden `ACTION_WEB_SEARCH` y los navegadores. Necesita esos intents en `<queries>`. */
internal fun Context.webSearchApps(): List<WebSearchApp> {
    val intents =
        listOf(
            Intent(Intent.ACTION_WEB_SEARCH),
            Intent(Intent.ACTION_VIEW, "https://example.com".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        )
    return intents
        .flatMap { packageManager.queryIntentActivities(it, PackageManager.MATCH_ALL) }
        .map { it.activityInfo.packageName }
        .distinct()
        .mapNotNull { packageName -> appLabel(packageName)?.let { WebSearchApp(packageName, it) } }
        .sortedBy { it.label.lowercase() }
}

/**
 * Le pide al reloj una alarma o un temporizador, sin pasar por su pantalla. Necesita el permiso
 * `SET_ALARM`; sin él o sin una app de reloj que lo atienda, devuelve `false`.
 */
internal fun Context.setClock(command: ClockCommand): Boolean = when (command) {
    is ClockCommand.Alarm -> setAlarm(command.hour, command.minute, label = null)

    is ClockCommand.Timer ->
        open(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, command.seconds)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        )
}

/**
 * Alarma a esa hora, con [label] como su nombre en el reloj (`EXTRA_MESSAGE`). La etiqueta es texto
 * del usuario: con ella el intent no se escribe en el registro.
 * [skipUi] en `false` abre la pantalla del reloj en lugar de ponerla en silencio. Lo usa todo lo que
 * no enseña antes la hora exacta (lo que lee Gemini Nano, las notas), para que el dueño vea qué se
 * programa antes de guardarlo.
 */
internal fun Context.setAlarm(hour: Int, minute: Int, label: String?, skipUi: Boolean = true): Boolean {
    val intent =
        Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, skipUi)
    if (label != null) intent.putExtra(AlarmClock.EXTRA_MESSAGE, label)
    return open(intent, secret = label != null)
}

/**
 * Abre el editor de eventos del calendario ya relleno. No necesita permiso: el editor es la
 * confirmación y quien guarda. El título va con `secret`, para que no llegue al registro. Devuelve
 * `false` si ninguna app atiende `ACTION_INSERT` (un calendario que solo sincroniza).
 */
internal fun Context.insertEvent(event: AgendaCommand.Event, zone: ZoneId): Boolean {
    val intent =
        Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, event.title)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin(zone).toInstant().toEpochMilli())
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end(zone).toInstant().toEpochMilli())
            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, event.time == null)
    return open(intent, secret = true)
}

// El tipo de lo que se pide en `MEDIA_PLAY_FROM_SEARCH`: cualquier cosa (canción, artista, álbum),
// lo que la propia app decida que encaja mejor.
private const val ANY_MEDIA_FOCUS = "vnd.android.cursor.item/*"

private fun playFromSearchIntent(packageName: String, query: String) =
    Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
        .putExtra(SearchManager.QUERY, query)
        .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, ANY_MEDIA_FOCUS)
        .setPackage(packageName)

/**
 * Si [packageName] sabe poner directamente lo que se le pide (`MEDIA_PLAY_FROM_SEARCH`). No hace
 * falta un `<queries>` para este intent: la app ya es visible por su icono de inicio, y la
 * visibilidad es por paquete (docs/PLAN.md §11).
 */
internal fun Context.supportsPlayFromSearch(packageName: String): Boolean =
    packageManager.queryIntentActivities(playFromSearchIntent(packageName, ""), 0).isNotEmpty()

/**
 * Pide a la app de música que busque [query] y lo ponga. La consulta es texto del usuario: el intent
 * no se escribe en el registro.
 */
internal fun Context.playFromSearch(packageName: String, query: String): Boolean =
    open(playFromSearchIntent(packageName, query), secret = true)

/**
 * Abre la búsqueda de [query] en la app de [target] por su dirección web ([searchUrl]); si la app no
 * la atiende, la misma dirección en el navegador. Las dos llevan la consulta en la URI: con `secret`.
 */
internal fun Context.searchMusicIn(target: MusicSearchTarget, packageName: String, query: String): Boolean {
    val uri = searchUrl(target, query).toUri()
    return open(Intent(Intent.ACTION_VIEW, uri).setPackage(packageName), secret = true) ||
        open(Intent(Intent.ACTION_VIEW, uri), secret = true)
}

/** La app de calendario, sin más. La usan la barra y lo que tienes hoy del Inicio. */
internal fun Context.openCalendar(): Boolean =
    open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))

/**
 * La acción de lo que había en el portapapeles: abrir el enlace, escribir el correo, seguir el envío,
 * marcar el teléfono, ver el mapa o preguntar a [assistantPackage] por el texto. Todas llevan lo
 * copiado en el intent (en la URI o como texto): con `secret`, para que no llegue al registro.
 */
internal fun Context.openClip(content: ClipContent, assistantPackage: String): Boolean {
    val intent =
        when (content) {
            is ClipContent.Url -> Intent(Intent.ACTION_VIEW, content.url.toUri())

            is ClipContent.Email -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", content.address, null))

            is ClipContent.Tracking -> Intent(Intent.ACTION_VIEW, content.url.toUri())

            // El marcador y no la llamada: un número copiado se revisa antes de llamar.
            is ClipContent.Phone -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", content.number, null))

            is ClipContent.Address -> Intent(Intent.ACTION_VIEW, "geo:0,0?q=${Uri.encode(content.text)}".toUri())

            is ClipContent.LongText -> return askAssistant(assistantPackage, content.text)

            // Una frase corta solo se arregla con Nano en la barra (ClipTools): no sale a otra app.
            is ClipContent.Sentence -> return false
        }
    return open(intent, secret = true)
}

/** Abre la app de SMS con [number] puesto, sin texto: el mensaje se escribe y se envía allí. Con `secret`. */
internal fun Context.messageNumber(number: String): Boolean =
    open(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)), secret = true)

/**
 * Abre la app de Contactos con un contacto nuevo que ya lleva [number]: el dueño pone el nombre y
 * guarda allí. No necesita permiso de escritura. El número va en un extra: con `secret`.
 */
internal fun Context.addContact(number: String): Boolean = open(
    Intent(ContactsContract.Intents.Insert.ACTION)
        .setType(ContactsContract.RawContacts.CONTENT_TYPE)
        .putExtra(ContactsContract.Intents.Insert.PHONE, number),
    secret = true
)

/**
 * Abre la ruta hasta [destination] (el lugar de un evento, tal como se escribió). La dirección de
 * indicaciones de Maps la abre la app de Google Maps ya en modo ruta y, sin ella, el navegador; si
 * nadie la atiende, el mapa por `geo:` con la búsqueda del sitio. Lleva el lugar en la URI: con `secret`.
 */
internal fun Context.openRoute(destination: String): Boolean {
    val directions = "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(destination)}".toUri()
    return open(Intent(Intent.ACTION_VIEW, directions), secret = true) ||
        open(Intent(Intent.ACTION_VIEW, "geo:0,0?q=${Uri.encode(destination)}".toUri()), secret = true)
}

/**
 * Abre en WhatsApp el chat con [digits], las cifras con prefijo de país que da `internationalDigits`.
 * Lleva el número en la URI: con `secret`.
 */
internal fun Context.openWhatsAppChat(digits: String): Boolean = open(waMe(digits), secret = true)

/**
 * El país del teléfono en ISO de dos letras, para poner el prefijo a un número copiado sin él: el de
 * la SIM y, sin SIM, el del idioma. Ninguno de los dos pide permiso.
 */
internal fun Context.phoneCountryIso(): String? {
    val sim = getSystemService(TelephonyManager::class.java)?.simCountryIso?.takeIf { it.isNotBlank() }
    return sim ?: Locale.getDefault().country.takeIf { it.isNotBlank() }
}

// Las apps que guardan contraseñas marcan así lo que copian (constante de Android 13,
// `ClipDescription.EXTRA_IS_SENSITIVE`; en Android 12 nadie la pone y no estorba).
private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"

/**
 * El texto del portapapeles, para que [detectClip] lo mire fuera del hilo principal. Android avisa
 * al usuario en cada lectura, así que solo se llama al abrir la barra; y antes mira la descripción,
 * que no avisa, para no leer imágenes ni contraseñas. El texto no se guarda ni se registra.
 */
internal fun Context.clipboardText(): String? = try {
    val clipboard = getSystemService(ClipboardManager::class.java)
    val description = clipboard.primaryClipDescription
    val readable =
        description != null &&
            description.hasMimeType("text/*") &&
            description.extras?.getBoolean(EXTRA_IS_SENSITIVE) != true
    val text = if (readable) clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text else null
    text?.toString()
} catch (_: RuntimeException) {
    // Si el sistema niega la lectura (SecurityException), la barra se abre sin esa acción.
    null
}

/**
 * La clave de la copia de texto que guarda el portapapeles (la hora en que se copió), mirando solo la
 * descripción: no dispara el aviso de Android, así que el Inicio puede llamarla cada vez que recupera
 * el foco y leer el texto ([clipboardText]) solo con una copia nueva. `null` sin texto legible o con lo
 * marcado como sensible (una contraseña).
 */
internal fun Context.clipboardTextKey(): String? = try {
    getSystemService(ClipboardManager::class.java).primaryClipDescription
        ?.takeIf { it.hasMimeType("text/*") && it.extras?.getBoolean(EXTRA_IS_SENSITIVE) != true }
        ?.let { "txt:${it.timestamp}" }
} catch (_: RuntimeException) {
    null
}

/**
 * Cuándo se copió lo que hay en el portapapeles (`ClipDescription.getTimestamp`), mirando solo la
 * descripción. Va en el reloj de pared: compararla con `System.currentTimeMillis`, no con
 * `SystemClock.elapsedRealtime` (en el S26 da una hora de 2026, no el tiempo desde el arranque).
 * `null` si no se puede saber.
 */
internal fun Context.clipboardCopiedAt(): Long? = try {
    getSystemService(ClipboardManager::class.java).primaryClipDescription?.timestamp
} catch (_: RuntimeException) {
    null
}

/**
 * Una imagen en el portapapeles, conocida solo por su descripción: ni sus píxeles ni su dirección.
 *
 * @param key distingue esta copia de la siguiente (la hora en que se copió) sin leerla: es la clave de
 *   la memoria de respuestas de Gemini, para que tocar otra vez el mismo chip no la lea de nuevo.
 */
internal data class ClipImage(val key: String)

private fun ClipDescription.isReadableImage(): Boolean =
    hasMimeType("image/*") && extras?.getBoolean(EXTRA_IS_SENSITIVE) != true

// La hora en que se copió: cambia con cada copia y se lee sin abrir lo copiado.
private fun ClipDescription.imageKey(): String = "img:$timestamp"

/**
 * Si lo copiado es una imagen, mirando solo la descripción: no dispara el aviso de Android «Alisio ha
 * pegado…», así que puede llamarse al abrir la barra. Las imágenes marcadas como sensibles no cuentan.
 */
internal fun Context.clipboardImage(): ClipImage? = try {
    val description = getSystemService(ClipboardManager::class.java).primaryClipDescription
    if (description != null && description.isReadableImage()) ClipImage(description.imageKey()) else null
} catch (_: RuntimeException) {
    null
}

/**
 * Lee la imagen copiada (su `ClipData`, con la dirección en el primer elemento). Android avisa al
 * usuario de esta lectura, así que solo se llama al tocar «Describir» o «Sacar el texto». El `ClipData`
 * sirve también para devolver la imagen al portapapeles con Deshacer ([restoreClip]). `null` si ya no
 * está la imagen de [image] (se ha copiado otra cosa desde que se abrió la barra) o el sistema niega
 * la lectura: así la respuesta nunca es de una imagen distinta de la que guarda su clave.
 */
internal fun Context.readClipboardImage(image: ClipImage): ClipData? = try {
    val clipboard = getSystemService(ClipboardManager::class.java)
    val description = clipboard.primaryClipDescription
    if (description != null && description.isReadableImage() && description.imageKey() == image.key) {
        clipboard.primaryClip?.takeIf { it.itemCount > 0 && it.getItemAt(0).uri != null }
    } else {
        null
    }
} catch (_: RuntimeException) {
    null
}

/**
 * Decodifica [uri] reducida para que su lado mayor no pase de `IMAGE_MAX_SIDE` ([imageTarget]), fuera
 * del hilo principal y en memoria normal: Nano lee los píxeles, y un bitmap de hardware no se puede
 * leer. `null` si no se puede abrir; al registro va solo el tipo del error, no la dirección.
 */
internal suspend fun Context.decodeClipImage(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
            val (width, height) = imageTarget(info.size.width, info.size.height)
            decoder.setTargetSize(width, height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } catch (e: IOException) {
        Log.w(TAG, "No se ha podido leer la imagen copiada: ${e.javaClass.simpleName}")
        null
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se ha podido leer la imagen copiada: ${e.javaClass.simpleName}")
        null
    }
}

/**
 * Vuelve a poner [clip] en el portapapeles (Deshacer tras copiar lo leído de una imagen). Android puede
 * negarlo si la dirección de la imagen era de otra app y su permiso ya ha caducado: devuelve `false`.
 */
internal fun Context.restoreClip(clip: ClipData): Boolean = try {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    true
} catch (e: RuntimeException) {
    Log.w(TAG, "No se ha podido devolver lo copiado: ${e.javaClass.simpleName}")
    false
}

/** @param secret el intent lleva algo del usuario (lo copiado): no se escribe en el registro. */
private fun Context.open(intent: Intent, secret: Boolean = false): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: RuntimeException) {
    // ActivityNotFoundException o SecurityException: en este teléfono no hay quien lo abra.
    if (secret) {
        // El mensaje de la excepción también lleva el intent entero: solo se apunta su tipo.
        Log.w(TAG, "No se ha podido abrir ${intent.action}: ${e.javaClass.simpleName}")
    } else {
        Log.w(TAG, "No se ha podido abrir $intent", e)
    }
    false
}
