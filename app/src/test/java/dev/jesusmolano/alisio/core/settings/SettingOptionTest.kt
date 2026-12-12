package dev.jesusmolano.alisio.core.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingOptionTest {
    @Test
    fun `cada id de opción y de grupo es único`() {
        val ids = SETTING_OPTIONS.map { it.id } + SETTING_GROUPS.map { it.id }
        assertEquals(ids.groupBy { it }.filterValues { it.size > 1 }.keys, emptySet<String>())
    }

    @Test
    fun `cada opción vive en una sola página, la de su id y la de su grupo`() {
        SETTING_OPTIONS.forEach { option ->
            assertEquals(option.id, option.destination.id, option.id.substringBefore('.'))
            val group = settingGroup(option.group)
            assertNotNull("${option.id}: falta el grupo ${option.group}", group)
            assertEquals(option.id, option.destination, group?.destination)
        }
    }

    @Test
    fun `cada motivo de un acceso lleva a una opción o un grupo que existe`() {
        AccessReason.entries.forEach { reason ->
            assertNotNull(reason.name, settingDestination(reason.settingId))
        }
    }

    @Test
    fun `cada grupo lleva el prefijo de su página`() {
        SETTING_GROUPS.forEach { assertEquals(it.id, it.destination.id, it.id.substringBefore('.')) }
    }

    @Test
    fun `una opción depende de otra de su misma página y sin ciclos`() {
        SETTING_OPTIONS.filter { it.dependsOn != null }.forEach { option ->
            val parent = settingOption(option.dependsOn!!)
            assertNotNull("${option.id}: no existe ${option.dependsOn}", parent)
            assertEquals(option.id, option.destination, parent?.destination)
            // La cadena llega a una opción sin madre antes de recorrer todo el registro.
            val chain = settingLandings(option.id).filter { settingOption(it) != null }
            assertNull(option.id, settingOption(chain.last())?.dependsOn)
        }
    }

    @Test
    fun `ninguna clave de DataStore está en dos opciones`() {
        val keys = SETTING_OPTIONS.flatMap { it.prefsKeys }
        assertEquals(keys.groupBy { it }.filterValues { it.size > 1 }.keys, emptySet<String>())
        assertTrue(keys.none { it in INTERNAL_PREFS_KEYS })
    }

    @Test
    fun `la llegada a una opción cae en ella, en su madre y al final en su grupo`() {
        assertEquals(listOf("icons.mono_tint", "icons.icon_style", "icons.style"), settingLandings("icons.mono_tint"))
        assertEquals(
            listOf("dock.unread_style", "dock.unread_dots", "dock.slot_count", "dock.dots", "dock.slots"),
            settingLandings("dock.unread_style")
        )
        assertEquals(listOf("gemini.bar"), settingLandings("gemini.bar"))
        assertEquals(emptyList<String>(), settingLandings("no.existe"))
    }

    @Test
    fun `la página de un id sale de su opción o de su grupo`() {
        assertEquals(SettingsDestination.LOOK, settingDestination("look.night_tone"))
        assertEquals(SettingsDestination.NOW, settingDestination("now.messages"))
        assertEquals("search.keyboard", settingGroupOf("search.keyboard_open"))
        assertEquals("gemini.zones", settingGroupOf("gemini.zones"))
        assertNull(settingDestination("look"))
    }
}
