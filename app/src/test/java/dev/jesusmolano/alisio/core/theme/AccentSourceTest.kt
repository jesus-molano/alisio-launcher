package dev.jesusmolano.alisio.core.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class AccentSourceTest {
    @Test
    fun `sin nada encendido manda el acento guardado`() {
        assertEquals(AccentSource.CHOSEN, accentSource(false, false, false, false))
    }

    @Test
    fun `el borrador del acento gana a todo`() {
        assertEquals(AccentSource.ACCENT_DRAFT, accentSource(true, true, true, true))
    }

    @Test
    fun `el borrador del tono de noche gana a la calma y al color del dia`() {
        assertEquals(AccentSource.NIGHT_DRAFT, accentSource(false, true, true, true))
    }

    @Test
    fun `la calma gana al color del dia`() {
        assertEquals(AccentSource.CALM, accentSource(false, false, true, true))
    }

    @Test
    fun `el color del dia gana al acento guardado`() {
        assertEquals(AccentSource.DAY, accentSource(false, false, false, true))
    }
}
