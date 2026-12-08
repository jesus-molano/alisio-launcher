package dev.jesusmolano.alisio.core.time

import dev.jesusmolano.alisio.core.agenda.parseDay
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DaysUntilTest {
    // Martes 8 de diciembre de 2026, el mismo «hoy» que usa DateWordsTest en el plan.
    private val today = LocalDate.of(2026, 12, 8)

    private fun days(input: String): Long? = daysUntil(input, today)?.days

    @Test
    fun `fecha con mes escrito en espanol y en ingles`() {
        assertEquals(DaysUntil(LocalDate.of(2026, 12, 25), 17), daysUntil("días hasta 25 dic", today))
        assertEquals(17L, days("dias hasta 25 de diciembre"))
        assertEquals(17L, days("cuántos días faltan para el 25 de diciembre"))
        assertEquals(17L, days("¿Cuántos días quedan para el 25 dic?"))
        assertEquals(17L, days("days until dec 25"))
        assertEquals(17L, days("days until december 25th"))
        assertEquals(17L, days("how many days until the 25th december"))
        assertEquals(17L, days("days to 25 dec"))
    }

    @Test
    fun `fecha en numeros`() {
        assertEquals(17L, days("dias hasta 25/12"))
        assertEquals(17L, days("dias hasta 25-12"))
        assertEquals(17L, days("dias hasta 25.12"))
        // Orden estadounidense cuando el español no existe.
        assertEquals(17L, days("days until 12/25"))
    }

    @Test
    fun `hoy es cero`() {
        assertEquals(0L, days("dias hasta hoy"))
        assertEquals(0L, days("dias hasta 8 dic"))
        assertEquals(0L, days("days until today"))
    }

    @Test
    fun `cambio de anio`() {
        assertEquals(DaysUntil(LocalDate.of(2027, 1, 6), 29), daysUntil("días hasta 6 ene", today))
        assertEquals(DaysUntil(LocalDate.of(2027, 12, 7), 364), daysUntil("días hasta 7 dic", today))
        assertEquals(24L, days("dias hasta año nuevo"))
        assertEquals(24L, days("days until new year"))
    }

    @Test
    fun `anio escrito`() {
        assertEquals(LocalDate.of(2027, 12, 25), daysUntil("dias hasta 25 dic 2027", today)?.date)
        assertEquals(382L, days("dias hasta 25 de diciembre de 2027"))
        assertEquals(382L, days("days until dec 25, 2027"))
        assertEquals(382L, days("dias hasta 25/12/2027"))
        assertEquals(382L, days("dias hasta 25/12/27"))
        // Un año pasado da días en negativo.
        assertEquals(-2533L, days("dias hasta 1/1/2020"))
    }

    @Test
    fun `29 de febrero salta al siguiente bisiesto`() {
        assertEquals(LocalDate.of(2028, 2, 29), daysUntil("dias hasta 29 feb", today)?.date)
    }

    @Test
    fun `palabras de dia con y sin tilde`() {
        assertEquals(1L, days("días hasta mañana"))
        assertEquals(1L, days("dias hasta manana"))
        assertEquals(2L, days("dias hasta pasado manana"))
        assertEquals(1L, days("days until tomorrow"))
    }

    @Test
    fun `dias de la semana`() {
        assertEquals(1L, days("días hasta el miércoles"))
        assertEquals(1L, days("dias hasta el miercoles"))
        assertEquals(4L, days("dias para el sabado"))
        assertEquals(6L, days("dias hasta el lunes"))
        // El mismo día de la semana que hoy es dentro de una semana.
        assertEquals(7L, days("dias hasta el martes"))
        assertEquals(3L, days("days until friday"))
    }

    @Test
    fun `fiestas de fecha fija`() {
        assertEquals(17L, days("dias hasta navidad"))
        assertEquals(17L, days("days until christmas"))
        assertEquals(16L, days("dias para nochebuena"))
        assertEquals(23L, days("dias hasta nochevieja"))
        assertEquals(29L, days("dias hasta reyes"))
    }

    @Test
    fun `lee las fechas igual que la agenda`() {
        // El mismo lector (parseDay): lo que entiende la agenda vale aquí sin otra lista de palabras.
        listOf("12 de enero", "jan 12th", "el viernes", "pasado mañana", "el 20").forEach { words ->
            assertEquals(words, parseDay(words, today), daysUntil("dias hasta $words", today)?.date)
        }
        assertEquals(12L, days("dias hasta el 20"))
    }

    @Test
    fun `lo que no es la pregunta devuelve null`() {
        assertNull(days("lunes"))
        assertNull(days("9 reinas"))
        assertNull(days("2 x 3"))
        assertNull(days("25 dic"))
        assertNull(days("dias hasta"))
        assertNull(days("dias hasta 31 feb"))
        assertNull(days("dias hasta 32 dic"))
        assertNull(days("dias hasta 25 diciembrito"))
        assertNull(days("dias hasta 13/13"))
        assertNull(days("dias hasta el concierto"))
        assertNull(days("hora en tokio"))
    }
}
