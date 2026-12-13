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
    private val apps = listOf(NowApp("whatsapp", 0), NowApp("ytmusic", 0), NowApp("maps", 0), NowApp("spotify", 0))
    private val buds = ConnectedAudio("Powerbeats Pro", now - minute)
    private val car = ConnectedAudio("Coche", now - minute, car = true)

    private fun input(
        bluetooth: ConnectedAudio,
        cases: Map<String, Int>,
        audioKeys: Set<String> = setOf("ytmusic"),
        music: NowMusic? = null,
        feedback: Map<Pair<NowRule, String>, NowFeedback> = emptyMap(),
        calls: List<CallRecord> = emptyList(),
        at: Long = now
    ) = NowInput(
        now = at,
        zone = zone,
        apps = apps,
        openings = emptyMap(),
        dockKeys = emptySet(),
        bluetooth = bluetooth,
        bluetoothOpenings = mapOf(bluetooth.name to cases),
        audioKeys = audioKeys,
        music = music,
        feedback = feedback,
        calls = calls
    )

    private val headphonesMusic =
        NowMusic(
            "ytmusic",
            starts = emptyList(),
            playing = false,
            headphonesSince = buds.since,
            headphones = buds.name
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
    fun `con los cascos y app de musica por defecto no se propone otra de audio`() {
        // Lo visto en el S26: Spotify se abría más con los Powerbeats, pero la música elegida es YT Music.
        val music = NowMusic("ytmusic", starts = emptyList(), playing = false)
        val audio = setOf("ytmusic", "spotify")
        assertEquals(
            "ytmusic",
            suggest(input(buds, mapOf("spotify" to 9, "ytmusic" to 3), audioKeys = audio, music = music))?.appKey
        )
        // Sin YT Music aprendida con los cascos no hay propuesta: Spotify no ocupa su sitio.
        assertNull(suggest(input(buds, mapOf("spotify" to 9), audioKeys = audio, music = music)))
        // Sin app de música por defecto vale cualquiera de audio.
        assertEquals("spotify", suggest(input(buds, mapOf("spotify" to 9), audioKeys = audio))?.appKey)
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
        assertEquals(
            NowSuggestion(NowRule.MUSIC, "ytmusic", device = "Powerbeats Pro"),
            suggest(input(buds, mapOf("ytmusic" to 4), music = headphonesMusic))
        )
    }

    @Test
    fun `descartar reanudar con los cascos no trae la misma app por bluetooth`() {
        // Una X la oculta también con las demás reglas durante una hora.
        val once = mapOf((NowRule.MUSIC to "ytmusic") to NowFeedback(1, now - minute))
        assertNull(suggest(input(buds, mapOf("ytmusic" to 4), music = headphonesMusic, feedback = once)))
        // Silenciada «Reanudar», pasada esa hora, Bluetooth tampoco la propone con otro motivo.
        val silenced =
            mapOf((NowRule.MUSIC to "ytmusic") to NowFeedback(SILENCED_DISMISSALS, now - DISMISS_HIDE_MILLIS))
        assertNull(suggest(input(buds, mapOf("ytmusic" to 4), music = headphonesMusic, feedback = silenced)))
    }

    @Test
    fun `con la escena auriculares reanudar va antes que la llamada y la llamada sigue despues`() {
        val missed = CallRecord("+34 600 11 22 33", "lookup-laura", CallKind.MISSED, now - 5 * minute)
        assertEquals(
            NowRule.MUSIC,
            suggest(input(buds, emptyMap(), music = headphonesMusic, calls = listOf(missed)))?.rule
        )
        val later = buds.since + BLUETOOTH_SUGGEST_MILLIS
        assertEquals(
            NowRule.CALL_BACK,
            suggest(input(buds, emptyMap(), music = headphonesMusic, calls = listOf(missed), at = later))?.rule
        )
    }
}
