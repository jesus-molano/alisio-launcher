package dev.jesusmolano.alisio.core.lock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenLockTest {
    private val main = 0L
    private val work = 10L
    private val locked = lockedTargets(listOf("org.secret" to main, "com.bank" to work))
    private val secret = LockTarget("org.secret", main)

    private fun opens(target: LockTarget?, enabled: Boolean = true, unlocked: Boolean = false) =
        needsUnlock(LockAction.OPEN_APP, target, enabled, locked, unlocked)

    @Test
    fun `apagado nunca pide para abrir ni para ver la lista`() {
        assertFalse(opens(secret, enabled = false))
        assertFalse(needsUnlock(LockAction.SEE_HIDDEN_LIST, null, false, locked, false))
        assertFalse(needsUnlock(LockAction.UNHIDE_APP, secret, false, locked, false))
    }

    @Test
    fun `una app oculta pide al abrirla`() {
        assertTrue(opens(secret))
        assertTrue(opens(LockTarget("com.bank", work)))
    }

    @Test
    fun `ya desbloqueada no pide`() {
        assertFalse(opens(secret, unlocked = true))
        assertFalse(needsUnlock(LockAction.SEE_HIDDEN_LIST, null, true, locked, true))
        assertFalse(needsUnlock(LockAction.UNHIDE_APP, secret, true, locked, true))
    }

    @Test
    fun `un clon de otro usuario que no esta oculto no pide`() {
        assertFalse(opens(LockTarget("org.secret", work)))
        assertFalse(opens(LockTarget("com.bank", main)))
    }

    @Test
    fun `una app visible no pide`() {
        assertFalse(opens(LockTarget("com.spotify.music", main)))
    }

    @Test
    fun `el paquete tiene que coincidir entero`() {
        assertFalse(opens(LockTarget("org.secret.lite", main)))
        assertFalse(opens(LockTarget("org", main)))
    }

    @Test
    fun `sin app conocida abrir no pide`() {
        assertFalse(opens(null))
    }

    @Test
    fun `un usuario desconocido cuenta como el principal`() {
        val unknown = lockTarget("org.secret", null, main)
        assertEquals(secret, unknown)
        assertTrue(opens(unknown))
        // Lo oculto solo en otro perfil no se bloquea por no saber el usuario.
        assertFalse(opens(lockTarget("com.bank", null, main)))
    }

    @Test
    fun `el principal no tiene por que ser el serie cero`() {
        val lockedOnFive = lockedTargets(listOf("org.secret" to 5L))
        assertTrue(needsUnlock(LockAction.OPEN_APP, lockTarget("org.secret", null, 5L), true, lockedOnFive, false))
        assertFalse(needsUnlock(LockAction.OPEN_APP, lockTarget("org.secret", null, 0L), true, lockedOnFive, false))
    }

    @Test
    fun `un usuario conocido manda sobre el principal`() {
        assertEquals(LockTarget("com.bank", work), lockTarget("com.bank", work, main))
    }

    @Test
    fun `la lista de ocultas y mostrar una app piden con el candado encendido`() {
        assertTrue(needsUnlock(LockAction.SEE_HIDDEN_LIST, null, true, locked, false))
        assertTrue(needsUnlock(LockAction.UNHIDE_APP, secret, true, locked, false))
    }

    @Test
    fun `la lista de ocultas pide aunque no haya ninguna oculta`() {
        assertTrue(needsUnlock(LockAction.SEE_HIDDEN_LIST, null, true, emptySet(), false))
    }

    @Test
    fun `encender o apagar el candado pide siempre`() {
        for (enabled in listOf(true, false)) {
            for (unlocked in listOf(true, false)) {
                assertTrue(needsUnlock(LockAction.TOGGLE_LOCK, null, enabled, locked, unlocked))
            }
        }
    }

    @Test
    fun `sin ocultas abrir no pide`() {
        assertFalse(needsUnlock(LockAction.OPEN_APP, secret, true, emptySet(), false))
    }

    @Test
    fun `las ocultas repetidas cuentan una vez`() {
        val twice = lockedTargets(listOf("org.secret" to main, "org.secret" to main))
        assertEquals(setOf(secret), twice)
        assertTrue(lockedTargets(emptyList()).isEmpty())
    }

    @Test
    fun `el reproductor calla una app oculta solo mientras esta bloqueada`() {
        assertTrue(conceals(secret, true, locked, false))
        assertFalse(conceals(secret, true, locked, true))
        assertFalse(conceals(secret, false, locked, false))
        assertFalse(conceals(LockTarget("org.secret", work), true, locked, false))
        assertFalse(conceals(LockTarget("com.spotify.music", main), true, locked, false))
    }

    @Test
    fun `una sesion nueva empieza bloqueada`() {
        val session = HiddenLockSession()
        assertFalse(session.unlocked)
        assertFalse(session.authenticating)
        assertFalse(session.ignoresStop)
    }

    @Test
    fun `autenticarse desbloquea hasta salir del inicio`() {
        val session = HiddenLockSession().startAuthentication().authenticated()
        assertTrue(session.unlocked)
        assertFalse(session.authenticating)
        assertEquals(HiddenLockSession(), session.onHomeStopped())
    }

    @Test
    fun `el onStop del dialogo del sistema no bloquea ni se aplica`() {
        val authenticating = HiddenLockSession().startAuthentication()
        assertTrue(authenticating.ignoresStop)
        assertEquals(authenticating, authenticating.onHomeStopped())
        // Si ya estaba desbloqueada, el diálogo tampoco la vuelve a bloquear.
        val again = HiddenLockSession(unlocked = true).startAuthentication()
        assertTrue(again.onHomeStopped().unlocked)
    }

    @Test
    fun `el desbloqueo sobrevive al onStop del dialogo y cae en el siguiente`() {
        val session = HiddenLockSession().startAuthentication().onHomeStopped().authenticated()
        assertTrue(session.unlocked)
        assertFalse(session.onHomeStopped().unlocked)
    }

    @Test
    fun `un fallo no desbloquea y vuelve a atender onStop`() {
        val failed = HiddenLockSession().startAuthentication().authenticationFailed()
        assertFalse(failed.unlocked)
        assertFalse(failed.ignoresStop)
        assertEquals(HiddenLockSession(), failed.onHomeStopped())
    }

    @Test
    fun `una app con bloqueo individual siempre pide al abrirse y al quitarlo`() {
        val visible = LockTarget("com.whatsapp", main)
        val perApp = setOf(visible)
        assertTrue(
            needsUnlock(LockAction.OPEN_APP, visible, enabled = false, locked, unlocked = false, appLocked = perApp)
        )
        assertTrue(
            needsUnlock(LockAction.OPEN_APP, visible, enabled = true, locked, unlocked = true, appLocked = perApp)
        )
        assertTrue(
            needsUnlock(LockAction.UNLOCK_APP, visible, enabled = false, locked, unlocked = true, appLocked = perApp)
        )
    }

    @Test
    fun `encode y decode de apps bloqueadas es reversible e ignora basura`() {
        val targets = setOf(LockTarget("com.whatsapp", 0L), LockTarget("com.bank", 10L))
        val encoded = targets.map(::encodeLockTarget).toSet() + setOf("invalida", "sin.numero#abc", "#10")
        assertEquals(targets, decodeLockTargets(encoded))
    }

    @Test
    fun `un fallo no quita un desbloqueo anterior`() {
        val failed = HiddenLockSession(unlocked = true).startAuthentication().authenticationFailed()
        assertTrue(failed.unlocked)
    }
}
