package dev.jesusmolano.alisio.data.net

import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val HTTP_TIMEOUT_MILLIS = 8_000

/**
 * Pide [url] y devuelve el cuerpo como texto; `null` sin red, con un código que no es 2xx o si la
 * conexión se corta. Solo lo que lleva la URL sale del teléfono: ni cabeceras propias ni cookies
 * (docs/PLAN.md §7). La comparten el tiempo, las divisas y los sitios cercanos; [tag] y [service] solo
 * van al registro. [timeoutMillis] vale para conectar y para leer.
 */
suspend fun httpGetText(url: String, tag: String, service: String, timeoutMillis: Int = HTTP_TIMEOUT_MILLIS): String? =
    withContext(Dispatchers.IO) {
        val connection =
            try {
                URL(url).openConnection() as HttpURLConnection
            } catch (e: IOException) {
                Log.w(tag, "No se ha podido preparar la petición", e)
                return@withContext null
            }
        try {
            connection.connectTimeout = timeoutMillis
            connection.readTimeout = timeoutMillis
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode !in 200..299) {
                Log.w(tag, "$service ha respondido ${connection.responseCode}")
                null
            } else {
                connection.inputStream.bufferedReader().use { it.readText() }
            }
        } catch (e: IOException) {
            // Sin red, o la red se corta a mitad: quien llama se queda con lo guardado.
            Log.i(tag, "Sin respuesta de $service: ${e.message}")
            null
        } finally {
            connection.disconnect()
        }
    }
