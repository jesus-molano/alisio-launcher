package dev.jesusmolano.alisio.core.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnitsTest {
    private fun assertConversion(input: String, from: MeasureUnit, to: MeasureUnit, result: Double) {
        val conversion = convertUnits(input) ?: throw AssertionError("«$input» no da conversión")
        assertEquals(from, conversion.from)
        assertEquals(to, conversion.to)
        assertEquals(result, conversion.result, 1e-6 * maxOf(1.0, kotlin.math.abs(result)))
    }

    @Test
    fun `longitud en espanol y en ingles`() {
        assertConversion("10 km en millas", MeasureUnit.KILOMETER, MeasureUnit.MILE, 6.2137119)
        assertConversion("10 km to miles", MeasureUnit.KILOMETER, MeasureUnit.MILE, 6.2137119)
        assertConversion("1 milla a metros", MeasureUnit.MILE, MeasureUnit.METER, 1609.344)
        assertConversion("12 pulgadas a cm", MeasureUnit.INCH, MeasureUnit.CENTIMETER, 30.48)
        assertConversion("6 ft in m", MeasureUnit.FOOT, MeasureUnit.METER, 1.8288)
        assertConversion("3 yardas a pies", MeasureUnit.YARD, MeasureUnit.FOOT, 9.0)
        assertConversion("1500 mm a m", MeasureUnit.MILLIMETER, MeasureUnit.METER, 1.5)
    }

    @Test
    fun `in vale como unidad y como conector`() {
        assertConversion("5 in in cm", MeasureUnit.INCH, MeasureUnit.CENTIMETER, 12.7)
        assertConversion("10 cm in inches", MeasureUnit.CENTIMETER, MeasureUnit.INCH, 3.9370079)
    }

    @Test
    fun `masa`() {
        assertConversion("5 kg to lb", MeasureUnit.KILOGRAM, MeasureUnit.POUND, 11.0231131)
        assertConversion("1 libra a gramos", MeasureUnit.POUND, MeasureUnit.GRAM, 453.59237)
        assertConversion("16 onzas en libras", MeasureUnit.OUNCE, MeasureUnit.POUND, 1.0)
        assertConversion("2 toneladas a kilos", MeasureUnit.TONNE, MeasureUnit.KILOGRAM, 2000.0)
        assertConversion("500 mg a g", MeasureUnit.MILLIGRAM, MeasureUnit.GRAM, 0.5)
    }

    @Test
    fun `temperatura con cero desplazado`() {
        assertConversion("30 c a f", MeasureUnit.CELSIUS, MeasureUnit.FAHRENHEIT, 86.0)
        assertConversion("30°C a °F", MeasureUnit.CELSIUS, MeasureUnit.FAHRENHEIT, 86.0)
        assertConversion("30ºc en ºf", MeasureUnit.CELSIUS, MeasureUnit.FAHRENHEIT, 86.0)
        assertConversion("212 fahrenheit to celsius", MeasureUnit.FAHRENHEIT, MeasureUnit.CELSIUS, 100.0)
        assertConversion("-40 f a c", MeasureUnit.FAHRENHEIT, MeasureUnit.CELSIUS, -40.0)
        assertConversion("0 k a c", MeasureUnit.KELVIN, MeasureUnit.CELSIUS, -273.15)
        assertConversion("20 grados celsius a grados fahrenheit", MeasureUnit.CELSIUS, MeasureUnit.FAHRENHEIT, 68.0)
    }

    @Test
    fun `volumen`() {
        assertConversion("1 galon a litros", MeasureUnit.GALLON, MeasureUnit.LITER, 3.785411784)
        assertConversion("33 cl a ml", MeasureUnit.CENTILITER, MeasureUnit.MILLILITER, 330.0)
        assertConversion("8 fl oz a ml", MeasureUnit.FLUID_OUNCE, MeasureUnit.MILLILITER, 236.5882365)
        assertConversion("2 liters to gallons", MeasureUnit.LITER, MeasureUnit.GALLON, 0.5283441)
    }

    @Test
    fun `velocidad con unidades de varias palabras`() {
        assertConversion("100 km/h a mph", MeasureUnit.KILOMETERS_PER_HOUR, MeasureUnit.MILES_PER_HOUR, 62.1371192)
        assertConversion(
            "50 km a la hora a mph",
            MeasureUnit.KILOMETERS_PER_HOUR,
            MeasureUnit.MILES_PER_HOUR,
            31.0685596
        )
        assertConversion(
            "60 millas por hora en km por hora",
            MeasureUnit.MILES_PER_HOUR,
            MeasureUnit.KILOMETERS_PER_HOUR,
            96.56064
        )
        assertConversion("10 m/s to km/h", MeasureUnit.METERS_PER_SECOND, MeasureUnit.KILOMETERS_PER_HOUR, 36.0)
        assertConversion("20 nudos a km/h", MeasureUnit.KNOT, MeasureUnit.KILOMETERS_PER_HOUR, 37.04)
    }

    @Test
    fun `decimales con coma o punto, numero pegado y sin tildes`() {
        assertConversion("2,5 km a m", MeasureUnit.KILOMETER, MeasureUnit.METER, 2500.0)
        assertConversion("2.5 km a m", MeasureUnit.KILOMETER, MeasureUnit.METER, 2500.0)
        assertConversion("10km en millas", MeasureUnit.KILOMETER, MeasureUnit.MILE, 6.2137119)
        assertConversion("  3   Kilómetros   a   metros ", MeasureUnit.KILOMETER, MeasureUnit.METER, 3000.0)
        assertConversion("1 m -> cm", MeasureUnit.METER, MeasureUnit.CENTIMETER, 100.0)
        assertConversion("1 m = cm", MeasureUnit.METER, MeasureUnit.CENTIMETER, 100.0)
    }

    @Test
    fun `conserva el valor de origen`() {
        val conversion = convertUnits("10 km en millas")!!
        assertEquals(10.0, conversion.value, 0.0)
    }

    @Test
    fun `lo que no es una conversion devuelve null`() {
        assertNull(convertUnits("lunes"))
        assertNull(convertUnits("9 reinas"))
        assertNull(convertUnits("2 x 3"))
        assertNull(convertUnits("10 km"))
        assertNull(convertUnits("km en millas"))
        assertNull(convertUnits("10 km en"))
        assertNull(convertUnits("10 km en km"))
        assertNull(convertUnits("10 km a kg"))
        assertNull(convertUnits("30 c a litros"))
        assertNull(convertUnits("10 reinas en millas"))
        assertNull(convertUnits("10 km millas"))
        assertNull(convertUnits("10 libras a euros"))
        assertNull(convertUnits(""))
    }

    @Test
    fun `convertir entre magnitudes distintas falla`() {
        val error = runCatching { MeasureUnit.METER.convert(1.0, MeasureUnit.KILOGRAM) }.exceptionOrNull()
        assertEquals(IllegalArgumentException::class.java, error?.javaClass)
    }
}
