package dev.jesusmolano.alisio.core.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetScrollBarrierTest {
    @Test
    fun handleAndHeaderOnlyAlwaysConsumesDownwardPostScrollAndFling() {
        val gate = SheetDragGate(SheetDismissPolicy.HANDLE_AND_HEADER_ONLY)

        assertTrue(gate.shouldConsumePostScroll(availableY = 12f, consumedY = 0f))
        assertFalse(gate.shouldConsumePostScroll(availableY = -8f, consumedY = 0f))
        assertTrue(gate.shouldConsumePostFling(availableY = 300f))
        assertFalse(gate.shouldConsumePostFling(availableY = -300f))
    }

    @Test
    fun contentFromTopAllowsDismissWhenStartedAtTopWithoutScrolling() {
        val gate = SheetDragGate(SheetDismissPolicy.CONTENT_FROM_TOP)

        assertFalse(gate.shouldConsumePostScroll(availableY = 24f, consumedY = 0f))
        assertFalse(gate.shouldConsumePostFling(availableY = 400f))
    }

    @Test
    fun contentFromTopBlocksDismissAfterListScrolledInSameGesture() {
        val gate = SheetDragGate(SheetDismissPolicy.CONTENT_FROM_TOP)

        assertTrue(gate.shouldConsumePostScroll(availableY = 4f, consumedY = 30f))
        assertTrue(gate.shouldConsumePostScroll(availableY = 40f, consumedY = 0f))
        assertTrue(gate.shouldConsumePostFling(availableY = 250f))
    }

    @Test
    fun contentFromTopBlocksAfterPreScrollConsumesAndResetsAfterFling() {
        val gate = SheetDragGate(SheetDismissPolicy.CONTENT_FROM_TOP)
        gate.onContentScrolled(consumedY = -20f)

        assertTrue(gate.shouldConsumePostScroll(availableY = 18f, consumedY = 0f))
        assertTrue(gate.shouldConsumePostFling(availableY = 150f))

        // Siguiente gesto limpio desde arriba vuelve a permitir cerrar.
        assertFalse(gate.shouldConsumePostScroll(availableY = 18f, consumedY = 0f))
        assertFalse(gate.shouldConsumePostFling(availableY = 150f))
    }
}
