package dev.jesusmolano.alisio.core.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TraceGridTest {
    private fun grid(count: Int, centerY: Float = 500f, maxRows: Int = 6, margin: Float = 0f) = TraceGrid(
        count = count,
        maxColumns = 4,
        maxRows = maxRows,
        cellWidth = 100f,
        cellHeight = 100f,
        right = 900f,
        centerY = centerY,
        minTop = 200f,
        maxBottom = 1000f,
        margin = margin
    )

    @Test
    fun `traceColumns progresa de 1 a 2 a 3 segun la cantidad`() {
        assertEquals(1, traceColumns(1, maxColumns = 4))
        assertEquals(1, traceColumns(3, maxColumns = 4))
        assertEquals(2, traceColumns(4, maxColumns = 4))
        assertEquals(2, traceColumns(8, maxColumns = 4))
        assertEquals(3, traceColumns(9, maxColumns = 4))
        assertEquals(2, traceColumns(12, maxColumns = 2))
    }

    @Test
    fun `pocas apps forman una columna pegada al indice y a la altura del dedo`() {
        val grid = grid(count = 3)
        assertEquals(1, grid.columns)
        assertEquals(3, grid.rows)
        assertEquals(800f, grid.left)
        assertEquals(350f, grid.top)
        assertEquals(800f, grid.cellLeft(2))
    }

    @Test
    fun `ocho apps usan dos columnas pegadas al indice`() {
        val grid = grid(count = 6)
        assertEquals(2, grid.columns)
        assertEquals(3, grid.rows)
        assertEquals(700f, grid.left)
        assertEquals(800f, grid.cellLeft(1))
    }

    @Test
    fun `muchas apps se reparten en tres columnas en orden de lectura`() {
        val grid = grid(count = 10)
        assertEquals(3, grid.columns)
        assertEquals(4, grid.rows)
        assertEquals(600f, grid.cellLeft(3))
        assertEquals(grid.top + 100f, grid.cellTop(3))
    }

    @Test
    fun `la ultima fila incompleta se pega al indice`() {
        val grid = grid(count = 10)
        // Dos huecos a la izquierda: la décima app queda pegada al índice.
        assertEquals(800f, grid.cellLeft(9))
    }

    @Test
    fun `no se sale por arriba ni por abajo`() {
        assertEquals(200f, grid(count = 10, centerY = 0f).top)
        assertEquals(1000f, grid(count = 10, centerY = 5000f).bottom)
    }

    @Test
    fun `solo enseña las que caben y expone overflow`() {
        val grid = grid(count = 30, maxRows = 2)
        assertEquals(8, grid.shown)
        assertEquals(22, grid.overflow)
        assertEquals(4, grid.columns)
    }

    @Test
    fun `encuentra la app bajo el dedo`() {
        val grid = grid(count = 10)
        assertEquals(0, grid.indexAt(610f, grid.top + 10f))
        assertEquals(5, grid.indexAt(890f, grid.top + 150f))
        assertEquals(9, grid.indexAt(890f, grid.top + 350f))
    }

    @Test
    fun `un hueco de la ultima fila no elige nada`() {
        val grid = grid(count = 10)
        assertNull(grid.indexAt(610f, grid.top + 350f))
        assertNull(grid.indexAt(710f, grid.top + 350f))
    }

    @Test
    fun `el margen deja el borde de la rejilla como su ultima columna`() {
        val grid = grid(count = 3, margin = 12f)
        assertEquals(2, grid.indexAt(905f, grid.cellTop(2) + 50f))
        assertNull(grid.indexAt(915f, grid.cellTop(2) + 50f))
    }

    @Test
    fun `la app elegida aguanta un poco al pasar a la vecina`() {
        val grid = grid(count = 4)
        val y = grid.cellTop(0) + 50f
        // 10 px dentro de la vecina: sigue la de antes.
        assertEquals(0, grid.indexAt(810f, y, current = 0))
        // 20 px dentro: ya cambia.
        assertEquals(1, grid.indexAt(820f, y, current = 0))
        // Sin app elegida, manda la celda.
        assertEquals(1, grid.indexAt(810f, y))
    }

    @Test
    fun `lejos de la rejilla no hay seleccion`() {
        val grid = grid(count = 3)
        assertNull(grid.indexAt(500f, 500f))
        assertNull(grid.indexAt(850f, 200f))
        assertNull(grid.indexAt(850f, 900f))
        assertNull(grid(count = 0).indexAt(850f, 500f))
    }

    @Test
    fun `sin desbordamiento la geometria completa coincide exactamente con la continua`() {
        listOf(1, 3, 4, 7, 10).forEach { count ->
            val grid = grid(count = count)
            assertEquals(count, grid.totalCount)
            assertEquals(grid.rows, grid.totalRows)
            assertEquals(grid.rows * 100f, grid.fullContentHeight)
            for (index in 0 until count) {
                assertEquals(grid.column(index), grid.totalColumn(index))
                assertEquals(grid.cellLeft(index), grid.totalCellLeft(index))
                assertEquals(grid.cellTop(index), grid.totalCellTop(index))
            }
        }
    }

    @Test
    fun `con desbordamiento las filas visibles coinciden y la ultima fila se pega al indice`() {
        val grid = grid(count = 10, maxRows = 2)
        // 4 columnas x 2 filas visibles = 8 mostradas; en total 3 filas (la última tiene 2 apps).
        assertEquals(8, grid.shown)
        assertEquals(2, grid.overflow)
        assertEquals(4, grid.columns)
        assertEquals(3, grid.totalRows)
        assertEquals(300f, grid.fullContentHeight)
        for (index in 0 until grid.shown) {
            assertEquals(grid.cellLeft(index), grid.totalCellLeft(index))
            assertEquals(grid.cellTop(index), grid.totalCellTop(index))
        }
        // Las 2 apps restantes (8 y 9) quedan en la fila 2 pegadas a la derecha (columnas 2 y 3).
        assertEquals(grid.left + 200f, grid.totalCellLeft(8))
        assertEquals(grid.left + 300f, grid.totalCellLeft(9))
        assertEquals(grid.top + 200f, grid.totalCellTop(8))
        assertEquals(grid.top + 200f, grid.totalCellTop(9))
    }
}
