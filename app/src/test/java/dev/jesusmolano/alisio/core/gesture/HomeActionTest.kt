package dev.jesusmolano.alisio.core.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeActionTest {
    private val serie = GestureAction(HomeAction.SETTINGS)

    @Test
    fun `cada acción se guarda y se vuelve a leer igual`() {
        HomeAction.entries.filter { it != HomeAction.APP }.forEach {
            assertEquals(GestureAction(it), GestureAction.parse(GestureAction(it).id, serie))
        }
        val app = GestureAction(HomeAction.APP, "com.example/.Main#0")
        assertEquals("app:com.example/.Main#0", app.id)
        assertEquals(app, GestureAction.parse(app.id, serie))
    }

    @Test
    fun `sin nada guardado vale la de serie y lo que no se entiende no hace nada`() {
        assertEquals(serie, GestureAction.parse(null, serie))
        assertEquals(GestureAction(HomeAction.NONE), GestureAction.parse("rocket", serie))
        assertEquals(GestureAction(HomeAction.NONE), GestureAction.parse("app:", serie))
        // «app» a secas es una app sin clave: tampoco hace nada.
        assertEquals(GestureAction(HomeAction.NONE), GestureAction.parse("app", serie))
    }

    @Test
    fun `los interruptores antiguos apagados pasan a no hacer nada`() {
        assertEquals(GestureAction(HomeAction.LOCK), GestureAction.legacy(HomeGesture.DOUBLE_TAP, null))
        assertEquals(GestureAction(HomeAction.LOCK), GestureAction.legacy(HomeGesture.DOUBLE_TAP, true))
        assertEquals(GestureAction(HomeAction.NONE), GestureAction.legacy(HomeGesture.DOUBLE_TAP, false))
        assertEquals(GestureAction(HomeAction.NONE), GestureAction.legacy(HomeGesture.PINCH, false))
    }

    @Test
    fun `de serie los gestos hacen lo de siempre`() {
        val options = gestureOptionsFor(HomeGestureActions(), canLock = true, canNotify = true) { false }
        assertEquals(
            GestureOptions(swipeDown = true, doubleTap = true, pinch = true, hold = true),
            options
        )
        assertEquals(Candidate.LOCK, HomeGesture.DOUBLE_TAP.candidate)
        assertEquals(HomeGesture.SWIPE_DOWN, HomeGesture.of(Candidate.NOTIFICATIONS))
        assertEquals(null, HomeGesture.of(Candidate.SEARCH))
    }

    @Test
    fun `un gesto que no puede hacer nada no se escucha`() {
        val actions =
            HomeGestureActions(
                doubleTap = GestureAction(HomeAction.APP, "camara"),
                swipeDown = GestureAction(HomeAction.NOTIFICATIONS),
                longPress = GestureAction(HomeAction.NONE),
                pinch = GestureAction(HomeAction.APP, "desinstalada")
            )
        val options = gestureOptionsFor(actions, canLock = false, canNotify = false) { it == "camara" }
        assertTrue(options.doubleTap)
        assertFalse(options.swipeDown)
        assertFalse(options.hold)
        assertFalse(options.pinch)
    }

    @Test
    fun `sabe si algún gesto necesita el servicio`() {
        assertTrue(HomeGestureActions().uses(HomeAction.LOCK))
        val sinServicio =
            HomeGestureActions(
                doubleTap = GestureAction(HomeAction.SEARCH),
                swipeDown = GestureAction(HomeAction.ZONES)
            )
        assertFalse(sinServicio.uses(HomeAction.LOCK))
        assertFalse(sinServicio.uses(HomeAction.NOTIFICATIONS))
        assertTrue(GestureAction(HomeAction.NOTIFICATIONS).action.needsService)
        assertTrue(GestureAction(HomeAction.TODAY).usable(canLock = false, canNotify = false) { false })
        assertTrue(GestureAction(HomeAction.ASSISTANT).usable(canLock = false, canNotify = false) { false })
    }
}
