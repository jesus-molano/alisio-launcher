package dev.jesusmolano.alisio.core.pause

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MindfulPauseTest {
    @Test
    fun `solo pausa si la app está marcada y no tiene margen reciente`() {
        val paused = setOf("com.example.x/.Main#0")
        assertTrue(shouldPause("com.example.x/.Main#0", paused, bypassUntil = null, nowMillis = 1_000L))
        assertFalse(shouldPause("com.other.app/.Main#0", paused, bypassUntil = null, nowMillis = 1_000L))
        assertFalse(shouldPause("com.example.x/.Main#0", paused, bypassUntil = 16_000L, nowMillis = 10_000L))
        assertTrue(shouldPause("com.example.x/.Main#0", paused, bypassUntil = 16_000L, nowMillis = 16_000L))
    }
}
