package dev.jesusmolano.alisio.core.now

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NowViewTest {
    private val zone = ZoneOffset.UTC

    // Miércoles 11 de noviembre de 2026, 09:25.
    private val now = at(11, 9, 25)
    private val minute = 60_000L

    private fun at(day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(2026, 11, day, hour, minute).toInstant(zone).toEpochMilli()

    // «gym» se abre a las 09:10 los tres laborables anteriores: costumbre de 08:40 a 09:40.
    private val input =
        NowInput(
            now = now,
            zone = zone,
            apps = listOf(NowApp("gym", 0), NowApp("news", 0)),
            openings = mapOf("gym" to listOf(at(10, 9, 10), at(9, 9, 10), at(6, 9, 10))),
            dockKeys = emptySet()
        )
    private val gym = suggest(input)!! to "gym-app"

    @Test
    fun `mientras espera conserva la placa de antes aunque el calculo viejo cambie`() {
        val before = NowView(gym, fresh = true)
        // Lectura 1 aún sin llegar (freshFrom = 2): otro cálculo con lo visto de antes no da nada.
        val waiting = nextNowView(before, null, input, generation = 1, freshFrom = 2, at = now)
        assertEquals(NowView(gym, fresh = false), waiting)
        // Tampoco cambia ni aparece otra mientras espera.
        val other = suggest(input)!!.copy(appKey = "news") to "news-app"
        assertEquals(NowView(gym, fresh = false), nextNowView(waiting, other, input, 1, 2, now))
    }

    @Test
    fun `sin placa antes de salir no aparece una con lo visto de antes`() {
        val before = NowView<String>(null, fresh = true)
        val waiting = nextNowView(before, gym, input, generation = 1, freshFrom = 2, at = now)
        assertEquals(NowView<String>(null, fresh = false), waiting)
        // Llega la lectura nueva: el gimnasio ya se abrió fuera y no hay nada que proponer.
        assertEquals(NowView<String>(null, fresh = true), nextNowView(waiting, null, input, 2, 2, now))
    }

    @Test
    fun `con la lectura al dia enseña el calculo nuevo`() {
        val waiting = NowView<String>(null, fresh = false)
        assertEquals(NowView(gym, fresh = true), nextNowView(waiting, gym, input, 2, 2, now))
    }

    @Test
    fun `el tic retira lo caducado solo con la lectura al dia`() {
        val shown = NowView(gym, fresh = true)
        val late = at(11, 9, 41)
        assertEquals(NowView<String>(null, fresh = true), nextNowView(shown, gym, input, 2, 2, late))
        // Esperando, el mismo tic no la retira: se decide con el cálculo nuevo.
        assertEquals(NowView(gym, fresh = false), nextNowView(shown, gym, input, 1, 2, late))
    }

    @Test
    fun `un tic anterior al calculo no retira nada`() {
        val shown = NowView(gym, fresh = true)
        assertEquals(shown, nextNowView(shown, gym, input, 0, 0, now - 30 * minute))
        assertEquals(shown, nextNowView(shown, gym, input, 0, 0, 0))
    }

    @Test
    fun `sin entrada no hay nada que caduque`() {
        assertEquals(NowView(gym, fresh = true), nextNowView(NowView(null, true), gym, null, 0, 0, now))
    }

    @Test
    fun `una sugerencia sin app se enseña y espera igual que las demas`() {
        // «Comer cerca» sin app de mapas a la vista: lo que la acompaña es `null`.
        val nearbyInput = input.copy(openings = emptyMap(), nearby = NowNearby(NearbyKind.FOOD, null))
        val food: Pair<NowSuggestion, String?> = suggest(nearbyInput)!! to null
        assertEquals(NowRule.NEARBY, food.first.rule)
        val shown = nextNowView(NowView<String?>(null, fresh = false), food, nearbyInput, 2, 2, now)
        assertEquals(NowView(food, fresh = true), shown)
        assertEquals(NowView(food, fresh = false), nextNowView(shown, null, nearbyInput, 2, 3, now))
        assertEquals(shown, nextNowView(shown, food, nearbyInput, 3, 3, now + 30 * minute))
    }

    @Test
    fun `una lectura que acaba tarde no pisa a otra mas nueva`() {
        val newer = SeenApps(mapOf("gym" to now), generation = 3)
        val older = SeenApps(emptyMap(), generation = 2)
        assertSame(newer, latestSeen(newer, older))
        assertSame(newer, latestSeen(older, newer))
        val first = SeenApps(emptyMap(), generation = 0)
        assertTrue(latestSeen(first, older) === older)
        assertFalse(latestSeen(newer, older) === older)
        assertNull(latestSeen(older, newer).at["news"])
    }
}
