package dev.jesusmolano.alisio.core.calc

/** Magnitud de una unidad: solo se convierte entre unidades de la misma. */
enum class Quantity { LENGTH, MASS, TEMPERATURE, VOLUME, SPEED }

/**
 * Unidad que la barra entiende. [symbol] es el símbolo internacional, el mismo en español y en
 * inglés, para pintar el resultado sin textos traducidos. [toBase] pasa a la unidad base de su
 * magnitud (metro, kilo, kelvin, litro, metro por segundo) y [fromBase] vuelve de ella.
 */
enum class MeasureUnit(
    val quantity: Quantity,
    val symbol: String,
    private val toBase: (Double) -> Double,
    private val fromBase: (Double) -> Double
) {
    MILLIMETER(Quantity.LENGTH, "mm", 0.001),
    CENTIMETER(Quantity.LENGTH, "cm", 0.01),
    METER(Quantity.LENGTH, "m", 1.0),
    KILOMETER(Quantity.LENGTH, "km", 1000.0),
    INCH(Quantity.LENGTH, "in", 0.0254),
    FOOT(Quantity.LENGTH, "ft", 0.3048),
    YARD(Quantity.LENGTH, "yd", 0.9144),
    MILE(Quantity.LENGTH, "mi", 1609.344),

    MILLIGRAM(Quantity.MASS, "mg", 0.000001),
    GRAM(Quantity.MASS, "g", 0.001),
    KILOGRAM(Quantity.MASS, "kg", 1.0),
    TONNE(Quantity.MASS, "t", 1000.0),
    OUNCE(Quantity.MASS, "oz", 0.028349523125),
    POUND(Quantity.MASS, "lb", 0.45359237),

    // La temperatura no es proporcional: Celsius y Fahrenheit tienen el cero desplazado.
    CELSIUS(Quantity.TEMPERATURE, "°C", { it + 273.15 }, { it - 273.15 }),
    FAHRENHEIT(Quantity.TEMPERATURE, "°F", { (it - 32) * 5 / 9 + 273.15 }, { (it - 273.15) * 9 / 5 + 32 }),
    KELVIN(Quantity.TEMPERATURE, "K", { it }, { it }),

    MILLILITER(Quantity.VOLUME, "ml", 0.001),
    CENTILITER(Quantity.VOLUME, "cl", 0.01),
    LITER(Quantity.VOLUME, "l", 1.0),

    // Galón y onza líquida de EE. UU., los que dan los conversores habituales.
    GALLON(Quantity.VOLUME, "gal", 3.785411784),
    FLUID_OUNCE(Quantity.VOLUME, "fl oz", 0.0295735295625),

    KILOMETERS_PER_HOUR(Quantity.SPEED, "km/h", 1000.0 / 3600.0),
    MILES_PER_HOUR(Quantity.SPEED, "mph", 1609.344 / 3600.0),
    METERS_PER_SECOND(Quantity.SPEED, "m/s", 1.0),
    KNOT(Quantity.SPEED, "kn", 1852.0 / 3600.0)
    ;

    constructor(quantity: Quantity, symbol: String, factor: Double) :
        this(quantity, symbol, { it * factor }, { it / factor })

    /** Convierte [value] de esta unidad a [target]; las dos deben ser de la misma magnitud. */
    fun convert(value: Double, target: MeasureUnit): Double {
        require(quantity == target.quantity) { "$this y $target miden cosas distintas" }
        return target.fromBase(toBase(value))
    }
}

/** «10 km en millas» leído y resuelto: [value] [from] = [result] [to]. */
data class UnitConversion(val value: Double, val from: MeasureUnit, val result: Double, val to: MeasureUnit)

// Lista cerrada de nombres, ya normalizados (minúsculas y sin tildes), en español y en inglés. Una
// lista corta evita que «9 reinas» o «lunes» se lean como unidades.
private val UNIT_NAMES: Map<String, MeasureUnit> =
    buildMap {
        fun add(unit: MeasureUnit, vararg names: String) = names.forEach { put(it, unit) }
        add(MeasureUnit.MILLIMETER, "mm", "milimetro", "milimetros")
        add(MeasureUnit.MILLIMETER, "millimeter", "millimeters", "millimetre", "millimetres")
        add(MeasureUnit.CENTIMETER, "cm", "centimetro", "centimetros")
        add(MeasureUnit.CENTIMETER, "centimeter", "centimeters", "centimetre", "centimetres")
        add(MeasureUnit.METER, "m", "metro", "metros", "meter", "meters", "metre", "metres")
        add(MeasureUnit.KILOMETER, "km", "kms", "kilometro", "kilometros")
        add(MeasureUnit.KILOMETER, "kilometer", "kilometers", "kilometre", "kilometres")
        add(MeasureUnit.INCH, "in", "pulgada", "pulgadas", "inch", "inches", "\"")
        add(MeasureUnit.FOOT, "ft", "pie", "pies", "foot", "feet", "'")
        add(MeasureUnit.YARD, "yd", "yarda", "yardas", "yard", "yards")
        add(MeasureUnit.MILE, "mi", "milla", "millas", "mile", "miles")

        add(MeasureUnit.MILLIGRAM, "mg", "miligramo", "miligramos", "milligram", "milligrams")
        add(MeasureUnit.GRAM, "g", "gr", "gramo", "gramos", "gram", "grams")
        add(MeasureUnit.KILOGRAM, "kg", "kgs", "kilo", "kilos", "kilogramo", "kilogramos", "kilogram", "kilograms")
        add(MeasureUnit.TONNE, "t", "tonelada", "toneladas", "tonne", "tonnes")
        add(MeasureUnit.OUNCE, "oz", "onza", "onzas", "ounce", "ounces")
        // «libra» también es moneda: aquí solo gana si la otra parte es otra unidad de masa.
        add(MeasureUnit.POUND, "lb", "lbs", "libra", "libras", "pound", "pounds")

        add(MeasureUnit.CELSIUS, "c", "celsius", "centigrado", "centigrados", "degrees c", "degrees celsius")
        add(MeasureUnit.CELSIUS, "grados c", "grados celsius", "grados centigrados")
        add(MeasureUnit.FAHRENHEIT, "f", "fahrenheit", "degrees f", "degrees fahrenheit")
        add(MeasureUnit.FAHRENHEIT, "grados f", "grados fahrenheit")
        add(MeasureUnit.KELVIN, "k", "kelvin", "kelvins")

        add(MeasureUnit.MILLILITER, "ml", "mililitro", "mililitros")
        add(MeasureUnit.MILLILITER, "milliliter", "milliliters", "millilitre", "millilitres")
        add(MeasureUnit.CENTILITER, "cl", "centilitro", "centilitros")
        add(MeasureUnit.CENTILITER, "centiliter", "centiliters", "centilitre", "centilitres")
        add(MeasureUnit.LITER, "l", "litro", "litros", "liter", "liters", "litre", "litres")
        add(MeasureUnit.GALLON, "gal", "galon", "galones", "gallon", "gallons")
        add(MeasureUnit.FLUID_OUNCE, "fl oz", "floz", "onza liquida", "onzas liquidas", "fluid ounce", "fluid ounces")

        add(MeasureUnit.KILOMETERS_PER_HOUR, "km/h", "kmh", "kph", "kilometers per hour", "kilometres per hour")
        add(
            MeasureUnit.KILOMETERS_PER_HOUR,
            "km por hora",
            "kilometros por hora",
            "km a la hora",
            "kilometros a la hora"
        )
        add(MeasureUnit.MILES_PER_HOUR, "mph", "mi/h", "millas por hora", "millas a la hora", "miles per hour")
        add(MeasureUnit.METERS_PER_SECOND, "m/s", "metros por segundo", "meters per second", "metres per second")
        add(MeasureUnit.KNOT, "kn", "kt", "nudo", "nudos", "knot", "knots")
    }

/** Busca una unidad por su nombre normalizado; quita el signo de grado de «°c» o «ºf». */
internal fun measureUnit(name: String): MeasureUnit? = UNIT_NAMES[name.replace("°", "").replace("º", "").trim()]

/**
 * Lee «10 km en millas», «30 c a f», «5 kg to lb» o «100 km/h a mph» y hace la conversión. Pide
 * número, unidad, conector y unidad, todos de la lista cerrada y de la misma magnitud. Devuelve
 * `null` en cualquier otro caso, también si las dos unidades son la misma, porque no hay respuesta.
 */
fun convertUnits(input: String): UnitConversion? {
    val (value, rest) = leadingQuantity(input) ?: return null
    return splitOnConnector(rest) { fromName, toName ->
        val from = measureUnit(fromName)
        val to = measureUnit(toName)
        if (from == null || to == null || from == to || from.quantity != to.quantity) {
            null
        } else {
            // Un valor enorme («1e308 km en mm») da Infinity, que formatNumber no puede escribir.
            from.convert(value, to).takeIf { it.isFinite() }?.let { UnitConversion(value, from, it, to) }
        }
    }
}
