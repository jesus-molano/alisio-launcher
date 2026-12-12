package dev.jesusmolano.alisio.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneQueryTest {
    @Test
    fun `un movil escrito con espacios se puede marcar`() {
        val phone = dialable("600 12 34 56", calculated = false)
        assertEquals("600123456", phone?.number)
        assertEquals("600 12 34 56", phone?.text)
    }

    @Test
    fun `con prefijo internacional conserva el mas`() {
        assertEquals("+34600123456", dialable(" +34 600 123 456 ", calculated = false)?.number)
    }

    @Test
    fun `pocas cifras o letras no son un telefono`() {
        assertNull(dialable("12345", calculated = false))
        assertNull(dialable("600 12 34 5a", calculated = false))
        assertNull(dialable("alarma 7:30", calculated = false))
        assertNull(dialable("", calculated = false))
    }

    @Test
    fun `una resta con guiones sigue siendo una cuenta`() {
        assertNull(dialable("600-12-34-56", calculated = true))
        assertEquals("600123456", dialable("600-12-34-56", calculated = false)?.number)
    }

    @Test
    fun `un numero tecleado tal cual gana a la cuenta`() {
        assertEquals("+34600123456", dialable("+34600123456", calculated = true)?.number)
    }

    @Test
    fun `el mismo telefono con y sin prefijo`() {
        assertTrue(samePhone("+34 600 12 34 56", "600123456"))
        assertTrue(samePhone("0034600123456", "600-12-34-56"))
        assertFalse(samePhone("600123456", "600123457"))
    }

    @Test
    fun `los cortos se comparan enteros`() {
        assertTrue(samePhone("112", "112"))
        assertFalse(samePhone("112", "600112"))
        assertFalse(samePhone("", "600123456"))
    }

    @Test
    fun `encuentra a quien tiene el numero entre todos sus telefonos`() {
        val people =
            listOf(
                "Laura" to listOf("+34 911 22 33 44", "+34 600 12 34 56"),
                "Pablo" to listOf("622 00 00 00"),
                "Sin" to emptyList()
            )
        assertEquals(listOf("Laura"), ownersOf("600123456", people) { it.second }.map { it.first })
        assertEquals(emptyList<String>(), ownersOf("699999999", people) { it.second }.map { it.first })
    }
}
