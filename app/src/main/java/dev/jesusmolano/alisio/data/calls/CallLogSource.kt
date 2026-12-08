package dev.jesusmolano.alisio.data.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.util.Log
import androidx.core.net.toUri
import dev.jesusmolano.alisio.core.now.CALL_BACK_WINDOW_MILLIS
import dev.jesusmolano.alisio.core.now.CallKind
import dev.jesusmolano.alisio.core.now.CallRecord
import dev.jesusmolano.alisio.core.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "CallLogSource"

/**
 * Las llamadas de las últimas horas, para «Devolver la llamada» de Ahora.
 *
 * @param calls las llamadas, ya traducidas a [CallRecord].
 * @param names el nombre que el registro guardó para cada contacto (por su clave): sirve cuando no
 *   hay permiso de contactos para leerlo de la agenda.
 */
class RecentCalls(val calls: List<CallRecord>, val names: Map<String, String>)

/**
 * El registro de llamadas, leído solo cuando el Inicio vuelve a verse ([refresh]) y solo con
 * «Devolver llamadas» encendida y el permiso `READ_CALL_LOG`. No escucha cambios ni guarda nada: lo
 * leído vive en memoria y se pisa en la siguiente lectura.
 *
 * @param wanted si la regla está encendida; apagada, [recent] queda vacío.
 */
class CallLogSource(
    context: Context,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val wanted: StateFlow<Boolean>
) {
    private val appContext = context.applicationContext

    private val _granted = MutableStateFlow(hasPermission())
    val granted: StateFlow<Boolean> = _granted.asStateFlow()

    private val _recent = MutableStateFlow(RecentCalls(emptyList(), emptyMap()))
    val recent: StateFlow<RecentCalls> = _recent.asStateFlow()

    private var reading: Job? = null

    init {
        // Los ajustes viven en la misma actividad que el Inicio: al volver de ellos no hay `onResume` que
        // llame a [refresh]. Apagar la regla borra al momento las llamadas de memoria (y su placa), y
        // encenderla las lee ya. Solo los cambios: la primera lectura es la de volver al Inicio.
        scope.launch {
            wanted.drop(1).collect { on ->
                if (on) refresh() else _recent.value = RecentCalls(emptyList(), emptyMap())
            }
        }
    }

    fun onPermissionChanged() {
        _granted.value = hasPermission()
    }

    /**
     * El Inicio vuelve a verse: relee las llamadas de las últimas horas si la regla lo pide. Devuelve
     * la lectura en curso, para que Ahora pueda esperarla; `null` si no lee nada.
     */
    fun refresh(): Job? {
        onPermissionChanged()
        if (!wanted.value || !_granted.value) {
            _recent.value = RecentCalls(emptyList(), emptyMap())
            return null
        }
        reading?.takeIf { it.isActive }?.let { return it }
        val job = scope.launch { _recent.value = withContext(Dispatchers.IO) { read(clock.now()) } }
        reading = job
        return job
    }

    private fun read(now: Long): RecentCalls {
        val calls = ArrayList<CallRecord>()
        val names = HashMap<String, String>()
        try {
            appContext.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                PROJECTION,
                "${CallLog.Calls.DATE} >= ?",
                arrayOf((now - CALL_BACK_WINDOW_MILLIS).toString()),
                "${CallLog.Calls.DATE} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val key = lookupKey(cursor.getString(COLUMN_LOOKUP_URI))
                    cursor.getString(COLUMN_NAME)?.takeIf(String::isNotBlank)?.let { name ->
                        if (key != null) names[key] = name
                    }
                    calls +=
                        CallRecord(
                            number = cursor.getString(COLUMN_NUMBER).orEmpty(),
                            contactKey = key,
                            kind = kindOf(cursor.getInt(COLUMN_TYPE)),
                            at = cursor.getLong(COLUMN_DATE)
                        )
                }
            }
        } catch (e: RuntimeException) {
            // SecurityException si se retira el permiso a medias, o un proveedor que responde mal.
            Log.w(TAG, "No se ha podido leer el registro de llamadas", e)
        }
        return RecentCalls(calls, names)
    }

    /**
     * La clave del contacto sale de la dirección que el registro guardó al recibir la llamada
     * (`content://com.android.contacts/contacts/lookup/<clave>/<id>`). Sin ella el número no estaba
     * en la agenda.
     */
    private fun lookupKey(uri: String?): String? {
        val segments = uri?.toUri()?.pathSegments ?: return null
        val index = segments.indexOf(LOOKUP_SEGMENT)
        return segments.getOrNull(index + 1)?.takeIf { index >= 0 && it.isNotBlank() }
    }

    private fun kindOf(type: Int): CallKind = when (type) {
        CallLog.Calls.INCOMING_TYPE -> CallKind.INCOMING
        CallLog.Calls.OUTGOING_TYPE -> CallKind.OUTGOING
        CallLog.Calls.MISSED_TYPE -> CallKind.MISSED
        CallLog.Calls.REJECTED_TYPE -> CallKind.REJECTED
        else -> CallKind.OTHER
    }

    private fun hasPermission(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val LOOKUP_SEGMENT = "lookup"

        val PROJECTION =
            arrayOf(
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.CACHED_LOOKUP_URI,
                CallLog.Calls.CACHED_NAME
            )
        const val COLUMN_NUMBER = 0
        const val COLUMN_TYPE = 1
        const val COLUMN_DATE = 2
        const val COLUMN_LOOKUP_URI = 3
        const val COLUMN_NAME = 4
    }
}
