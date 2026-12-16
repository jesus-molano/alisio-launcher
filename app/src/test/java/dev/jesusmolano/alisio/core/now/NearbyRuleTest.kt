package dev.jesusmolano.alisio.core.now

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyRuleTest {
    private val zone = ZoneOffset.UTC
    private val minute = 60_000L
    private val home = PlaceCell(14_010, 2_005)
    private val office = PlaceCell(14_000, 2_000)

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 11, day, hour, minute).toInstant(zone).toEpochMilli()

    // Miércoles 11 de noviembre de 2026, 14:00.
    private val lunch = at(11, 14)

    // Sitios alrededor de 40,4168 -3,7038: uno a unos 110 m y otro a unos 220 m.
    private val tasca = NearbyPlace("node/1", "La Tasca", "restaurant", 40.4178, -3.7038)
    private val cafe = NearbyPlace("node/2", "Café Sol", "cafe", 40.4188, -3.7038)
    private val station = NearbyPlace("way/3", "Repsol", "fuel", 40.4208, -3.7038)

    // --- La casa ---

    @Test
    fun `la casa es la celda con mas noches distintas`() {
        val placed =
            mapOf(
                "a" to listOf(at(3, 23), at(4, 23), at(6, 1)).map { PlacedOpening(it, home) },
                "b" to listOf(at(7, 9), at(8, 9), at(9, 9), at(10, 9)).map { PlacedOpening(it, office) }
            )
        assertEquals(home, homeCell(lunch, zone, placed))
    }

    @Test
    fun `la madrugada cuenta como la noche anterior`() {
        // Las 23:00 del 3 y la 01:00 del 4 son la misma noche: solo hay dos.
        val placed = mapOf("a" to listOf(at(3, 23), at(4, 1), at(5, 23)).map { PlacedOpening(it, home) })
        assertNull(homeCell(lunch, zone, placed))
    }

    @Test
    fun `menos de tres noches no hacen casa`() {
        val placed = mapOf("a" to listOf(at(3, 23), at(4, 23)).map { PlacedOpening(it, home) })
        assertNull(homeCell(lunch, zone, placed))
    }

    @Test
    fun `las noches de hace mas de catorce dias no cuentan`() {
        val placed =
            mapOf(
                "a" to listOf(LocalDateTime.of(2026, 10, 20, 23, 0), LocalDateTime.of(2026, 10, 21, 23, 0))
                    .map { PlacedOpening(it.toInstant(zone).toEpochMilli(), home) } +
                    PlacedOpening(at(5, 23), home)
            )
        assertNull(homeCell(lunch, zone, placed))
    }

    // --- Qué toca ---

    @Test
    fun `en la franja de comida y fuera de casa toca comer`() {
        assertEquals(NearbyKind.FOOD, nearbyKind(lunch, zone, office, home, inCar = false))
    }

    @Test
    fun `en casa solo toca comer si hay app de reparto instalada`() {
        assertNull(nearbyKind(lunch, zone, home, home, inCar = false, hasDeliveryApp = false))
        assertEquals(NearbyKind.FOOD, nearbyKind(lunch, zone, home, home, inCar = false, hasDeliveryApp = true))
    }

    @Test
    fun `sin casa conocida o sin ubicacion vale en la franja`() {
        assertEquals(NearbyKind.FOOD, nearbyKind(lunch, zone, office, null, inCar = false))
        assertEquals(NearbyKind.FOOD, nearbyKind(lunch, zone, null, home, inCar = false))
    }

    @Test
    fun `fuera de las franjas no toca nada`() {
        assertNull(nearbyKind(at(11, 11), zone, office, home, inCar = false))
        assertNull(nearbyKind(at(11, 17), zone, office, home, inCar = false))
    }

    @Test
    fun `con el coche toca gasolinera a cualquier hora`() {
        assertEquals(NearbyKind.FUEL, nearbyKind(at(11, 11), zone, home, home, inCar = true))
    }

    // --- El sitio ---

    @Test
    fun `de comer sale el mas cercano con la distancia redondeada`() {
        val nearby = nowNearby(lunch, zone, NearbyKind.FOOD, 40.4168, -3.7038, listOf(cafe, tasca, station))
        assertEquals(NowSpot("La Tasca", 40.4178, -3.7038, 110), nearby.spot)
    }

    @Test
    fun `de cena no valen las cafeterias`() {
        val dinner = at(11, 21)
        val nearby = nowNearby(dinner, zone, NearbyKind.FOOD, 40.4168, -3.7038, listOf(cafe))
        assertNull(nearby.spot)
    }

    @Test
    fun `la gasolinera llega mas lejos que un restaurante`() {
        val nearby = nowNearby(lunch, zone, NearbyKind.FUEL, 40.4168, -3.7038, listOf(tasca, station))
        assertEquals("Repsol", nearby.spot?.name)
        assertEquals(440, nearby.spot?.meters)
    }

    @Test
    fun `sin ubicacion o sin sitios guardados la placa busca en el mapa`() {
        assertNull(nowNearby(lunch, zone, NearbyKind.FOOD, null, null, listOf(tasca)).spot)
        assertNull(nowNearby(lunch, zone, NearbyKind.FOOD, 40.4168, -3.7038, null).spot)
    }

    // --- Cuándo se pregunta ---

    @Test
    fun `se pregunta en la franja util`() {
        assertTrue(nearbyQueryDue(at(11, 13, 0), zone, NearbyKind.FOOD, null, null))
        assertTrue(nearbyQueryDue(at(11, 15, 29), zone, NearbyKind.FOOD, null, null))
        assertTrue(nearbyQueryDue(at(11, 22, 29), zone, NearbyKind.FOOD, null, null))
    }

    @Test
    fun `al final de la franja ya no se pregunta`() {
        assertFalse(nearbyQueryDue(at(11, 15, 30), zone, NearbyKind.FOOD, null, null))
        assertFalse(nearbyQueryDue(at(11, 22, 30), zone, NearbyKind.FOOD, null, null))
        assertFalse(nearbyQueryDue(at(11, 12, 59), zone, NearbyKind.FOOD, null, null))
    }

    @Test
    fun `como mucho una consulta cada media hora`() {
        assertFalse(nearbyQueryDue(lunch, zone, NearbyKind.FOOD, lunch - 29 * minute, null))
        assertTrue(nearbyQueryDue(lunch, zone, NearbyKind.FOOD, lunch - 30 * minute, null))
    }

    @Test
    fun `con la celda guardada no se vuelve a preguntar en una semana`() {
        assertFalse(nearbyQueryDue(lunch, zone, NearbyKind.FOOD, null, lunch - 6 * 24 * 60 * minute))
        assertTrue(nearbyQueryDue(lunch, zone, NearbyKind.FOOD, null, lunch - NEARBY_CACHE_MILLIS))
    }

    @Test
    fun `la gasolinera se pregunta a cualquier hora`() {
        assertTrue(nearbyQueryDue(at(11, 11), zone, NearbyKind.FUEL, null, null))
    }

    // --- En el motor ---

    private fun input(nearby: NowNearby?, feedback: Map<Pair<NowRule, String>, NowFeedback> = emptyMap()) = NowInput(
        now = lunch,
        zone = zone,
        apps = listOf(NowApp("news", 0)),
        openings = emptyMap(),
        dockKeys = emptySet(),
        feedback = feedback,
        nearby = nearby
    )

    @Test
    fun `el motor propone el sitio cercano con su clave`() {
        val spot = NowSpot("La Tasca", 40.4178, -3.7038, 110)
        assertEquals(
            NowSuggestion(NowRule.NEARBY, "food", spot = spot),
            suggest(input(NowNearby(NearbyKind.FOOD, spot)))
        )
    }

    @Test
    fun `el sitio cercano va antes que la costumbre horaria`() {
        val habit = mapOf("news" to listOf(at(10, 14), at(9, 14), at(6, 14)))
        val withHabit =
            NowInput(
                now = lunch,
                zone = zone,
                apps = listOf(NowApp("news", 0)),
                openings = habit,
                dockKeys = emptySet(),
                nearby = NowNearby(NearbyKind.FOOD, null)
            )
        assertEquals(NowRule.NEARBY, suggest(withHabit)?.rule)
    }

    @Test
    fun `descartar comer cerca oculta esta comida pero no la cena`() {
        val nearby = NowNearby(NearbyKind.FOOD, null)
        // Vista a las 13:30: a las 14:00 no sale.
        val seen = mapOf((NowRule.NEARBY to "food") to NowFeedback(0, at(11, 13, 30)))
        assertNull(suggest(input(nearby, seen)))
        // A las 15:30, pasada la hora, sigue siendo la misma comida.
        assertNull(suggest(input(nearby, seen).copy(now = at(11, 15, 30))))
        // A las 21:00, la cena es otra vez.
        assertEquals(NowRule.NEARBY, suggest(input(nearby, seen).copy(now = at(11, 21)))?.rule)
        // Ni la comida del día siguiente ni un contador alto la silencian.
        val many = mapOf((NowRule.NEARBY to "food") to NowFeedback(SILENCED_DISMISSALS, at(10, 14)))
        assertEquals(NowRule.NEARBY, suggest(input(nearby, many))?.rule)
    }

    @Test
    fun `descartar la gasolinera la oculta en este viaje`() {
        val nearby = NowNearby(NearbyKind.FUEL, null)
        // En el coche desde hace dos horas; vista hace hora y media: sigue oculta en este viaje.
        val car = ConnectedAudio("Coche", lunch - 120 * minute, car = true)
        val seen = mapOf((NowRule.NEARBY to "fuel") to NowFeedback(0, lunch - 90 * minute))
        assertNull(suggest(input(nearby, seen).copy(bluetooth = car)))
        // El viaje siguiente es otra vez.
        val nextDrive = car.copy(since = lunch - minute)
        assertEquals(NowRule.NEARBY, suggest(input(nearby, seen).copy(bluetooth = nextDrive))?.rule)
    }

    @Test
    fun `el sitio cercano no se puede olvidar porque no se aprende`() {
        assertFalse(NowRule.NEARBY.learned)
    }
}
