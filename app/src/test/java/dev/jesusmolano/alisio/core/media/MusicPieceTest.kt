package dev.jesusmolano.alisio.core.media

import dev.jesusmolano.alisio.core.now.NowRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicPieceTest {
    @Test
    fun `con musica sonando se oculta ya`() {
        assertNull(musicPieceDelay(watching = true, playing = true, starting = false, hiddenBefore = false))
    }

    @Test
    fun `al tocarla se oculta aunque aun no suene`() {
        assertNull(musicPieceDelay(watching = true, playing = false, starting = true, hiddenBefore = false))
    }

    @Test
    fun `al abrir el Inicio sin musica sale sin esperar`() {
        assertEquals(0L, musicPieceDelay(watching = true, playing = false, starting = false, hiddenBefore = false))
    }

    @Test
    fun `tras ocultarse solo vuelve despues del margen`() {
        assertEquals(
            MUSIC_PIECE_GRACE_MILLIS,
            musicPieceDelay(watching = true, playing = false, starting = false, hiddenBefore = true)
        )
    }

    @Test
    fun `con musica en pausa a la vista la pieza no sale`() {
        assertNull(
            musicPieceDelay(
                watching = true,
                playing = false,
                starting = false,
                hiddenBefore = false,
                musicPlayerShown = true
            )
        )
    }

    @Test
    fun `al apartar el reproductor vuelve tras el margen`() {
        // La pieza estaba oculta por la música en pausa a la vista: vuelve como tras una pausa.
        assertEquals(
            MUSIC_PIECE_GRACE_MILLIS,
            musicPieceDelay(
                watching = true,
                playing = false,
                starting = false,
                hiddenBefore = true,
                musicPlayerShown = false
            )
        )
    }

    @Test
    fun `sin escuchar las sesiones sale siempre, tambien al tocarla`() {
        assertEquals(0L, musicPieceDelay(watching = false, playing = false, starting = true, hiddenBefore = true))
    }

    @Test
    fun `Reanudar en Ahora calla la pieza`() {
        assertTrue(nowRepeatsMusicPiece(NowRule.MUSIC, "com.spotify", "com.yt"))
    }

    @Test
    fun `los auriculares solo la callan con la misma app`() {
        assertTrue(nowRepeatsMusicPiece(NowRule.BLUETOOTH, "com.spotify", "com.spotify"))
        assertFalse(nowRepeatsMusicPiece(NowRule.BLUETOOTH, "com.waze", "com.spotify"))
        assertFalse(nowRepeatsMusicPiece(NowRule.BLUETOOTH, null, null))
    }

    @Test
    fun `otras placas no la callan`() {
        assertFalse(nowRepeatsMusicPiece(NowRule.HABIT, "com.spotify", "com.spotify"))
        assertFalse(nowRepeatsMusicPiece(null, null, "com.spotify"))
    }
}
