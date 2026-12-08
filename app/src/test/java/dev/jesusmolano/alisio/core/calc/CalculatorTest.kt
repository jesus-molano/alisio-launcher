package dev.jesusmolano.alisio.core.calc

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTest {
    private val es = NumberSymbols(decimal = ',', grouping = '.')
    private val en = NumberSymbols(decimal = '.', grouping = ',')

    private fun shown(input: String, symbols: NumberSymbols = es) = calculate(input, symbols)?.shown

    @Test
    fun `operaciones basicas`() {
        assertEquals("4", shown("2+2"))
        assertEquals("7", shown("10 - 3"))
        assertEquals("42", shown("6*7"))
        assertEquals("2,5", shown("5/2"))
    }

    @Test
    fun `precedencia y parentesis`() {
        assertEquals("14", shown("2+3*4"))
        assertEquals("20", shown("(2+3)*4"))
        assertEquals("-6", shown("-2*3"))
        assertEquals("1", shown("3 - -2 - 4"))
    }

    @Test
    fun `decimales con coma o punto y simbolos de teclado`() {
        assertEquals("3,75", shown("1,5 × 2.5"))
        assertEquals("4", shown("12 ÷ 3"))
        assertEquals("6", shown("2x3"))
        assertEquals("0,3", shown("0,1+0,2"))
        assertEquals("0,33333333", shown("1/3"))
    }

    @Test
    fun `al leer la coma y el punto son decimales en los dos idiomas`() {
        assertEquals("5", shown("2.5*2", es))
        assertEquals("5", shown("2,5*2", es))
        assertEquals("5", shown("2.5*2", en))
        assertEquals("5", shown("2,5*2", en))
    }

    @Test
    fun `la salida usa el decimal del idioma`() {
        assertEquals("2.5", shown("10/4", en))
        assertEquals("2,5", shown("10/4", es))
    }

    @Test
    fun `la salida agrupa los miles y lo copiado no`() {
        assertEquals("1.000.000", shown("1000*1000", es))
        assertEquals("1,000,000", shown("1000*1000", en))
        assertEquals("-1.234.567,5", shown("-1234567-0.5", es))
        assertEquals("999", shown("900+99", es))
        val copied = calculate("1000000/4*3+0.25", en)!!.copied
        assertEquals("750000.25", copied)
        assertEquals("-1234567,5", calculate("-1234567-0.5", es)!!.copied)
    }

    @Test
    fun `los separadores salen del Locale`() {
        val spanish = NumberSymbols.of(Locale.forLanguageTag("es-ES"))
        assertEquals(',', spanish.decimal)
        assertEquals('.', spanish.grouping)
        val english = NumberSymbols.of(Locale.US)
        assertEquals('.', english.decimal)
        assertEquals(',', english.grouping)
    }

    @Test
    fun `lo que no es una operacion completa devuelve null`() {
        assertNull(shown("12"))
        assertNull(shown("-5"))
        assertNull(shown("12 café"))
        assertNull(shown("2+"))
        assertNull(shown("(2+3"))
        assertNull(shown("wi-fi 6"))
        assertNull(shown("xbox 360"))
        assertNull(shown("1/0"))
        assertNull(shown(""))
    }

    @Test
    fun `formato de las respuestas en linea`() {
        assertEquals("6,21", formatNumber(6.2137119, es, answerDecimals(6.2137119)).shown)
        assertEquals("0,0006", formatNumber(0.000621, es, answerDecimals(0.000621)).shown)
        assertEquals("1,234.5", formatNumber(1234.5, en, 2).shown)
        assertEquals("1234,5", formatNumber(1234.5, es, 2).copied)
        // Un negativo que se redondea a cero no lleva signo.
        assertEquals("0", formatNumber(-0.001, es, 2).shown)
        assertEquals("-40", formatNumber(-40.0, es, 2).shown)
    }
}
