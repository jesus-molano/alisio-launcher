package dev.jesusmolano.alisio.core.settings

import dev.jesusmolano.alisio.core.backup.PrefValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedStylesTest {
    private val black = PrefValue.Text("black")
    private val now =
        mapOf(
            "surface_tone" to black,
            "font" to PrefValue.Text("inter"),
            "dock_slots" to PrefValue.Whole(4),
            "paused_apps" to PrefValue.Texts(setOf("a"))
        )

    // Una lectura de juguete: el tono de superficie es «graphite» sin escribir, como en `Prefs`.
    private fun read(values: Map<String, PrefValue>): Map<String, PrefValue> =
        values + ("surface_tone" to (values["surface_tone"] ?: PrefValue.Text("graphite")))

    @Test
    fun `un estilo guarda solo las claves de aspecto`() {
        assertEquals(mapOf("surface_tone" to black, "font" to PrefValue.Text("inter")), lookOf(now))
    }

    @Test
    fun `aplicar un estilo cambia el aspecto, borra lo que no trae y deja lo demás`() {
        val large = BUILT_IN_STYLES.first { it.id == STYLE_LARGE }
        val applied = withStyle(now, large)
        assertEquals(PrefValue.Text("large"), applied["icon_scale"])
        assertEquals(PrefValue.Text("regular"), applied["clock_weight"])
        assertEquals(PrefValue.Bool(true), applied["dock_labels"])
        assertNull(applied["surface_tone"])
        assertNull(applied["font"])
        assertEquals(PrefValue.Whole(4), applied["dock_slots"])
        assertEquals(PrefValue.Texts(setOf("a")), applied["paused_apps"])
    }

    @Test
    fun `el estilo de ahora se compara por lo que se lee, no por lo escrito`() {
        val graphiteWritten = mapOf("surface_tone" to PrefValue.Text("graphite"))
        assertEquals(STYLE_DEFAULTS, matchingStyle(graphiteWritten, BUILT_IN_STYLES, ::read)?.id)
        val pureBlack = BUILT_IN_STYLES.first { it.id == STYLE_PURE_BLACK }
        assertEquals(STYLE_PURE_BLACK, matchingStyle(pureBlack.values, BUILT_IN_STYLES, ::read)?.id)
        assertNull(matchingStyle(now, BUILT_IN_STYLES, ::read))
    }

    @Test
    fun `guardar, renombrar y borrar estilos propios`() {
        val one = addStyle(emptyList(), "  Noche  ", now)
        assertEquals("Noche", one.single().name)
        assertEquals(lookOf(now), one.single().values)
        val two = addStyle(one, "Día", emptyMap())
        assertEquals(listOf("own_1", "own_2"), two.map { it.id })
        // Tras borrar el primero, el id siguiente no reutiliza ninguno.
        val three = addStyle(removeStyle(two, "own_1"), "Otro", emptyMap())
        assertEquals(listOf("own_2", "own_3"), three.map { it.id })
        assertEquals("Mañana", renameStyle(three, "own_2", "Mañana").first().name)
        // En blanco no se crea ni se renombra.
        assertEquals(three, addStyle(three, "   ", now))
        assertEquals(three, renameStyle(three, "own_2", " "))
    }

    @Test
    fun `los de serie no se renombran ni se borran`() {
        assertTrue(BUILT_IN_STYLES.all { it.builtIn })
        assertEquals(BUILT_IN_STYLES, removeStyle(BUILT_IN_STYLES, STYLE_DEFAULTS))
        assertEquals(BUILT_IN_STYLES, renameStyle(BUILT_IN_STYLES, STYLE_LARGE, "Enorme"))
    }

    @Test
    fun `el nombre se recorta`() {
        assertEquals(STYLE_NAME_MAX, styleName("x".repeat(STYLE_NAME_MAX + 5)).length)
    }

    @Test
    fun `el próximo nombre salta los usados`() {
        val styles =
            listOf(SavedStyle("own_1", "Mi estilo 1", emptyMap()), SavedStyle("own_2", "Mi estilo 3", emptyMap()))
        assertEquals("Mi estilo 2", nextStyleName(styles) { "Mi estilo $it" })
    }

    @Test
    fun `los estilos se escriben y se leen igual`() {
        val styles =
            listOf(
                SavedStyle("own_1", "Noche", mapOf("surface_tone" to black, "icon_scale" to PrefValue.Text("large"))),
                SavedStyle(
                    "own_2",
                    "Día",
                    mapOf("accent" to PrefValue.Whole(2), "surface_tint" to PrefValue.Bool(true))
                )
            )
        assertEquals(styles, decodeStyles(encodeStyles(styles)))
    }

    @Test
    fun `los de serie no se escriben`() {
        assertEquals(emptyList<SavedStyle>(), decodeStyles(encodeStyles(BUILT_IN_STYLES)))
    }

    @Test
    fun `un texto dañado o filas raras no rompen la lista`() {
        assertEquals(emptyList<SavedStyle>(), decodeStyles(null))
        assertEquals(emptyList<SavedStyle>(), decodeStyles("{no es json"))
        val text =
            """
            [
              {"id": "own_1", "name": "Bien", "values": {"font": {"type": "string", "value": "inter"},
                "dock_slots": {"type": "int", "value": 3}}},
              {"id": "own_1", "name": "Repetido", "values": {}},
              {"id": "defaults", "name": "De serie falso", "values": {}},
              {"name": "Sin id", "values": {}},
              {"id": "own_2", "name": "  ", "values": {}}
            ]
            """.trimIndent()
        val styles = decodeStyles(text)
        assertEquals(listOf("own_1"), styles.map { it.id })
        // Una clave que no es de aspecto no entra en el estilo.
        assertEquals(mapOf("font" to PrefValue.Text("inter")), styles.single().values)
        assertFalse(styles.single().builtIn)
    }
}
