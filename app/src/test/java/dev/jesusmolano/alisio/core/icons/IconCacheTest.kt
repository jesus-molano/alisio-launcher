package dev.jesusmolano.alisio.core.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IconCacheTest {
    private val mail = IconKey("com.mail", "com.mail.Main", 0L, 100L)
    private val maps = IconKey("com.maps", "com.maps.Main", 0L, 200L)
    private val look = iconLook("color", "rounded", 182, 0L, "t")

    @Test
    fun `lo guardado se devuelve con el mismo aspecto`() {
        val cache = IconCache<String>()
        cache.useLook(look)
        cache.put(look, mail, "a")
        assertEquals("a", cache.get(look, mail))
        assertNull(cache.get(look, maps))
    }

    @Test
    fun `otro aspecto lo suelta todo`() {
        val cache = IconCache<String>()
        cache.useLook(look)
        cache.put(look, mail, "a")
        val bigger = iconLook("color", "rounded", 203, 0L, "t")
        cache.useLook(bigger)
        assertEquals(0, cache.size())
        assertNull(cache.get(look, mail))
        // Lo que termina de dibujar una recarga del aspecto anterior no entra.
        cache.put(look, maps, "b")
        assertEquals(0, cache.size())
    }

    @Test
    fun `repetir el mismo aspecto conserva lo dibujado`() {
        val cache = IconCache<String>()
        cache.useLook(look)
        cache.put(look, mail, "a")
        cache.useLook(look)
        assertEquals("a", cache.get(look, mail))
    }

    @Test
    fun `una versión nueva es otra clave y la vieja se suelta al retener`() {
        val cache = IconCache<String>()
        cache.useLook(look)
        cache.put(look, mail, "a")
        cache.put(look, maps, "b")
        val updated = mail.copy(updatedAt = 101L)
        assertNotEquals(mail, updated)
        assertNull(cache.get(look, updated))
        cache.put(look, updated, "c")
        cache.retainOnly(look, setOf(updated, maps))
        assertEquals(2, cache.size())
        assertNull(cache.get(look, mail))
    }

    @Test
    fun `olvidar un paquete quita todas sus actividades y perfiles`() {
        val cache = IconCache<String>()
        cache.useLook(look)
        cache.put(look, mail, "a")
        cache.put(look, mail.copy(userSerial = 10L), "a2")
        cache.put(look, maps, "b")
        cache.forgetPackages(setOf("com.mail"))
        assertEquals(1, cache.size())
        assertEquals("b", cache.get(look, maps))
    }

    @Test
    fun `el aspecto cambia con estilo, forma, lado, versión del paquete o tema del sistema`() {
        val base = iconLook("pack:x", "rounded", 182, 5L, "t")
        assertNotEquals(base, iconLook("pack:x", "soft", 182, 5L, "t"))
        assertNotEquals(base, iconLook("pack:x", "rounded", 160, 5L, "t"))
        assertNotEquals(base, iconLook("pack:x", "rounded", 182, 6L, "t"))
        assertNotEquals(base, iconLook("color", "rounded", 182, 5L, "t"))
        assertNotEquals(base, iconLook("pack:x", "rounded", 182, 5L, "u"))
    }
}
