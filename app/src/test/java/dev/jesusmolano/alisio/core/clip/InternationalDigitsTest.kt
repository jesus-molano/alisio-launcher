package dev.jesusmolano.alisio.core.clip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InternationalDigitsTest {
    @Test
    fun `un numero con mas o con 00 se respeta sin mirar el pais`() {
        assertEquals("34612345678", internationalDigits("+34 612 34 56 78", null))
        assertEquals("34612345678", internationalDigits("0034 612-345-678", "FR"))
        assertEquals("442079460958", internationalDigits("+44 20 7946 0958", "ES"))
    }

    @Test
    fun `el cero entre parentesis del Reino Unido no se marca`() {
        assertEquals("442079460958", internationalDigits("+44 (0)20 7946 0958", null))
    }

    @Test
    fun `del portapapeles el cero del Reino Unido se quita sobre el texto copiado`() {
        // La barra pasa el texto copiado, no `number`: en él ya no queda el «(0)» que hay que quitar.
        val phone = detectClip("+44 (0)20 7946 0000") as ClipContent.Phone
        assertEquals("442079460000", internationalDigits(phone.text, null))
        assertEquals("+4402079460000", phone.number)
    }

    @Test
    fun `un numero nacional recibe el prefijo del pais`() {
        assertEquals("34612345678", internationalDigits("612 34 56 78", "ES"))
        assertEquals("34612345678", internationalDigits("612345678", "es"))
        assertEquals("34912345678", internationalDigits("912 345 678", " ES "))
        assertEquals("351912345678", internationalDigits("912 345 678", "PT"))
        assertEquals("525512345678", internationalDigits("55 1234 5678", "MX"))
    }

    @Test
    fun `se quita el prefijo de larga distancia`() {
        assertEquals("33612345678", internationalDigits("06 12 34 56 78", "FR"))
        assertEquals("442079460958", internationalDigits("020 7946 0958", "GB"))
        assertEquals("4930123456", internationalDigits("030 123456", "DE"))
        assertEquals("15551234567", internationalDigits("(555) 123-4567", "US"))
        assertEquals("15551234567", internationalDigits("1 555 123 4567", "US"))
        assertEquals("15551234567", internationalDigits("555.123.4567", "CA"))
    }

    @Test
    fun `en Italia el cero es parte del numero`() {
        assertEquals("390612345678", internationalDigits("06 1234 5678", "IT"))
        assertEquals("393123456789", internationalDigits("312 345 6789", "IT"))
    }

    @Test
    fun `copiado con el prefijo pero sin el mas no se duplica`() {
        assertEquals("34612345678", internationalDigits("34612345678", "ES"))
        assertEquals("33612345678", internationalDigits("33 6 12 34 56 78", "FR"))
    }

    @Test
    fun `sin pais conocido no hay numero`() {
        assertNull(internationalDigits("612345678", null))
        assertNull(internationalDigits("612345678", "ZZ"))
        assertNull(internationalDigits("612345678", ""))
    }

    @Test
    fun `con una longitud que no cuadra con el pais no hay numero`() {
        assertNull(internationalDigits("6123456", "ES"))
        assertNull(internationalDigits("6123456789012", "ES"))
        assertNull(internationalDigits("123 4567", "US"))
        assertNull(internationalDigits("12345", "DE"))
    }

    @Test
    fun `lo que no es un telefono no da numero`() {
        assertNull(internationalDigits("612 34 56 78 llámame", "ES"))
        assertNull(internationalDigits("", "ES"))
        assertNull(internationalDigits("+12", null))
        assertNull(internationalDigits("+1234567890123456", null))
        assertNull(internationalDigits("00 12", null))
    }

    @Test
    fun `prefijo de cada pais`() {
        assertEquals("34", callingCodeFor("ES"))
        assertEquals("1", callingCodeFor("us"))
        assertEquals("44", callingCodeFor("GB"))
        assertEquals("39", callingCodeFor("IT"))
        assertNull(callingCodeFor("XX"))
        assertNull(callingCodeFor(null))
    }
}
