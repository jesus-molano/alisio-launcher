package dev.jesusmolano.alisio.core.now

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceHabitTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private val now = at(2026, 12, 8, 13, 0)

    // Puerta del Sol y un punto a ~1 km, en otra celda.
    private val home = placeCell(40.416775, -3.703790)
    private val work = placeCell(40.425000, -3.700000)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun daysAgo(days: Long, hour: Int = 10, cell: PlaceCell = home) =
        PlacedOpening(now - days * 24 * 60 * 60 * 1000 + (hour - 13) * 60 * 60 * 1000L, cell)

    // --- Celdas ---

    @Test
    fun `dos puntos a unos metros caen en la misma celda`() {
        assertEquals(placeCell(40.41680, -3.70380), placeCell(40.41690, -3.70370))
    }

    @Test
    fun `puntos a un kilometro caen en celdas distintas`() {
        assertNotEquals(home, work)
        assertNotEquals(placeCell(40.4168, -3.7038), placeCell(40.4168, -3.6920))
    }

    @Test
    fun `la celda mide unos 300 metros de alto y de ancho`() {
        val cell = placeCell(40.4168, -3.7038)
        val north = PlaceCell(cell.row + 1, cell.column)
        val height =
            distanceMeters(cell.centerLatitude, cell.centerLongitude, north.centerLatitude, cell.centerLongitude)
        val east = PlaceCell(cell.row, cell.column + 1)
        val width = distanceMeters(cell.centerLatitude, cell.centerLongitude, cell.centerLatitude, east.centerLongitude)
        assertEquals(PLACE_CELL_METERS, height, 1.0)
        assertEquals(PLACE_CELL_METERS, width, 1.0)
    }

    @Test
    fun `el ancho se mantiene lejos del ecuador`() {
        val cell = placeCell(64.1466, -21.9426)
        val east = PlaceCell(cell.row, cell.column + 1)
        val width = distanceMeters(cell.centerLatitude, cell.centerLongitude, cell.centerLatitude, east.centerLongitude)
        assertEquals(PLACE_CELL_METERS, width, 2.0)
    }

    @Test
    fun `el centro de la celda cae dentro de ella y a menos de media diagonal`() {
        val latitude = 40.416775
        val longitude = -3.703790
        val cell = placeCell(latitude, longitude)
        assertEquals(cell, placeCell(cell.centerLatitude, cell.centerLongitude))
        assertTrue(distanceMeters(latitude, longitude, cell.centerLatitude, cell.centerLongitude) < 215)
    }

    @Test
    fun `el hemisferio sur y el oeste dan filas y columnas negativas`() {
        val cell = placeCell(-33.8688, -151.2093)
        assertTrue(cell.row < 0)
        assertTrue(cell.column < 0)
        assertEquals(cell, placeCell(cell.centerLatitude, cell.centerLongitude))
    }

    @Test
    fun `la longitud 180 y -180 son la misma celda`() {
        assertEquals(placeCell(10.0, 180.0), placeCell(10.0, -180.0))
        assertEquals(placeCell(10.0, 190.0), placeCell(10.0, -170.0))
    }

    @Test
    fun `los polos no rompen la cuenta`() {
        val north = placeCell(90.0, 0.0)
        val beyond = placeCell(95.0, 10.0)
        assertEquals(north.row, beyond.row)
        assertTrue(north.centerLongitude.isFinite())
    }

    @Test
    fun `el id se guarda y se vuelve a leer`() {
        assertEquals(home, PlaceCell.parse(home.id))
        assertEquals(PlaceCell(-12, 34), PlaceCell.parse("-12:34"))
    }

    @Test
    fun `un id roto no es una celda`() {
        assertNull(PlaceCell.parse(null))
        assertNull(PlaceCell.parse(""))
        assertNull(PlaceCell.parse("12"))
        assertNull(PlaceCell.parse("1:2:3"))
        assertNull(PlaceCell.parse("a:2"))
    }

    // --- Sueles abrirla aquí ---

    @Test
    fun `tres dias en la celda bastan`() {
        val openings = mapOf("maps" to listOf(daysAgo(1), daysAgo(3), daysAgo(7)))
        assertEquals(PlaceHabit("maps", 3), placeHabit(now, zone, home, openings))
    }

    @Test
    fun `con dos dias aun no es costumbre`() {
        val openings = mapOf("maps" to listOf(daysAgo(1), daysAgo(3)))
        assertNull(placeHabit(now, zone, home, openings))
    }

    @Test
    fun `varias aperturas el mismo dia cuentan como uno`() {
        val openings = mapOf("maps" to listOf(daysAgo(1, 9), daysAgo(1, 11), daysAgo(1, 12), daysAgo(2)))
        assertNull(placeHabit(now, zone, home, openings))
    }

    @Test
    fun `las aperturas en otra celda no cuentan`() {
        val openings = mapOf("maps" to listOf(daysAgo(1), daysAgo(2, cell = work), daysAgo(3, cell = work)))
        assertNull(placeHabit(now, zone, home, openings))
        assertNull(placeHabit(now, zone, work, openings))
    }

    @Test
    fun `sin celda no se sugiere nada`() {
        val openings = mapOf("maps" to listOf(daysAgo(1), daysAgo(2), daysAgo(3)))
        assertNull(placeHabit(now, zone, null, openings))
    }

    @Test
    fun `solo cuentan los ultimos catorce dias`() {
        val openings = mapOf("maps" to listOf(daysAgo(1), daysAgo(14), daysAgo(15), daysAgo(30)))
        assertNull(placeHabit(now, zone, home, openings))
        val inside = mapOf("maps" to listOf(daysAgo(1), daysAgo(13), daysAgo(14)))
        assertEquals(3, placeHabit(now, zone, home, inside)?.evidence)
    }

    @Test
    fun `abierta hoy aqui ya no se sugiere`() {
        val openings = mapOf("maps" to listOf(daysAgo(1), daysAgo(2), daysAgo(3), PlacedOpening(now - 60_000, home)))
        assertNull(placeHabit(now, zone, home, openings))
    }

    @Test
    fun `abierta hoy en otro sitio si se sugiere aqui`() {
        val openings = mapOf("maps" to listOf(daysAgo(1), daysAgo(2), daysAgo(3), PlacedOpening(now - 60_000, work)))
        assertEquals("maps", placeHabit(now, zone, home, openings)?.appKey)
    }

    @Test
    fun `las aperturas futuras se ignoran`() {
        val openings = mapOf("maps" to listOf(daysAgo(1), daysAgo(2), PlacedOpening(now + 60_000, home)))
        assertNull(placeHabit(now, zone, home, openings))
    }

    @Test
    fun `gana la app con mas dias`() {
        val openings = mapOf(
            "maps" to listOf(daysAgo(1), daysAgo(2), daysAgo(3)),
            "gym" to listOf(daysAgo(1), daysAgo(2), daysAgo(4), daysAgo(6))
        )
        assertEquals(PlaceHabit("gym", 4), placeHabit(now, zone, home, openings))
    }

    @Test
    fun `en empate gana la clave menor para que no baile`() {
        val days = listOf(daysAgo(1), daysAgo(2), daysAgo(3))
        val openings = mapOf("zeta" to days, "alfa" to days)
        assertEquals("alfa", placeHabit(now, zone, home, openings)?.appKey)
    }

    @Test
    fun `una app descartada deja paso a la siguiente`() {
        val openings = mapOf(
            "gym" to listOf(daysAgo(1), daysAgo(2), daysAgo(4), daysAgo(6)),
            "maps" to listOf(daysAgo(1), daysAgo(2), daysAgo(3))
        )
        assertEquals("maps", placeHabit(now, zone, home, openings) { it == "gym" }?.appKey)
        assertNull(placeHabit(now, zone, home, openings) { true })
    }

    @Test
    fun `el dia se cuenta en la zona horaria del telefono`() {
        // 00:30 en Madrid es aún el día anterior en UTC: no debe contar como hoy.
        val earlyToday = PlacedOpening(at(2026, 12, 8, 0, 30), home)
        val openings = mapOf("maps" to listOf(daysAgo(1), daysAgo(2), daysAgo(3), earlyToday))
        assertNull(placeHabit(now, zone, home, openings))
    }
}
