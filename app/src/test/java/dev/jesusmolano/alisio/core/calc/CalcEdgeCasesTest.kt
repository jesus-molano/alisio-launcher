package dev.jesusmolano.alisio.core.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Casos que antes cerraban la app o redondeaban mal en la barra: resultados que se salen de Double
 * (formatNumber no puede escribir Infinity) y el redondeo de decimales como «1,005».
 */
class CalcEdgeCasesTest {
    private val es = NumberSymbols(decimal = ',', grouping = '.')

    @Test
    fun `el redondeo parte del decimal escrito y no del binario`() {
        assertEquals("1,01", formatNumber(1.005, es, 2).shown)
        assertEquals("2,68", formatNumber(2.675, es, 2).shown)
        assertEquals("0,3", formatNumber(0.1 + 0.2, es).shown)
    }

    @Test
    fun `un porcentaje que desborda no tiene respuesta`() {
        val big = "1" + "0".repeat(200)
        assertNull(percentAnswer("$big% de $big"))
        assertNull(percentAnswer("$big + $big%"))
    }

    @Test
    fun `una conversion que desborda no tiene respuesta`() {
        assertNull(convertUnits("1" + "0".repeat(307) + " km en mm"))
    }

    @Test
    fun `un importe que desborda no tiene respuesta`() {
        val rates = CurrencyRates("EUR", mapOf("JPY" to 160.0))
        assertNull(convertCurrency(CurrencyQuery(1e308, "EUR", "JPY"), rates))
    }
}
