package dev.jesusmolano.alisio.core.dock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeOwnerTest {
    @Test
    fun `reconoce solo dueños de pila validos`() {
        assertEquals("stack:0", stackSwipeOwner(0))
        assertEquals("stack:7", stackSwipeOwner(7))
        assertEquals(0, swipeOwnerStackSlot("stack:0"))
        assertEquals(7, swipeOwnerStackSlot("stack:7"))
        assertTrue(isStackSwipeOwner("stack:3"))

        assertNull(swipeOwnerStackSlot("stack:-1"))
        assertNull(swipeOwnerStackSlot("stack:"))
        assertNull(swipeOwnerStackSlot("stack:abc"))
        assertNull(swipeOwnerStackSlot("com.example/.Main#0"))
        assertNull(swipeOwnerStackSlot("shortcut:com.example/id#0"))
        assertFalse(isStackSwipeOwner("stack:-1"))
        assertFalse(isStackSwipeOwner("com.example/.Main#0"))
    }

    @Test
    fun `remapSwipeOwner sigue los movimientos del dock en ida y vuelta`() {
        val count = 8
        for (from in 0 until count) {
            for (to in 0 until count) {
                val forward = dockMoves(from, to, count)
                val back = dockMoves(to, from, count)
                val owner = stackSwipeOwner(from)
                val moved = remapSwipeOwner(owner, forward)
                assertEquals(stackSwipeOwner(to), moved)
                assertEquals(owner, remapSwipeOwner(moved, back))
            }
        }
    }

    @Test
    fun `remapSwipeOwner no toca claves de app ni huecos fuera del tramo`() {
        val moves = dockMoves(2, 5, 8)
        assertEquals("com.example/.Main#0", remapSwipeOwner("com.example/.Main#0", moves))
        assertEquals("stack:1", remapSwipeOwner("stack:1", moves))
        assertEquals("stack:6", remapSwipeOwner("stack:6", moves))
        assertEquals("stack:2", remapSwipeOwner("stack:2", emptyMap()))
    }
}
