package dev.jesusmolano.alisio.core.calc

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyTest {
    // Tipos inventados con base EUR, como los publica el BCE.
    private val rates = CurrencyRates("EUR", mapOf("USD" to 1.25, "GBP" to 0.8, "JPY" to 160.0))

    @Test
    fun `lee codigos, nombres y simbolos`() {
        assertEquals(CurrencyQuery(50.0, "USD", "EUR"), parseCurrencyQuery("50 usd en euros"))
        assertEquals(CurrencyQuery(100.0, "EUR", "USD"), parseCurrencyQuery("100 eur to usd"))
        assertEquals(CurrencyQuery(20.0, "USD", "EUR"), parseCurrencyQuery("20$ a €"))
        assertEquals(CurrencyQuery(20.0, "USD", "EUR"), parseCurrencyQuery("20 $ en €"))
        assertEquals(CurrencyQuery(10.0, "GBP", "EUR"), parseCurrencyQuery("10 libras a euros"))
        assertEquals(CurrencyQuery(5.0, "EUR", "JPY"), parseCurrencyQuery("5 euros in yen"))
        assertEquals(CurrencyQuery(3.0, "USD", "GBP"), parseCurrencyQuery("3 dollars into pounds"))
        assertEquals(CurrencyQuery(7.0, "MXN", "USD"), parseCurrencyQuery("7 pesos mexicanos a dólares"))
    }

    @Test
    fun `simbolo delante del numero`() {
        assertEquals(CurrencyQuery(20.0, "USD", "EUR"), parseCurrencyQuery("$20 a eur"))
        assertEquals(CurrencyQuery(20.5, "EUR", "USD"), parseCurrencyQuery("€ 20,5 in usd"))
        assertEquals(CurrencyQuery(9.99, "GBP", "USD"), parseCurrencyQuery("£9.99 to \$"))
    }

    @Test
    fun `mayusculas, tildes y espacios dan igual`() {
        assertEquals(CurrencyQuery(50.0, "USD", "EUR"), parseCurrencyQuery("  50   USD  en  Euros "))
        assertEquals(CurrencyQuery(2.0, "USD", "EUR"), parseCurrencyQuery("2 dólares a euros"))
    }

    @Test
    fun `lo que no es una divisa devuelve null`() {
        assertNull(parseCurrencyQuery("50 usd"))
        assertNull(parseCurrencyQuery("usd en euros"))
        assertNull(parseCurrencyQuery("50 usd en usd"))
        assertNull(parseCurrencyQuery("50 usd en km"))
        assertNull(parseCurrencyQuery("10 libras a kg"))
        assertNull(parseCurrencyQuery("10 km en millas"))
        assertNull(parseCurrencyQuery("-5 usd a eur"))
        assertNull(parseCurrencyQuery("9 reinas"))
        assertNull(parseCurrencyQuery("lunes"))
        assertNull(parseCurrencyQuery("2 x 3"))
        assertNull(parseCurrencyQuery("50 usd euros"))
    }

    @Test
    fun `convierte pasando por la base`() {
        val usdToEur = convertCurrency(CurrencyQuery(50.0, "USD", "EUR"), rates)!!
        assertEquals(40.0, usdToEur.result, 1e-9)
        assertEquals(0.8, usdToEur.rate, 1e-9)

        assertEquals(125.0, convertCurrency(CurrencyQuery(100.0, "EUR", "USD"), rates)!!.result, 1e-9)
        // Entre dos monedas que no son la base: 10 USD = 8 EUR = 6,4 GBP.
        assertEquals(6.4, convertCurrency(CurrencyQuery(10.0, "USD", "GBP"), rates)!!.result, 1e-9)
        assertEquals(1280.0, convertCurrency(CurrencyQuery(10.0, "USD", "JPY"), rates)!!.result, 1e-9)
    }

    @Test
    fun `de lo leido a lo convertido`() {
        val query = parseCurrencyQuery("20$ a €")!!
        assertEquals(16.0, convertCurrency(query, rates)!!.result, 1e-9)
    }

    @Test
    fun `sin tipo para una moneda no hay conversion`() {
        assertNull(convertCurrency(CurrencyQuery(1.0, "CHF", "EUR"), rates))
        assertNull(convertCurrency(CurrencyQuery(1.0, "EUR", "CHF"), rates))
        val broken = CurrencyRates("EUR", mapOf("USD" to 0.0, "GBP" to Double.NaN))
        assertNull(convertCurrency(CurrencyQuery(1.0, "USD", "EUR"), broken))
        assertNull(convertCurrency(CurrencyQuery(1.0, "EUR", "GBP"), broken))
    }

    @Test
    fun `codigo por nombre`() {
        assertEquals("EUR", currencyCode("€"))
        assertEquals("USD", currencyCode("usd"))
        assertEquals("GBP", currencyCode("libras esterlinas"))
        assertNull(currencyCode("km"))
    }

    @Test
    fun `lee la respuesta de frankfurter`() {
        val json = """{"amount":1.0,"base":"EUR","date":"2026-12-07","rates":{"USD":1.0512,"JPY":158,"GBP":0.83}}"""
        val dated = parseEcbRates(json)!!
        assertEquals(LocalDate.of(2026, 12, 7), dated.date)
        assertEquals("EUR", dated.rates.base)
        assertEquals(1.0512, dated.rates.rate("USD")!!, 1e-9)
        assertEquals(158.0, dated.rates.rate("JPY")!!, 1e-9)
        val conversion = convertCurrency(CurrencyQuery(100.0, "USD", "EUR"), dated.rates)!!
        assertEquals(95.13, conversion.result, 0.01)
    }

    @Test
    fun `una respuesta rara no da tipos`() {
        assertNull(parseEcbRates("<html>error</html>"))
        assertNull(parseEcbRates("""{"message":"not found"}"""))
        assertNull(parseEcbRates("""{"base":"EUR","date":"ayer","rates":{"USD":1.05}}"""))
        assertNull(parseEcbRates("""{"base":"EUR","date":"2026-12-07","rates":{}}"""))
        // Un tipo cero o negativo no vale: dividiría entre cero al convertir.
        assertNull(parseEcbRates("""{"base":"EUR","date":"2026-12-07","rates":{"USD":0}}"""))
    }

    @Test
    fun `la cache dura un dia`() {
        val fetched = 1_000_000_000L
        assertTrue(ratesExpired(null, fetched))
        assertFalse(ratesExpired(fetched, fetched + RATES_MAX_AGE_MILLIS - 1))
        assertTrue(ratesExpired(fetched, fetched + RATES_MAX_AGE_MILLIS))
        // Reloj atrasado a mano: se vuelve a pedir en vez de quedarse con la caché para siempre.
        assertTrue(ratesExpired(fetched, fetched - 1))
    }

    @Test
    fun `toda moneda de la lista sale en una respuesta real de frankfurter`() {
        // Respuesta de /v1/latest del 8 de diciembre de 2026, guardada tal cual: si la barra lee una
        // moneda que el BCE no publica, pediría los tipos y nunca podría convertirla.
        val json = javaClass.getResource("/frankfurter_latest.json")!!.readText()
        val rates = parseEcbRates(json)!!.rates
        val missing = CURRENCY_CODES.filter { rates.rate(it) == null }
        assertTrue("Sin tipo del BCE: $missing", missing.isEmpty())
    }

    @Test
    fun `tras un fallo se espera antes de volver a pedir`() {
        val now = 1_000_000_000L
        assertTrue(shouldFetchRates(null, null, now))
        // Caché al día: no se pide aunque no haya fallado nunca.
        assertFalse(shouldFetchRates(now - 1, null, now))
        assertFalse(shouldFetchRates(null, now - RATES_RETRY_AFTER_FAILURE_MILLIS + 1, now))
        assertTrue(shouldFetchRates(null, now - RATES_RETRY_AFTER_FAILURE_MILLIS, now))
        // Reloj hacia atrás tras el fallo: no se queda bloqueado hasta que el reloj vuelva a pasarlo.
        assertTrue(shouldFetchRates(null, now + 60_000, now))
    }

    @Test
    fun `decimales por moneda`() {
        assertEquals(2, currencyDecimals("EUR"))
        assertEquals(0, currencyDecimals("JPY"))
        val symbols = NumberSymbols(',', '.')
        assertEquals("46,10", formatNumber(46.1, symbols, currencyDecimals("EUR"), currencyDecimals("EUR")).shown)
        assertEquals("7.812", formatNumber(7812.4, symbols, currencyDecimals("JPY"), currencyDecimals("JPY")).shown)
    }
}
