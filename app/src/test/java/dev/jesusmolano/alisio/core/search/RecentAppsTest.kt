package dev.jesusmolano.alisio.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentAppsTest {
    private val openings =
        mapOf(
            "insta" to listOf(10L, 90L),
            "x" to listOf(80L),
            "whatsapp" to listOf(70L),
            "spark" to listOf(60L),
            "maps" to listOf(50L),
            "oculta" to listOf(100L),
            "nunca" to emptyList()
        )
    private val apps = listOf("insta", "x", "whatsapp", "spark", "maps", "nunca").associateWith { it.uppercase() }

    @Test
    fun `una quitada de Recientes deja su sitio a la siguiente`() {
        assertEquals(
            listOf("X", "WHATSAPP", "SPARK", "MAPS"),
            recentApps(
                openings,
                apps,
                dockKeys = emptySet(),
                skipDock = false,
                limit = 4,
                removedSince = mapOf("insta" to 95L)
            )
        )
    }

    @Test
    fun `una quitada vuelve al abrirla otra vez`() {
        val reopened = openings + ("insta" to listOf(10L, 90L, 120L))
        assertEquals(
            listOf("INSTA", "X"),
            recentApps(
                reopened,
                apps,
                dockKeys = emptySet(),
                skipDock = false,
                limit = 2,
                removedSince = mapOf("insta" to 95L)
            )
        )
    }

    @Test
    fun `openedSince solo recorta las claves quitadas`() {
        val kept = openings.openedSince(mapOf("insta" to 50L, "x" to 85L))
        assertEquals(listOf(90L), kept["insta"])
        assertFalse("x" in kept)
        assertEquals(listOf(70L), kept["whatsapp"])
        assertEquals(openings, openings.openedSince(emptyMap()))
    }

    @Test
    fun `de la mas reciente a la mas antigua y hasta el limite`() {
        assertEquals(
            listOf("INSTA", "X", "WHATSAPP", "SPARK"),
            recentApps(openings, apps, dockKeys = emptySet(), skipDock = false, limit = 4)
        )
    }

    @Test
    fun `una clave que no se puede sugerir no sale ni ocupa sitio`() {
        val result = recentApps(openings, apps, dockKeys = emptySet(), skipDock = false, limit = 4)
        assertFalse("OCULTA" in result)
        assertEquals(4, result.size)
    }

    @Test
    fun `sin saltar el dock salen tambien sus apps`() {
        assertEquals(
            listOf("INSTA", "X"),
            recentApps(openings, apps, dockKeys = setOf("insta"), skipDock = false, limit = 2)
        )
    }

    @Test
    fun `saltando el dock sus apps dejan sitio a las siguientes`() {
        assertEquals(
            listOf("X", "SPARK", "MAPS"),
            recentApps(openings, apps, dockKeys = setOf("insta", "whatsapp"), skipDock = true, limit = 4)
        )
    }

    @Test
    fun `sin aperturas no hay recientes`() {
        assertTrue(recentApps(emptyMap(), apps, emptySet(), skipDock = false, limit = 4).isEmpty())
        assertTrue(recentApps(mapOf("nunca" to emptyList()), apps, emptySet(), skipDock = false, limit = 4).isEmpty())
    }

    @Test
    fun `que ensena cada modo`() {
        assertTrue(SearchRecents.APPS.showsApps && !SearchRecents.APPS.showsPeople)
        assertTrue(SearchRecents.APPS_AND_PEOPLE.showsApps && SearchRecents.APPS_AND_PEOPLE.showsPeople)
        assertTrue(!SearchRecents.PEOPLE.showsApps && SearchRecents.PEOPLE.showsPeople)
        assertTrue(!SearchRecents.NONE.showsApps && !SearchRecents.NONE.showsPeople)
    }

    @Test
    fun `un valor desconocido vuelve a solo apps`() {
        assertEquals(SearchRecents.APPS, SearchRecents.parse(null))
        assertEquals(SearchRecents.APPS, SearchRecents.parse("otro"))
        assertEquals(SearchRecents.PEOPLE, SearchRecents.parse("people"))
    }
}
