package dev.jesusmolano.alisio.core.today

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoodWaveTest {
    private fun wave(query: String) = moodWave(MoodPlaylist("x", query))

    @Test
    fun `entra y sale por el medio y no se sale de la caratula`() {
        MoodWave.Swell.entries.forEach { swell ->
            (2..11).forEach { cycles ->
                val wave = MoodWave(cycles, 0.36f, swell)
                assertEquals(0f, wave.at(0f), 0.001f)
                assertEquals(0f, wave.at(1f), 0.001f)
                (0..100).forEach { assertTrue(abs(wave.at(it / 100f)) <= 0.36f) }
            }
        }
    }

    @Test
    fun `la musica tranquila ondula menos que la animada`() {
        assertTrue(wave("late night chill lofi mix").cycles < wave("upbeat morning discovery").cycles)
        assertTrue(wave("late night chill lofi mix").height < wave("road trip hits radio").height)
    }

    @Test
    fun `lo que manda es lo animado y despues la concentracion`() {
        assertEquals(MoodWave.Swell.EVEN, wave("chill workout").swell)
        assertEquals(MoodWave.Swell.CENTER, wave("ambient electronic focus night").swell)
        assertEquals(MoodWave.Swell.RISING, wave("new releases mix").swell)
    }

    @Test
    fun `la misma mezcla sale siempre igual`() {
        assertEquals(wave("electronic flow mix"), wave("electronic flow mix"))
    }
}
