package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.search.DAY_MILLIS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveAiTest {
    private val now = 1_765_900_000_000L

    @Test
    fun `reconoce paquetes conocidos y clientes remotos por nombre`() {
        assertTrue(isAiApp("com.anthropic.claude", "Claude"))
        assertTrue(isAiApp("com.openai.chatgpt", "ChatGPT"))
        assertTrue(isAiApp("com.google.android.apps.bard", "Gemini"))
        assertTrue(isAiApp("org.chromium.webapk.a1234", "Antigravity Remote"))
        assertFalse(isAiApp("dev.jesusmolano.alisio", "Alisio"))
        assertFalse(isAiApp("com.google.android.gm", "Gmail"))
    }

    @Test
    fun `prioriza la IA elegida en ajustes y ordena el resto por uso reciente`() {
        val candidates =
            listOf(
                AiCandidate("com.google.android.apps.bard", "Gemini", "p:bard"),
                AiCandidate("com.anthropic.claude", "Claude", "p:claude"),
                AiCandidate("org.chromium.webapk.antigravity", "Antigravity", "p:antigravity"),
                AiCandidate("com.google.android.gm", "Gmail", "p:gmail")
            )
        val openings =
            mapOf(
                "p:bard" to listOf(now - 5 * DAY_MILLIS),
                "p:claude" to listOf(now - 60_000L, now - 3_600_000L, now - 7_200_000L),
                "p:antigravity" to listOf(now - 2 * 3_600_000L)
            )
        val ranked = rankActiveAi(candidates, openings, now, preferredPackage = "com.google.android.apps.bard")
        assertEquals(
            listOf("com.google.android.apps.bard", "com.anthropic.claude", "org.chromium.webapk.antigravity"),
            ranked.map { it.packageName }
        )
    }

    @Test
    fun `sin asistente preferido instalado ordena por uso reciente`() {
        val candidates =
            listOf(
                AiCandidate("com.google.android.apps.bard", "Gemini", "p:bard"),
                AiCandidate("com.anthropic.claude", "Claude", "p:claude"),
                AiCandidate("org.chromium.webapk.antigravity", "Antigravity", "p:antigravity")
            )
        val openings =
            mapOf(
                "p:bard" to listOf(now - 5 * DAY_MILLIS),
                "p:claude" to listOf(now - 60_000L, now - 3_600_000L, now - 7_200_000L),
                "p:antigravity" to listOf(now - 2 * 3_600_000L)
            )
        val ranked = rankActiveAi(candidates, openings, now, preferredPackage = "com.openai.chatgpt")
        assertEquals(
            listOf("com.anthropic.claude", "org.chromium.webapk.antigravity", "com.google.android.apps.bard"),
            ranked.map { it.packageName }
        )
    }

    @Test
    fun `usa el asistente preferido como desempate cuando no hay historial`() {
        val candidates =
            listOf(
                AiCandidate("com.openai.chatgpt", "ChatGPT", "p:gpt"),
                AiCandidate("com.anthropic.claude", "Claude", "p:claude")
            )
        val ranked = rankActiveAi(candidates, emptyMap(), now, preferredPackage = "com.openai.chatgpt")
        assertEquals(listOf("com.openai.chatgpt", "com.anthropic.claude"), ranked.map { it.packageName })
    }
}
