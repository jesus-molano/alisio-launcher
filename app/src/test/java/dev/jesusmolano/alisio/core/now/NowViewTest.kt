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
    fun `sin entrada se espera sin enseñar nada`() {
        // Sin apps o sin saber qué suena no se sabe qué proponer: la placa espera invisible.
        val cold = NowView<String>(null, fresh = false)
        assertEquals(cold, nextNowView(cold, null, null, 1, 1, now))
        assertEquals(NowView(gym, fresh = false), nextNowView(NowView(gym, true), null, null, 1, 1, now))
    }

    @Test
    fun `en frio no se enseña nada hasta la primera lectura`() {
        // El ViewModel empieza esperando la lectura 1, la del primer refreshNow de onResume.
        val cold = NowView<String>(null, fresh = false)
        val early = nextNowView(cold, gym, input, generation = 0, freshFrom = 1, at = now)
        assertEquals(cold, early)
        assertEquals(NowView(gym, fresh = true), nextNowView(early, gym, input, 1, 1, now))
    }

    @Test
    fun `una entrada tardia con la lectura al dia no cambia la placa por otra`() {
        val shown = NowView(gym, fresh = true)
        // Llega la ubicación tarde y otra regla tendría más prioridad: la placa no cambia por otra.
        val other = suggest(input)!!.copy(rule = NowRule.PLACE, appKey = "news") to "news-app"
        assertEquals(NowView<String>(null, fresh = true), nextNowView(shown, other, input, 2, 2, now))
        // Sin placa, tampoco aparece una.
        assertEquals(NowView<String>(null, fresh = true), nextNowView(NowView(null, true), gym, input, 2, 2, now))
        // La misma regla y app sí se rehace (otro motivo, otro icono).
        val updated = gym.first.copy(evidence = gym.first.evidence + 1) to "gym-app-2"
        assertEquals(NowView(updated, fresh = true), nextNowView(shown, updated, input, 2, 2, now))
    }

    @Test
    fun `lo que hace el dueño si pone otra placa`() {
        // Descartar la de ahora deja ver la siguiente; deshacer la devuelve.
        val other = suggest(input)!!.copy(appKey = "news") to "news-app"
        val shown = NowView(gym, fresh = true)
        val next = nextNowView(shown, other, input, 2, 2, now, owner = true)
        assertEquals(NowView(other, fresh = true), next)
        assertEquals(shown, nextNowView(next, gym, input, 2, 2, now, owner = true))
    }

    @Test
    fun `una sugerencia sin app se enseña y espera igual que las demas`() {
        // «Comer cerca» sin app de mapas a la vista: lo que la acompaña es `null`. A las 13:25, en la
        // franja de comida.
        val lunch = at(11, 13, 25)
        val nearbyInput =
            input.copy(now = lunch, openings = emptyMap(), nearby = NowNearby(NearbyKind.FOOD, null))
        val food: Pair<NowSuggestion, String?> = suggest(nearbyInput)!! to null
        assertEquals(NowRule.NEARBY, food.first.rule)
        val shown = nextNowView(NowView<String?>(null, fresh = false), food, nearbyInput, 2, 2, lunch)
        assertEquals(NowView(food, fresh = true), shown)
        assertEquals(NowView(food, fresh = false), nextNowView(shown, null, nearbyInput, 2, 3, lunch))
        assertEquals(shown, nextNowView(shown, food, nearbyInput, 3, 3, lunch + 30 * minute))
    }

    @Test
    fun `el tic retira comer cerca al acabar la franja`() {
        val lunch = at(11, 15, 50)
        val nearbyInput =
            input.copy(now = lunch, openings = emptyMap(), nearby = NowNearby(NearbyKind.FOOD, null))
        val food: Pair<NowSuggestion, String?> = suggest(nearbyInput)!! to null
        val shown = NowView(food, fresh = true)
        assertEquals(shown, nextNowView(shown, food, nearbyInput, 2, 2, at(11, 15, 59)))
        assertEquals(NowView<String?>(null, fresh = true), nextNowView(shown, food, nearbyInput, 2, 2, at(11, 16, 0)))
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
