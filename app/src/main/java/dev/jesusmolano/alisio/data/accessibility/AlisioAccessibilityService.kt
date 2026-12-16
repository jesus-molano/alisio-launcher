package dev.jesusmolano.alisio.data.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import dev.jesusmolano.alisio.AlisioApp
import dev.jesusmolano.alisio.AppLockGateActivity
import dev.jesusmolano.alisio.data.lock.AppLock

/**
 * Servicio de accesibilidad mínimo y opcional (§5.8). Además de bloquear la pantalla y bajar las
 * notificaciones (`performGlobalAction`), escucha solo cambios de ventana (`TYPE_WINDOW_STATE_CHANGED`,
 * sin leer el contenido) para volver a exigir huella al entrar desde Recientes en una app protegida.
 */
class AlisioAccessibilityService : AccessibilityService() {
    private val actions: GlobalActions
        get() = (application as AlisioApp).container.globalActions

    private val appLock: AppLock
        get() = (application as AlisioApp).container.appLock

    private var screenReceiver: BroadcastReceiver? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        actions.onServiceConnected(this)
        registerScreenReceiver()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        // Al minimizar/cerrar un panel o ventana en One UI llegan avisos de desaparición o popups transitorios.
        val paneFlags =
            AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_DISAPPEARED or
                AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_TITLE
        if ((event.contentChangeTypes and paneFlags) != 0) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString().orEmpty()
        if (
            cls == Toast::class.java.name ||
            cls.contains("InputMethod", ignoreCase = true) ||
            cls.contains("PopupWindow", ignoreCase = true) ||
            cls.contains("Snackbar", ignoreCase = true)
        ) {
            return
        }

        val gate = appLock.onForegroundWindow(pkg, currentImePackage()) ?: return
        runCatching { startActivity(AppLockGateActivity.intent(this, gate.packageName, gate.label)) }
            .onFailure { appLock.clearGate(gate.packageName) }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterScreenReceiver()
        actions.onServiceGone(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        unregisterScreenReceiver()
        actions.onServiceGone(this)
        super.onDestroy()
    }

    private fun registerScreenReceiver() {
        if (screenReceiver != null) return
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    when (intent?.action) {
                        Intent.ACTION_SCREEN_OFF -> appLock.onScreenOff()

                        Intent.ACTION_USER_PRESENT -> {
                            val gate = appLock.onUserPresent() ?: return
                            runCatching {
                                startActivity(
                                    AppLockGateActivity.intent(
                                        this@AlisioAccessibilityService,
                                        gate.packageName,
                                        gate.label
                                    )
                                )
                            }.onFailure { appLock.clearGate(gate.packageName) }
                        }
                    }
                }
            }
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        screenReceiver = receiver
    }

    private fun unregisterScreenReceiver() {
        val current = screenReceiver ?: return
        screenReceiver = null
        runCatching { unregisterReceiver(current) }
    }

    private fun currentImePackage(): String? {
        val ime = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: return null
        return ComponentName.unflattenFromString(ime)?.packageName
    }
}
