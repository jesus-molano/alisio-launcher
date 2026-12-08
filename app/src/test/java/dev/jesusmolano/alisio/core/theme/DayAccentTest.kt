package dev.jesusmolano.alisio.core.theme

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DayAccentTest {
    private val text = 0xFF0B0C0E.toInt()
    private val teal = 0xFF6FD6C6.toInt()
    private val amber = 0xFFF2B872.toInt()
    private val sun = SunMinutes(sunrise = 8 * 60, sunset = 18 * 60)

    @Test
    fun `de noche, de dia y a medias`() {
        assertEquals(0f, daylight(3 * 60, sun), 0f)
        assertEquals(1f, daylight(13 * 60, sun), 0f)
        assertEquals(0.5f, daylight(8 * 60, sun), 0.01f)
        assertEquals(0.5f, daylight(18 * 60, sun), 0.01f)
        assertEquals(0f, daylight(23 * 60, sun), 0f)
    }

    @Test
    fun `el cambio es suave, sin saltos de un minuto a otro`() {
        val steps = (0 until DAY_MINUTES).map { daylight(it, sun) }
        assertTrue(steps.zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) < 0.02f })
    }

    @Test
    fun `los extremos son los dos tonos elegidos`() {
        assertEquals(teal, dayAccent(teal, amber, 1f, text))
        assertEquals(amber, dayAccent(teal, amber, 0f, text))
    }

    @Test
    fun `la mezcla siempre se lee`() {
        val navy = 0xFF1A237E.toInt()
        (0..10).forEach { step ->
            assertTrue(isLegibleAccent(dayAccent(teal, navy, step / 10f, text), text))
        }
    }

    @Test
    fun `salida y puesta en Madrid en verano`() {
        val madrid = sunMinutes(LocalDate.of(2026, 6, 21), ZoneId.of("Europe/Madrid"), 40.42, -3.70)
        // El OAN da 6:44 y 21:48 para ese día.
        assertEquals((6 * 60 + 44).toDouble(), madrid.sunrise.toDouble(), 3.0)
        assertEquals((21 * 60 + 48).toDouble(), madrid.sunset.toDouble(), 3.0)
    }

    @Test
    fun `sin ubicacion se usa la zona horaria`() {
        val guess = sunMinutes(LocalDate.of(2026, 3, 20), ZoneId.of("Europe/Madrid"), null, null)
        // Una hora sobre UTC es la longitud 15° E: en el equinoccio, hacia las 6:05 y las 18:15.
        assertTrue(guess.sunrise in 5 * 60 + 45..6 * 60 + 30)
        assertTrue(guess.sunset in 17 * 60 + 45..18 * 60 + 45)
    }

    @Test
    fun `la franja tiene un color por media hora`() {
        val strip = dayStrip(teal, amber, sun, text)
        assertEquals(48, strip.size)
        assertEquals(amber, strip.first())
        assertEquals(teal, strip[26])
    }

    @Test
    fun `a mediodia manda el de dia hasta la puesta`() {
        assertEquals(AccentNow(AccentPhase.DAY, sun.sunset), accentPhase(12 * 60, sun))
    }

    @Test
    fun `a las once de la noche manda la noche hasta la salida de manana`() {
        assertEquals(AccentNow(AccentPhase.NIGHT, sun.sunrise + DAY_MINUTES), accentPhase(23 * 60, sun))
        // Pasada la medianoche, la salida ya es la de hoy.
        assertEquals(AccentNow(AccentPhase.NIGHT, sun.sunrise), accentPhase(3 * 60, sun))
    }

    @Test
    fun `en la hora y media del paso cambia hasta que acaba`() {
        assertEquals(AccentNow(AccentPhase.DUSK, 18 * 60 + 45), accentPhase(18 * 60 - 45, sun))
        assertEquals(AccentNow(AccentPhase.DUSK, 18 * 60 + 45), accentPhase(18 * 60 + 44, sun))
        assertEquals(AccentNow(AccentPhase.DUSK, 8 * 60 + 45), accentPhase(8 * 60, sun))
        // Fuera del paso, a cada lado, ya manda uno de los dos tonos.
        assertEquals(AccentPhase.NIGHT, accentPhase(18 * 60 + 45, sun).phase)
        assertEquals(AccentPhase.DAY, accentPhase(18 * 60 - 46, sun).phase)
    }

    @Test
    fun `el tramo coincide con lo que pinta la franja`() {
        (0 until DAY_MINUTES).forEach { minute ->
            val light = daylight(minute, sun)
            when (accentPhase(minute, sun).phase) {
                AccentPhase.DAY -> assertEquals(1f, light, 0f)
                AccentPhase.NIGHT -> assertEquals(0f, light, 0f)
                AccentPhase.DUSK -> Unit
            }
        }
    }

    @Test
    fun `con dias polares o salidas raras no falla`() {
        val polar = sunMinutes(LocalDate.of(2026, 6, 21), ZoneId.of("Europe/Oslo"), 78.22, 15.65)
        val odd = SunMinutes(sunrise = 10, sunset = DAY_MINUTES - 10)
        val short = SunMinutes(sunrise = 12 * 60, sunset = 12 * 60 + 30)
        listOf(polar, odd, short).forEach { sun ->
            (-60 until DAY_MINUTES + 60).forEach { minute ->
                val now = accentPhase(minute, sun)
                assertTrue(now.until > Math.floorMod(minute, DAY_MINUTES))
                assertTrue(now.until <= Math.floorMod(minute, DAY_MINUTES) + DAY_MINUTES)
            }
        }
    }

    @Test
    fun `el tono de noche propio ilegible se vuelve legible`() {
        val palette = listOf(teal, 0xFF8FB4FF.toInt(), amber, 0xFFC9A7FF.toInt())
        val navy = 0xFF1A237E.toInt()
        val night = nightAccent(CUSTOM_ACCENT, navy, palette, text)
        assertTrue(isLegibleAccent(night, text))
        assertEquals(legibleAccent(navy, text), night)
        // Uno que ya se lee no cambia.
        assertEquals(amber, nightAccent(CUSTOM_ACCENT, amber, palette, text))
    }

    @Test
    fun `el propio sin color o un indice raro cae en el de serie`() {
        // El orden real de la paleta: turquesa, azul, ámbar y lila; el de serie es el ámbar.
        val palette = listOf(teal, 0xFF8FB4FF.toInt(), amber, 0xFFC9A7FF.toInt())
        assertEquals(amber, palette[DEFAULT_NIGHT_ACCENT])
        assertEquals(amber, nightAccent(CUSTOM_ACCENT, null, palette, text))
        assertEquals(amber, nightAccent(9, null, palette, text))
        assertEquals(amber, nightAccent(2, 0xFF1A237E.toInt(), palette, text))
    }

    @Test
    fun `el circulo marcado de noche es el que se usa`() {
        assertEquals(CUSTOM_ACCENT, nightAccentIndex(CUSTOM_ACCENT, 0xFF1A237E.toInt(), 4))
        assertEquals(DEFAULT_NIGHT_ACCENT, nightAccentIndex(CUSTOM_ACCENT, null, 4))
        assertEquals(DEFAULT_NIGHT_ACCENT, nightAccentIndex(9, null, 4))
        assertEquals(1, nightAccentIndex(1, 0xFF1A237E.toInt(), 4))
    }

    @Test
    fun `dos tonos iguales no se distinguen`() {
        assertFalse(accentsDiffer(teal, teal))
        assertTrue(accentsDiffer(teal, amber))
    }
}
