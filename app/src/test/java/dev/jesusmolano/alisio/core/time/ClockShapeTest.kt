package dev.jesusmolano.alisio.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockShapeTest {
    private fun shape(
        hour: String,
        minute: String,
        stacked: Boolean = false,
        height: Float = 100f,
        maxWidth: Float = 1000f,
        width: Float = 0f,
        center: Float? = null
    ) = clockShape(hour, minute, stacked, height, maxWidth, width, width, center)

    private fun ClockShape.stroke(id: String) = strokes.single { it.id == id }

    private fun ClockStroke.has(x: Float, y: Float) = (0 until STROKE_POINTS).any {
        kotlin.math.abs(points[it * 2] - x) < 0.01f && kotlin.math.abs(points[it * 2 + 1] - y) < 0.01f
    }

    @Test
    fun `cada cifra es un trazo dentro de su caja y apoyado en la línea`() {
        ('0'..'9').forEach { digit ->
            val stroke = shape("$digit", "00").stroke("h0")
            assertEquals(STROKE_POINTS * 2, stroke.points.size)
            val xs = stroke.points.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = stroke.points.filterIndexed { i, _ -> i % 2 == 1 }
            assertTrue("$digit", xs.min() >= -0.01f && xs.max() <= 60.01f)
            assertTrue("$digit", ys.min() >= -0.01f && ys.max() <= 100.01f)
            assertEquals("$digit", 100f, ys.max(), 0.5f)
        }
    }

    @Test
    fun `las esquinas conservan su vértice`() {
        assertTrue(shape("7", "00").stroke("h0").has(56f, 0f))
        assertTrue(shape("4", "00").stroke("h0").has(46f, 0f))
        assertTrue(shape("4", "00").stroke("h0").has(4f, 70f))
        assertTrue(shape("4", "00").stroke("h0").has(46f, 100f))
        assertTrue(shape("1", "00").stroke("h0").has(34f, 0f))
    }

    @Test
    fun `el hilo sale de un punto de la última cifra apoyado en la línea`() {
        ('0'..'9').forEach { digit ->
            val shape = shape("12", "4$digit", stacked = true, width = 6f)
            val last = shape.stroke("m0")
            assertTrue("$digit", last.has(shape.exitX, shape.exitY))
            assertEquals("$digit", shape.baseline, shape.exitY, 0.01f)
            assertEquals(6f, shape.exitWidth, 0f)
        }
    }

    @Test
    fun `una cifra de pie dobla hacia la línea solo si es la última`() {
        val shape = shape("12", "44")
        val inner = shape.stroke("m1").points
        val last = shape.stroke("m0").points
        assertEquals(inner[inner.size - 4], inner[inner.size - 2], 0.01f)
        assertTrue(last[last.size - 2] > last[last.size - 4] + 0.1f)
    }

    @Test
    fun `a medio cambio el hilo sigue naciendo del trazo`() {
        listOf("42" to "43", "49" to "50", "44" to "45").forEach { (from, to) ->
            for (step in 1..9) {
                val shape = blendClock(shape("12", from), shape("12", to), step / 10f)
                val points = shape.stroke("m0").points
                val near =
                    (0 until STROKE_POINTS).minOf {
                        kotlin.math.hypot(points[it * 2] - shape.exitX, points[it * 2 + 1] - shape.exitY)
                    }
                assertTrue("$from-$to $step: $near", near < 3f)
            }
        }
    }

    @Test
    fun `el tamaño de la apilada se sabe sin componerla`() {
        listOf(1000f, 130f).forEach { room ->
            val size = stackedClockSize(100f, room, 8f)
            val shape = shape("23", "59", stacked = true, maxWidth = room, width = 8f)
            assertEquals(shape.width, size.width, 0.01f)
            assertEquals(shape.baseline, size.baseline, 0.01f)
        }
    }

    @Test
    fun `pasar de una a dos cifras en la hora no cambia el tamaño`() {
        assertEquals(
            shape("9", "59", maxWidth = 200f).baseline,
            shape("10", "00", maxWidth = 200f).baseline,
            0.01f
        )
    }

    @Test
    fun `si no cabe se encoge hasta caber con su grosor`() {
        val tight = shape("23", "59", maxWidth = 200f, width = 10f)
        assertTrue(tight.baseline < 100f)
        assertTrue(tight.left + tight.width <= 200.01f)
        assertEquals(0f, tight.left, 0.01f)
    }

    @Test
    fun `centrada deja lo mismo a los dos lados`() {
        listOf(false, true).forEach { stacked ->
            val shape = shape("9", "41", stacked = stacked, width = 8f, center = 300f)
            assertEquals(300f, shape.left + shape.width / 2, 0.01f)
        }
    }

    @Test
    fun `apilada no lleva puntos y apoya los minutos en la línea`() {
        val shape = shape("12", "48", stacked = true)
        assertFalse(shape.strokes.any { it.id.startsWith("dot") })
        val lowest = shape.stroke("m0").points.filterIndexed { i, _ -> i % 2 == 1 }.max()
        assertEquals(shape.baseline, lowest, 0.5f)
    }

    @Test
    fun `los extremos de la mezcla son las dos horas`() {
        val from = shape("9", "59")
        val to = shape("10", "00")
        assertTrue(blendClock(from, to, 0f) === from)
        assertTrue(blendClock(from, to, 1f) === to)
    }

    @Test
    fun `a medias las cifras se transforman y la nueva se escribe`() {
        val half = blendClock(shape("9", "59"), shape("10", "00"), 0.5f)
        assertEquals(0.5f, half.stroke("h1").drawn, 0.001f)
        assertEquals(1f, half.stroke("h0").drawn, 0.001f)
        val from = shape("9", "59").stroke("m0").points
        val to = shape("10", "00").stroke("m0").points
        assertEquals((from[20] + to[20]) / 2, half.stroke("m0").points[20], 0.01f)
    }

    @Test
    fun `al apilar los puntos se encogen sin quitarse de golpe`() {
        val inline = shape("12", "48", width = 4f)
        val part = blendClock(inline, shape("12", "48", stacked = true, width = 4f), 0.75f)
        assertNotNull(part.strokes.find { it.id == "dot-low" })
        assertEquals(inline.stroke("dot-low").width * 0.25f, part.stroke("dot-low").width, 0.01f)
    }

    @Test
    fun `una mezcla interrumpida sigue desde donde iba`() {
        val midway = blendClock(shape("12", "48"), shape("12", "49"), 0.4f)
        val again = blendClock(midway, shape("12", "50"), 0.0001f)
        assertEquals(midway.stroke("m0").points[40], again.stroke("m0").points[40], 0.05f)
    }
}
