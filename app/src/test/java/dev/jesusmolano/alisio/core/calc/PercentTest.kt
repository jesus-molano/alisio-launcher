package dev.jesusmolano.alisio.core.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PercentTest {
    @Test
    fun `porcentaje de una cantidad`() {
        assertEquals(PercentAnswer(PercentKind.OF, 15.0, 80.0, 12.0), percentAnswer("15% de 80"))
        assertEquals(PercentAnswer(PercentKind.OF, 15.0, 80.0, 12.0), percentAnswer("15 % of 80"))
        assertEquals(PercentAnswer(PercentKind.OF, 20.0, 50.0, 10.0), percentAnswer("20 por ciento de 50"))
        assertEquals(PercentAnswer(PercentKind.OF, 20.0, 50.0, 10.0), percentAnswer("20 percent of 50"))
        assertEquals(PercentAnswer(PercentKind.OF, 10.0, 200.0, 20.0), percentAnswer("10% del 200"))
    }

    @Test
    fun `decimales con coma o punto`() {
        assertEquals(1.25, percentAnswer("2,5% de 50")!!.result, 1e-9)
        assertEquals(1.25, percentAnswer("2.5% of 50")!!.result, 1e-9)
        assertEquals(10.5, percentAnswer("50% de 21")!!.result, 1e-9)
    }

    @Test
    fun `sumar y restar un porcentaje`() {
        assertEquals(PercentAnswer(PercentKind.PLUS, 15.0, 80.0, 92.0), percentAnswer("80 + 15%"))
        assertEquals(PercentAnswer(PercentKind.MINUS, 15.0, 80.0, 68.0), percentAnswer("80 - 15 %"))
        assertEquals(PercentAnswer(PercentKind.PLUS, 21.0, 100.0, 121.0), percentAnswer("100+21%"))
    }

    @Test
    fun `el calculo no coge las sumas con porcentaje`() {
        assertNull(calculate("80 + 15%", NumberSymbols(',', '.')))
    }

    @Test
    fun `lo que no es un porcentaje devuelve null`() {
        assertNull(percentAnswer("15%"))
        assertNull(percentAnswer("15% de"))
        assertNull(percentAnswer("de 80"))
        assertNull(percentAnswer("2 x 3"))
        assertNull(percentAnswer("lunes"))
        assertNull(percentAnswer("9 reinas"))
        assertNull(percentAnswer("15% de descuento"))
        assertNull(percentAnswer("80 * 15%"))
    }
}
