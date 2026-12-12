package dev.jesusmolano.alisio.core.now

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** «Sueles abrirla aquí» dentro del motor: su sitio entre las reglas y lo que se deja fuera. */
class NowPlaceRuleTest {
    private val zone = ZoneOffset.UTC

    // Miércoles 11 de noviembre de 2026, 18:00.
    private val now = at(11, 18, 0)
    private val gym = PlaceCell(14_000, 2_000)
    private val home = PlaceCell(14_010, 2_005)

    private fun at(day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(2026, 11, day, hour, minute).toInstant(zone).toEpochMilli()

    /** Aperturas en el gimnasio a las 07:00 de los días de noviembre indicados. */
    private fun atGym(vararg days: Int): List<PlacedOpening> = days.map { PlacedOpening(at(it, 7, 0), gym) }

    private fun input(
        here: PlaceCell? = gym,
        placed: Map<String, List<PlacedOpening>> = mapOf("gymapp" to atGym(4, 6, 9)),
        openings: Map<String, List<Long>> = placed.mapValues { (_, list) -> list.map { it.at } },
        dockKeys: Set<String> = emptySet(),
        feedback: Map<Pair<NowRule, String>, NowFeedback> = emptyMap(),
        seenAt: Map<String, Long> = emptyMap(),
        forgotten: Map<Pair<NowRule, String>, Long> = emptyMap(),
        bluetooth: ConnectedAudio? = null,
        bluetoothOpenings: Map<String, Map<String, Int>> = emptyMap(),
        apps: List<NowApp> = listOf(NowApp("gymapp", 0), NowApp("news", 0), NowApp("car", 0))
    ) = NowInput(
        now = now,
        zone = zone,
        apps = apps,
        openings = openings,
        dockKeys = dockKeys,
        bluetooth = bluetooth,
        bluetoothOpenings = bluetoothOpenings,
        feedback = feedback,
        seenAt = seenAt,
        forgotten = forgotten,
        here = here,
        placedOpenings = placed
    )

    @Test
    fun `tres dias en la celda sugieren la app con sus dias como motivo`() {
        assertEquals(NowSuggestion(NowRule.PLACE, "gymapp", evidence = 3), suggest(input()))
    }

    @Test
    fun `sin celda actual no sugiere nada por lugar`() {
        assertNull(suggest(input(here = null)))
    }

    @Test
    fun `en otra celda no sugiere la app del gimnasio`() {
        assertNull(suggest(input(here = home)))
    }

    @Test
    fun `una app del dock no se sugiere por lugar`() {
        assertNull(suggest(input(dockKeys = setOf("gymapp"))))
    }

    @Test
    fun `una app no instalada no se sugiere`() {
        assertNull(suggest(input(apps = listOf(NowApp("news", 0)))))
    }

    @Test
    fun `una app abierta hoy en otro sitio no se sugiere y pasa la siguiente`() {
        val placed = mapOf("gymapp" to atGym(4, 6, 9), "news" to atGym(3, 5))
        val withNews = placed + ("news" to atGym(3, 5, 8))
        // Hoy, a las 10:00, se abrió gymapp desde fuera de Alisio.
        val suggestion = suggest(input(placed = withNews, seenAt = mapOf("gymapp" to at(11, 10, 0))))
        assertEquals("news", suggestion?.appKey)
    }

    @Test
    fun `descartada hoy no sale y pasa la siguiente`() {
        val placed = mapOf("gymapp" to atGym(4, 6, 9, 10), "news" to atGym(3, 5, 8))
        // Descartada a las 9:00 de hoy: a las 18:00 sigue oculta.
        val feedback = mapOf((NowRule.PLACE to "gymapp") to NowFeedback(1, at(11, 9, 0)))
        assertEquals("news", suggest(input(placed = placed, feedback = feedback))?.appKey)
        // Descartada ayer: hoy es otra vez.
        val yesterday = mapOf((NowRule.PLACE to "gymapp") to NowFeedback(1, at(10, 18, 0)))
        assertEquals("gymapp", suggest(input(placed = placed, feedback = yesterday))?.appKey)
    }

    @Test
    fun `silenciada con no volver a sugerirla`() {
        val feedback = mapOf((NowRule.PLACE to "gymapp") to NowFeedback(SILENCED_DISMISSALS, 0))
        assertNull(suggest(input(feedback = feedback)))
    }

    @Test
    fun `lo olvidado deja de contar hasta volver a aprenderlo`() {
        val forgotten = mapOf((NowRule.PLACE to "gymapp") to at(5, 0, 0))
        // Solo quedan el 6 y el 9: dos días no bastan.
        assertNull(suggest(input(forgotten = forgotten)))
    }

    @Test
    fun `bluetooth va antes que el lugar`() {
        val bluetooth = ConnectedAudio("Coche", now - 60_000, car = true)
        val suggestion =
            suggest(input(bluetooth = bluetooth, bluetoothOpenings = mapOf("Coche" to mapOf("car" to 4))))
        assertEquals(NowRule.BLUETOOTH, suggestion?.rule)
    }

    @Test
    fun `el lugar va antes que la costumbre horaria`() {
        // news se abre a las 18:00 los tres laborables anteriores: costumbre horaria.
        val habit = listOf(at(10, 18, 0), at(9, 18, 0), at(6, 18, 0))
        val openings = mapOf("gymapp" to atGym(4, 6, 9).map { it.at }, "news" to habit)
        assertEquals(NowRule.PLACE, suggest(input(openings = openings))?.rule)
        // Sin celda, sale la costumbre.
        assertEquals(NowRule.HABIT, suggest(input(here = null, openings = openings))?.rule)
    }
}
