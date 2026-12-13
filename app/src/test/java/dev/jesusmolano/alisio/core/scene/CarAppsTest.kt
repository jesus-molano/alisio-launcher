package dev.jesusmolano.alisio.core.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarAppsTest {
    @Test
    fun `lo guardado vuelve en su orden, sin vacios ni repetidas y con cuatro como mucho`() {
        assertEquals(listOf("a", "b", "c", "d"), parseCarApps("a\n\nb\na\n c \nd\ne"))
        assertEquals(emptyList<String>(), parseCarApps(null))
    }

    @Test
    fun `guardar y leer devuelve lo mismo`() {
        val keys = listOf("maps", "spotify")
        assertEquals(keys, parseCarApps(formatCarApps(keys)))
    }

    @Test
    fun `una app nueva va al final y una elegida se quita`() {
        assertEquals(listOf("a", "b"), toggleCarApp(listOf("a"), "b"))
        assertEquals(listOf("b"), toggleCarApp(listOf("a", "b"), "a"))
    }

    @Test
    fun `con el dock lleno no entra otra, pero se puede quitar una`() {
        val full = listOf("a", "b", "c", "d")
        assertNull(toggleCarApp(full, "e"))
        assertEquals(listOf("a", "b", "c"), toggleCarApp(full, "d"))
    }

    @Test
    fun `reordenar solo cambia el orden de lo guardado`() {
        assertEquals(listOf("c", "a", "b"), reordered(listOf("a", "b", "c"), listOf("c", "a", "b")))
        // Quitada mientras se arrastraba: no vuelve.
        assertEquals(listOf("c", "a"), reordered(listOf("a", "c"), listOf("c", "a", "b")))
        // Añadida mientras se arrastraba: queda al final.
        assertEquals(listOf("b", "a", "d"), reordered(listOf("a", "b", "d"), listOf("b", "a")))
    }
}
