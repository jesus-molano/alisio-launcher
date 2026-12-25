package dev.jesusmolano.alisio.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class VisibleOutputsTest {
    private val none = VisibleOutputs(assistant = false, web = false, maps = false, play = false)

    @Test
    fun `con el campo vacio y al escribir no sale ninguna salida`() {
        assertEquals(none, visibleOutputs(SearchOutputs.WHILE_TYPING, true, FallbackTarget.ASSISTANT, false))
        assertFalse(visibleOutputs(SearchOutputs.WHILE_TYPING, true, FallbackTarget.ASSISTANT, false).any)
    }

    @Test
    fun `siempre saca las cuatro tambien con el campo vacio`() {
        assertEquals(
            VisibleOutputs(assistant = true, web = true, maps = true, play = true),
            visibleOutputs(SearchOutputs.ALWAYS, true, FallbackTarget.ASSISTANT, false)
        )
    }

    @Test
    fun `sin salida del asistente si la fila de respaldo ya pregunta al asistente`() {
        assertEquals(
            VisibleOutputs(assistant = false, web = true, maps = true, play = true),
            visibleOutputs(SearchOutputs.WHILE_TYPING, false, FallbackTarget.ASSISTANT, true)
        )
    }

    @Test
    fun `la salida del asistente vuelve si no hay fila de respaldo`() {
        assertEquals(
            VisibleOutputs(assistant = true, web = true, maps = true, play = true),
            visibleOutputs(SearchOutputs.WHILE_TYPING, false, FallbackTarget.ASSISTANT, false)
        )
    }

    @Test
    fun `sin salida Web si la fila de respaldo ya busca en la web`() {
        assertEquals(
            VisibleOutputs(assistant = false, web = false, maps = true, play = true),
            visibleOutputs(SearchOutputs.WHILE_TYPING, false, FallbackTarget.WEB, true)
        )
    }

    @Test
    fun `sin asistente instalado no hay salida suya`() {
        assertEquals(
            VisibleOutputs(assistant = false, web = true, maps = true, play = true),
            visibleOutputs(SearchOutputs.ALWAYS, false, FallbackTarget.WEB, false)
        )
    }

    @Test
    fun `sin resultados solo saca las salidas cuando lo escrito no encuentra nada`() {
        assertEquals(none, visibleOutputs(SearchOutputs.NO_RESULTS, false, FallbackTarget.ASSISTANT, false))
        assertEquals(none, visibleOutputs(SearchOutputs.NO_RESULTS, true, FallbackTarget.ASSISTANT, false))
        assertEquals(
            VisibleOutputs(assistant = false, web = true, maps = true, play = true),
            visibleOutputs(SearchOutputs.NO_RESULTS, false, FallbackTarget.ASSISTANT, true)
        )
    }

    // Decisión del dueño: «sin resultados» es literal. Si un extra («alarma 7») se queda Enter no hay
    // fila de respaldo, así que tampoco sale el chip de Claude para mandarle lo escrito.
    @Test
    fun `sin resultados no saca ningun chip si un extra se queda Enter`() {
        assertEquals(none, visibleOutputs(SearchOutputs.NO_RESULTS, false, FallbackTarget.ASSISTANT, false))
        assertEquals(none, visibleOutputs(SearchOutputs.NO_RESULTS, false, FallbackTarget.WEB, false))
    }

    @Test
    fun `un valor desconocido cae en al escribir`() {
        assertEquals(SearchOutputs.WHILE_TYPING, SearchOutputs.parse("otro"))
        assertEquals(SearchOutputs.NO_RESULTS, SearchOutputs.parse("no_results"))
    }
}
