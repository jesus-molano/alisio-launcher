package dev.jesusmolano.alisio.core.scene

import dev.jesusmolano.alisio.core.zones.Zone
import dev.jesusmolano.alisio.core.zones.ZoneId
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private val car = SceneAudio("AA:00", "Coche", since = 1_000)
    private val buds = SceneAudio("BB:00", "Buds", since = 2_000)

    private fun input(
        audio: List<SceneAudio> = emptyList(),
        carAddress: String? = car.address,
        carOn: Boolean = true,
        nightOn: Boolean = true,
        headphonesOn: Boolean = true,
        date: LocalDate = monday,
        minute: Int = 12 * 60
    ) = SceneInput(audio, carAddress, carOn, nightOn, headphonesOn, date, minute)

    // Prioridad

    @Test
    fun `sin nada conectado y de dia no hay escena`() {
        assertNull(activeScene(input()))
    }

    @Test
    fun `coche y noche a la vez gana el coche`() {
        val scene = activeScene(input(audio = listOf(car), minute = 23 * 60 + 30))
        assertEquals(ActiveScene(SceneKind.CAR, "CAR:1000", "Coche"), scene)
    }

    @Test
    fun `coche y auriculares a la vez gana el coche aunque los auriculares sean mas recientes`() {
        assertEquals(SceneKind.CAR, activeScene(input(audio = listOf(car, buds)))?.kind)
    }

    @Test
    fun `auriculares de noche gana la noche`() {
        val scene = activeScene(input(audio = listOf(buds), minute = 23 * 60 + 30))
        assertEquals(ActiveScene(SceneKind.NIGHT, "NIGHT:2026-12-07", null), scene)
    }

    @Test
    fun `auriculares de dia activan Auriculares con su nombre`() {
        assertEquals(
            ActiveScene(SceneKind.HEADPHONES, "HEADPHONES:2000", "Buds"),
            activeScene(input(audio = listOf(buds)))
        )
    }

    // Interruptores

    @Test
    fun `todas apagadas no hay escena aunque todo aplique`() {
        val off = input(audio = listOf(car, buds), carOn = false, nightOn = false, headphonesOn = false, minute = 0)
        assertNull(activeScene(off))
    }

    @Test
    fun `con el coche apagado el coche conectado no cuenta como auriculares`() {
        assertNull(activeScene(input(audio = listOf(car), carOn = false)))
        assertEquals(SceneKind.HEADPHONES, activeScene(input(audio = listOf(car, buds), carOn = false))?.kind)
    }

    @Test
    fun `con el coche apagado de noche manda la noche`() {
        assertEquals(SceneKind.NIGHT, activeScene(input(audio = listOf(car), carOn = false, minute = 0))?.kind)
    }

    @Test
    fun `con la noche apagada los auriculares mandan de noche`() {
        assertEquals(SceneKind.HEADPHONES, activeScene(input(audio = listOf(buds), nightOn = false, minute = 0))?.kind)
    }

    // Coche

    @Test
    fun `coche elegido pero no conectado no activa nada`() {
        assertNull(activeScene(input(headphonesOn = false)))
    }

    @Test
    fun `sin coche elegido no hay escena Coche y todo audio es auriculares`() {
        val scene = activeScene(input(audio = listOf(car), carAddress = null))
        assertEquals(ActiveScene(SceneKind.HEADPHONES, "HEADPHONES:1000", "Coche"), scene)
    }

    @Test
    fun `el coche se reconoce por direccion aunque cambie el nombre`() {
        val renamed = car.copy(name = "Mi coche")
        assertEquals(ActiveScene(SceneKind.CAR, "CAR:1000", "Mi coche"), activeScene(input(audio = listOf(renamed))))
    }

    @Test
    fun `otro dispositivo con el nombre del coche no es el coche`() {
        val impostor = SceneAudio("CC:00", "Coche", since = 3_000)
        assertEquals(SceneKind.HEADPHONES, activeScene(input(audio = listOf(impostor)))?.kind)
    }

    // Salir hasta la proxima vez

    @Test
    fun `salir del coche lo oculta y una conexion nueva lo devuelve`() {
        val dismissed = setOf("CAR:1000")
        assertNull(activeScene(input(audio = listOf(car), headphonesOn = false), dismissed))
        val again = car.copy(since = 5_000)
        assertEquals("CAR:5000", activeScene(input(audio = listOf(again)), dismissed)?.trigger)
    }

    @Test
    fun `salir del coche deja paso a la siguiente escena`() {
        val scene = activeScene(input(audio = listOf(car), minute = 23 * 60 + 30), setOf("CAR:1000"))
        assertEquals(SceneKind.NIGHT, scene?.kind)
        val day = activeScene(input(audio = listOf(car, buds)), setOf("CAR:1000"))
        assertEquals(SceneKind.HEADPHONES, day?.kind)
    }

    @Test
    fun `salir de los auriculares los oculta hasta otra conexion`() {
        val dismissed = setOf("HEADPHONES:2000")
        assertNull(activeScene(input(audio = listOf(buds)), dismissed))
        assertEquals(
            "HEADPHONES:9000",
            activeScene(input(audio = listOf(buds.copy(since = 9_000))), dismissed)?.trigger
        )
    }

    @Test
    fun `salir de la noche el lunes vale toda esa noche y no la del martes`() {
        val dismissed = setOf(activeScene(input(minute = 23 * 60 + 30))!!.trigger)
        assertNull(activeScene(input(minute = 23 * 60 + 45), dismissed))
        assertNull(activeScene(input(date = monday.plusDays(1), minute = 6 * 60 + 59), dismissed))
        val tuesdayNight = activeScene(input(date = monday.plusDays(1), minute = 23 * 60 + 30), dismissed)
        assertEquals("NIGHT:2026-12-08", tuesdayNight?.trigger)
    }

    // Noche

    @Test
    fun `inNight con un rango que cruza la medianoche`() {
        assertTrue(inNight(23 * 60 + 30, from = 23 * 60, until = 7 * 60))
        assertTrue(inNight(23 * 60, from = 23 * 60, until = 7 * 60))
        assertTrue(inNight(0, from = 23 * 60, until = 7 * 60))
        assertTrue(inNight(6 * 60 + 59, from = 23 * 60, until = 7 * 60))
        assertFalse(inNight(7 * 60, from = 23 * 60, until = 7 * 60))
        assertFalse(inNight(22 * 60 + 59, from = 23 * 60, until = 7 * 60))
        assertFalse(inNight(12 * 60, from = 23 * 60, until = 7 * 60))
    }

    @Test
    fun `inNight con un rango dentro del mismo dia`() {
        assertTrue(inNight(60, from = 30, until = 6 * 60))
        assertTrue(inNight(30, from = 30, until = 6 * 60))
        assertFalse(inNight(6 * 60, from = 30, until = 6 * 60))
        assertFalse(inNight(29, from = 30, until = 6 * 60))
        assertFalse(inNight(23 * 60, from = 30, until = 6 * 60))
    }

    @Test
    fun `inNight con el mismo inicio y fin es nunca`() {
        assertFalse(inNight(0, from = 0, until = 0))
        assertFalse(inNight(22 * 60, from = 22 * 60, until = 22 * 60))
        assertNull(activeScene(input(minute = 0).copy(nightFrom = 60, nightUntil = 60, headphonesOn = false)))
    }

    @Test
    fun `nightStart de madrugada es el dia anterior`() {
        assertEquals(monday.minusDays(1), nightStart(monday, 3 * 60, from = 23 * 60, until = 7 * 60))
        assertEquals(monday, nightStart(monday, 23 * 60 + 10, from = 23 * 60, until = 7 * 60))
        assertNull(nightStart(monday, 12 * 60, from = 23 * 60, until = 7 * 60))
    }

    @Test
    fun `nightStart sin cruzar la medianoche es el mismo dia`() {
        assertEquals(monday, nightStart(monday, 2 * 60, from = 60, until = 6 * 60))
    }

    @Test
    fun `de madrugada el trigger de la noche lleva la fecha de inicio`() {
        assertEquals("NIGHT:2026-12-06", activeScene(input(minute = 2 * 60))?.trigger)
    }

    // Auriculares

    @Test
    fun `headphonesSince es el audio mas reciente que no es el coche`() {
        val older = SceneAudio("DD:00", "Altavoz", since = 500)
        val newerCar = car.copy(since = 9_000)
        assertEquals(2_000L, headphonesSince(listOf(older, buds, newerCar), car.address))
    }

    @Test
    fun `headphonesSince sin auriculares es null`() {
        assertNull(headphonesSince(emptyList(), car.address))
        assertNull(headphonesSince(listOf(car), car.address))
    }

    @Test
    fun `headphonesSince sin coche elegido cuenta todo el audio`() {
        assertEquals(1_000L, headphonesSince(listOf(car), carAddress = null))
    }

    @Test
    fun `con dos auriculares a la vez cuenta el ultimo y en empate el nombre`() {
        val a = SceneAudio("A1", "Alfa", since = 2_000)
        val b = SceneAudio("B1", "Beta", since = 2_000)
        assertEquals("Alfa", activeScene(input(audio = listOf(b, a), carAddress = null))?.device)
        assertEquals("Alfa", activeScene(input(audio = listOf(a, b), carAddress = null))?.device)
    }

    // Dock del coche

    @Test
    fun `carDockKeys respeta lo elegido y su orden`() {
        val installed = setOf("a", "b", "c", "maps", "music")
        assertEquals(listOf("c", "a"), carDockKeys(listOf("c", "a"), installed, "maps", "music"))
    }

    @Test
    fun `carDockKeys sin nada elegido da Maps y la musica`() {
        assertEquals(listOf("maps", "music"), carDockKeys(emptyList(), setOf("maps", "music"), "maps", "music"))
    }

    @Test
    fun `carDockKeys quita lo desinstalado y lo repetido`() {
        val installed = setOf("a", "b")
        assertEquals(listOf("a", "b"), carDockKeys(listOf("a", "x", "a", "b"), installed, "maps", "music"))
    }

    @Test
    fun `carDockKeys con todo lo elegido desinstalado vuelve a Maps y la musica`() {
        assertEquals(listOf("maps"), carDockKeys(listOf("x"), setOf("maps"), "maps", "music"))
    }

    @Test
    fun `carDockKeys sin Maps ni musica instaladas queda vacio`() {
        assertEquals(emptyList<String>(), carDockKeys(emptyList(), emptySet(), "maps", null))
        assertEquals(emptyList<String>(), carDockKeys(emptyList(), setOf("a"), null, null))
    }

    @Test
    fun `carDockKeys con Maps y musica iguales no la repite`() {
        assertEquals(listOf("m"), carDockKeys(emptyList(), setOf("m"), "m", "m"))
    }

    @Test
    fun `carDockKeys nunca pasa del maximo`() {
        val chosen = listOf("a", "b", "c", "d", "e")
        assertEquals(listOf("a", "b", "c", "d"), carDockKeys(chosen, chosen.toSet(), null, null))
        assertEquals(listOf("a", "b"), carDockKeys(chosen, chosen.toSet(), null, null, max = 2))
    }

    // Islas de noche

    private fun zone(id: ZoneId) = Zone(id, null, emptyList())

    @Test
    fun `solo Dev, las propias y las pilas se pueden ocultar de noche`() {
        assertTrue(hideableAtNight(ZoneId.Dev))
        assertTrue(hideableAtNight(ZoneId.Custom(3)))
        assertTrue(hideableAtNight(ZoneId.Stack(1)))
        assertFalse(hideableAtNight(ZoneId.Daily))
        assertFalse(hideableAtNight(ZoneId.System))
        assertFalse(hideableAtNight(ZoneId.Rest))
    }

    @Test
    fun `hiddenAtNight quita las ocultables elegidas y mantiene el orden`() {
        val zones = listOf(
            ZoneId.Daily,
            ZoneId.Stack(0),
            ZoneId.Dev,
            ZoneId.Custom(1),
            ZoneId.Custom(2),
            ZoneId.System,
            ZoneId.Rest
        )
            .map(::zone)
        val hidden = setOf(ZoneId.Stack(0), ZoneId.Dev, ZoneId.Custom(2))
        assertEquals(
            listOf(ZoneId.Daily, ZoneId.Custom(1), ZoneId.System, ZoneId.Rest),
            hiddenAtNight(zones, hidden).map { it.id }
        )
    }

    @Test
    fun `hiddenAtNight nunca quita Diario, Sistema ni Resto`() {
        val zones = listOf(ZoneId.Daily, ZoneId.System, ZoneId.Rest).map(::zone)
        assertEquals(zones, hiddenAtNight(zones, setOf(ZoneId.Daily, ZoneId.System, ZoneId.Rest)))
    }

    @Test
    fun `hiddenAtNight sin nada oculto o con islas que ya no existen no cambia nada`() {
        val zones = listOf(ZoneId.Daily, ZoneId.Dev).map(::zone)
        assertEquals(zones, hiddenAtNight(zones, emptySet()))
        assertEquals(zones, hiddenAtNight(zones, setOf(ZoneId.Custom(99))))
    }
}
