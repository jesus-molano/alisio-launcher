package dev.jesusmolano.alisio.core.dock

import dev.jesusmolano.alisio.core.icons.IconScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DockLayoutTest {
    @Test
    fun `lo guardado se queda entre 0 y 8, con 6 por defecto`() {
        assertEquals(6, normalizeDockSlots(null))
        assertEquals(0, normalizeDockSlots(0))
        assertEquals(8, normalizeDockSlots(12))
        assertEquals(0, normalizeDockSlots(-3))
    }

    @Test
    fun `en el S26 los iconos miden 52 hasta seis y encogen con siete y ocho`() {
        (1..6).forEach { assertEquals("con $it", 52, dockIconSize(it, 412f)) }
        assertEquals(44, dockIconSize(7, 412f))
        assertEquals(38, dockIconSize(8, 412f))
    }

    @Test
    fun `los iconos caben siempre con su aire y nunca bajan del mínimo`() {
        listOf(360f, 384f, 412f, 426f).forEach { width ->
            (1..MAX_DOCK_SLOTS).forEach { count ->
                val size = dockIconSize(count, width)
                assertTrue(size in DOCK_ICON_MIN_DP..DOCK_ICON_MAX_DP)
                assertEquals(0, size % 2)
                if (size > DOCK_ICON_MIN_DP) assertTrue(count * (size + DOCK_ITEM_SPARE_DP) <= width - 40f)
            }
        }
        assertEquals(DOCK_ICON_MAX_DP, dockIconSize(0, 412f))
    }

    @Test
    fun `el tamaño elegido escala el máximo y solo baja el mínimo`() {
        assertEquals(42, dockIconSize(6, 412f, IconScale.COMPACT))
        assertEquals(64, dockIconSize(5, 412f, IconScale.LARGE))
        // Con seis huecos grandes no caben 64: se queda en el mayor par que cabe.
        assertEquals(58, dockIconSize(6, 412f, IconScale.LARGE))
        // Grande no sube el mínimo de 36: en una pantalla estrecha se queda en el de serie.
        assertEquals(DOCK_ICON_MIN_DP, dockIconSize(8, 300f, IconScale.LARGE))
        assertEquals(28, dockIconSize(8, 300f, IconScale.COMPACT))
        assertEquals(64, dockIconSize(0, 412f, IconScale.LARGE))
    }

    @Test
    fun `con muchos huecos Compacto sigue siendo menor que Normal`() {
        // Con 7 huecos en 384 dp el ancho deja 40 a Normal; antes Compacto también medía 40.
        assertEquals(40, dockIconSize(7, 384f))
        assertEquals(32, dockIconSize(7, 384f, IconScale.COMPACT))
        assertEquals(36, dockIconSize(7, 412f, IconScale.COMPACT))
    }

    @Test
    fun `con seis huecos en el S26 Normal sigue en 52 y Grande se nota`() {
        assertEquals(52, dockIconSize(6, 412f, IconScale.NORMAL))
        assertTrue(dockIconSize(6, 412f, IconScale.LARGE) >= 58)
    }

    @Test
    fun `solo Grande estrecha el aire de cada hueco`() {
        assertEquals(DOCK_ITEM_SPARE_DP, dockItemSpareDp(IconScale.NORMAL))
        assertEquals(DOCK_ITEM_SPARE_DP, dockItemSpareDp(IconScale.COMPACT))
        assertEquals(4, dockItemSpareDp(IconScale.LARGE))
    }

    @Test
    fun `con Grande el dock cabe en el S26 con cualquier número de huecos`() {
        (1..MAX_DOCK_SLOTS).forEach { count ->
            val size = dockIconSize(count, 412f, IconScale.LARGE)
            // Ancho total: cada hueco con su aire más lo que guarda la pantalla a cada lado (2 × 20 dp).
            assertTrue("con $count", count * (size + dockItemSpareDp(IconScale.LARGE)) + 40 <= 412)
        }
    }

    @Test
    fun `sin elegir, los nombres se ven hasta seis huecos`() {
        assertTrue(dockLabelsShown(null, 6))
        assertFalse(dockLabelsShown(null, 7))
        assertTrue(dockLabelsShown(true, 8))
        assertFalse(dockLabelsShown(false, 3))
    }
}
