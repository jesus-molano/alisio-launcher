package dev.jesusmolano.alisio.core.today

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NanoPlaylistsTest {
    private val fallback =
        listOf(
            MoodPlaylist("afternoon_flow", "electronic flow mix"),
            MoodPlaylist("afternoon_fresh", "fresh indie pop discovery"),
            MoodPlaylist("afternoon_rhythm", "coding beats radio"),
            MoodPlaylist("afternoon_ambient", "ambient electronic groove")
        )

    @Test
    fun `recordListening ignora entradas vacias, deduplica consecutivas y limita a maxSize`() {
        val e1 = ListeningEntry("Daft Punk", "Veridis Quo", 16, TodayAudioMode.HEADPHONES_DAY, 100L)
        val e2 = ListeningEntry("  daft punk ", "veridis quo", 16, TodayAudioMode.HEADPHONES_DAY, 200L)
        val empty = ListeningEntry("  ", " ", 16, TodayAudioMode.DEFAULT, 300L)
        var list = recordListening(emptyList(), empty)
        assertTrue(list.isEmpty())
        list = recordListening(list, e1)
        list = recordListening(list, e2)
        assertEquals(1, list.size)

        for (i in 1..30) {
            list = recordListening(list, ListeningEntry("Artist $i", "Track $i", 18, TodayAudioMode.CAR, i.toLong()))
        }
        assertEquals(25, list.size)
        assertEquals("Artist 30", list.last().artist)
    }

    @Test
    fun `playlistPrompt incluye contexto horario, modo de audio e historial reciente`() {
        val history =
            listOf(
                ListeningEntry("Fred again..", "Delilah", 17, TodayAudioMode.HEADPHONES_DAY, 10L),
                ListeningEntry("Bicep", "Glue", 23, TodayAudioMode.HEADPHONES_NIGHT, 20L)
            )
        val prompt =
            playlistPrompt(
                mode = TodayAudioMode.HEADPHONES_NIGHT,
                hour = 23,
                dayOfWeek = DayOfWeek.FRIDAY,
                history = history,
                language = "es"
            )
        assertTrue(prompt.contains("language code 'es'"))
        assertTrue(prompt.contains("headphones late at night"))
        assertTrue(prompt.contains("Fred again.. - Delilah"))
        assertTrue(prompt.contains("Bicep - Glue"))
    }

    @Test
    fun `parseNanoPlaylists acepta JSON valido o con vallas markdown y rellena si faltan`() {
        val raw =
            """
            ```json
            [
              {"label": "Electrónica nocturna", "query": "bicep fred again night mix"},
              {"label": "Pulso tranquilo", "query": "ambient electronic chill beats"},
              {"label": "Descubrir hoy", "query": "new indie electronic discovery"},
              {"label": "Bajos suaves", "query": "deep melodic house radio"}
            ]
            ```
            """.trimIndent()
        val parsed = parseNanoPlaylists(raw, fallback)
        assertNotNull(parsed)
        assertEquals(4, parsed!!.size)
        assertTrue(parsed.all { it.directLabel })
        assertEquals("Electrónica nocturna", parsed[0].customLabel)
        assertEquals("bicep fred again night mix", parsed[0].query)

        val partial = parseNanoPlaylists("""[{"label":"Solo una","query":"melodic techno mix"}]""", fallback)
        assertNotNull(partial)
        assertEquals(4, partial!!.size)
        assertEquals("Solo una", partial[0].customLabel)
        assertEquals("afternoon_flow", partial[1].id)
    }

    @Test
    fun `parseNanoPlaylists rechaza URLs o JSON invalido`() {
        assertNull(parseNanoPlaylists("no json at all", fallback))
        assertNull(parseNanoPlaylists("""[{"label":"Bad","query":"https://music.youtube.com/x"}]""", fallback))
    }

    @Test
    fun `serializacion de historial y playlists es reversible`() {
        val entries = listOf(ListeningEntry("Bicep", "Apricots", 14, TodayAudioMode.CAR, 999L))
        assertEquals(entries, listeningFromJson(listeningToJson(entries)))

        val key1 = playlistCacheKey(LocalDate.of(2026, 12, 16), TodayAudioMode.CAR, 14, entries, "es")
        val key2 = playlistCacheKey(LocalDate.of(2026, 12, 16), TodayAudioMode.CAR, 16, entries, "es")
        assertEquals(key1, key2)
    }
}
