package dev.jesusmolano.alisio.core.calc

import dev.jesusmolano.alisio.core.json.JsonException
import dev.jesusmolano.alisio.core.json.obj
import dev.jesusmolano.alisio.core.json.parseJson
import dev.jesusmolano.alisio.core.json.text
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** «50 usd en euros» leído: [amount] en la moneda [from] a la moneda [to], con códigos ISO 4217. */
data class CurrencyQuery(val amount: Double, val from: String, val to: String)

/**
 * Tipos de cambio: cuántas unidades de cada moneda vale una unidad de [base] (como los publica el
 * BCE, con base EUR). La base no hace falta en [perBase]: vale 1. Este archivo no descarga nada;
 * quien tenga los tipos (con su interruptor y su red, §7 del plan) los pasa aquí.
 */
data class CurrencyRates(val base: String, val perBase: Map<String, Double>) {
    /** Unidades de [code] por una de [base]; `null` si no hay tipo o no es positivo. */
    fun rate(code: String): Double? = if (code == base) 1.0 else perBase[code]?.takeIf { it > 0 && it.isFinite() }
}

/** Conversión hecha: [result] en [CurrencyQuery.to] y [rate], lo que vale 1 de origen en destino. */
data class CurrencyConversion(val query: CurrencyQuery, val result: Double, val rate: Double)

// Lista cerrada de nombres normalizados (minúsculas, sin tildes) y símbolos. El «$» suelto se lee
// como dólar estadounidense, que es lo que se espera al escribir «20$ a €». Solo monedas que el BCE
// publica en su tabla de referencia: con otra (el peso argentino, por ejemplo) la barra pediría los
// tipos y nunca podría convertir. CurrencyTest lo comprueba con una respuesta real de Frankfurter.
private val CURRENCY_NAMES: Map<String, String> =
    buildMap {
        fun add(code: String, vararg names: String) {
            put(code.lowercase(), code)
            names.forEach { put(it, code) }
        }
        add("USD", "$", "us$", "dolar", "dolares", "dollar", "dollars", "us dollar", "us dollars")
        add("USD", "dolar estadounidense", "dolares estadounidenses")
        add("EUR", "€", "euro", "euros")
        // «libra» también es unidad de masa: aquí solo gana si la otra parte es otra moneda.
        add("GBP", "£", "libra", "libras", "libra esterlina", "libras esterlinas")
        add("GBP", "pound", "pounds", "pound sterling", "pounds sterling", "sterling")
        add("JPY", "¥", "yen", "yenes", "yens")
        add("CHF", "franco suizo", "francos suizos", "swiss franc", "swiss francs")
        add("CAD", "dolar canadiense", "dolares canadienses", "canadian dollar", "canadian dollars")
        add("AUD", "dolar australiano", "dolares australianos", "australian dollar", "australian dollars")
        add("MXN", "peso mexicano", "pesos mexicanos", "mexican peso", "mexican pesos")
        add("BRL", "real brasileno", "reales brasilenos", "brazilian real", "brazilian reais")
        add("CNY", "yuan", "yuanes", "renminbi")
        add("INR", "rupia", "rupias", "rupee", "rupees")
        add("KRW", "won", "wones")
        add("SEK", "corona sueca", "coronas suecas", "swedish krona", "swedish kronor")
        add("NOK", "corona noruega", "coronas noruegas", "norwegian krone", "norwegian kroner")
        add("DKK", "corona danesa", "coronas danesas", "danish krone", "danish kroner")
        add("PLN", "zloty", "zlotys", "esloti", "eslotis")
        add("TRY", "lira turca", "liras turcas", "turkish lira")
    }

// Símbolo delante del número («$20», «€ 20,5»): se pasa detrás para leerlo como «20 $».
private val SYMBOL_FIRST = Regex("""^([$€£¥])\s*(\d+(?:[.,]\d+)?)(.*)$""")

/** Códigos ISO de las monedas que la barra sabe leer. */
val CURRENCY_CODES: Set<String> = CURRENCY_NAMES.values.toSet()

/** Código ISO de una moneda escrita por su código, nombre o símbolo; `null` si no está en la lista. */
fun currencyCode(name: String): String? = CURRENCY_NAMES[name.trim()]

/**
 * Lee «50 usd en euros», «100 eur to usd», «20$ a €» o «$20 in eur». Pide cantidad, moneda,
 * conector y moneda distinta. Solo lee: la conversión va aparte en [convertCurrency], porque los
 * tipos llegan de la red y la barra no debe esperar a ellos para saber que es una divisa.
 */
fun parseCurrencyQuery(input: String): CurrencyQuery? {
    val clean = cleanQuery(input)
    val text =
        SYMBOL_FIRST.matchEntire(clean)?.let { "${it.groupValues[2]} ${it.groupValues[1]}${it.groupValues[3]}" }
            ?: clean
    val (amount, rest) = leadingQuantity(text) ?: return null
    if (amount < 0) return null
    return splitOnConnector(rest) { fromName, toName ->
        val from = currencyCode(fromName)
        val to = currencyCode(toName)
        if (from == null || to == null || from == to) null else CurrencyQuery(amount, from, to)
    }
}

/**
 * Convierte [query] con [rates] pasando por su base: importe / tipo(origen) × tipo(destino).
 * Devuelve `null` si falta el tipo de alguna de las dos monedas.
 */
fun convertCurrency(query: CurrencyQuery, rates: CurrencyRates): CurrencyConversion? {
    val from = rates.rate(query.from) ?: return null
    val to = rates.rate(query.to) ?: return null
    val rate = to / from
    // Un importe que se sale de Double no tiene respuesta que escribir (formatNumber lanza con Infinity).
    val result = (query.amount * rate).takeIf { it.isFinite() } ?: return null
    return CurrencyConversion(query, result, rate)
}

/** Tipos de cambio con el día en que el BCE los publicó, que la fila enseña siempre. */
data class DatedRates(val rates: CurrencyRates, val date: LocalDate)

/**
 * Lee la respuesta de Frankfurter (`/latest`): `{"base":"EUR","date":"2026-12-07","rates":{…}}`.
 * `null` si no es ese JSON o no trae ningún tipo utilizable: así un error del servicio no pisa lo
 * guardado.
 */
fun parseEcbRates(json: String): DatedRates? {
    val root =
        try {
            parseJson(json) as? Map<*, *>
        } catch (_: JsonException) {
            null
        } ?: return null
    val base = root.text("base")?.uppercase()?.takeIf { it.length == ISO_LENGTH } ?: return null
    val date =
        try {
            LocalDate.parse(root.text("date") ?: return null)
        } catch (_: DateTimeParseException) {
            return null
        }
    val perBase =
        root.obj("rates")
            ?.mapNotNull { (code, value) ->
                val rate = (value as? Double)?.takeIf { it > 0 && it.isFinite() } ?: return@mapNotNull null
                (code as? String)?.uppercase()?.takeIf { it.length == ISO_LENGTH }?.let { it to rate }
            }
            ?.toMap()
            .orEmpty()
    if (perBase.isEmpty()) return null
    return DatedRates(CurrencyRates(base, perBase), date)
}

/** Lo que dura un cambio guardado antes de pedir otro: el BCE publica uno por día laborable. */
const val RATES_MAX_AGE_MILLIS = 24 * 60 * 60 * 1_000L

/**
 * Si hay que pedir los tipos otra vez: nunca se pidieron, pasó un día o el reloj del teléfono ha ido
 * hacia atrás (se pidieron «en el futuro»), que de otro modo dejaría la caché congelada.
 */
fun ratesExpired(fetchedAt: Long?, now: Long): Boolean =
    fetchedAt == null || now < fetchedAt || now - fetchedAt >= RATES_MAX_AGE_MILLIS

/** Lo que se espera tras un intento fallido: sin red, cada conversión escrita volvería a intentarlo. */
const val RATES_RETRY_AFTER_FAILURE_MILLIS = 15 * 60 * 1_000L

/**
 * Si hay que pedir los tipos ahora: han caducado ([ratesExpired]) y no hubo un fallo hace menos de
 * [RATES_RETRY_AFTER_FAILURE_MILLIS]. Un fallo «en el futuro» (el reloj fue hacia atrás) no bloquea.
 */
fun shouldFetchRates(fetchedAt: Long?, lastFailure: Long?, now: Long): Boolean {
    val recentFailure =
        lastFailure != null && now >= lastFailure && now - lastFailure < RATES_RETRY_AFTER_FAILURE_MILLIS
    return ratesExpired(fetchedAt, now) && !recentFailure
}

// Monedas que no usan céntimos en el día a día: «7.812 JPY» y no «7.812,00 JPY».
private val WITHOUT_CENTS = setOf("JPY", "KRW")

/** Decimales con que se escribe un importe en [code]. */
fun currencyDecimals(code: String): Int = if (code in WITHOUT_CENTS) 0 else 2

private const val ISO_LENGTH = 3
