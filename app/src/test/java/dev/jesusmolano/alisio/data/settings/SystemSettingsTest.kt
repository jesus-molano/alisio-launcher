package dev.jesusmolano.alisio.data.settings

import dev.jesusmolano.alisio.core.command.PhoneSettingId
import org.junit.Assert.assertEquals
import org.junit.Test

class SystemSettingsTest {
    // Cada id que puede dar `PhoneCommand.settingId` debe estar en una sola fila: si falta, la barra
    // vuelve a enseñar el ajuste debajo de su orden; si está dos veces, quita una fila que no la repite.
    @Test
    fun `cada orden repite exactamente un ajuste de la barra`() {
        val ids = SYSTEM_SETTINGS.mapNotNull { it.commandId }
        assertEquals(ids.distinct(), ids)
        assertEquals(
            setOf(
                PhoneSettingId.WIFI,
                PhoneSettingId.BLUETOOTH,
                PhoneSettingId.LOCATION,
                PhoneSettingId.AIRPLANE,
                PhoneSettingId.DISPLAY
            ),
            ids.toSet()
        )
    }
}
