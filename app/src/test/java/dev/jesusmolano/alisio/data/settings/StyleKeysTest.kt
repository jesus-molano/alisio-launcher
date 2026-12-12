package dev.jesusmolano.alisio.data.settings

import dev.jesusmolano.alisio.core.settings.PERSONAL_PREFS_KEYS
import dev.jesusmolano.alisio.core.settings.STYLE_KEYS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleKeysTest {
    @Test
    fun `las claves de los estilos y las personales son claves que Alisio lee`() {
        val known = AlisioSettings.knownKeys()
        assertEquals(emptySet<String>(), STYLE_KEYS - known)
        assertEquals(emptySet<String>(), PERSONAL_PREFS_KEYS - known)
    }

    @Test
    fun `un estilo no guarda listas personales ni lo que es de este teléfono`() {
        assertTrue(STYLE_KEYS.none { it in PERSONAL_PREFS_KEYS })
        assertTrue(STYLE_KEYS.none { it in AlisioSettings.DEVICE_KEYS })
    }
}
