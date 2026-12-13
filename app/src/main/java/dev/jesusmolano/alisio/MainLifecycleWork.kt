package dev.jesusmolano.alisio

import android.content.Intent
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock
import android.view.Choreographer
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import dev.jesusmolano.alisio.data.lock.AppLock
import dev.jesusmolano.alisio.data.lock.UnlockRequest
import dev.jesusmolano.alisio.ui.components.canReadWallpaperImage

// Lo que hace MainActivity en cada evento del ciclo de vida. Cada override llama a su función después
// de `super`, así que el orden super → trabajo no cambia.

/** Al volver al Inicio: refresca lo que pudo cambiar fuera (permisos, accesos, papel de inicio). */
internal fun MainActivity.refreshOnResume() {
    TouchTrace.returned("onResume")
    val workStart = SystemClock.uptimeMillis()
    homeViewModel.refreshNow()
    // El permiso de contactos también se puede cambiar desde los ajustes del sistema.
    (application as AlisioApp).container.contacts.onPermissionChanged()
    (application as AlisioApp).container.bluetoothAudio.onPermissionChanged()
    // El acceso a notificaciones se concede en los ajustes del sistema: al volver ya puede estar.
    (application as AlisioApp).container.notificationAccess.refresh()
    (application as AlisioApp).container.mediaSessions.refresh()
    // Lo que está en curso, por si «En curso» se encendió o algo empezó mientras Alisio no se veía.
    (application as AlisioApp).container.notificationAccess.refreshLive()
    // El último mensaje sin contestar, solo con «Respuestas rápidas» encendido (las respuestas de la
    // app o de Android; las de Gemini van aparte, abajo). Mientras se ve Alisio, un mensaje nuevo también.
    (application as AlisioApp).container.notificationAccess.messagesWatched = true
    (application as AlisioApp).container.notificationAccess.refreshMessages()
    // Lo mismo con el acceso a uso.
    (application as AlisioApp).container.usageAccess.refresh()
    // Y con el servicio de accesibilidad, que se activa y se desactiva en los ajustes del sistema.
    (application as AlisioApp).container.globalActions.refresh()
    // La línea bajo la hora: calendario, uso de hoy, alarma y, si ha caducado, el tiempo.
    (application as AlisioApp).container.glance.refresh()
    val container = (application as AlisioApp).container
    // Una mirada barata a AICore (no baja nada) solo si el Inicio va a pedir algo a Nano.
    if (container.settings.prefs.value?.usesNanoOnHome() == true) container.gemini.refresh()
    // Respuestas de Gemini sin toque, solo con «Al volver al Inicio» encendido (decisión D1): en
    // primer plano, una vez por mensaje (ReplySuggester guarda lo validado) y cediendo ante la barra.
    if (container.settings.prefs.value?.quickRepliesNanoAuto() == true) {
        val access = container.notificationAccess
        container.replySuggester.autoSuggest(access.message.value) { access.messagesWatched }
    }
    writeSettingsGranted = container.phoneControls.canWriteSettings()
    dndGranted = container.phoneControls.dndGranted()
    wallpaperImageGranted = canReadWallpaperImage()
    val holdsRole = holdsHomeRole()
    if (holdsRole && !isDefaultHome) homeViewModel.onHomeRoleGranted()
    // One UI puede dar el papel de inicio a otra app (al instalar un launcher, tras una
    // actualización): se ofrece recuperarlo en el sitio, sin ir a buscarlo a los ajustes.
    if (!holdsRole && isDefaultHome) homeRoleLost = true
    isDefaultHome = holdsRole
    TouchTrace.mark("trabajo de onResume", took = SystemClock.uptimeMillis() - workStart)
    // El primer fotograma tras volver: hasta él, un toque no tiene qué tocar.
    Choreographer.getInstance().postFrameCallback { TouchTrace.mark("primer fotograma tras volver") }
}

internal fun MainActivity.startHomeWatch() {
    // La batería, la alarma y el calendario solo se escuchan con el Inicio a la vista (§5).
    (application as AlisioApp).container.glance.start()
    homeViewModel.onHomeStarted()
}

/**
 * Al dejar de verse el Inicio: deja de escuchar, vuelve a bloquear y cierra las capas. Va entera en
 * una función por el `return` de `appLock.ignoresStop`, que se salta todo lo de después.
 */
internal fun MainActivity.leaveHome() {
    (application as AlisioApp).container.glance.stop()
    // Fuera de Alisio no se lee ningún mensaje al llegar: solo al volver (onResume).
    (application as AlisioApp).container.notificationAccess.messagesWatched = false
    // Una sugerencia de respuestas a medias se cancela: AICore no atiende en segundo plano.
    (application as AlisioApp).container.replySuggester.cancel()
    // Al volver, la placa de Ahora espera invisible al cálculo nuevo de onResume (refreshNow).
    homeViewModel.onHomeStopped()
    // El orden de Zonas por lotes, igual: para con lo ya leído.
    zonesViewModel.onStopped()
    // El diálogo de la huella (o la pantalla del PIN) también para el Inicio: esa parada no cierra
    // la barra ni los ajustes, no cancela la pausa y no vuelve a bloquear. Si lo hiciera, lo que
    // pidió la huella se perdería justo al autenticarse (B2).
    if ((application as AlisioApp).container.appLock.ignoresStop) return
    // Fuera de eso, dejar de verse el Inicio vuelve a bloquear las apps ocultas.
    (application as AlisioApp).container.appLock.onHomeStopped()
    // Al volver de otra app el Inicio aparece limpio, sin la barra, Zonas ni los ajustes a medias.
    layers.searchOpen = false
    layers.accessibilityNoticeOpen = false
    // Una pausa a medias no espera a la vuelta: abrir la app más tarde sería una sorpresa.
    (application as AlisioApp).container.launchPause.cancel()
    if (!leavingForSystemSettings) {
        layers.settingsOpen = false
        layers.zonesOpen = false
    }
    // Vale para una sola salida: si después se va a otra app, el Inicio vuelve limpio.
    leavingForSystemSettings = false
    // Los fondos que rotan cambian una vez al día al salir del Inicio, sin trabajo de fondo. Al
    // volver no: poner un fondo cambia los colores del sistema y Android rehace la actividad, y
    // eso cerraría la barra o un Trazo recién empezados. En el ámbito de la aplicación, para que
    // la parada no corte el fondo a medio poner.
    val container = (application as AlisioApp).container
    container.settings.prefs.value?.let { prefs ->
        if (prefs.wallpaperRotation) container.launchDetached { container.wallpaperRotation.rotateIfDue(prefs) }
    }
}

/** Pulsar «inicio» estando ya en Alisio: se cierran la barra y las hojas. */
internal fun MainActivity.onHomeIntent(intent: Intent) {
    if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
        // Desde otra app llega también onResume, que es quien marca la vuelta.
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) TouchTrace.returned("inicio")
        layers.searchOpen = false
        layers.settingsOpen = false
        layers.zonesOpen = false
        layers.accessibilityNoticeOpen = false
        (application as AlisioApp).container.launchPause.cancel()
        layers.homePresses++
        // Pulsar «inicio» es volver al Inicio: la escena se decide ahora, nunca con él a la vista.
        homeViewModel.refreshScene()
    }
}

/**
 * El diálogo del sistema para el candado de las apps ocultas: huella fuerte o PIN, sin botón de
 * cancelar propio (el PIN ya es la alternativa). Cancelarlo no abre nada; acertar hace lo que
 * esperaba ([UnlockRequest.onUnlocked]), que pasa después por la pausa si la app la lleva.
 */
internal fun MainActivity.authenticate(request: UnlockRequest) {
    val lock = (application as AlisioApp).container.appLock
    lock.startAuthentication(request)
    val prompt =
        BiometricPrompt.Builder(this)
            .setTitle(getString(R.string.hidden_lock_title))
            .setSubtitle(getString(R.string.hidden_lock_subtitle))
            .setAllowedAuthenticators(AppLock.AUTHENTICATORS)
            .build()
    val callback =
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                lock.authenticated(request)
                // El fallo va a la píldora de Alisio, como cualquier app que no se abre (DISENO §4.8).
                // La petición solo lleva el nombre, no la app: por eso sin «Ficha».
                if (!request.onUnlocked()) {
                    request.label?.let { pendingNotice = getString(R.string.app_launch_failed, it) }
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                lock.authenticationFailed()
                // Si el diálogo se cerró porque se salió del Inicio (botón de inicio, apagar la
                // pantalla), la parada se ignoró mientras estaba abierto: se bloquea ahora.
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) lock.onHomeStopped()
                val message =
                    when (errorCode) {
                        BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,
                        BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> null

                        BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
                        BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT -> R.string.hidden_lock_lockout

                        else -> R.string.settings_hidden_lock_unavailable
                    }
                message?.let { Toast.makeText(this@authenticate, it, Toast.LENGTH_SHORT).show() }
            }
        }
    prompt.authenticate(CancellationSignal(), mainExecutor, callback)
}
