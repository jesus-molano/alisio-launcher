package dev.jesusmolano.alisio.core.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeNotesTest {
    @Test
    fun `una nota empieza por mas`() {
        assertEquals("comprar pan", parseNoteCommand("+ comprar pan"))
        assertEquals("comprar pan", parseNoteCommand("+comprar   pan "))
        assertEquals("Call mum", parseNoteCommand("  + Call mum"))
    }

    @Test
    fun `sin letras o sin mas no es una nota`() {
        assertNull(parseNoteCommand("+5"))
        assertNull(parseNoteCommand("+ 12 + 3"))
        assertNull(parseNoteCommand("+"))
        assertNull(parseNoteCommand("comprar pan"))
        assertNull(parseNoteCommand("5 + pan"))
    }

    @Test
    fun `una nota larga se corta`() {
        assertEquals(MAX_NOTE_LENGTH, parseNoteCommand("+ " + "a".repeat(400))!!.length)
    }

    @Test
    fun `lo compartido junta titulo y enlace`() {
        assertEquals("Receta · https://example.org/pan", sharedNote("https://example.org/pan", "Receta"))
        assertEquals("https://example.org/pan", sharedNote("https://example.org/pan", null))
        assertEquals("Mira esto https://a.es", sharedNote("Mira esto https://a.es", "esto"))
        assertEquals("Solo título", sharedNote("  ", "Solo  título"))
        assertNull(sharedNote(null, "  "))
    }

    @Test
    fun `al cortar lo compartido el enlace llega entero`() {
        val title = "T".repeat(120)
        val url = "https://example.org/articulo?" + "utm=x&".repeat(28) + "fin=1"
        assertEquals(true, url.length in 190..210)
        val note = sharedNote(url, title)!!
        assertEquals(MAX_NOTE_LENGTH, note.length)
        assertEquals(url, noteLink(note))
        // El título se acorta, pero se sigue leyendo él y no la dirección.
        assertEquals(true, noteDisplay(note).startsWith("TTT"))
    }

    @Test
    fun `lo compartido dice si se ha cortado`() {
        val short = readSharedNote("https://example.org/pan", "Receta")!!
        assertFalse(short.clipped)
        assertEquals("Receta · https://example.org/pan", short.text)
        val long = readSharedNote("a".repeat(400), null)!!
        assertTrue(long.clipped)
        assertEquals(MAX_NOTE_LENGTH, long.text.length)
        // Justo en el límite no se corta nada.
        assertFalse(readSharedNote("b".repeat(MAX_NOTE_LENGTH), null)!!.clipped)
        assertNull(readSharedNote(" ", null))
    }

    @Test
    fun `un enlace que ya pasa del limite se guarda entero`() {
        val url = "https://example.org/" + "a".repeat(300)
        assertEquals(url, sharedNote(url, "Título"))
        assertEquals(url, noteLink(clampNote("Leer $url después")))
    }

    @Test
    fun `el enlace de una nota`() {
        assertEquals("https://example.org/a?b=1", noteLink("Leer https://example.org/a?b=1."))
        assertEquals("https://www.elpais.com", noteLink("ver www.elpais.com, luego"))
        assertEquals("http://x.io/p", noteLink("(http://x.io/p)"))
        assertNull(noteLink("comprar pan"))
        assertNull(noteLink("www."))
    }

    @Test
    fun `lo que se lee de una nota`() {
        assertEquals("Receta", noteDisplay("Receta · https://example.org/pan"))
        assertEquals("example.org", noteDisplay("https://www.example.org/pan"))
        assertEquals("comprar pan", noteDisplay("comprar  pan"))
        assertEquals("Leer luego", noteDisplay("Leer https://a.es/x luego"))
    }

    @Test
    fun `se ven dos y se cuentan las demas`() {
        val notes = visibleNotes(listOf("a", "b", "c", "d"))
        assertEquals(listOf("a", "b"), notes.shown)
        assertEquals(2, notes.more)
        assertEquals(0, visibleNotes(listOf("a")).more)
    }

    @Test
    fun `con sitio de sobra salen las pedidas`() {
        assertEquals(2, notesThatFit(total = 5, wanted = 2, room = 1000f, row = 32f, moreRow = 36f))
        assertEquals(3, notesThatFit(total = 3, wanted = 6, room = 1000f, row = 32f, moreRow = 36f))
    }

    @Test
    fun `con poco sitio salen menos y el mas cuenta`() {
        // Tres notas sin «+N» miden 96: caben justas.
        assertEquals(3, notesThatFit(total = 3, wanted = 6, room = 96f, row = 32f, moreRow = 36f))
        // Con seis notas, tres más «+N» serían 132: salen dos (64 + 36).
        assertEquals(2, notesThatFit(total = 6, wanted = 6, room = 100f, row = 32f, moreRow = 36f))
        // Sin sitio ni para una con su «+N».
        assertEquals(0, notesThatFit(total = 4, wanted = 2, room = 40f, row = 32f, moreRow = 36f))
        assertEquals(0, notesThatFit(total = 0, wanted = 2, room = 0f, row = 32f, moreRow = 36f))
    }

    @Test
    fun `el mas solo abre si caben mas notas`() {
        // Con sitio de sobra, abrir pasa de dos a seis.
        assertTrue(notesCanGrow(total = 8, fitting = 2, expanded = 6, room = 1000f, row = 32f, moreRow = 36f))
        // Con 100 solo caben dos más «+N»: abrir no sacaría ninguna más.
        assertFalse(notesCanGrow(total = 8, fitting = 2, expanded = 6, room = 100f, row = 32f, moreRow = 36f))
        // Sin sitio ni para una, tampoco.
        assertFalse(notesCanGrow(total = 4, fitting = 0, expanded = 6, room = 40f, row = 32f, moreRow = 36f))
        // Con 140 caben tres más «+N» (132): abrir saca una más.
        assertTrue(notesCanGrow(total = 8, fitting = 2, expanded = 6, room = 140f, row = 32f, moreRow = 36f))
    }
}
