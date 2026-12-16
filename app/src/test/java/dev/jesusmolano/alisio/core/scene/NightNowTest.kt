package dev.jesusmolano.alisio.core.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NightNowTest {
    private val now = 1_000_000_000L
    private val hour = 60 * 60_000L

    @Test
    fun `apagadas las dos partes no hay placa`() {
        assertNull(nightNow(false, now + hour, false, 10, charging = false, now = now))
    }

    @Test
    fun `la alarma sale si suena en las proximas 24 horas`() {
        assertEquals(NightNow(now + 7 * hour, null), nightNow(true, now + 7 * hour, false, 10, false, now))
        assertNull(nightNow(true, now + 30 * hour, false, null, false, now))
        // Una que ya ha sonado no es la próxima.
        assertNull(nightNow(true, now - hour, false, null, false, now))
        assertNull(nightNow(true, null, false, null, false, now))
    }

    @Test
    fun `pon a cargar solo por debajo del umbral y sin cargar`() {
        assertEquals(NightNow(null, 23), nightNow(false, null, true, 23, charging = false, now = now))
        assertNull(nightNow(false, null, true, 23, charging = true, now = now))
        assertNull(nightNow(false, null, true, NIGHT_CHARGE_BELOW, charging = false, now = now))
        assertNull(nightNow(false, null, true, null, charging = false, now = now))
    }

    @Test
    fun `alarma y carga van juntas en la misma placa`() {
        assertEquals(NightNow(now + hour, 15), nightNow(true, now + hour, true, 15, false, now))
    }

    @Test
    fun `un mensaje es de una favorita por su nombre, sin mayusculas ni espacios de mas`() {
        val favorites = listOf("Ana López", "Luis")
        assertTrue(fromFavorite("ana  lópez", favorites))
        assertTrue(fromFavorite("Luis (3 mensajes)", favorites))
        assertFalse(fromFavorite("Luisa", favorites))
        assertFalse(fromFavorite("Familia", favorites))
        assertFalse(fromFavorite("", favorites))
        assertFalse(fromFavorite("Ana López", emptyList()))
    }

    @Test
    fun `una linterna se reconoce por su paquete o su nombre`() {
        assertTrue(isFlashlightApp("com.example.torch", "Luz"))
        assertTrue(isFlashlightApp("com.example.app", "Linterna"))
        assertTrue(isFlashlightApp("com.example.app", "Flashlight"))
        assertFalse(isFlashlightApp("com.spotify.music", "Spotify"))
    }

    @Test
    fun `el dock de la noche usa lo elegido o, sin nada, lo propuesto que este instalado`() {
        val installed = setOf("reloj", "musica", "notas")
        assertEquals(listOf("notas"), sceneDockKeys(listOf("notas", "ya-no"), installed, listOf("reloj"), 4))
        assertEquals(
            listOf("reloj", "musica"),
            sceneDockKeys(emptyList(), installed, listOf("reloj", null, "musica"), 4)
        )
        assertEquals(emptyList<String>(), sceneDockKeys(emptyList(), installed, listOf("linterna"), 4))
    }

    @Test
    fun `no molestar se enciende al entrar solo si estaba apagado`() {
        assertEquals(
            NightDndStep(turnOn = true, ours = true),
            nightDndStep(true, ours = false, off = true, asLeft = false)
        )
        // Ya encendido por el dueño: no es de la Noche y no se apaga al salir.
        assertEquals(
            NightDndStep(turnOn = null, ours = false),
            nightDndStep(true, ours = false, off = false, asLeft = true)
        )
        // Encendido por la Noche en una vuelta anterior: sigue siendo suyo.
        assertEquals(
            NightDndStep(turnOn = null, ours = true),
            nightDndStep(true, ours = true, off = false, asLeft = true)
        )
    }

    @Test
    fun `no molestar se apaga al salir solo si lo encendio la Noche y sigue igual`() {
        assertEquals(
            NightDndStep(turnOn = false, ours = false),
            nightDndStep(false, ours = true, off = false, asLeft = true)
        )
        // El dueño lo cambió a mano (solo alarmas) o ya lo apagó: no se toca.
        assertEquals(
            NightDndStep(turnOn = null, ours = false),
            nightDndStep(false, ours = true, off = false, asLeft = false)
        )
        assertEquals(
            NightDndStep(turnOn = null, ours = false),
            nightDndStep(false, ours = true, off = true, asLeft = false)
        )
        assertEquals(
            NightDndStep(turnOn = null, ours = false),
            nightDndStep(false, ours = false, off = false, asLeft = true)
        )
    }

    @Test
    fun `los efectos nuevos de la noche se cuentan despues del aspecto`() {
        val effects =
            nightEffects(
                NightLook(icons = NightIcons.COLOR, softAccent = false),
                hiddenIslands = false,
                NightExtras(dock = true, alarm = true, charge = true, favoriteMessages = true, doNotDisturb = true)
            )
        assertEquals(
            listOf(
                NightEffect.NIGHT_DOCK,
                NightEffect.NEXT_ALARM,
                NightEffect.CHARGE,
                NightEffect.FAVORITE_MESSAGES,
                NightEffect.DO_NOT_DISTURB
            ),
            effects
        )
    }

    @Test
    fun `la alarma duplicada se omite si el resumen nocturno ya la ensena y conserva bateria baja`() {
        val alarm = now + 7 * hour
        assertNull(NightNow(alarm, null).withoutRedundantAlarm(alarm))
        assertEquals(NightNow(null, 15), NightNow(alarm, 15).withoutRedundantAlarm(alarm))
        assertEquals(NightNow(alarm, null), NightNow(alarm, null).withoutRedundantAlarm(null))
        assertEquals(NightNow(alarm, null), NightNow(alarm, null).withoutRedundantAlarm(alarm + hour))
    }
}
