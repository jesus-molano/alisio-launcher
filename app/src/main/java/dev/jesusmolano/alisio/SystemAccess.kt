package dev.jesusmolano.alisio

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.feature.settings.AccessibilityNotice
import dev.jesusmolano.alisio.feature.settings.SettingsAccess
import dev.jesusmolano.alisio.ui.components.wallpaperImageAccessIntent

// Cómo pide Alisio un permiso o un acceso: unos van por el diálogo de permisos (PermissionRequests)
// y otros por una pantalla del sistema (las extensiones de abajo); settingsAccess junta los dos.

// Menos que lo que tarda nadie en responder a un diálogo de permisos.
private const val NO_DIALOG_MILLIS = 350L

/**
 * Los permisos que se piden con el diálogo del sistema. Registra sus selectores al construirse: tiene
 * que ser un inicializador de propiedad de [MainActivity], antes que [SystemPickers], para que el
 * orden de registro (y con él la entrega de resultados tras rehacer la actividad) no cambie.
 */
internal class PermissionRequests(private val activity: MainActivity) {
    private var contactsAskedAt = 0L
    private var contactsRequestPending = false
    private var bluetoothAskedAt = 0L
    private var bluetoothRequestPending = false

    // Se pidió ser el inicio y el diálogo del sistema se cerró sin darlo: se avisa con «Reintentar».
    var homeRoleDeclined by mutableStateOf(false)

    // Concedido, onResume lo recoge (onHomeRoleGranted). Rechazado, onResume no avisa, porque solo
    // avisa cuando antes se era el inicio: el aviso sale de aquí.
    private val requestHomeRole =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (!activity.holdsHomeRole()) homeRoleDeclined = true
        }

    private val requestContacts =
        activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            contactsRequestPending = false
            val contacts = (activity.application as AlisioApp).container.contacts
            contacts.onPermissionChanged()
            // Denegado para siempre, el sistema responde al instante y sin diálogo: el único camino
            // que queda es la ficha de la app, y se abre para que el botón no parezca roto.
            val answeredWithoutDialog = SystemClock.uptimeMillis() - contactsAskedAt < NO_DIALOG_MILLIS
            if (!contacts.granted.value && answeredWithoutDialog) activity.openAppDetails()
        }

    private val requestBluetooth =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            bluetoothRequestPending = false
            val bluetooth = (activity.application as AlisioApp).container.bluetoothAudio
            bluetooth.onPermissionChanged()
            // Como en los contactos: denegado para siempre no hay diálogo, y se abre la ficha de la app.
            val answeredWithoutDialog = SystemClock.uptimeMillis() - bluetoothAskedAt < NO_DIALOG_MILLIS
            if (!bluetooth.granted.value && answeredWithoutDialog) activity.openAppDetails()
        }

    // Calendario y ubicación aproximada, para la línea bajo la hora. Como en los contactos: denegado
    // para siempre no hay diálogo, y se abre la ficha de la app para que el botón no parezca roto.
    private var glanceAskedAt = 0L
    private var glanceRequestPending = false
    private val requestGlancePermission =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            glanceRequestPending = false
            (activity.application as AlisioApp).container.glance.refresh()
            val answeredWithoutDialog = SystemClock.uptimeMillis() - glanceAskedAt < NO_DIALOG_MILLIS
            if (!granted && answeredWithoutDialog) activity.openAppDetails()
        }

    // Los permisos de las reglas de Ahora que se piden al encender su interruptor (ubicación, registro
    // de llamadas). Basta con que se conceda uno de los pedidos: la ubicación se pide precisa y
    // aproximada a la vez, y el sistema deja elegir. Lo de después se pierde si la actividad se rehace
    // con el diálogo abierto: el interruptor queda apagado y otro toque lo vuelve a pedir.
    private var nowAskedAt = 0L
    private var nowRequestPending = false
    private var onNowGranted: (() -> Unit)? = null
    private val requestNowPermissions =
        activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            nowRequestPending = false
            val container = (activity.application as AlisioApp).container
            container.places.onPermissionChanged()
            container.callLog.onPermissionChanged()
            container.glance.refresh()
            val then = onNowGranted
            onNowGranted = null
            // Lo que ya estaba concedido cuenta: negar el paso a precisa no apaga lo que va con la aproximada.
            if (result.keys.any { activity.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
                then?.invoke()
            } else if (SystemClock.uptimeMillis() - nowAskedAt < NO_DIALOG_MILLIS) {
                // Denegado para siempre: sin diálogo, solo queda la ficha de la app.
                activity.openAppDetails()
            }
        }

    private var microphoneAskedAt = 0L
    private var microphonePending = false
    private var onMicrophoneGranted: (() -> Unit)? = null
    private val requestMicrophone =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            microphonePending = false
            val then = onMicrophoneGranted
            onMicrophoneGranted = null
            if (granted) {
                then?.invoke()
            } else if (SystemClock.uptimeMillis() - microphoneAskedAt < NO_DIALOG_MILLIS) {
                activity.openAppDetails()
            }
        }

    /** Leer la agenda y, si se concede, llamar sin pasar por el marcador. Se piden juntos. */
    fun askContacts() {
        // Un segundo toque con la petición en curso la cancelaría con un resultado vacío al instante,
        // que se confundiría con un permiso denegado para siempre.
        if (contactsRequestPending) return
        contactsRequestPending = true
        contactsAskedAt = SystemClock.uptimeMillis()
        requestContacts.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE))
    }

    /** Dispositivos cercanos: solo para saber qué audio Bluetooth está conectado (regla de Ahora). */
    fun askBluetooth() {
        // Igual que en [askContacts]: un segundo toque no debe parecer un «denegado para siempre».
        if (bluetoothRequestPending) return
        bluetoothRequestPending = true
        bluetoothAskedAt = SystemClock.uptimeMillis()
        requestBluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }

    /** Calendario o ubicación aproximada, uno cada vez: cada uno lo pide su pieza de la línea. */
    fun askGlancePermission(permission: String) {
        // Igual que en [askContacts]: un segundo toque no debe parecer un «denegado para siempre».
        if (glanceRequestPending) return
        glanceRequestPending = true
        glanceAskedAt = SystemClock.uptimeMillis()
        requestGlancePermission.launch(permission)
    }

    /**
     * Pide [permissions] para una regla de Ahora y, si después hay alguno concedido, hace [onGranted]
     * (encender su interruptor). Solo se salta el diálogo si ya están todos: con la aproximada
     * concedida para el tiempo, pedir también la precisa deja al sistema ofrecer «cambiar a precisa»;
     * sin ella, «Sitios cercanos» nunca daría nombres ni distancia.
     */
    fun askNowPermissions(permissions: Array<String>, onGranted: () -> Unit) {
        if (permissions.all { activity.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            onGranted()
            return
        }
        // Igual que en [askContacts]: un segundo toque no debe parecer un «denegado para siempre».
        if (nowRequestPending) return
        nowRequestPending = true
        nowAskedAt = SystemClock.uptimeMillis()
        onNowGranted = onGranted
        requestNowPermissions.launch(permissions)
    }

    /** Pide el permiso del micrófono para dictado en vivo y ejecuta [onGranted] si se concede. */
    fun askMicrophone(onGranted: () -> Unit) {
        if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            onGranted()
            return
        }
        if (microphonePending) return
        microphonePending = true
        microphoneAskedAt = SystemClock.uptimeMillis()
        onMicrophoneGranted = onGranted
        requestMicrophone.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun requestHomeRole() {
        val roleManager = activity.getSystemService(RoleManager::class.java)
        try {
            if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
            } else {
                activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            }
        } catch (_: ActivityNotFoundException) {
            activity.startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}

/**
 * Los permisos y accesos de Alisio, con qué pedir cada uno: lo usan los ajustes y la bienvenida.
 *
 * @param onAccessibilityNotice abre el aviso que se lee antes de activar el servicio de accesibilidad.
 */
@Composable
internal fun MainActivity.settingsAccess(
    accessibilityEnabled: Boolean,
    onAccessibilityNotice: () -> Unit
): SettingsAccess {
    val container = (application as AlisioApp).container
    val contactsGranted by container.contacts.granted.collectAsStateWithLifecycle()
    val bluetoothGranted by container.bluetoothAudio.granted.collectAsStateWithLifecycle()
    val bluetoothConnected by container.bluetoothAudio.connected.collectAsStateWithLifecycle()
    val notificationsGranted by container.notificationAccess.granted.collectAsStateWithLifecycle()
    val usageGranted by homeViewModel.usageGranted.collectAsStateWithLifecycle()
    val calendarGranted by container.glance.calendarGranted.collectAsStateWithLifecycle()
    val locationGranted by container.glance.locationGranted.collectAsStateWithLifecycle()
    val placeGranted by container.places.granted.collectAsStateWithLifecycle()
    val preciseGranted by container.places.precise.collectAsStateWithLifecycle()
    val callLogGranted by container.callLog.granted.collectAsStateWithLifecycle()
    return SettingsAccess(
        homeRole = isDefaultHome,
        onHomeRole = { if (isDefaultHome) openHomeSettings() else permissions.requestHomeRole() },
        contacts = contactsGranted,
        onContacts = { if (contactsGranted) openAppDetails() else permissions.askContacts() },
        calendar = calendarGranted,
        onCalendar = {
            if (calendarGranted) {
                openAppDetails()
            } else {
                permissions.askGlancePermission(Manifest.permission.READ_CALENDAR)
            }
        },
        location = locationGranted,
        onLocation = {
            if (locationGranted) {
                openAppDetails()
            } else {
                permissions.askGlancePermission(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        },
        bluetooth = bluetoothGranted,
        bluetoothDevice = bluetoothConnected?.name,
        onBluetooth = { if (bluetoothGranted) openAppDetails() else permissions.askBluetooth() },
        notifications = notificationsGranted,
        onNotifications = this::openNotificationAccess,
        usage = usageGranted,
        onUsage = this::openUsageAccess,
        accessibility = accessibilityEnabled,
        // Activado, el aviso ya se leyó: se va directo a donde se desactiva.
        onAccessibility = {
            val stalled = container.globalActions.stalled()
            if (accessibilityEnabled || stalled) openAccessibilitySettings() else onAccessibilityNotice()
        },
        writeSettings = writeSettingsGranted,
        onWriteSettings = { openSystemScreen(container.phoneControls.writeSettingsIntent()) },
        doNotDisturb = dndGranted,
        onDoNotDisturb = { openSystemScreen(container.phoneControls.dndAccessIntent()) },
        wallpaperImage = wallpaperImageGranted,
        onWallpaperImage = { openSystemScreen(wallpaperImageAccessIntent(this)) },
        placeLocation = placeGranted,
        preciseLocation = preciseGranted,
        onPlaceLocation = { onGranted ->
            permissions.askNowPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                onGranted
            )
        },
        callLog = callLogGranted,
        onCallLog = { onGranted ->
            permissions.askNowPermissions(arrayOf(Manifest.permission.READ_CALL_LOG), onGranted)
        },
        onAppDetails = this::openAppDetails
    )
}

/** Una pantalla del sistema donde se concede algo; si este sistema no la tiene, la ficha de Alisio. */
internal fun MainActivity.openSystemScreen(intent: Intent) {
    leavingForSystemSettings = true
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        openAppDetails()
    }
}

/** La ficha de Alisio en los ajustes del sistema: ahí se retiran los permisos. */
internal fun MainActivity.openAppDetails() {
    leavingForSystemSettings = true
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
}

/**
 * El acceso a notificaciones no se pide con un diálogo: se da en una pantalla del sistema. Se abre
 * directamente la de Alisio y, si este sistema no la tiene, la lista de todas las apps.
 */
internal fun MainActivity.openNotificationAccess() {
    leavingForSystemSettings = true
    val component = (application as AlisioApp).container.notificationAccess.component
    val detail =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
    try {
        startActivity(detail)
    } catch (_: ActivityNotFoundException) {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            openAppDetails()
        }
    }
}

/**
 * El acceso a uso tampoco se pide con un diálogo. Se intenta abrir la pantalla de Alisio dentro
 * de «Acceso a datos de uso»; el sistema que no admite ir a una app concreta abre la lista.
 */
internal fun MainActivity.openUsageAccess() {
    leavingForSystemSettings = true
    try {
        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, "package:$packageName".toUri()))
    } catch (_: ActivityNotFoundException) {
        try {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            openAppDetails()
        }
    }
}

/**
 * El servicio de accesibilidad solo se activa en los ajustes del sistema, y siempre después del
 * aviso propio ([AccessibilityNotice]). No hay pantalla de una app concreta: se abre la lista.
 */
internal fun MainActivity.openAccessibilitySettings() {
    leavingForSystemSettings = true
    try {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        openAppDetails()
    }
}

internal fun MainActivity.holdsHomeRole(): Boolean =
    getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

/** Donde se cambia de app de inicio una vez que Alisio ya lo es. */
internal fun MainActivity.openHomeSettings() {
    leavingForSystemSettings = true
    try {
        startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        openAppDetails()
    }
}
