package dev.jesusmolano.alisio.core.thread

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadRouteTest {
    private val corner =
        ThreadRoute().apply {
            lineTo(0f, 0f)
            lineTo(100f, 0f)
            lineTo(100f, 50f)
        }

    @Test
    fun `mide lo andado y no solo la distancia entre extremos`() {
        assertEquals(150f, corner.length, 0.001f)
    }

    @Test
    fun `el recorrido entero conserva sus puntos`() {
        val all = corner.cut(0f, corner.length)
        assertArrayEquals(floatArrayOf(0f, 0f, 0f, 100f, 0f, 100f, 100f, 50f, 150f), all, 0.001f)
    }

    @Test
    fun `un corte a media recta empieza y acaba justo ahi`() {
        val piece = corner.cut(40f, 120f)
        assertArrayEquals(floatArrayOf(40f, 0f, 40f, 100f, 0f, 100f, 100f, 20f, 120f), piece, 0.001f)
    }

    @Test
    fun `un corte dentro de un solo tramo son dos puntos`() {
        assertArrayEquals(floatArrayOf(10f, 0f, 10f, 30f, 0f, 30f), corner.cut(10f, 30f), 0.001f)
    }

    @Test
    fun `pedir mas de lo que hay se queda en los extremos`() {
        assertArrayEquals(corner.cut(0f, 150f), corner.cut(-20f, 900f), 0.001f)
    }

    @Test
    fun `sin nada que ensenar no hay tramo`() {
        assertNull(corner.cut(80f, 80f))
        assertNull(corner.cut(90f, 20f))
        assertNull(ThreadRoute().cut(0f, 10f))
    }

    @Test
    fun `la esquina doblada acaba donde se le pide y ataja`() {
        val turned =
            ThreadRoute().apply {
                lineTo(0f, 0f)
                turnTo(20f, 0f, 20f, 20f)
            }
        val points = turned.cut(0f, turned.length)!!
        assertEquals(20f, points[points.size - 3], 0.001f)
        assertEquals(20f, points[points.size - 2], 0.001f)
        assertTrue(turned.length < 40f && turned.length > 28f)
    }

    @Test
    fun `los puntos repetidos no cuentan`() {
        val route =
            ThreadRoute().apply {
                lineTo(5f, 5f)
                lineTo(5f, 5f)
            }
        assertEquals(0f, route.length, 0f)
        assertNull(route.cut(0f, 1f))
    }
}
