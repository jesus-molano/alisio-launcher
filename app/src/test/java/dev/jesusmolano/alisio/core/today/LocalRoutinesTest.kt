package dev.jesusmolano.alisio.core.today

import dev.jesusmolano.alisio.core.ai.AiCandidate
import dev.jesusmolano.alisio.core.scene.SceneKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalRoutinesTest {
    private val sampleApps =
        listOf(
            AiCandidate("org.chromium.webapk.expenses", "Expenses app", "p:expenses"),
            AiCandidate("com.twitter.android", "X", "p:x"),
            AiCandidate("com.google.android.youtube", "YouTube", "p:yt")
        )

    @Test
    fun `reconoce app de gastos por nombre o paquete`() {
        assertTrue(isExpensesApp("org.chromium.webapk.123", "Expenses"))
        assertTrue(isExpensesApp("dev.user.gastos", "Control"))
        assertFalse(isExpensesApp("dev.jesusmolano.alisio", "Expenses"))
        assertFalse(isExpensesApp("com.whatsapp", "WhatsApp"))
    }

    @Test
    fun `detecta rutinas de dia y oculta distracciones en coche`() {
        val day = detectLocalRoutines(sampleApps, hour = 11, headphonesConnected = false, scene = null)
        assertEquals(listOf(RoutineKind.EXPENSES, RoutineKind.AI_NEWS), day.map { it.kind })

        val car = detectLocalRoutines(sampleApps, hour = 11, headphonesConnected = false, scene = SceneKind.CAR)
        assertTrue(car.isEmpty())
    }

    @Test
    fun `ofrece YouTube nocturno en rutinas solo si no esta ya con auriculares de noche`() {
        val nightNoPhones = detectLocalRoutines(sampleApps, hour = 23, headphonesConnected = false, scene = null)
        assertEquals(listOf(RoutineKind.EXPENSES, RoutineKind.NIGHT_YOUTUBE), nightNoPhones.map { it.kind })

        val earlyMorningNoPhones = detectLocalRoutines(sampleApps, hour = 5, headphonesConnected = false, scene = null)
        assertEquals(listOf(RoutineKind.EXPENSES, RoutineKind.NIGHT_YOUTUBE), earlyMorningNoPhones.map { it.kind })

        val nightHeadphones = detectLocalRoutines(sampleApps, hour = 23, headphonesConnected = true, scene = null)
        assertEquals(listOf(RoutineKind.EXPENSES), nightHeadphones.map { it.kind })
    }
}
