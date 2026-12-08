package dev.jesusmolano.alisio.core.agenda

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeOfDayTest {
    private fun strong(hour: Int, minute: Int = 0) = TimeOfDay(hour, minute, strong = true)

    private fun weak(hour: Int, minute: Int = 0) = TimeOfDay(hour, minute, strong = false)

    @Test
    fun `un número suelto es una hora débil`() {
        assertEquals(weak(9), parseTimeOfDay("9"))
        assertEquals(weak(0), parseTimeOfDay("0"))
        assertEquals(weak(23), parseTimeOfDay("23"))
    }

    @Test
    fun `los minutos y la h la hacen fuerte`() {
        assertEquals(strong(9, 30), parseTimeOfDay("9:30"))
        assertEquals(strong(9, 30), parseTimeOfDay("9.30"))
        assertEquals(strong(9, 30), parseTimeOfDay("9h30"))
        assertEquals(strong(18), parseTimeOfDay("18h"))
        assertEquals(strong(9, 30), parseTimeOfDay("9:30h"))
    }

    @Test
    fun `a las y at la hacen fuerte`() {
        assertEquals(strong(18), parseTimeOfDay("a las 18"))
        assertEquals(strong(1), parseTimeOfDay("a la 1"))
        assertEquals(strong(7), parseTimeOfDay("para las 7"))
        assertEquals(strong(6), parseTimeOfDay("at 6"))
        assertEquals(strong(9, 30), parseTimeOfDay("A las 9:30"))
    }

    @Test
    fun `am y pm pegados o separados`() {
        assertEquals(strong(18), parseTimeOfDay("6pm"))
        assertEquals(strong(18), parseTimeOfDay("6 pm"))
        assertEquals(strong(18), parseTimeOfDay("6 p.m."))
        assertEquals(strong(9), parseTimeOfDay("9am"))
        assertEquals(strong(19, 30), parseTimeOfDay("7:30 pm"))
        assertEquals(strong(18), parseTimeOfDay("at 6pm"))
    }

    @Test
    fun `las 12 am son las 0 y las 12 pm las 12`() {
        assertEquals(strong(0), parseTimeOfDay("12 am"))
        assertEquals(strong(0, 15), parseTimeOfDay("12:15 am"))
        assertEquals(strong(12), parseTimeOfDay("12 pm"))
    }

    @Test
    fun `franjas del día en español`() {
        assertEquals(strong(18), parseTimeOfDay("6 de la tarde"))
        assertEquals(strong(9), parseTimeOfDay("9 de la mañana"))
        assertEquals(strong(9), parseTimeOfDay("9 de la manana"))
        assertEquals(strong(22), parseTimeOfDay("10 de la noche"))
        assertEquals(strong(0), parseTimeOfDay("12 de la noche"))
        assertEquals(strong(2), parseTimeOfDay("2 de la noche"))
        assertEquals(strong(3), parseTimeOfDay("3 de la madrugada"))
        assertEquals(strong(12), parseTimeOfDay("12 de la tarde"))
        assertEquals(strong(17, 30), parseTimeOfDay("5:30 de la tarde"))
        assertEquals(strong(18), parseTimeOfDay("a las 6 de la tarde"))
        assertEquals(strong(18), parseTimeOfDay("6 por la tarde"))
        assertEquals(strong(18), parseTimeOfDay("18 de la tarde"))
    }

    @Test
    fun `franjas del día en inglés`() {
        assertEquals(strong(19), parseTimeOfDay("7 in the evening"))
        assertEquals(strong(8), parseTimeOfDay("8 in the morning"))
        assertEquals(strong(15), parseTimeOfDay("3 in the afternoon"))
        assertEquals(strong(23), parseTimeOfDay("11 at night"))
    }

    @Test
    fun `mediodía y medianoche`() {
        assertEquals(strong(12), parseTimeOfDay("mediodía"))
        assertEquals(strong(12), parseTimeOfDay("mediodia"))
        assertEquals(strong(12), parseTimeOfDay("a mediodía"))
        assertEquals(strong(12), parseTimeOfDay("noon"))
        assertEquals(strong(12), parseTimeOfDay("at noon"))
        assertEquals(strong(0), parseTimeOfDay("medianoche"))
        assertEquals(strong(0), parseTimeOfDay("midnight"))
    }

    @Test
    fun `horas que no existen`() {
        assertNull(parseTimeOfDay("24:00"))
        assertNull(parseTimeOfDay("24"))
        assertNull(parseTimeOfDay("7:60"))
        assertNull(parseTimeOfDay("7:3"))
        assertNull(parseTimeOfDay("730"))
        assertNull(parseTimeOfDay("13 pm"))
        assertNull(parseTimeOfDay("0 am"))
        assertNull(parseTimeOfDay("8 de la madrugada"))
        assertNull(parseTimeOfDay("0 de la tarde"))
        assertNull(parseTimeOfDay("18 de la mañana"))
    }

    @Test
    fun `texto que no es solo una hora`() {
        assertNull(parseTimeOfDay(""))
        assertNull(parseTimeOfDay("   "))
        assertNull(parseTimeOfDay("dentista"))
        assertNull(parseTimeOfDay("9 dentista"))
        assertNull(parseTimeOfDay("a 9"))
        assertNull(parseTimeOfDay("a las"))
        assertNull(parseTimeOfDay("25*4"))
        assertNull(parseTimeOfDay("at morning"))
    }

    @Test
    fun `dentro de una frase prefiere la hora fuerte`() {
        val words = agendaWords("el 12 a las 17 ITV")
        val match = findTimeOfDay(words)!!
        assertEquals(strong(17), match.time)
        assertEquals(2, match.start)
        assertEquals(5, match.end)
    }

    @Test
    fun `sin hora fuerte se queda con la primera débil`() {
        val match = findTimeOfDay(agendaWords("tomorrow 3 doors 4"))!!
        assertEquals(weak(3), match.time)
        assertEquals(1, match.start)
    }

    @Test
    fun `una palabra vacía corta la hora`() {
        assertNull(findTimeOfDay(listOf("a", "las", "")))
        assertEquals(weak(9), findTimeOfDay(listOf("", "9"))!!.time)
    }
}
