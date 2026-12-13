package dev.jesusmolano.alisio.core.icons

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconShapeTest {
    private val size = 192f

    /** Todos los puntos (finales y de control) de un contorno. */
    private fun points(ops: List<PathOp>): List<Pair<Float, Float>> = ops.flatMap {
        when (it) {
            is PathOp.MoveTo -> listOf(it.x to it.y)
            is PathOp.LineTo -> listOf(it.x to it.y)
            is PathOp.CubicTo -> listOf(it.x1 to it.y1, it.x2 to it.y2, it.x to it.y)
            PathOp.Close -> emptyList()
        }
    }

    /** Solo los puntos por los que pasa el contorno, sin los de control. */
    private fun endpoints(ops: List<PathOp>): List<Pair<Float, Float>> = ops.mapNotNull {
        when (it) {
            is PathOp.MoveTo -> it.x to it.y
            is PathOp.LineTo -> it.x to it.y
            is PathOp.CubicTo -> it.x to it.y
            PathOp.Close -> null
        }
    }

    /** Punto de una cúbica en t, para medir la curva entre sus extremos. */
    private fun cubicAt(from: Pair<Float, Float>, c: PathOp.CubicTo, t: Float): Pair<Float, Float> {
        val u = 1 - t
        val x = u * u * u * from.first + 3 * u * u * t * c.x1 + 3 * u * t * t * c.x2 + t * t * t * c.x
        val y = u * u * u * from.second + 3 * u * u * t * c.y1 + 3 * u * t * t * c.y2 + t * t * t * c.y
        return x to y
    }

    @Test
    fun `cada forma se recupera de su id`() {
        IconShape.entries.forEach { assertEquals(it, IconShape.parse(it.id)) }
    }

    @Test
    fun `los ids no se repiten`() {
        assertEquals(IconShape.entries.size, IconShape.entries.map { it.id }.toSet().size)
    }

    @Test
    fun `lo que no se reconoce es la forma redondeada`() {
        assertEquals(IconShape.ROUNDED, IconShape.parse(null))
        assertEquals(IconShape.ROUNDED, IconShape.parse(""))
        assertEquals(IconShape.ROUNDED, IconShape.parse("otra"))
        assertEquals(IconShape.ROUNDED, IconShape.parse("ROUNDED"))
    }

    @Test
    fun `el radio es un tercio en la redondeada y la mitad en el círculo`() {
        assertEquals(0.33f, IconShape.ROUNDED.cornerFraction, 0f)
        assertEquals(0.5f, IconShape.CIRCLE.cornerFraction, 0f)
        val soft = IconShape.SOFT.cornerFraction
        assertTrue(soft > IconShape.ROUNDED.cornerFraction && soft < IconShape.CIRCLE.cornerFraction)
    }

    @Test
    fun `todo contorno empieza con un movimiento y acaba cerrado`() {
        IconShape.entries.forEach { shape ->
            val ops = shape.outline(size)
            assertTrue(shape.name, ops.first() is PathOp.MoveTo)
            assertEquals(shape.name, PathOp.Close, ops.last())
            assertEquals(shape.name, 1, ops.count { it is PathOp.MoveTo })
            assertEquals(shape.name, 1, ops.count { it == PathOp.Close })
        }
    }

    @Test
    fun `el último tramo vuelve al punto de partida`() {
        IconShape.entries.forEach { shape ->
            val ends = endpoints(shape.outline(size))
            val start = ends.first()
            val last = ends.last()
            // En la superelipse el cierre lo hace Close; el último punto está a un tramo del inicio.
            val gap = hypot(start.first - last.first, start.second - last.second)
            assertTrue("${shape.name}: $gap", gap < size * 0.05f)
        }
    }

    @Test
    fun `ningún punto se sale del cuadrado`() {
        IconShape.entries.forEach { shape ->
            points(shape.outline(size)).forEach { (x, y) ->
                assertTrue("${shape.name} x=$x", x in -EPS..size + EPS)
                assertTrue("${shape.name} y=$y", y in -EPS..size + EPS)
            }
        }
    }

    @Test
    fun `cada forma toca los cuatro lados del cuadrado`() {
        IconShape.entries.forEach { shape ->
            val ends = endpoints(shape.outline(size))
            assertEquals(shape.name, 0f, ends.minOf { it.first }, EPS)
            assertEquals(shape.name, size, ends.maxOf { it.first }, EPS)
            assertEquals(shape.name, 0f, ends.minOf { it.second }, EPS)
            assertEquals(shape.name, size, ends.maxOf { it.second }, EPS)
        }
    }

    @Test
    fun `el contorno respeta el desplazamiento y el rectángulo`() {
        IconShape.entries.forEach { shape ->
            points(shape.outline(width = 120f, height = 80f, left = 10f, top = 20f)).forEach { (x, y) ->
                assertTrue("${shape.name} x=$x", x in 10f - EPS..130f + EPS)
                assertTrue("${shape.name} y=$y", y in 20f - EPS..100f + EPS)
            }
        }
    }

    @Test
    fun `desplazar el contorno solo mueve sus puntos`() {
        IconShape.entries.forEach { shape ->
            val base = points(shape.outline(size))
            val moved = points(shape.outline(size, size, left = 7f, top = -3f))
            assertEquals(base.size, moved.size)
            base.zip(moved).forEach { (a, b) ->
                assertEquals(a.first + 7f, b.first, EPS)
                assertEquals(a.second - 3f, b.second, EPS)
            }
        }
    }

    @Test
    fun `la redondeada tiene lados rectos y cuatro esquinas curvas`() {
        val ops = IconShape.ROUNDED.outline(size)
        assertEquals(4, ops.count { it is PathOp.LineTo })
        assertEquals(4, ops.count { it is PathOp.CubicTo })
        val start = ops.first() as PathOp.MoveTo
        assertEquals(size * 0.33f, start.x, EPS)
        assertEquals(0f, start.y, 0f)
    }

    @Test
    fun `el círculo cuadrado no deja tramos rectos vacíos`() {
        val ops = IconShape.CIRCLE.outline(size)
        assertEquals(0, ops.count { it is PathOp.LineTo })
        assertEquals(4, ops.count { it is PathOp.CubicTo })
    }

    @Test
    fun `el círculo en un rectángulo es una píldora con dos lados rectos`() {
        val ops = IconShape.CIRCLE.outline(width = 200f, height = 100f)
        assertEquals(2, ops.count { it is PathOp.LineTo })
    }

    @Test
    fun `el círculo pasa por su radio en toda la curva`() {
        val ops = IconShape.CIRCLE.outline(size)
        val c = size / 2
        var from = (ops.first() as PathOp.MoveTo).let { it.x to it.y }
        ops.filterIsInstance<PathOp.CubicTo>().forEach { cubic ->
            for (step in 0..10) {
                val (x, y) = cubicAt(from, cubic, step / 10f)
                // La cúbica aproxima el cuarto de círculo con un error menor del 0,03 %.
                assertEquals(c, hypot(x - c, y - c), c * 0.0003f)
            }
            from = cubic.x to cubic.y
        }
    }

    @Test
    fun `las esquinas redondeadas siguen su arco`() {
        val ops = IconShape.ROUNDED.outline(size)
        val r = size * 0.33f
        val corner = ops.filterIsInstance<PathOp.CubicTo>().first()
        val from = (ops[1] as PathOp.LineTo).let { it.x to it.y }
        // La primera esquina es la de arriba a la derecha; su centro está a un radio de cada lado.
        for (step in 0..10) {
            val (x, y) = cubicAt(from, corner, step / 10f)
            assertEquals(r, hypot(x - (size - r), y - r), r * 0.0003f)
        }
    }

    @Test
    fun `la superelipse es simétrica en los dos ejes y la diagonal`() {
        val ends = endpoints(IconShape.SOFT.outline(size))
        val c = size / 2
        fun near(x: Float, y: Float) = ends.any { abs(it.first - x) < 0.01f && abs(it.second - y) < 0.01f }
        ends.forEach { (x, y) ->
            assertTrue("espejo horizontal de $x,$y", near(2 * c - x, y))
            assertTrue("espejo vertical de $x,$y", near(x, 2 * c - y))
            assertTrue("diagonal de $x,$y", near(y, x))
        }
    }

    @Test
    fun `la superelipse queda dentro del cuadrado y fuera del círculo`() {
        val ends = endpoints(IconShape.SOFT.outline(size))
        val c = size / 2
        ends.forEach { (x, y) ->
            assertTrue(x in -EPS..size + EPS && y in -EPS..size + EPS)
            assertTrue("$x,$y", hypot(x - c, y - c) >= c - EPS)
        }
    }

    @Test
    fun `el contorno cae justo en el borde de la silueta`() {
        val c = size / 2
        IconShape.entries.forEach { shape ->
            endpoints(shape.outline(size)).forEach { (x, y) ->
                val dx = x - c
                val dy = y - c
                val d = hypot(dx, dy)
                // Un poco hacia el centro está dentro; un poco hacia fuera, fuera.
                val inX = x - dx / d * 0.5f
                val inY = y - dy / d * 0.5f
                val outX = x + dx / d * 0.5f
                val outY = y + dy / d * 0.5f
                assertTrue("${shape.name} dentro de $x,$y", shape.contains(inX, inY, size))
                assertFalse("${shape.name} fuera de $x,$y", shape.contains(outX, outY, size))
            }
        }
    }

    @Test
    fun `el centro está dentro y las esquinas del cuadrado fuera`() {
        IconShape.entries.forEach { shape ->
            assertTrue(shape.name, shape.contains(size / 2, size / 2, size))
            assertFalse(shape.name, shape.contains(0f, 0f, size))
            assertFalse(shape.name, shape.contains(size, 0f, size))
            assertFalse(shape.name, shape.contains(0f, size, size))
            assertFalse(shape.name, shape.contains(size, size, size))
        }
    }

    @Test
    fun `nada fuera del rectángulo está dentro`() {
        IconShape.entries.forEach { shape ->
            assertFalse(shape.contains(-1f, size / 2, size))
            assertFalse(shape.contains(size / 2, size + 1f, size))
            assertFalse(shape.contains(5f, 5f, size, left = 10f, top = 10f))
            assertTrue(shape.contains(10f + size / 2, 10f + size / 2, size, left = 10f, top = 10f))
        }
    }

    @Test
    fun `cuanto más redonda la forma menos ocupa en la diagonal`() {
        // En la diagonal, el borde del círculo está más cerca del centro que el de la redondeada.
        val p = size * 0.12f
        assertTrue(IconShape.ROUNDED.contains(p, p, size))
        assertFalse(IconShape.CIRCLE.contains(p, p, size))
    }

    @Test
    fun `la cuadrada tiene esquinas pequeñas`() {
        assertEquals(0.12f, IconShape.SQUARE.cornerFraction, 0f)
        val ops = IconShape.SQUARE.outline(size)
        assertEquals(4, ops.count { it is PathOp.LineTo })
        // Ocupa más que la redondeada en la diagonal, pero no la esquina.
        val p = size * 0.06f
        assertTrue(IconShape.SQUARE.contains(p, p, size))
        assertFalse(IconShape.ROUNDED.contains(p, p, size))
    }

    @Test
    fun `la gota cierra solo la esquina de abajo a la derecha`() {
        val gota = IconShape.TEARDROP
        val p = size * 0.08f
        // Las tres esquinas de círculo dejan fuera este punto; la cerrada lo deja dentro.
        assertFalse(gota.contains(p, p, size))
        assertFalse(gota.contains(size - p, p, size))
        assertFalse(gota.contains(p, size - p, size))
        assertTrue(gota.contains(size - p, size - p, size))
        // Sus esquinas grandes son las del círculo: mismo borde en la diagonal de arriba a la izquierda.
        val q = size * 0.15f
        assertEquals(IconShape.CIRCLE.contains(q, q, size), gota.contains(q, q, size))
    }

    @Test
    fun `la gota tiene dos lados rectos, los que llegan a la esquina cerrada`() {
        val ops = IconShape.TEARDROP.outline(size)
        assertEquals(2, ops.count { it is PathOp.LineTo })
        assertEquals(4, ops.count { it is PathOp.CubicTo })
        val lines = ops.filterIsInstance<PathOp.LineTo>()
        // El lado derecho baja hasta la esquina cerrada y el de abajo sale de ella.
        assertEquals(size, lines[0].x, EPS)
        assertEquals(size - size * TEARDROP_TIP_FRACTION, lines[0].y, EPS)
        assertEquals(size / 2, lines[1].x, EPS)
        assertEquals(size, lines[1].y, EPS)
    }

    @Test
    fun `en un rectángulo la gota mide sus radios con el lado corto`() {
        val ops = IconShape.TEARDROP.outline(width = 200f, height = 100f)
        val start = ops.first() as PathOp.MoveTo
        assertEquals(50f, start.x, EPS)
        // Las dos esquinas grandes de la izquierda llenan ese lado: solo los otros tres son rectos.
        assertEquals(3, ops.count { it is PathOp.LineTo })
        assertTrue(IconShape.TEARDROP.contains(195f, 95f, 200f, 100f))
        assertFalse(IconShape.TEARDROP.contains(5f, 95f, 200f, 100f))
    }

    @Test
    fun `la galleta tiene sus lóbulos en los ejes y sus festones entre ellos`() {
        val cookie = IconShape.COOKIE
        val c = size / 2
        // Punta de lóbulo arriba: el borde llega al lado del cuadrado.
        assertTrue(cookie.contains(c, 0.5f, size))
        // A 15° del eje cae un festón: a la misma distancia del centro, ya está fuera.
        val angle = Math.toRadians(-90.0 + 15.0)
        val r = c - 1f
        val x = c + (r * cos(angle)).toFloat()
        val y = c + (r * sin(angle)).toFloat()
        assertFalse(cookie.contains(x, y, size))
        // El festón no pasa de su hondura: al 85 % del radio sigue dentro.
        val inner = c * 0.85f
        assertTrue(cookie.contains(c + (inner * cos(angle)).toFloat(), c + (inner * sin(angle)).toFloat(), size))
    }

    @Test
    fun `los parámetros de las formas no de serie se distinguen a tamaño de icono`() {
        assertEquals(8, COOKIE_LOBES)
        assertEquals(0.16, COOKIE_DEPTH, 0.0)
        assertEquals(0.06f, TEARDROP_TIP_FRACTION, 0f)
        assertEquals(5.0, SOFT_EXPONENT, 0.0)
        // La galleta: entre dos lóbulos (22,5° del eje) el borde baja a 1 − hondura del radio.
        val c = size / 2
        val angle = Math.toRadians(-90.0 + 22.5)
        val inside = c * (1f - 0.16f) - 1f
        val outside = c * (1f - 0.16f) + 1f
        assertTrue(
            IconShape.COOKIE.contains(c + (inside * cos(angle)).toFloat(), c + (inside * sin(angle)).toFloat(), size)
        )
        assertFalse(
            IconShape.COOKIE.contains(c + (outside * cos(angle)).toFloat(), c + (outside * sin(angle)).toFloat(), size)
        )
        // La gota: su esquina cerrada deja dentro un punto a 3 % del borde, que la redondeada deja fuera.
        val p = size * 0.03f
        assertTrue(IconShape.TEARDROP.contains(size - p, size - p, size))
        assertFalse(IconShape.ROUNDED.contains(size - p, size - p, size))
        // La suave ocupa más que la redondeada en la diagonal.
        val d = size * 0.08f
        assertTrue(IconShape.SOFT.contains(d, d, size))
        assertFalse(IconShape.ROUNDED.contains(d, d, size))
    }

    @Test
    fun `la galleta es simétrica en los dos ejes y la diagonal`() {
        val ends = endpoints(IconShape.COOKIE.outline(size))
        val c = size / 2
        fun near(x: Float, y: Float) = ends.any { abs(it.first - x) < 0.01f && abs(it.second - y) < 0.01f }
        ends.forEach { (x, y) ->
            assertTrue("espejo horizontal de $x,$y", near(2 * c - x, y))
            assertTrue("espejo vertical de $x,$y", near(x, 2 * c - y))
            assertTrue("diagonal de $x,$y", near(y, x))
        }
    }

    @Test
    fun `en un rectángulo la galleta se estira y sigue tocando los cuatro lados`() {
        val ends = endpoints(IconShape.COOKIE.outline(width = 200f, height = 100f, left = 10f, top = 20f))
        assertEquals(10f, ends.minOf { it.first }, EPS)
        assertEquals(210f, ends.maxOf { it.first }, EPS)
        assertEquals(20f, ends.minOf { it.second }, EPS)
        assertEquals(120f, ends.maxOf { it.second }, EPS)
    }

    @Test
    fun `toda forma empieza arriba en el centro o a su izquierda`() {
        // El anillo de lo que suena (`ProgressOutline`) cuenta con que el contorno empiece en el
        // borde de arriba, sin pasar del centro.
        IconShape.entries.forEach { shape ->
            val start = shape.outline(size).first() as PathOp.MoveTo
            assertEquals(shape.name, 0f, start.y, EPS)
            assertTrue(shape.name, start.x <= size / 2 + EPS)
        }
    }

    @Test
    fun `un tamaño cero no rompe nada`() {
        IconShape.entries.forEach { shape ->
            val ops = shape.outline(0f)
            assertTrue(points(ops).all { it.first == 0f && it.second == 0f })
            assertFalse(shape.contains(1f, 1f, 0f))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un tamaño negativo se rechaza`() {
        IconShape.ROUNDED.outline(-1f)
    }

    private companion object {
        const val EPS = 0.001f
    }
}
