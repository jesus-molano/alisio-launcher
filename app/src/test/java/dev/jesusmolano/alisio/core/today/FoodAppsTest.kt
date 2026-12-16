package dev.jesusmolano.alisio.core.today

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoodAppsTest {
    @Test
    fun `respeta la elegida si esta instalada y si no usa la primera conocida`() {
        val installed = setOf("com.ubercab.eats", "com.glovo")
        assertEquals("com.ubercab.eats", foodDeliveryAppFor("com.ubercab.eats", installed))
        assertEquals("com.glovo", foodDeliveryAppFor(null, installed))
        assertEquals("com.glovo", foodDeliveryAppFor("com.missing.app", installed))
        assertNull(foodDeliveryAppFor(null, setOf("com.whatsapp")))
    }
}
