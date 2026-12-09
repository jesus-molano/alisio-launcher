package dev.jesusmolano.alisio.core.now

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * La regla de Bluetooth con unos cascos y con el coche: lo visto en el S26, WhatsApp propuesto con el
 * motivo «Powerbeats Pro conectados».
 */
class NowBluetoothAudioTest {
    private val zone = ZoneOffset.UTC

    // Miércoles 11 de noviembre de 2026, 09:00.
    private val now = LocalDateTime.of(2026, 11, 11, 9, 0).toInstant(zone).toEpochMilli()
    private val minute = 60_000L
    private val apps = listOf(NowApp("whatsapp", 0), NowApp("ytmusic", 0), NowApp("maps", 0))
    private val buds = ConnectedAudio("Powerbeats Pro", now - minute)
    private val car = ConnectedAudio("Coche", now - minute, car = true)

    private fun input(
        bluetooth: ConnectedAudio,
        cases: Map<String, Int>,
        audioKeys: Set<String> = setOf("ytmusic"),
        music: NowMusic? = null
    ) = NowInput(
        now = now,
        zone = zone,
        apps = apps,
        openings = emptyMap(),
        dockKeys = emptySet(),
        bluetooth = bluetooth,
        bluetoothOpenings = mapOf(bluetooth.name to cases),
        audioKeys = audioKeys,
        music = music
    )

    @Test
    fun `con los cascos no se propone la mensajeria aprendida`() {
        assertNull(suggest(input(buds, mapOf("whatsapp" to 6))))
    }

    @Test
    fun `con los cascos se propone la app de musica aprendida aunque otra se abra mas`() {
        assertEquals(
            NowSuggestion(NowRule.BLUETOOTH, "ytmusic", device = "Powerbeats Pro", evidence = 3),
            suggest(input(buds, mapOf("whatsapp" to 6, "ytmusic" to 3)))
        )
    }

    @Test
    fun `con los cascos cuenta como audio la app de musica por defecto`() {
        val music = NowMusic("ytmusic", starts = emptyList(), playing = false)
        assertEquals(
            "ytmusic",
            suggest(input(buds, mapOf("ytmusic" to 4), audioKeys = emptySet(), music = music))?.appKey
        )
    }

    @Test
    fun `con el coche se propone cualquier app aprendida`() {
        assertEquals(
            NowSuggestion(NowRule.BLUETOOTH, "maps", device = "Coche", evidence = 5),
            suggest(input(car, mapOf("maps" to 5, "ytmusic" to 3)))
        )
    }

    @Test
    fun `con la escena auriculares reanudar va antes que bluetooth`() {
        val music =
            NowMusic(
                "ytmusic",
                starts = emptyList(),
                playing = false,
                headphonesSince = buds.since,
                headphones = buds.name
            )
        assertEquals(
            NowSuggestion(NowRule.MUSIC, "ytmusic", device = "Powerbeats Pro"),
            suggest(input(buds, mapOf("ytmusic" to 4), music = music))
        )
    }
}
