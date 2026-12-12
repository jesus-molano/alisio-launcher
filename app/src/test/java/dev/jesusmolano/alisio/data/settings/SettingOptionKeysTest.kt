package dev.jesusmolano.alisio.data.settings

import dev.jesusmolano.alisio.core.settings.INTERNAL_PREFS_KEYS
import dev.jesusmolano.alisio.core.settings.SETTING_OPTIONS
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingOptionKeysTest {
    @Test
    fun `cada clave de Prefs está en una sola opción o en la lista de internas`() {
        val known = AlisioSettings.knownKeys()
        val inOptions = SETTING_OPTIONS.flatMap { it.prefsKeys }
        assertEquals(emptySet<String>(), known - inOptions.toSet() - INTERNAL_PREFS_KEYS)
        // Ni opciones con claves que Alisio ya no lee.
        assertEquals(emptySet<String>(), inOptions.toSet() + INTERNAL_PREFS_KEYS - known)
    }
}
