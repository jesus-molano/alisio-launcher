package dev.jesusmolano.alisio.core.settings

import dev.jesusmolano.alisio.core.backup.PrefValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageDefaultsTest {
    // Una lectura de juguete: el tamaño de los iconos es «normal» sin escribir, como en `Prefs`.
    private fun read(values: Map<String, PrefValue>): Map<String, PrefValue> =
        values + ("icon_scale" to (values["icon_scale"] ?: PrefValue.Text("normal")))

    @Test
    fun `De serie nunca toca las listas personales ni las internas`() {
        SettingsDestination.entries.forEach { page ->
            val keys = defaultsKeys(page)
            assertTrue(page.id, keys.none { it in PERSONAL_PREFS_KEYS || it in INTERNAL_PREFS_KEYS })
        }
        assertFalse("hidden_lock" in defaultsKeys(SettingsDestination.ZONES))
        assertFalse("saved_styles" in defaultsKeys(SettingsDestination.LOOK))
        assertFalse("paused_apps" in defaultsKeys(SettingsDestination.PAUSE))
        assertTrue("pause_seconds" in defaultsKeys(SettingsDestination.PAUSE))
    }

    @Test
    fun `la portada y Permisos no tienen nada que volver a lo de serie`() {
        assertEquals(emptySet<String>(), defaultsKeys(SettingsDestination.COVER))
        assertEquals(emptySet<String>(), defaultsKeys(SettingsDestination.PERMISSIONS))
    }

    @Test
    fun `cuenta solo las opciones de la página que cambian al quitarlas`() {
        val values =
            mapOf(
                "icon_scale" to PrefValue.Text("large"),
                "icon_shape" to PrefValue.Text("circle"),
                // Escrito igual que lo de serie: no cambia nada al quitarlo.
                "live_icons" to PrefValue.Bool(false),
                // De otra página.
                "font" to PrefValue.Text("inter")
            )
        val ignoringLive = { stored: Map<String, PrefValue> -> read(stored) - "live_icons" }
        val changed = changedOptions(SettingsDestination.ICONS, values, ignoringLive).map { it.id }
        assertEquals(listOf("icons.icon_shape", "icons.icon_size"), changed)
    }

    @Test
    fun `una lista personal escrita no cuenta como cambio`() {
        val values = mapOf("paused_apps" to PrefValue.Texts(setOf("a")))
        assertEquals(emptyList<SettingOption>(), changedOptions(SettingsDestination.PAUSE, values, ::read))
    }

    @Test
    fun `sin escribir nada, nada cambia`() {
        SettingsDestination.entries.forEach { page ->
            assertEquals(page.id, emptyList<SettingOption>(), changedOptions(page, emptyMap(), ::read))
        }
    }
}
