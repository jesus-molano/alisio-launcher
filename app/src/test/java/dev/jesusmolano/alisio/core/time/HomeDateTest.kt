package dev.jesusmolano.alisio.core.time

import dev.jesusmolano.alisio.core.theme.PlateDensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeDateTest {
    @Test
    fun dateSkeletonPerStyle() {
        assertEquals("EEEEdMMMM", dateSkeleton(DateStyle.LONG))
        assertEquals("EEEdMMM", dateSkeleton(DateStyle.SHORT))
        assertNull(dateSkeleton(DateStyle.HIDDEN))
    }

    @Test
    fun `la fecha en dos renglones dice lo mismo que en uno`() {
        DateStyle.entries.forEach { style ->
            assertEquals(dateSkeleton(style), datePartSkeletons(style)?.let { (weekday, day) -> weekday + day })
        }
    }

    @Test
    fun parseFallsBackToCurrentLook() {
        assertEquals(DateStyle.LONG, DateStyle.parse(null))
        assertEquals(DateStyle.LONG, DateStyle.parse("other"))
        assertEquals(DateStyle.HIDDEN, DateStyle.parse("hidden"))
        assertEquals(ClockAlign.START, ClockAlign.parse(null))
        assertEquals(ClockAlign.CENTER, ClockAlign.parse("center"))
        assertEquals(PlateDensity.NORMAL, PlateDensity.parse(null))
        assertEquals(PlateDensity.COMPACT, PlateDensity.parse("compact"))
    }

    @Test
    fun idsRoundTrip() {
        DateStyle.entries.forEach { assertEquals(it, DateStyle.parse(it.id)) }
        ClockAlign.entries.forEach { assertEquals(it, ClockAlign.parse(it.id)) }
        PlateDensity.entries.forEach { assertEquals(it, PlateDensity.parse(it.id)) }
    }
}
