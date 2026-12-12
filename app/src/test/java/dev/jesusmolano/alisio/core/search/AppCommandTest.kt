package dev.jesusmolano.alisio.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCommandTest {
    @Test
    fun `lee desinstalar en los dos idiomas sin mayusculas ni acentos`() {
        assertEquals(AppCommand(AppVerb.UNINSTALL, "spotify"), parseAppCommand("desinstalar Spotify"))
        assertEquals(AppCommand(AppVerb.UNINSTALL, "spotify"), parseAppCommand("Desinstala spotify"))
        assertEquals(AppCommand(AppVerb.UNINSTALL, "google maps"), parseAppCommand("uninstall Google Maps "))
    }

    @Test
    fun `lee info con sus variantes y quita el de`() {
        assertEquals(AppCommand(AppVerb.INFO, "spotify"), parseAppCommand("info spotify"))
        assertEquals(AppCommand(AppVerb.INFO, "spotify"), parseAppCommand("app info spotify"))
        assertEquals(AppCommand(AppVerb.INFO, "camara"), parseAppCommand("Información de Cámara"))
        assertEquals(AppCommand(AppVerb.INFO, "spotify"), parseAppCommand("ficha spotify"))
    }

    @Test
    fun `sin espacio o sin nombre detras es una busqueda normal`() {
        assertNull(parseAppCommand("info"))
        assertNull(parseAppCommand("info "))
        assertNull(parseAppCommand("infojobs"))
        assertNull(parseAppCommand("desinstalar"))
        assertNull(parseAppCommand("spotify"))
        assertNull(parseAppCommand(""))
    }

    @Test
    fun `nombra la app por su nombre entero o su principio`() {
        assertTrue(namesApp("spotify", listOf("Spotify")))
        assertTrue(namesApp("Spo", listOf("Spotify")))
        assertTrue(namesApp("camara", listOf("Cámara")))
        // Renombrada: vale también el nombre de siempre.
        assertTrue(namesApp("chrome", listOf("Navegador", "Chrome")))
    }

    @Test
    fun `unas letras sueltas o un inicio de palabra no nombran la app`() {
        assertFalse(namesApp("maps", listOf("Google Maps")))
        assertFalse(namesApp("sptf", listOf("Spotify")))
        assertFalse(namesApp("  ", listOf("Spotify")))
    }
}
