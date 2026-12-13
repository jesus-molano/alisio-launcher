package dev.jesusmolano.alisio.core.scene

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NightLookTest {
    @Test
    fun `sin valor guardado los iconos van en grises, como antes de poder elegirlo`() {
        assertEquals(NightIcons.GRAY, NightIcons.parse(null))
        assertEquals(NightIcons.GRAY, NightIcons.parse("otra"))
        NightIcons.entries.forEach { assertEquals(it, NightIcons.parse(it.id)) }
    }

    @Test
    fun `lo de serie conserva la calma de siempre`() {
        val look = NightLook()
        assertEquals(NightIcons.GRAY, look.icons)
        assertEquals(true, look.softAccent)
        assertEquals(0f, look.dim, 0f)
        assertEquals(false, look.hideDots)
    }

    @Test
    fun `atenuar se queda entre 0 y el maximo`() {
        assertEquals(0, normalizeNightDim(null))
        assertEquals(0, normalizeNightDim(-5))
        assertEquals(30, normalizeNightDim(30))
        assertEquals(80, NIGHT_DIM_MAX)
        assertEquals(70, normalizeNightDim(70))
        assertEquals(NIGHT_DIM_MAX, normalizeNightDim(90))
        assertEquals(0.8f, NightLook(dimPercent = 200).dim, 0.0001f)
    }

    @Test
    fun `a color no lleva filtro`() {
        assertNull(nightIconMatrix(NightIcons.COLOR))
    }

    @Test
    fun `en grises cada canal sale con la misma luminancia`() {
        val m = nightIconMatrix(NightIcons.GRAY)!!
        // Las tres filas de color son iguales: el resultado es un gris.
        assertArrayEquals(m.copyOfRange(0, 3), m.copyOfRange(5, 8), 0.0001f)
        assertArrayEquals(m.copyOfRange(0, 3), m.copyOfRange(10, 13), 0.0001f)
        // Un blanco sigue siendo blanco y la alfa no cambia.
        assertEquals(1f, m[0] + m[1] + m[2], 0.001f)
        assertEquals(1f, m[18], 0f)
    }

    @Test
    fun `tenues conservan algo de color con menos brillo`() {
        val m = nightIconMatrix(NightIcons.DIM)!!
        // Un rojo puro sigue más rojo que verde, pero un blanco ya no llega a blanco.
        assertEquals(true, m[0] > m[5])
        assertEquals(true, m[0] + m[1] + m[2] < 1f)
        assertEquals(1f, m[18], 0f)
    }

    @Test
    fun `tenues usan la saturacion y el brillo que se distinguen de las otras dos`() {
        assertArrayEquals(saturationMatrix(0.3f, 0.55f), nightIconMatrix(NightIcons.DIM), 0.0001f)
        // Un blanco tenue queda a poco más de la mitad: se nota frente a «A color» y «En grises».
        val m = nightIconMatrix(NightIcons.DIM)!!
        assertEquals(0.55f, m[0] + m[1] + m[2], 0.001f)
    }

    @Test
    fun `saturacion 1 y brillo 1 no cambian nada`() {
        val identity =
            floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)
        assertArrayEquals(identity, saturationMatrix(1f, 1f), 0.0001f)
    }

    @Test
    fun `los efectos siguen lo elegido y su orden`() {
        assertEquals(
            listOf(NightEffect.GRAY_ICONS, NightEffect.SOFT_ACCENT),
            nightEffects(NightLook(), hiddenIslands = false)
        )
        assertEquals(
            listOf(NightEffect.DIM_ICONS, NightEffect.DIM_HOME, NightEffect.NO_DOTS, NightEffect.HIDDEN_ISLANDS),
            nightEffects(
                NightLook(NightIcons.DIM, softAccent = false, dimPercent = 20, hideDots = true),
                hiddenIslands = true
            )
        )
        assertEquals(
            emptyList<NightEffect>(),
            nightEffects(NightLook(NightIcons.COLOR, softAccent = false), hiddenIslands = false)
        )
    }

    @Test
    fun `la enumeracion une con comas y la conjuncion al final`() {
        assertEquals("", joinAsList(emptyList(), " y "))
        assertEquals("a", joinAsList(listOf("a"), " y "))
        assertEquals("a y b", joinAsList(listOf("a", "b"), " y "))
        assertEquals("a, b y c", joinAsList(listOf("a", "b", "c"), " y "))
    }
}
