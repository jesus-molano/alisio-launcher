package dev.jesusmolano.alisio.core.now

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Devolver la llamada» dentro del motor: su sitio entre las reglas y los descartes. */
class NowCallBackRuleTest {
    private val zone = ZoneOffset.UTC
    private val minute = 60_000L

    // Miércoles 11 de noviembre de 2026, 09:00.
    private val now = LocalDateTime.of(2026, 11, 11, 9, 0).toInstant(zone).toEpochMilli()
    private val laura = "lookup-laura"

    private fun missed(at: Long, key: String? = laura, number: String = "+34 600 11 22 33") =
        CallRecord(number, key, CallKind.MISSED, at)

    private fun input(
        calls: List<CallRecord>,
        feedback: Map<Pair<NowRule, String>, NowFeedback> = emptyMap(),
        bluetooth: ConnectedAudio? = null,
        bluetoothOpenings: Map<String, Map<String, Int>> = emptyMap(),
        here: PlaceCell? = null,
        placed: Map<String, List<PlacedOpening>> = emptyMap()
    ) = NowInput(
        now = now,
        zone = zone,
        apps = listOf(NowApp("gym", 0), NowApp("car", 0)),
        openings = placed.mapValues { (_, list) -> list.map { it.at } },
        dockKeys = emptySet(),
        bluetooth = bluetooth,
        bluetoothOpenings = bluetoothOpenings,
        feedback = feedback,
        here = here,
        placedOpenings = placed,
        calls = calls
    )

    @Test
    fun `una perdida reciente de un contacto se sugiere con su numero y su hora`() {
        val at = now - 20 * minute
        assertEquals(
            NowSuggestion(NowRule.CALL_BACK, laura, since = at, evidence = 1, number = "+34 600 11 22 33"),
            suggest(input(listOf(missed(at))))
        )
    }

    @Test
    fun `una llamada devuelta ya no se sugiere`() {
        val calls =
            listOf(missed(now - 30 * minute), CallRecord("600112233", null, CallKind.OUTGOING, now - 10 * minute))
        assertNull(suggest(input(calls)))
    }

    @Test
    fun `un numero sin contacto no se sugiere`() {
        assertNull(suggest(input(listOf(missed(now - 5 * minute, key = null)))))
    }

    @Test
    fun `pasadas dos horas no se sugiere`() {
        assertNull(suggest(input(listOf(missed(now - CALL_BACK_WINDOW_MILLIS)))))
    }

    @Test
    fun `descartada no vuelve hasta otra perdida posterior`() {
        val first = now - 40 * minute
        val dismissed = mapOf((NowRule.CALL_BACK to laura) to NowFeedback(1, now - 30 * minute))
        assertNull(suggest(input(listOf(missed(first)), dismissed)))
        val again = now - 10 * minute
        val suggestion = suggest(input(listOf(missed(first), missed(again)), dismissed))
        assertEquals(again, suggestion?.since)
        assertEquals(1, suggestion?.evidence)
    }

    @Test
    fun `tres descartes no silencian a una persona para siempre`() {
        val dismissed = mapOf((NowRule.CALL_BACK to laura) to NowFeedback(DISMISSALS_TO_SILENCE, now - 60 * minute))
        assertEquals(NowRule.CALL_BACK, suggest(input(listOf(missed(now - 5 * minute)), dismissed))?.rule)
    }

    @Test
    fun `bluetooth va antes que la llamada`() {
        val bluetooth = ConnectedAudio("Coche", now - minute, car = true)
        val suggestion =
            suggest(
                input(
                    listOf(missed(now - 5 * minute)),
                    bluetooth = bluetooth,
                    bluetoothOpenings = mapOf("Coche" to mapOf("car" to 4))
                )
            )
        assertEquals(NowRule.BLUETOOTH, suggestion?.rule)
    }

    @Test
    fun `la llamada va antes que el lugar`() {
        val gym = PlaceCell(1, 1)
        val days = (2..4).map { LocalDateTime.of(2026, 11, 11 - it, 7, 0).toInstant(zone).toEpochMilli() }
        val placed = mapOf("gym" to days.map { PlacedOpening(it, gym) })
        assertEquals(NowRule.PLACE, suggest(input(emptyList(), here = gym, placed = placed))?.rule)
        val suggestion = suggest(input(listOf(missed(now - 5 * minute)), here = gym, placed = placed))
        assertEquals(NowRule.CALL_BACK, suggestion?.rule)
    }

    @Test
    fun `devolver la llamada no abre una app ni se aprende`() {
        assertFalse(NowRule.CALL_BACK.opensApp)
        assertFalse(NowRule.CALL_BACK.learned)
    }

    @Test
    fun `solo lo que abre una app se silencia para siempre`() {
        assertFalse(NowRule.CALL_BACK.silenceable)
        assertFalse(NowRule.NEARBY.silenceable)
        assertTrue(NowRule.HABIT.silenceable)
        assertTrue(NowRule.PLACE.silenceable)
    }
}
