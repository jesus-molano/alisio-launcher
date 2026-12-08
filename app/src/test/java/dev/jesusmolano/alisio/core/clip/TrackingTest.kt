package dev.jesusmolano.alisio.core.clip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingTest {
    @Test
    fun `UPS con su digito de control`() {
        assertEquals(Shipment(Carrier.UPS, "1Z999AA10123456784"), detectShipment("1Z999AA10123456784"))
        // Como lo parte la web de UPS, y en minúsculas.
        assertEquals(Shipment(Carrier.UPS, "1Z999AA10123456784"), detectShipment("1Z 999 AA1 01 2345 6784"))
        assertEquals(Shipment(Carrier.UPS, "1Z999AA10123456784"), detectShipment("1z999aa10123456784"))
        assertTrue(upsCheckDigitOk("1Z999AA10123456784"))
    }

    @Test
    fun `UPS con el digito de control mal no es un envio`() {
        assertNull(detectShipment("1Z999AA10123456785"))
        assertFalse(upsCheckDigitOk("1Z999AA10123456780"))
        // Le falta un carácter.
        assertNull(detectShipment("1Z999AA1012345678"))
    }

    @Test
    fun `S10 de correo internacional`() {
        assertEquals(Shipment(Carrier.UPU_S10, "RR123456785ES"), detectShipment("RR123456785ES"))
        assertEquals(Shipment(Carrier.UPU_S10, "RR123456785ES"), detectShipment("rr 123 456 785 es"))
        // Resto 10: el dígito se escribe 0. Resto 11: se escribe 5.
        assertEquals(Shipment(Carrier.UPU_S10, "EE000600000ES"), detectShipment("EE000600000ES"))
        assertEquals(Shipment(Carrier.UPU_S10, "EE000000005CN"), detectShipment("EE000000005CN"))
    }

    @Test
    fun `S10 con el digito de control mal no es un envio`() {
        assertNull(detectShipment("RR123456780ES"))
        assertFalse(s10CheckDigitOk("EE000600001ES"))
        assertNull(detectShipment("R1123456785ES"))
    }

    @Test
    fun `Correos nacional, Amazon y DHL Parcel`() {
        assertEquals(
            Shipment(Carrier.CORREOS, "PQ4F6P0703373020128001X"),
            detectShipment("PQ4F6P0703373020128001X")
        )
        assertEquals(Shipment(Carrier.AMAZON, "TBA123456789012"), detectShipment("TBA123456789012"))
        assertEquals(Shipment(Carrier.DHL, "JJD000390007848652461"), detectShipment("JJD000390007848652461"))
        assertEquals(Shipment(Carrier.DHL, "JVGL0612345678"), detectShipment("JVGL0612345678"))
    }

    @Test
    fun `una palabra larga que empieza por P no es de Correos`() {
        assertNull(detectShipment("PARANGARICUTIRIMICUAROS"))
        assertNull(detectShipment("TBA12345678901"))
    }

    @Test
    fun `el codigo dentro de un aviso corto`() {
        assertEquals(
            Shipment(Carrier.UPS, "1Z999AA10123456784"),
            detectShipment("Tu pedido va con UPS: 1Z999AA10123456784. ¡Gracias!")
        )
        assertEquals(
            Shipment(Carrier.UPU_S10, "RR123456785ES"),
            detectShipment("Número de seguimiento RR123456785ES")
        )
    }

    @Test
    fun `DHL Express y SEUR solo si se nombra al transportista`() {
        assertNull(detectShipment("1234567890"))
        assertEquals(Shipment(Carrier.DHL, "1234567890"), detectShipment("DHL 1234567890"))
        assertEquals(Shipment(Carrier.DHL, "1234567890"), detectShipment("Envío dhl: 1234567890"))
        assertEquals(Shipment(Carrier.SEUR, "12345678901"), detectShipment("SEUR: 12345678901"))
        assertNull(detectShipment("12345678901"))
        // «DHL» dentro de otra palabra no nombra a nadie.
        assertNull(detectShipment("ADHLX 1234567890"))
        // Con dos números candidatos no se sabe cuál es.
        assertNull(detectShipment("DHL 1234567890 o 0987654321"))
        // Un teléfono de 9 cifras con el nombre al lado no es un envío de DHL Express.
        assertNull(detectShipment("DHL 612345678"))
        // Ni un teléfono con el nombre de SEUR al lado.
        assertNull(detectShipment("Llama a SEUR al 902101010"))
        assertNull(detectShipment("SEUR 612345678"))
    }

    @Test
    fun `codigos de un solo uso y frases no son envios`() {
        assertNull(detectShipment("123456"))
        assertNull(detectShipment("G-482913"))
        assertNull(detectShipment("hola qué tal"))
        assertNull(detectShipment(""))
        assertNull(detectShipment("Calle Mayor 5, Madrid"))
    }

    @Test
    fun `en un texto largo no se busca`() {
        assertNull(detectShipment("a ".repeat(200) + "1Z999AA10123456784"))
    }

    @Test
    fun `la web de seguimiento de cada transportista`() {
        assertEquals(
            "https://www.ups.com/track?tracknum=1Z999AA10123456784",
            trackingUrl(Carrier.UPS, "1Z999AA10123456784")
        )
        assertEquals(
            "https://www.correos.es/es/es/herramientas/localizador/envios/detalle?tracking-number=RR123456785ES",
            trackingUrl(Carrier.UPU_S10, "RR123456785ES")
        )
        assertEquals(
            "https://www.correos.es/es/es/herramientas/localizador/envios/detalle?tracking-number=PQ4F6P0703373020128001X",
            trackingUrl(Carrier.CORREOS, "PQ4F6P0703373020128001X")
        )
        assertEquals(
            "https://www.dhl.com/es-es/home/tracking.html?tracking-id=1234567890&submit=1",
            trackingUrl(Carrier.DHL, "1234567890")
        )
        assertEquals(
            "https://www.seur.com/livetracking/?segOnlineIdentificador=12345678901",
            trackingUrl(Carrier.SEUR, "12345678901")
        )
        assertEquals(
            "https://track.amazon.com/tracking/TBA123456789012",
            trackingUrl(Carrier.AMAZON, "TBA123456789012")
        )
    }

    @Test
    fun `la web de seguimiento codifica el codigo`() {
        assertEquals("https://track.amazon.com/tracking/A%2FB+C%26D", trackingUrl(Carrier.AMAZON, "A/B C&D"))
    }
}
