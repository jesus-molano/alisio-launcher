package dev.jesusmolano.alisio.data.lock

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import dev.jesusmolano.alisio.core.lock.HiddenLockSession
import dev.jesusmolano.alisio.core.lock.LockAction
import dev.jesusmolano.alisio.core.lock.LockTarget
import dev.jesusmolano.alisio.core.lock.conceals
import dev.jesusmolano.alisio.core.lock.lockTarget
import dev.jesusmolano.alisio.core.lock.lockedTargets
import dev.jesusmolano.alisio.core.lock.needsUnlock
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.settings.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Lo que la interfaz necesita saber del candado: si está encendido, qué apps protege y si ya se ha
 * desbloqueado en esta visita al Inicio.
 */
data class LockState(
    val enabled: Boolean = false,
    val locked: Set<LockTarget> = emptySet(),
    val unlocked: Boolean = false,
    // Las apps ya han cargado: hasta entonces [locked] sale vacío aunque haya ocultas (mayReadMessages).
    val known: Boolean = true
) {
    /** La lista de ocultas se puede enseñar: sin candado, o ya desbloqueado. */
    val listShown: Boolean get() = !enabled || unlocked

    /** Si el reproductor y En curso deben callar el icono y el nombre de [target]. */
    fun conceals(target: LockTarget): Boolean = conceals(target, enabled, locked, unlocked)
}

/**
 * Una autenticación pendiente. La enseña MainActivity con el diálogo del sistema (`authenticate`, en
 * MainLifecycleWork.kt).
 *
 * @param preview el botón «Probar» de los ajustes: enseña el diálogo y no desbloquea ni abre nada.
 * @param label el nombre de lo que se abre, para avisar si al final no se ha podido abrir.
 * @param onUnlocked lo que esperaba a la huella; devuelve `false` si no ha podido hacerse.
 */
class UnlockRequest(val preview: Boolean, val label: String?, val onUnlocked: () -> Boolean)

/**
 * El candado de las apps ocultas (`Prefs.hiddenLock`). Todo lo que Alisio abre pasa por
 * [open] / [guard]; los ajustes preguntan antes de enseñar la lista de ocultas o volver a mostrar
 * una. El desbloqueo vive solo en memoria ([HiddenLockSession]): se pierde cuando el Inicio deja de
 * verse ([onHomeStopped]) o al morir el proceso.
 *
 * No escucha nada ni trabaja en segundo plano: lee las preferencias y las apps que ya hay cargadas.
 */
class AppLock(
    context: Context,
    private val prefs: StateFlow<Prefs?>,
    private val apps: StateFlow<List<AppEntry>?>,
    scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val userManager = appContext.getSystemService(UserManager::class.java)
    private val mainUserSerial = userManager.getSerialNumberForUser(Process.myUserHandle())
    private val session = MutableStateFlow(HiddenLockSession())
    private val _request = MutableStateFlow<UnlockRequest?>(null)

    /** La autenticación que espera a enseñarse, o `null`. Una nueva sustituye a la anterior. */
    val request: StateFlow<UnlockRequest?> = _request.asStateFlow()

    val state: StateFlow<LockState> =
        combine(prefs, apps, session) { prefs, apps, session ->
            LockState(prefs?.hiddenLock == true, locked(apps), session.unlocked, known = apps != null)
        }.stateIn(scope, SharingStarted.Eagerly, LockState())

    /** Mientras el diálogo está abierto, el `onStop` que provoca no cierra ni bloquea nada (B2). */
    val ignoresStop: Boolean get() = session.value.ignoresStop

    /** La app [packageName] del perfil [user]; sin perfil conocido cuenta el principal ([lockTarget]). */
    fun target(packageName: String, user: UserHandle?): LockTarget {
        // getSerialNumberForUser da -1 con un perfil que ya no existe: cuenta como desconocido.
        val serial = user?.let { userManager.getSerialNumberForUser(it) }?.takeIf { it >= 0 }
        return lockTarget(packageName, serial, mainUserSerial)
    }

    fun target(app: AppEntry): LockTarget = LockTarget(app.key.packageName, app.key.userSerial)

    /** Abre [app] si el candado lo permite; si está oculta y bloqueada, pide la huella antes. */
    fun open(app: AppEntry, action: () -> Boolean): Boolean = guard(LockAction.OPEN_APP, target(app), app.label, action)

    /** Abre [shortcut] si el candado de su app lo permite. */
    fun open(shortcut: ShortcutEntry, action: () -> Boolean): Boolean =
        guard(LockAction.OPEN_APP, target(shortcut.app), shortcut.label, action)

    /** Abre [packageName] en el perfil [user] si el candado lo permite. */
    fun open(packageName: String, user: UserHandle?, label: String, action: () -> Boolean): Boolean =
        guard(LockAction.OPEN_APP, target(packageName, user), label, action)

    /**
     * Hace [block] ya o, si [action] lo pide ([needsUnlock]), después de la huella. Devuelve lo que
     * devuelve [block], o `true` si queda esperando para que quien llama no avise de un fallo antes
     * de tiempo.
     *
     * Lee los valores actuales, no [state]: así una apertura justo después de desbloquear ya no pide.
     */
    fun guard(action: LockAction, target: LockTarget?, label: String?, block: () -> Boolean): Boolean {
        val enabled = prefs.value?.hiddenLock == true
        if (!needsUnlock(action, target, enabled, locked(apps.value), session.value.unlocked)) return block()
        _request.value = UnlockRequest(preview = false, label = label, onUnlocked = block)
        return true
    }

    /** «Probar»: el diálogo real, sin abrir nada después. */
    fun preview() {
        _request.value = UnlockRequest(preview = true, label = null) { true }
    }

    /** Si el teléfono tiene huella fuerte o bloqueo de pantalla con el que autenticarse. */
    fun available(): Boolean = appContext.getSystemService(BiometricManager::class.java)
        ?.canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    /** MainActivity enseña el diálogo de [request] (`authenticate`, en MainLifecycleWork.kt). */
    fun startAuthentication(request: UnlockRequest) {
        if (_request.value === request) _request.value = null
        session.value = session.value.startAuthentication()
    }

    /** Huella o PIN correctos. «Probar» no desbloquea: solo enseña cómo es el diálogo. */
    fun authenticated(request: UnlockRequest) {
        session.value =
            if (request.preview) session.value.authenticationFailed() else session.value.authenticated()
    }

    /** Error, cancelación o demasiados intentos: no desbloquea ni quita un desbloqueo anterior. */
    fun authenticationFailed() {
        session.value = session.value.authenticationFailed()
    }

    /** El Inicio deja de verse: vuelve a bloquear y olvida lo que esperaba a la huella. */
    fun onHomeStopped() {
        if (session.value.ignoresStop) return
        session.value = session.value.onHomeStopped()
        _request.value = null
    }

    private fun locked(apps: List<AppEntry>?): Set<LockTarget> =
        lockedTargets(apps.orEmpty().filter { it.hidden }.map { it.key.packageName to it.key.userSerial })

    companion object {
        /** Huella de clase fuerte o el PIN, patrón o contraseña: la cara (clase débil) no vale. */
        const val AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }
}
