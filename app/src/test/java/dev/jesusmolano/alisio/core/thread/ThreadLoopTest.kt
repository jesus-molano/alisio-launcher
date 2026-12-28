package dev.jesusmolano.alisio.core.thread

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadLoopTest {
    @Test
    fun `el radio del lazo se acota a la mitad del ancho o del alto`() {
        assertEquals(26f, undoLoopCorner(width = 380f, height = 56f, corner = 26f), 0.001f)
        assertEquals(20f, undoLoopCorner(width = 380f, height = 40f, corner = 26f), 0.001f)
        assertEquals(12f, undoLoopCorner(width = 24f, height = 56f, corner = 26f), 0.001f)
        assertEquals(0f, undoLoopCorner(width = 0f, height = 56f, corner = 26f), 0.001f)
        assertEquals(0f, undoLoopCorner(width = 100f, height = 56f, corner = -5f), 0.001f)
    }

    @Test
    fun `resuelve los cinco modos de acople segun la pantalla y el estado del hilo`() {
        assertEquals(UndoThreadDock.RIGHT_LINE, dock(threadBottom = 900f, undoBottom = 901f))
        assertEquals(UndoThreadDock.RIGHT_RAIL, dock(threadBottom = 980f, undoBottom = 900f))
        assertEquals(UndoThreadDock.RIGHT_LINE, dock(zones = 1f, threadBottom = 900f, undoBottom = 900f))
        assertEquals(UndoThreadDock.RIGHT_LINE, dock(search = 1f, threadBottom = 600f, undoBottom = 600f))
        assertEquals(UndoThreadDock.LEFT_LINE, dock(today = 1f, threadBottom = 600f, undoBottom = 599f))
        assertEquals(UndoThreadDock.LEFT_RAIL, dock(today = 1f, threadBottom = 1040f, undoBottom = 900f))
    }

    @Test
    fun `en ajustes, trazo, transiciones o con el teclado bajando el lazo es autonomo`() {
        assertEquals(UndoThreadDock.STANDALONE, dock(threadVisible = false))
        assertEquals(UndoThreadDock.STANDALONE, dock(traceOpen = 0.2f))
        assertEquals(UndoThreadDock.STANDALONE, dock(tracePull = 0.5f))
        assertEquals(UndoThreadDock.STANDALONE, dock(today = 0.5f))
        assertEquals(UndoThreadDock.STANDALONE, dock(zones = 0.5f))
        assertEquals(UndoThreadDock.STANDALONE, dock(search = 0.5f))
        // Límites exactos de END_EPS (0.001f): en el borde sigue asentado; pasado el borde no.
        assertEquals(UndoThreadDock.RIGHT_LINE, dock(search = 0.001f))
        assertEquals(UndoThreadDock.STANDALONE, dock(search = 0.002f))
        assertEquals(UndoThreadDock.LEFT_LINE, dock(today = 0.999f))
        assertEquals(UndoThreadDock.STANDALONE, dock(today = 0.998f))
        // Límites exactos de tolerance (2f).
        assertEquals(UndoThreadDock.RIGHT_LINE, dock(threadBottom = 902f, undoBottom = 900f))
        assertEquals(UndoThreadDock.STANDALONE, dock(threadBottom = 902.1f, undoBottom = 900f, viewportHeight = 950f))
        // Gesto de subir búsqueda: el hilo queda por encima de la barra.
        assertEquals(UndoThreadDock.STANDALONE, dock(threadBottom = 880f, undoBottom = 900f))
        // Zonas o Búsqueda con el hilo por debajo no deben caer en RIGHT_RAIL.
        assertEquals(UndoThreadDock.STANDALONE, dock(zones = 1f, threadBottom = 980f, undoBottom = 900f))
        assertEquals(UndoThreadDock.STANDALONE, dock(search = 1f, threadBottom = 980f, undoBottom = 900f))
        // Teclado bajando tras cerrar Búsqueda: la barra sigue arriba, pero la píldora sigue en pantalla.
        assertEquals(UndoThreadDock.STANDALONE, dock(threadBottom = 900f, undoBottom = 600f, viewportHeight = 950f))
        assertEquals(
            UndoThreadDock.STANDALONE,
            dock(today = 1f, threadBottom = 950f, undoBottom = 600f, viewportHeight = 950f)
        )
    }

    @Test
    fun `las fases separan la recogida del rabillo de la apertura del arco y del contenido`() {
        assertEquals(1f, undoTailFraction(0f), 0.001f)
        assertEquals(0f, undoArchFraction(0f), 0.001f)
        assertEquals(0f, undoContentAlpha(0f, UndoThreadDock.RIGHT_LINE), 0.001f)
        assertEquals(0f, undoContentAlpha(0f, UndoThreadDock.STANDALONE), 0.001f)

        assertEquals(0f, undoTailFraction(UNDO_TAIL_PHASE), 0.001f)
        assertEquals(0f, undoArchFraction(UNDO_TAIL_PHASE), 0.001f)
        assertEquals(0f, undoContentAlpha(UNDO_TAIL_PHASE, UndoThreadDock.RIGHT_LINE), 0.001f)
        assertEquals(UNDO_TAIL_PHASE, undoContentAlpha(UNDO_TAIL_PHASE, UndoThreadDock.STANDALONE), 0.001f)

        val mid = (UNDO_TAIL_PHASE + 1f) / 2f
        assertEquals(0f, undoTailFraction(mid), 0.001f)
        assertEquals(0.5f, undoArchFraction(mid), 0.001f)
        assertEquals(0.5f, undoContentAlpha(mid, UndoThreadDock.RIGHT_LINE), 0.001f)
        assertEquals(mid, undoContentAlpha(mid, UndoThreadDock.STANDALONE), 0.001f)

        assertEquals(0f, undoTailFraction(1f), 0.001f)
        assertEquals(1f, undoArchFraction(1f), 0.001f)
        assertEquals(1f, undoContentAlpha(1f, UndoThreadDock.RIGHT_LINE), 0.001f)
        assertEquals(1f, undoContentAlpha(1f, UndoThreadDock.STANDALONE), 0.001f)
    }

    @Test
    fun `recorta el hilo derecho e izquierdo sin duplicar trazo ni dejar rabillos`() {
        // Sin progreso, autónomo o con raíl invertido no recorta nada ni lanza excepción.
        assertEquals(ThreadCut(10f, 1000f), trim(UndoThreadDock.RIGHT_LINE, progress = 0f, from = 10f, to = 1000f))
        assertEquals(ThreadCut(10f, 1000f), trim(UndoThreadDock.STANDALONE, progress = 1f, from = 10f, to = 1000f))
        assertEquals(
            ThreadCut(10f, 1000f),
            trim(UndoThreadDock.LEFT_LINE, progress = 1f, from = 10f, to = 1000f, railTop = 500f, railBottom = 400f)
        )

        // RIGHT_LINE (Inicio con píldora): corta en joinY = 846, railBottom = 900, head = 900 -> 846 + 1 = 847.
        assertEquals(ThreadCut(0f, 847f), trim(UndoThreadDock.RIGHT_LINE, from = 0f, to = 1200f))

        // Búsqueda (from == head): el corte queda vacio (from >= to) y UndoBar pinta todo el lazo.
        val searchCut = trim(UndoThreadDock.RIGHT_LINE, from = 900f, to = 1200f)
        assertTrue(searchCut.from >= searchCut.to)

        // RIGHT_RAIL: justo antes de abrir el arco alcanza bottomTurnY (900) y luego cede hasta joinY + extra.
        val railEndTail =
            trim(
                UndoThreadDock.RIGHT_RAIL,
                progress = UNDO_TAIL_PHASE - 0.0001f,
                head = 980f,
                railBottom = 980f
            )
        assertEquals(900f, railEndTail.to, 0.1f)
        val railOpen =
            trim(UndoThreadDock.RIGHT_RAIL, progress = UNDO_TAIL_PHASE, head = 980f, railBottom = 980f)
        assertEquals(847f, railOpen.to, 0.001f)

        // LEFT_LINE: climb - (joinY + extra) = 2000 - (846 + 1) = 1153.
        assertEquals(
            ThreadCut(1153f, 2100f),
            trim(UndoThreadDock.LEFT_LINE, from = 100f, to = 2100f)
        )

        // LEFT_RAIL: de visibleEndY (950) a bottomTurnY (900); al abrir cede hasta 847.
        val leftStartTail =
            trim(UndoThreadDock.LEFT_RAIL, progress = 0.0001f, from = 100f, to = 2100f, head = 980f, railBottom = 980f)
        assertEquals(1050f, leftStartTail.from, 0.1f)
        val leftEndTail =
            trim(
                UndoThreadDock.LEFT_RAIL,
                progress = UNDO_TAIL_PHASE - 0.0001f,
                from = 100f,
                to = 2100f,
                head = 980f,
                railBottom = 980f
            )
        assertEquals(1100f, leftEndTail.from, 0.1f)
        val leftOpen =
            trim(
                UndoThreadDock.LEFT_RAIL,
                progress = UNDO_TAIL_PHASE,
                from = 100f,
                to = 2100f,
                head = 980f,
                railBottom = 980f
            )
        assertEquals(1153f, leftOpen.from, 0.001f)

        // seamOverlap se acota cuando joinY == bottomTurnY (lazo de alto mínimo sin tramo recto).
        assertEquals(
            ThreadCut(0f, 846f),
            trim(UndoThreadDock.RIGHT_LINE, from = 0f, to = 1200f, undoBottom = 872f, seamOverlap = 5f)
        )
    }

    private fun dock(
        threadVisible: Boolean = true,
        today: Float = 0f,
        zones: Float = 0f,
        search: Float = 0f,
        traceOpen: Float = 0f,
        tracePull: Float = 0f,
        threadBottom: Float = 900f,
        undoBottom: Float = 900f,
        viewportHeight: Float = 950f,
        tolerance: Float = 2f
    ): UndoThreadDock = undoThreadDock(
        threadVisible = threadVisible,
        today = today,
        zones = zones,
        search = search,
        traceOpen = traceOpen,
        tracePull = tracePull,
        threadBottom = threadBottom,
        undoBottom = undoBottom,
        viewportHeight = viewportHeight,
        tolerance = tolerance
    )

    private fun trim(
        dock: UndoThreadDock,
        progress: Float = 1f,
        from: Float = 0f,
        to: Float = 1000f,
        head: Float = 900f,
        climb: Float = 2000f,
        railTop: Float = 100f,
        railBottom: Float = 900f,
        viewportHeight: Float = 950f,
        undoTop: Float = 820f,
        undoBottom: Float = 926f,
        undoCorner: Float = 26f,
        seamOverlap: Float = 1f
    ): ThreadCut = trimThreadForUndo(
        dock = dock,
        progress = progress,
        from = from,
        to = to,
        head = head,
        climb = climb,
        railTop = railTop,
        railBottom = railBottom,
        viewportHeight = viewportHeight,
        undoTop = undoTop,
        undoBottom = undoBottom,
        undoCorner = undoCorner,
        seamOverlap = seamOverlap
    )
}
