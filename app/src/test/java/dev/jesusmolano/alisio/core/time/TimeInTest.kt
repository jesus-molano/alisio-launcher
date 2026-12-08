package dev.jesusmolano.alisio.core.time

import java.time.Instant
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeInTest {
    // 8 de diciembre de 2026 a las 12:00 UTC: invierno en el norte y verano en el sur.
    private val now = Instant.parse("2026-12-08T12:00:00Z")

    private fun localTime(input: String): LocalTime? = timeIn(input, now)?.time?.toLocalTime()

    @Test
    fun `hora en espanol y en ingles`() {
        assertEquals(LocalTime.of(21, 0), localTime("hora en tokio"))
        assertEquals("Tokio", timeIn("hora en tokio", now)?.city)
        assertEquals(LocalTime.of(21, 0), localTime("time in tokyo"))
        assertEquals("Tokyo", timeIn("time in tokyo", now)?.city)
        assertEquals(LocalTime.of(7, 0), localTime("¿Qué hora es en Nueva York?"))
        assertEquals(LocalTime.of(7, 0), localTime("what time is it in new york"))
        assertEquals(LocalTime.of(12, 0), localTime("la hora en londres"))
    }

    @Test
    fun `con y sin tilde`() {
        assertEquals(LocalTime.of(15, 0), localTime("hora en moscú"))
        assertEquals(LocalTime.of(15, 0), localTime("hora en moscu"))
        assertEquals("Bogotá", timeIn("hora en bogota", now)?.city)
        assertEquals(LocalTime.of(6, 0), localTime("hora en Ciudad de México"))
        assertEquals(LocalTime.of(13, 0), localTime("hora en parís"))
    }

    @Test
    fun `horario de verano segun la fecha`() {
        // En diciembre Sídney va a UTC+11 y en julio a UTC+10.
        assertEquals(LocalTime.of(23, 0), localTime("hora en sidney"))
        val july = Instant.parse("2026-07-08T12:00:00Z")
        assertEquals(LocalTime.of(22, 0), timeIn("hora en sidney", july)?.time?.toLocalTime())
        assertEquals(LocalTime.of(8, 0), timeIn("hora en nueva york", july)?.time?.toLocalTime())
    }

    @Test
    fun `el mismo instante en otra zona`() {
        assertEquals(now, timeIn("hora en madrid", now)?.time?.toInstant())
    }

    @Test
    fun `lo que no es la pregunta devuelve null`() {
        assertNull(timeIn("tokio", now))
        assertNull(timeIn("hora en", now))
        assertNull(timeIn("hora en narnia", now))
        assertNull(timeIn("lunes", now))
        assertNull(timeIn("9 reinas", now))
        assertNull(timeIn("2 x 3", now))
        assertNull(timeIn("horario en tokio", now))
        assertNull(timeIn("dias hasta 25 dic", now))
    }
}
