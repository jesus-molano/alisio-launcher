package dev.jesusmolano.alisio.core.icons

import org.junit.Assert.assertEquals
import org.junit.Test

class IconScaleTest {
    @Test
    fun `cada escala da un lado par y la normal no cambia nada`() {
        assertEquals(42, IconScale.COMPACT.sizeDp(APP_ICON_DP))
        assertEquals(52, IconScale.NORMAL.sizeDp(APP_ICON_DP))
        assertEquals(64, IconScale.LARGE.sizeDp(APP_ICON_DP))
        assertEquals(28, IconScale.COMPACT.sizeDp(36))
        assertEquals(36, IconScale.NORMAL.sizeDp(36))
        assertEquals(44, IconScale.LARGE.sizeDp(36))
        IconScale.entries.forEach { scale -> (20..80).forEach { assertEquals(0, scale.sizeDp(it) % 2) } }
    }

    @Test
    fun `lo guardado que no se reconoce es la normal`() {
        assertEquals(IconScale.NORMAL, IconScale.parse(null))
        assertEquals(IconScale.NORMAL, IconScale.parse("enorme"))
        IconScale.entries.forEach { assertEquals(it, IconScale.parse(it.id)) }
    }

    @Test
    fun `la mayor es la grande`() {
        assertEquals(IconScale.LARGE, IconScale.LARGEST)
    }
}
