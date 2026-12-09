package dev.jesusmolano.alisio.core.dock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DockMoveTest {
    /** Lo que queda en cada puesto tras aplicar [moves] a [slots]. */
    private fun <T> List<T>.apply(moves: Map<Int, Int>): List<T> {
        val result = toMutableList()
        moves.forEach { (old, new) -> result[new] = this[old] }
        return result
    }

    @Test
    fun `hacia la derecha los de en medio corren a la izquierda`() {
        assertEquals(mapOf(0 to 3, 1 to 0, 2 to 1, 3 to 2), dockMoves(0, 3, 6))
    }

    @Test
    fun `hacia la izquierda los de en medio corren a la derecha`() {
        assertEquals(mapOf(4 to 1, 1 to 2, 2 to 3, 3 to 4), dockMoves(4, 1, 6))
    }

    @Test
    fun `sin cambio o con puestos que no existen no se mueve nada`() {
        assertTrue(dockMoves(2, 2, 6).isEmpty())
        assertTrue(dockMoves(-1, 2, 6).isEmpty())
        assertTrue(dockMoves(2, 6, 6).isEmpty())
        assertTrue(dockMoves(0, 0, 1).isEmpty())
        assertTrue(dockMoves(0, 1, 1).isEmpty())
        assertTrue(dockMoves(0, 1, 0).isEmpty())
    }

    @Test
    fun `los huecos fuera del tramo no se tocan`() {
        val moves = dockMoves(2, 4, 8)
        assertEquals(setOf(2, 3, 4), moves.keys)
        assertEquals(setOf(2, 3, 4), moves.values.toSet())
    }

    @Test
    fun `mover y deshacer deja el dock como estaba`() {
        val slots = listOf("a", "b", "c", "d", "e", "f")
        for (from in slots.indices) {
            for (to in slots.indices) {
                val moved = slots.apply(dockMoves(from, to, slots.size))
                assertEquals(slots[from], moved[to])
                assertEquals(slots, moved.apply(dockMoves(to, from, slots.size)))
            }
        }
    }

    @Test
    fun `al arrastrar a la derecha se apartan a la izquierda los de en medio`() {
        assertEquals(listOf(0, 0, -1, -1, -1, 0), (0 until 6).map { dockShift(it, 1, 4) })
    }

    @Test
    fun `al arrastrar a la izquierda se apartan a la derecha los de en medio`() {
        assertEquals(listOf(0, 1, 1, 1, 0, 0), (0 until 6).map { dockShift(it, 4, 1) })
    }

    @Test
    fun `sobre su propio sitio nadie se aparta`() {
        assertEquals(List(6) { 0 }, (0 until 6).map { dockShift(it, 3, 3) })
    }

    @Test
    fun `el apartado coincide con el puesto nuevo de cada hueco`() {
        for (from in 0 until 6) {
            for (to in 0 until 6) {
                val moves = dockMoves(from, to, 6)
                (0 until 6).filter { it != from }.forEach { index ->
                    assertEquals(moves[index] ?: index, index + dockShift(index, from, to))
                }
            }
        }
    }

    @Test
    fun `el destino es el centro más cercano`() {
        val centers = listOf(40f, 110f, 180f, 250f)
        assertEquals(2, dockDropIndex(180f, centers))
        assertEquals(1, dockDropIndex(130f, centers))
        assertEquals(2, dockDropIndex(150f, centers))
    }

    @Test
    fun `a medio camino gana el de la izquierda`() {
        assertEquals(1, dockDropIndex(145f, listOf(40f, 110f, 180f, 250f)))
    }

    @Test
    fun `fuera de la fila gana el extremo`() {
        val centers = listOf(40f, 110f, 180f, 250f)
        assertEquals(0, dockDropIndex(-300f, centers))
        assertEquals(3, dockDropIndex(900f, centers))
        assertEquals(-1, dockDropIndex(10f, emptyList()))
    }
}
