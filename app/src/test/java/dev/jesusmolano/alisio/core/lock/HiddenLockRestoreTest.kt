package dev.jesusmolano.alisio.core.lock

import dev.jesusmolano.alisio.core.backup.PrefValue
import dev.jesusmolano.alisio.core.backup.mergeRestored
import org.junit.Assert.assertEquals
import org.junit.Test

class HiddenLockRestoreTest {
    // Las claves del teléfono tal como las declara AlisioSettings.DEVICE_KEYS.
    private val device = setOf("welcome_done", "onboarding_skipped", HIDDEN_LOCK_KEY, LOCKED_APPS_KEY)

    @Test
    fun `cargar una copia tampoco borra apps bloqueadas por biometria`() {
        val lockedSet = setOf("com.whatsapp#0")
        val current = mapOf(LOCKED_APPS_KEY to PrefValue.Texts(lockedSet), "accent" to PrefValue.Whole(1))
        val fromOther = mapOf("accent" to PrefValue.Whole(3), LOCKED_APPS_KEY to PrefValue.Texts(emptySet()))

        assertEquals(
            mapOf("accent" to PrefValue.Whole(3), LOCKED_APPS_KEY to PrefValue.Texts(lockedSet)),
            mergeRestored(current, fromOther, device)
        )
    }

    @Test
    fun `cargar una copia no apaga el candado`() {
        val current = mapOf(HIDDEN_LOCK_KEY to PrefValue.Bool(true), "accent" to PrefValue.Whole(1))
        // Una copia sin la clave (anterior al candado) o editada a mano para apagarlo.
        val fromOld = mapOf("accent" to PrefValue.Whole(3))
        val fromEdited = mapOf("accent" to PrefValue.Whole(3), HIDDEN_LOCK_KEY to PrefValue.Bool(false))

        val expected = mapOf("accent" to PrefValue.Whole(3), HIDDEN_LOCK_KEY to PrefValue.Bool(true))
        assertEquals(expected, mergeRestored(current, fromOld, device))
        assertEquals(expected, mergeRestored(current, fromEdited, device))
    }

    @Test
    fun `cargar una copia tampoco enciende el candado sin autenticarse`() {
        val fromOther = mapOf("accent" to PrefValue.Whole(3), HIDDEN_LOCK_KEY to PrefValue.Bool(true))

        assertEquals(mapOf("accent" to PrefValue.Whole(3)), mergeRestored(emptyMap(), fromOther, device))
    }
}
