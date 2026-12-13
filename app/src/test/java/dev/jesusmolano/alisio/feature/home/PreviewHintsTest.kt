package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSlot
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewHintsTest {
    @Test
    fun `cada pista guarda la suya y conserva las demás`() {
        val hints =
            PreviewHints()
                .with(PreviewHint.Glance(GlanceItem.BATTERY))
                .with(PreviewHint.SampleTime(LocalTime.of(23, 0)))
                .with(PreviewHint.NightDimDraft(40))
                .with(PreviewHint.UnreadSample)
        assertEquals(GlanceItem.BATTERY, hints.glance)
        assertEquals(LocalTime.of(23, 0), hints.sampleTime)
        assertEquals(40, hints.nightDimDraft)
        assertTrue(hints.unreadSample)
        assertEquals(PreviewGlow.GLANCE, hints.glow)
    }

    @Test
    fun `una regla de Ahora pone delante la placa de la sugerencia`() {
        val hints = PreviewHints().with(PreviewHint.NowRule(NowRule.NEARBY))
        assertEquals(NowRule.NEARBY, hints.nowRule)
        assertEquals(NowSlot.HABIT, hints.now)
        assertEquals(PreviewGlow.NOW, hints.glow)
    }

    @Test
    fun `repetir la misma pista cambia el sello para volver a resaltar`() {
        val once = PreviewHints().with(PreviewHint.Now(NowSlot.DAY))
        val twice = once.with(PreviewHint.Now(NowSlot.DAY))
        assertEquals(once.now, twice.now)
        assertEquals(once.stamp + 1, twice.stamp)
    }

    @Test
    fun `sin pistas no hay nada que resaltar`() {
        assertNull(PreviewHints().glow)
        assertEquals(0, PreviewHints().stamp)
    }
}
