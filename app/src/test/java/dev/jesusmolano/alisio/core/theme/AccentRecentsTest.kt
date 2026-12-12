package dev.jesusmolano.alisio.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccentRecentsTest {
    @Test
    fun readsHexWithOrWithoutHash() {
        assertEquals(0xFFFF7A59.toInt(), parseHexColor("#FF7A59"))
        assertEquals(0xFFFF7A59.toInt(), parseHexColor("ff7a59"))
        assertEquals(0xFFFF7A59.toInt(), parseHexColor("  #ff7A59 "))
    }

    @Test
    fun rejectsIncompleteOrInvalidHex() {
        assertNull(parseHexColor(""))
        assertNull(parseHexColor("#FF7A5"))
        assertNull(parseHexColor("#FF7A59AA"))
        assertNull(parseHexColor("#GG7A59"))
        assertNull(parseHexColor("##FF7A59"))
    }

    @Test
    fun newColorGoesFirstWithoutDuplicates() {
        val recents = listOf(0xFF111111.toInt(), 0xFF222222.toInt())
        assertEquals(
            listOf(0xFF222222.toInt(), 0xFF111111.toInt()),
            rememberRecentAccent(recents, 0xFF222222.toInt())
        )
    }

    @Test
    fun oldestLeavesWhenFull() {
        val full = (1..RECENT_ACCENTS_LIMIT).map { 0xFF000000.toInt() or it }
        val next = rememberRecentAccent(full, 0xFFABCDEF.toInt())
        assertEquals(RECENT_ACCENTS_LIMIT, next.size)
        assertEquals(0xFFABCDEF.toInt(), next.first())
        assertEquals(full.dropLast(1), next.drop(1))
    }

    @Test
    fun storedTextRoundTripsAndSkipsGarbage() {
        val recents = listOf(0xFFFF7A59.toInt(), 0xFF3366CC.toInt())
        assertEquals("FF7A59,3366CC", formatRecentAccents(recents))
        assertEquals(recents, parseRecentAccents("FF7A59,3366CC"))
        assertEquals(recents, parseRecentAccents("FF7A59,xyz,3366CC,FF7A59"))
        assertEquals(emptyList<Int>(), parseRecentAccents(null))
        assertEquals(emptyList<Int>(), parseRecentAccents(""))
    }
}
