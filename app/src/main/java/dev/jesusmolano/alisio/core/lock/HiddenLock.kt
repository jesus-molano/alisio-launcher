package dev.jesusmolano.alisio.core.lock

/**
 * Una app concreta a efectos del candado: paquete y perfil. Ocultar va por app y usuario, así que el
 * candado compara igual; si no, un clon visible de otro perfil (Dual Messenger, perfil de trabajo)
 * quedaría bloqueado por la app oculta del perfil principal, o al revés.
 */
data class LockTarget(val packageName: String, val userSerial: Long)

/**
 * Lo que el candado puede frenar. Todas las aperturas de Alisio (dock, Trazo, Zonas, barra, pilas,
 * gestos de icono, Ahora, reproductor, En curso, música buscada, WhatsApp de una persona y del
 * portapapeles) pasan por la misma puerta, [OPEN_APP]; un acceso directo cuenta como su app.
 */
enum class LockAction {
    /** Abrir una app o uno de sus accesos directos. Solo pide si esa app está oculta. */
    OPEN_APP,

    /** Ver la lista de ocultas: enseñarla ya revela qué se esconde. */
    SEE_HIDDEN_LIST,

    /** Volver a mostrar una app oculta: sin esto, bastaría con mostrarla para saltarse el candado. */
    UNHIDE_APP,

    /** Quitar el bloqueo biométrico individual de una app visible: exige huella o PIN siempre. */
    UNLOCK_APP,

    /** Encender o apagar el candado. Pide siempre, también al encenderlo, para comprobar que hay PIN o huella. */
    TOGGLE_LOCK
}

/**
 * El perfil de una apertura. Algunas rutas no saben de qué perfil es la app (En curso con una
 * notificación sin usuario, una sobrecarga que solo recibe el paquete): un usuario desconocido
 * cuenta como el principal, que es donde vive casi todo lo que se oculta. Así el candado no se
 * salta por no saber el perfil.
 */
fun lockTarget(packageName: String, userSerial: Long?, mainUserSerial: Long): LockTarget = LockTarget(
    packageName,
    userSerial ?: mainUserSerial
)

/** Las apps que el candado protege, a partir de las ocultas (paquete y número de serie del perfil). */
fun lockedTargets(hidden: Iterable<Pair<String, Long>>): Set<LockTarget> =
    hidden.mapTo(HashSet()) { (pkg, serial) -> LockTarget(pkg, serial) }

/**
 * Si hay que pedir la huella o el PIN antes de [action].
 *
 * @param target la app que se abre; solo cuenta para [LockAction.OPEN_APP].
 * @param enabled el interruptor del candado; apagado no pide nunca, salvo para volver a encenderlo.
 * @param unlocked ya se ha autenticado en esta visita al Inicio (ver [HiddenLockSession]).
 */
fun needsUnlock(
    action: LockAction,
    target: LockTarget?,
    enabled: Boolean,
    locked: Set<LockTarget>,
    unlocked: Boolean,
    appLocked: Set<LockTarget> = emptySet()
): Boolean = when (action) {
    // Cambiar el candado o desactivar el bloqueo de una app exige siempre huella o PIN.
    LockAction.TOGGLE_LOCK, LockAction.UNLOCK_APP -> true

    LockAction.SEE_HIDDEN_LIST, LockAction.UNHIDE_APP -> enabled && !unlocked

    LockAction.OPEN_APP ->
        target != null && (target in appLocked || (enabled && !unlocked && target in locked))
}

/**
 * Si el reproductor y En curso deben callar el icono y el nombre de [target]: con el candado
 * encendido y sin desbloquear, enseñarlos ya revelaría una app oculta.
 */
fun conceals(target: LockTarget, enabled: Boolean, locked: Set<LockTarget>, unlocked: Boolean): Boolean =
    enabled && !unlocked && target in locked

/**
 * Cuánto dura un desbloqueo. Una autenticación vale para todas las ocultas mientras el dueño siga
 * en el Inicio, y se pierde cuando el Inicio deja de verse (`onStop`): al abrir la app, al ir a
 * Recientes o al apagar la pantalla. Vive solo en memoria, así que matar el proceso también bloquea.
 *
 * Excepción: el diálogo del sistema (huella o PIN) es otra actividad y también provoca `onStop`.
 * Mientras [authenticating] está activo, ese `onStop` no bloquea ni debe cancelar lo pendiente; si
 * lo hiciera, la apertura que pidió la huella se perdería justo al autenticarse.
 */
data class HiddenLockSession(val unlocked: Boolean = false, val authenticating: Boolean = false) {
    /** Se abre el diálogo del sistema. */
    fun startAuthentication(): HiddenLockSession = copy(authenticating = true)

    /** El dueño se ha autenticado: queda desbloqueado hasta salir del Inicio. */
    fun authenticated(): HiddenLockSession = HiddenLockSession(unlocked = true, authenticating = false)

    /** Error o cancelación: no desbloquea y deja de ignorar `onStop`. */
    fun authenticationFailed(): HiddenLockSession = copy(authenticating = false)

    /** Si el `onStop` actual debe ignorarse (cerrar la barra, cancelar la pausa y volver a bloquear). */
    val ignoresStop: Boolean get() = authenticating

    /** El Inicio deja de verse. Durante la autenticación no cambia nada. */
    fun onHomeStopped(): HiddenLockSession = if (authenticating) this else HiddenLockSession()
}
