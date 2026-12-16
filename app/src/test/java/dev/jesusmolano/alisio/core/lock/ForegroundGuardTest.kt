package dev.jesusmolano.alisio.core.lock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForegroundGuardTest {
    private val own = "dev.jesusmolano.alisio"
    private val locked = setOf("com.google.android.youtube", "com.whatsapp")

    @Test
    fun `abrir app bloqueada desde recientes tras ir a otro launcher pide huella`() {
        val afterRecents =
            onWindowPackage(ForegroundGuardState(), "com.sec.android.app.launcher", own, locked, 100L).first
        val (state, gate) =
            onWindowPackage(afterRecents, "com.google.android.youtube", own, locked, 200L)
        assertEquals("com.google.android.youtube", gate)
        assertEquals("com.google.android.youtube", state.gateActivePackage)
    }

    @Test
    fun `app recien desbloqueada no vuelve a pedir ni tras un frame intermedio del launcher`() {
        val unlocked = onForegroundUnlocked(ForegroundGuardState(), "com.google.android.youtube", 1_000L)
        val (afterOwn, ownGate) = onWindowPackage(unlocked, own, own, locked, 1_050L)
        assertNull(ownGate)
        assertEquals("com.google.android.youtube", afterOwn.activeUnlockedPackage)

        val (afterTarget, targetGate) =
            onWindowPackage(afterOwn, "com.google.android.youtube", own, locked, 1_200L)
        assertNull(targetGate)
        assertEquals(0L, afterTarget.unlockGraceUntilMillis)

        // Al salir a Inicio ya sin ventana de gracia, volver desde recientes sí vuelve a pedir huella.
        val (atHome, homeGate) = onWindowPackage(afterTarget, own, own, locked, 1_300L)
        assertNull(homeGate)
        assertNull(atHome.activeUnlockedPackage)

        val (_, reenteredGate) = onWindowPackage(atHome, "com.google.android.youtube", own, locked, 1_900L)
        assertEquals("com.google.android.youtube", reenteredGate)
    }

    @Test
    fun `capas del sistema ignoradas no cierran la sesion desbloqueada`() {
        val s1 = onForegroundUnlocked(ForegroundGuardState(), "com.whatsapp", 1_000L)
        val (s2, _) = onWindowPackage(s1, "com.whatsapp", own, locked, 1_100L)
        val (s3, sysGate) = onWindowPackage(s2, "com.android.systemui", own, locked, 1_500L)
        assertNull(sysGate)
        assertEquals("com.whatsapp", s3.activeUnlockedPackage)

        val (_, resumeGate) = onWindowPackage(s3, "com.whatsapp", own, locked, 1_600L)
        assertNull(resumeGate)
    }

    @Test
    fun `apagar pantalla y volver a desbloquear el telefono rebloquea la app abierta`() {
        val s1 = onForegroundUnlocked(ForegroundGuardState(), "com.whatsapp", 1_000L)
        val (s2, _) = onWindowPackage(s1, "com.whatsapp", own, locked, 1_100L)
        val off = onScreenOff(s2)
        assertNull(off.activeUnlockedPackage)

        val (gated, pkg) = onUserPresent(off, locked)
        assertEquals("com.whatsapp", pkg)
        assertEquals("com.whatsapp", gated.gateActivePackage)
    }

    @Test
    fun `mientras la puerta biometrica esta activa no se duplican disparos`() {
        val (gated, first) = onWindowPackage(ForegroundGuardState(), "com.whatsapp", own, locked, 500L)
        assertEquals("com.whatsapp", first)

        val (whileOwn, second) = onWindowPackage(gated, own, own, locked, 550L)
        assertNull(second)
        assertEquals("com.whatsapp", whileOwn.gateActivePackage)

        val (_, third) = onWindowPackage(whileOwn, "com.whatsapp", own, locked, 600L)
        assertNull(third)

        val closed = onGateClosed(whileOwn, "com.whatsapp")
        assertNull(closed.gateActivePackage)
    }

    @Test
    fun `evento residual al minimizar hacia el Inicio activo no vuelve a pedir huella`() {
        val unlocked = onForegroundUnlocked(ForegroundGuardState(), "com.google.android.youtube", 1_000L)
        val (inApp, _) = onWindowPackage(unlocked, "com.google.android.youtube", own, locked, 1_100L)
        val atHome = onHomeResumed(inApp, 1_500L)
        assertNull(atHome.activeUnlockedPackage)

        val (_, trailingGate) =
            onWindowPackage(atHome, "com.google.android.youtube", own, locked, 1_550L, homeResumed = true)
        assertNull(trailingGate)
    }

    @Test
    fun `minimizar hacia recientes ignora cierres inmediatos pero reentrar despues si pide huella`() {
        val unlocked = onForegroundUnlocked(ForegroundGuardState(), "com.google.android.youtube", 1_000L)
        val (inApp, _) = onWindowPackage(unlocked, "com.google.android.youtube", own, locked, 1_100L)
        val (inRecents, recentsGate) =
            onWindowPackage(inApp, "com.sec.android.app.launcher", own, locked, 2_000L)
        assertNull(recentsGate)

        // Dentro de los 500 ms de gracia de minimizado se descarta el aviso residual de la ventana que se cierra.
        val (_, immediateTrailingGate) =
            onWindowPackage(inRecents, "com.google.android.youtube", own, locked, 2_150L)
        assertNull(immediateTrailingGate)

        // Pasada la ventana de minimizado, volver a abrirla desde Recientes sí pide huella.
        val (_, reopenGate) =
            onWindowPackage(inRecents, "com.google.android.youtube", own, locked, 2_700L)
        assertEquals("com.google.android.youtube", reopenGate)
    }
}
