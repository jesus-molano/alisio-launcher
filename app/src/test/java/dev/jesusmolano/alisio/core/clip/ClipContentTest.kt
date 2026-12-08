package dev.jesusmolano.alisio.core.clip

import dev.jesusmolano.alisio.core.clip.ClipContent.Address
import dev.jesusmolano.alisio.core.clip.ClipContent.Email
import dev.jesusmolano.alisio.core.clip.ClipContent.LongText
import dev.jesusmolano.alisio.core.clip.ClipContent.Phone
import dev.jesusmolano.alisio.core.clip.ClipContent.Tracking
import dev.jesusmolano.alisio.core.clip.ClipContent.Url
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipContentTest {
    private val sentence = "Necesito que me resumas este párrafo sobre la reunión de mañana con el equipo."

    @Test
    fun `enlaces con esquema`() {
        assertEquals(Url("https://example.com/a?b=1"), detectClip("https://example.com/a?b=1"))
        assertEquals(Url("http://example.com"), detectClip("  http://example.com \n"))
    }

    @Test
    fun `enlace dentro de una frase, sin la puntuacion del final`() {
        assertEquals(Url("https://example.com/articulo"), detectClip("Mira esto: https://example.com/articulo."))
        assertEquals(Url("https://example.com/a"), detectClip("Título\nhttps://example.com/a\nEnviado desde X"))
    }

    @Test
    fun `dominios sin esquema`() {
        assertEquals(Url("https://www.example.xyz/ruta"), detectClip("www.example.xyz/ruta"))
        assertEquals(Url("https://github.com/JetBrains/kotlin"), detectClip("github.com/JetBrains/kotlin"))
        assertEquals(Url("https://jesusmolano.dev"), detectClip("jesusmolano.dev"))
    }

    @Test
    fun `lo que tiene un punto pero no es un enlace`() {
        assertNull(detectClip("informe.pdf"))
        assertNull(detectClip("v1.2"))
        assertNull(detectClip("hola.adios"))
        assertNull(detectClip("https://"))
        // Un dominio en medio de una frase no se abre: podría ser cualquier cosa.
        assertNull(detectClip("lo vi en github.com ayer"))
    }

    @Test
    fun `correos`() {
        assertEquals(Email("ana@example.com"), detectClip("ana@example.com"))
        assertEquals(Email("ana@example.es"), detectClip("Escríbeme a ana@example.es."))
        assertEquals(Email("ana.lopez+cole@mail.example.co.uk"), detectClip("ana.lopez+cole@mail.example.co.uk"))
        assertEquals(Email("ana@example.com"), detectClip("mailto:ana@example.com"))
        assertEquals("ana@example.com", Email("ana@example.com").text)
    }

    @Test
    fun `un enlace con arroba sigue siendo un enlace`() {
        assertEquals(Url("https://banco.es@otro.example/entrar"), detectClip("https://banco.es@otro.example/entrar"))
        assertEquals(
            Url("https://example.com/?u=ana@example.com"),
            detectClip("https://example.com/?u=ana@example.com")
        )
    }

    @Test
    fun `lo que tiene arroba pero no es un correo`() {
        assertNull(detectClip("ana@localhost"))
        assertNull(detectClip("@ana"))
        assertNull(detectClip("ana@"))
        assertNull(detectClip("ana@example.c"))
    }

    @Test
    fun `envios`() {
        assertEquals(Tracking(Carrier.UPS, "1Z999AA10123456784"), detectClip("1Z 999 AA1 01 2345 6784"))
        assertEquals(Tracking(Carrier.UPU_S10, "RR123456785ES"), detectClip("RR123456785ES"))
        assertEquals(Tracking(Carrier.DHL, "1234567890"), detectClip("DHL 1234567890"))
        assertEquals(Tracking(Carrier.AMAZON, "TBA123456789012"), detectClip("TBA123456789012"))
        assertEquals("RR123456785ES", Tracking(Carrier.UPU_S10, "RR123456785ES").text)
        assertEquals(
            trackingUrl(Carrier.UPS, "1Z999AA10123456784"),
            Tracking(Carrier.UPS, "1Z999AA10123456784").url
        )
    }

    @Test
    fun `diez cifras sin transportista son un telefono`() {
        assertEquals(Phone("1234567890", "1234567890"), detectClip("1234567890"))
    }

    @Test
    fun `telefonos`() {
        assertEquals(Phone("612345678", "612 34 56 78"), detectClip("612 34 56 78"))
        assertEquals(Phone("+34612345678", "+34 612-345-678"), detectClip("+34 612-345-678"))
        assertEquals(Phone("5551234567", "(555) 123-4567"), detectClip("(555) 123-4567"))
    }

    @Test
    fun `numeros que no son telefonos`() {
        assertNull(detectClip("28013"))
        assertNull(detectClip("2026-11-15"))
        assertNull(detectClip("1234 5678 9012 3456"))
        assertNull(detectClip("12,50"))
        assertNull(detectClip("612 34 56 78 llámame"))
    }

    @Test
    fun `los codigos de un solo uso no dan ninguna fila`() {
        assertNull(detectClip("123456"))
        assertNull(detectClip("G-482913"))
        assertNull(detectClip("4829"))
        assertNull(detectClip("482 913"))
    }

    @Test
    fun `direcciones postales`() {
        assertEquals(Address("Calle Mayor 5, Madrid"), detectClip("Calle Mayor 5, Madrid"))
        assertEquals(Address("C/ Alcalá, 12, 3ºB"), detectClip("C/ Alcalá, 12, 3ºB"))
        assertEquals(
            Address("Avda. de la Constitución 3, 41001 Sevilla"),
            detectClip("Avda. de la Constitución 3\n41001 Sevilla")
        )
        assertEquals(Address("221B Baker Street, London"), detectClip("221B Baker Street, London"))
        assertEquals(Address("Edificio Sol, 28013 Madrid"), detectClip("Edificio Sol, 28013 Madrid"))
    }

    @Test
    fun `frases que no son direcciones`() {
        assertNull(detectClip("Voy de camino, llego en 5 minutos"))
        assertNull(detectClip("Nos vemos en la plaza a las 8"))
        assertNull(detectClip("Calle Mayor"))
        assertNull(detectClip("Plazas libres para el 15"))
        assertNull(detectClip("Placas solares 3 kW"))
        assertNull(detectClip("Caminos de hierro 2"))
        assertNull(detectClip("Tengo 28013 motivos"))
        assertNull(detectClip("hola"))
        assertNull(detectClip("hola qué tal"))
        assertNull(detectClip(""))
        assertNull(detectClip("   \n "))
    }

    @Test
    fun `texto largo para preguntar al asistente`() {
        assertEquals(LongText(sentence, 14), detectClip(sentence))
        assertEquals(LongText(sentence, 14), detectClip("\n  $sentence  \n"))
    }

    @Test
    fun `un parrafo largo con un correo dentro es texto largo`() {
        val paragraph = "Hola, te paso el resumen de la reunión de ayer. ".repeat(8) + "Un saludo, ana@empresa.es"
        assertTrue(paragraph.length > 300)
        assertTrue(detectClip(paragraph) is LongText)
    }

    @Test
    fun `un texto corto o sin palabras no es texto largo`() {
        // Menos de 60 caracteres.
        assertNull(detectClip("Una frase con ocho palabras pero muy corta aquí"))
        // Muchos caracteres pero pocas palabras: una contraseña o un token copiados.
        assertNull(detectClip("x9F#kLm2pQ8rT5vW1yZ3aB6cD0eG4hJ7nP2sU5wX8zA1bC4dE7fH0iK3lM6oQ9rS2tV"))
        // Una tabla de cifras no tiene palabras.
        assertNull(detectClip("12 34 56 78 90 12 34 56 78 90 12 34 56 78 90 12 34 56 78 90 12 34 56"))
    }

    @Test
    fun `por encima del limite de acciones solo se mira el texto largo`() {
        val text = "https://example.com " + "palabra ".repeat(MAX_ACTION_LENGTH / 8)
        val content = detectClip(text)
        assertTrue(content is LongText)
        // Una dirección con mucho texto detrás deja de ser una dirección.
        assertTrue(detectClip("Calle Mayor 5, " + "muy lejos ".repeat(20)) is LongText)
    }

    @Test
    fun `un texto largo de pocas palabras no se mira`() {
        assertNull(detectClip("https://example.com " + "a".repeat(2_000)))
    }

    @Test
    fun `por encima del limite de preguntas no hay nada`() {
        val text = "palabra ".repeat(MAX_ASK_LENGTH / 8 + 1)
        assertTrue(text.trim().length > MAX_ASK_LENGTH)
        assertNull(detectClip(text))
        val justBelow = "palabra ".repeat(MAX_ASK_LENGTH / 8).trim()
        assertTrue(detectClip(justBelow) is LongText)
    }

    @Test
    fun `Enter solo ejecuta lo que no envia el texto fuera`() {
        assertTrue(Url("https://example.com").enterSafe)
        assertTrue(Email("ana@example.com").enterSafe)
        assertTrue(Tracking(Carrier.UPS, "1Z999AA10123456784").enterSafe)
        assertTrue(Phone("612345678", "612 34 56 78").enterSafe)
        assertTrue(Address("Calle Mayor 5").enterSafe)
        assertFalse(LongText(sentence, 14).enterSafe)
    }

    @Test
    fun `el sitio de un enlace`() {
        assertEquals("example.org", Url("https://example.org/receta?x=1").host)
        assertEquals("example.org", Url("https://www.Example.org").host)
        assertEquals("example.org", Url("http://example.org:8080/a").host)
        assertEquals("example.org", Url("https://example.org#parte").host)
        // Lo que va delante de la «@» no es el sitio: es donde se esconde un nombre conocido.
        assertEquals("otro.example", Url("https://banco.es@otro.example/entrar").host)
        assertEquals("[2001:db8::1]", Url("http://[2001:db8::1]:8080/").host)
    }
}
