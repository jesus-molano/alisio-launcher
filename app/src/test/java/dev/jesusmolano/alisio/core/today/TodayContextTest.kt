package dev.jesusmolano.alisio.core.today

import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.scene.SceneKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodayContextTest {
    @Test
    fun `el modo de audio prioriza coche y distingue auriculares de dia y de noche`() {
        assertEquals(TodayAudioMode.CAR, resolveAudioMode(SceneKind.CAR, headphonesConnected = true, hour = 23))
        assertEquals(TodayAudioMode.HEADPHONES_NIGHT, resolveAudioMode(SceneKind.HEADPHONES, false, hour = 23))
        assertEquals(
            TodayAudioMode.HEADPHONES_NIGHT,
            resolveAudioMode(SceneKind.NIGHT, headphonesConnected = true, hour = 20)
        )
        assertEquals(TodayAudioMode.HEADPHONES_NIGHT, resolveAudioMode(null, headphonesConnected = true, hour = 2))
        assertEquals(TodayAudioMode.HEADPHONES_DAY, resolveAudioMode(SceneKind.HEADPHONES, false, hour = 14))
        assertEquals(TodayAudioMode.DEFAULT, resolveAudioMode(null, headphonesConnected = false, hour = 14))
    }

    @Test
    fun `las playlists cambian segun contexto, franja horaria y artista reciente en 2x2`() {
        val morning = moodPlaylistsFor(TodayAudioMode.HEADPHONES_DAY, 9)
        val night = moodPlaylistsFor(TodayAudioMode.HEADPHONES_NIGHT, 23)
        val car = moodPlaylistsFor(TodayAudioMode.CAR, 16)
        assertEquals(4, morning.size)
        assertEquals(4, night.size)
        assertEquals(4, car.size)
        assertEquals("morning_focus", morning.first().id)
        assertEquals("night_chill", night.first().id)
        assertEquals("car_drive", car.first().id)

        val withArtist = moodPlaylistsFor(TodayAudioMode.HEADPHONES_DAY, 15, recentArtist = "Zavyre")
        assertEquals(4, withArtist.size)
        assertEquals("artist_mix", withArtist.first().id)
        assertEquals("Zavyre", withArtist.first().customLabel)
        assertEquals("Zavyre mix", withArtist.first().query)
        assertEquals("afternoon_flow", withArtist[1].id)
    }

    @Test
    fun `el circulo cercano respeta el canal aprendido o prioriza videollamada WhatsApp`() {
        val all =
            listOf(Channel.CALL, Channel.SMS, Channel.WHATSAPP_CHAT, Channel.WHATSAPP_CALL, Channel.WHATSAPP_VIDEO)
        assertEquals(Channel.WHATSAPP_VIDEO, preferredCloseCircleChannel(all, learnedTop = null))
        assertEquals(Channel.CALL, preferredCloseCircleChannel(all, learnedTop = Channel.CALL))
        assertEquals(
            Channel.WHATSAPP_CALL,
            preferredCloseCircleChannel(listOf(Channel.SMS, Channel.WHATSAPP_CALL), null)
        )
        assertNull(preferredCloseCircleChannel(emptyList(), null))
    }
}
