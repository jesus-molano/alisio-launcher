package dev.jesusmolano.alisio.core.now

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallBackTest {
    private val minute = 60_000L
    private val now = 1_800_000_000_000L
    private val laura = "laura"
    private val lauraNumber = "+34 600 11 22 33"

    private fun call(kind: CallKind, minutesAgo: Long, contact: String? = laura, number: String = lauraNumber) =
        CallRecord(number, contact, kind, now - minutesAgo * minute)

    @Test
    fun `una perdida reciente de un contacto se propone devolver`() {
        val result = callBack(now, listOf(call(CallKind.MISSED, 10)))
        assertEquals(CallBack(laura, lauraNumber, now - 10 * minute, 1), result)
    }

    @Test
    fun `una rechazada tambien cuenta`() {
        assertEquals(laura, callBack(now, listOf(call(CallKind.REJECTED, 5)))?.contactKey)
    }

    @Test
    fun `pasadas dos horas ya no se propone`() {
        assertNull(callBack(now, listOf(call(CallKind.MISSED, 120))))
        assertEquals(laura, callBack(now, listOf(call(CallKind.MISSED, 119)))?.contactKey)
    }

    @Test
    fun `un numero que no esta en la agenda no se propone`() {
        assertNull(callBack(now, listOf(call(CallKind.MISSED, 10, contact = null, number = "912345678"))))
    }

    @Test
    fun `una saliente posterior la resuelve aunque no la cogiera`() {
        val calls = listOf(call(CallKind.MISSED, 30), call(CallKind.OUTGOING, 10))
        assertNull(callBack(now, calls))
    }

    @Test
    fun `una entrante contestada posterior la resuelve`() {
        val calls = listOf(call(CallKind.MISSED, 30), call(CallKind.INCOMING, 10))
        assertNull(callBack(now, calls))
    }

    @Test
    fun `una llamada anterior a la perdida no la resuelve`() {
        val calls = listOf(call(CallKind.OUTGOING, 60), call(CallKind.MISSED, 10))
        assertEquals(1, callBack(now, calls)?.count)
    }

    @Test
    fun `otra perdida posterior la renueva y suma`() {
        val calls = listOf(call(CallKind.MISSED, 50), call(CallKind.REJECTED, 20), call(CallKind.MISSED, 5))
        val result = callBack(now, calls)
        assertEquals(now - 5 * minute, result?.at)
        assertEquals(3, result?.count)
    }

    @Test
    fun `solo suman las perdidas posteriores a la ultima conversacion`() {
        val calls = listOf(call(CallKind.MISSED, 90), call(CallKind.INCOMING, 60), call(CallKind.MISSED, 15))
        assertEquals(1, callBack(now, calls)?.count)
    }

    @Test
    fun `la saliente marcada a mano sin contacto la resuelve por el numero`() {
        val calls = listOf(call(CallKind.MISSED, 30), call(CallKind.OUTGOING, 10, contact = null, number = "600112233"))
        assertNull(callBack(now, calls))
    }

    @Test
    fun `una saliente a otra persona no la resuelve`() {
        val calls =
            listOf(call(CallKind.MISSED, 30), call(CallKind.OUTGOING, 10, contact = "pablo", number = "611223344"))
        assertEquals(laura, callBack(now, calls)?.contactKey)
    }

    @Test
    fun `con varias personas gana la perdida mas reciente`() {
        val calls = listOf(
            call(CallKind.MISSED, 40),
            call(CallKind.MISSED, 10, contact = "pablo", number = "611223344")
        )
        assertEquals("pablo", callBack(now, calls)?.contactKey)
    }

    @Test
    fun `si la mas reciente ya se devolvio sale la de otra persona`() {
        val calls = listOf(
            call(CallKind.MISSED, 40),
            call(CallKind.MISSED, 20, contact = "pablo", number = "611223344"),
            call(CallKind.OUTGOING, 10, contact = "pablo", number = "611223344")
        )
        assertEquals(laura, callBack(now, calls)?.contactKey)
    }

    @Test
    fun `un contacto descartado no se propone y pasa el siguiente`() {
        val calls = listOf(
            call(CallKind.MISSED, 40),
            call(CallKind.MISSED, 10, contact = "pablo", number = "611223344")
        )
        assertEquals(laura, callBack(now, calls) { it == "pablo" }?.contactKey)
        assertNull(callBack(now, calls) { true })
    }

    @Test
    fun `en empate de hora gana la clave menor para que no baile`() {
        val calls = listOf(
            call(CallKind.MISSED, 10, contact = "zoe", number = "622000000"),
            call(CallKind.MISSED, 10, contact = "ana", number = "633000000")
        )
        assertEquals("ana", callBack(now, calls)?.contactKey)
    }

    @Test
    fun `las llamadas con hora futura se ignoran`() {
        assertNull(callBack(now, listOf(call(CallKind.MISSED, -5))))
        // Una saliente «futura» tampoco tapa una perdida real.
        val calls = listOf(call(CallKind.MISSED, 10), call(CallKind.OUTGOING, -5))
        assertEquals(laura, callBack(now, calls)?.contactKey)
    }

    @Test
    fun `las llamadas de otro tipo ni proponen ni resuelven`() {
        assertNull(callBack(now, listOf(call(CallKind.OTHER, 10))))
        val calls = listOf(call(CallKind.MISSED, 30), call(CallKind.OTHER, 10))
        assertEquals(laura, callBack(now, calls)?.contactKey)
    }

    @Test
    fun `sin llamadas no hay nada`() {
        assertNull(callBack(now, emptyList()))
    }

    @Test
    fun `los numeros se comparan por sus nueve ultimas cifras`() {
        assertTrue(sameNumber("+34 600 11 22 33", "600112233"))
        assertTrue(sameNumber("0034600112233", "+34-600-112-233"))
        assertFalse(sameNumber("600112233", "600112234"))
    }

    @Test
    fun `los numeros cortos se comparan enteros y el oculto no casa`() {
        assertTrue(sameNumber("112", "112"))
        assertFalse(sameNumber("112", "0112"))
        assertFalse(sameNumber("", ""))
        assertFalse(sameNumber("Desconocido", "600112233"))
    }
}
