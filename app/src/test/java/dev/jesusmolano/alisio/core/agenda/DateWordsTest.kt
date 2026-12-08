package dev.jesusmolano.alisio.core.agenda

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DateWordsTest {
    // Martes 8 de diciembre de 2026.
    private val today = LocalDate.of(2026, 12, 8)

    private fun day(text: String) = parseDay(text, today)

    private fun date(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)

    @Test
    fun `hoy mañana y pasado mañana`() {
        assertEquals(today, day("hoy"))
        assertEquals(today, day("today"))
        assertEquals(today, day("esta noche"))
        assertEquals(today, day("tonight"))
        assertEquals(today, day("esta mañana"))
        assertEquals(date(12, 9), day("mañana"))
        assertEquals(date(12, 9), day("tomorrow"))
        assertEquals(date(12, 10), day("pasado mañana"))
        assertEquals(date(12, 10), day("day after tomorrow"))
        assertEquals(date(12, 10), day("the day after tomorrow"))
    }

    @Test
    fun `palabras escritas sin tilde`() {
        assertEquals(date(12, 9), day("manana"))
        assertEquals(date(12, 10), day("pasado manana"))
        assertEquals(date(12, 9), day("miercoles"))
        assertEquals(date(12, 12), day("sabado"))
        assertEquals(date(12, 9), day("MAÑANA"))
        assertEquals(date(12, 12), day("Sábado"))
    }

    @Test
    fun `día de la semana es siempre el siguiente`() {
        assertEquals(date(12, 14), day("lunes"))
        assertEquals(date(12, 15), day("martes"))
        assertEquals(date(12, 9), day("miércoles"))
        assertEquals(date(12, 10), day("jueves"))
        assertEquals(date(12, 11), day("viernes"))
        assertEquals(date(12, 12), day("sábado"))
        assertEquals(date(12, 13), day("domingo"))
        assertEquals(date(12, 14), day("monday"))
        assertEquals(date(12, 15), day("tuesday"))
        assertEquals(date(12, 13), day("sunday"))
    }

    @Test
    fun `día de la semana con el este o próximo`() {
        assertEquals(date(12, 14), day("el lunes"))
        assertEquals(date(12, 14), day("este lunes"))
        assertEquals(date(12, 14), day("el próximo lunes"))
        assertEquals(date(12, 11), day("next friday"))
        assertEquals(date(12, 11), day("on friday"))
        assertEquals(date(12, 11), day("this friday"))
    }

    @Test
    fun `el número es este mes o el siguiente`() {
        assertEquals(date(12, 12), day("el 12"))
        assertEquals(today, day("el 8"))
        assertEquals(date(12, 31), day("el 31"))
        assertEquals(date(1, 5, 2027), day("el 5"))
        assertEquals(date(12, 12), day("el día 12"))
        assertEquals(date(12, 12), day("on the 12th"))
        assertEquals(date(12, 12), day("the 12th"))
        assertEquals(date(12, 12), day("12th"))
        assertEquals(date(1, 1, 2027), day("the 1st"))
    }

    @Test
    fun `el 31 salta a un mes que lo tenga`() {
        assertEquals(date(3, 31, 2027), parseDay("el 31", LocalDate.of(2027, 2, 10)))
        assertEquals(date(5, 31, 2027), parseDay("el 31", LocalDate.of(2027, 4, 15)))
        assertEquals(date(3, 30, 2027), parseDay("el 30", LocalDate.of(2027, 2, 1)))
    }

    @Test
    fun `día y mes en español`() {
        assertEquals(date(1, 12, 2027), day("12 de enero"))
        assertEquals(date(1, 12, 2027), day("el 12 de enero"))
        assertEquals(date(12, 25), day("25 dic"))
        assertEquals(date(12, 25), day("25 de diciembre"))
        assertEquals(date(3, 29, 2027), day("29 de marzo"))
        assertEquals(today, day("8 de diciembre"))
        assertEquals(date(12, 7, 2027), day("7 de diciembre"))
        assertEquals(date(9, 1, 2027), day("1 de setiembre"))
    }

    @Test
    fun `mes y día en inglés`() {
        assertEquals(date(1, 12, 2027), day("jan 12"))
        assertEquals(date(1, 12, 2027), day("january 12th"))
        assertEquals(date(1, 12, 2027), day("12th of january"))
        assertEquals(date(12, 25), day("dec 25"))
        assertEquals(date(5, 3, 2027), day("may 3"))
    }

    @Test
    fun `con el año escrito`() {
        assertEquals(date(1, 12, 2027), day("12 de enero de 2027"))
        assertEquals(date(1, 12, 2028), day("12 enero 2028"))
        assertEquals(date(1, 12, 2027), day("january 12, 2027"))
        // Con el año escrito se respeta aunque ya haya pasado.
        assertEquals(date(1, 12, 2026), day("12 de enero de 2026"))
    }

    @Test
    fun `fecha con barras día y mes`() {
        assertEquals(date(1, 12, 2027), day("12/1"))
        assertEquals(today, day("8/12"))
        assertEquals(date(12, 1, 2027), day("1/12"))
        assertEquals(date(1, 12, 2027), day("12/1/2027"))
        assertEquals(date(1, 12, 2027), day("12/1/27"))
    }

    @Test
    fun `el 29 de febrero espera al año bisiesto`() {
        assertEquals(date(2, 29, 2028), day("29 de febrero"))
        assertNull(day("29 de febrero de 2027"))
    }

    @Test
    fun `fechas que no existen`() {
        assertNull(day("31 de febrero"))
        assertNull(day("32 de enero"))
        assertNull(day("el 32"))
        assertNull(day("el 0"))
        assertNull(day("13/13"))
        assertNull(day("0/1"))
    }

    @Test
    fun `texto que no es solo una fecha`() {
        assertNull(day(""))
        assertNull(day("12"))
        assertNull(day("el"))
        assertNull(day("spotify"))
        assertNull(day("mañana 9"))
        assertNull(day("lunes cena"))
        assertNull(day("9 de la mañana"))
        assertNull(day("enero"))
        assertNull(day("25*4"))
    }

    @Test
    fun `de la mañana es la hora y no el día`() {
        assertNull(findDay(agendaWords("dentista 9 de la mañana"), today))
        assertNull(findDay(agendaWords("dentista 9 de la manana"), today))
        assertNull(findDay(agendaWords("cena 9 por la mañana"), today))
        val both = findDay(agendaWords("mañana 9 de la mañana"), today)!!
        assertEquals(date(12, 9), both.date)
        assertEquals(0, both.start)
        assertEquals(1, both.end)
    }

    @Test
    fun `busca la fecha dentro de una frase`() {
        val match = findDay(agendaWords("dentista el lunes a las 9"), today)!!
        assertEquals(date(12, 14), match.date)
        assertEquals(1, match.start)
        assertEquals(3, match.end)
        assertNull(findDay(agendaWords("la casa de papel 3"), today))
        assertNull(findDay(agendaWords("12 café"), today))
        assertNull(findDay(agendaWords("calle 12"), today))
    }

    @Test
    fun `desde salta las palabras anteriores`() {
        assertNull(findDay(agendaWords("mañana cena"), today, from = 1))
    }
}
