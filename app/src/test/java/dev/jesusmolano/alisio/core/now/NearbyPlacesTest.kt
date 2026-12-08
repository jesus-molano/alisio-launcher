package dev.jesusmolano.alisio.core.now

import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyPlacesTest {
    private val zone = ZoneId.of("Europe/Madrid")

    private fun at(hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(2026, 12, 8, hour, minute).atZone(zone).toInstant().toEpochMilli()

    // Un punto en Madrid y sitios a distancias conocidas: 0,001° de latitud son ~111 m.
    private val latitude = 40.416775
    private val longitude = -3.703790

    private fun place(id: String, amenity: String, northMeters: Double, name: String = id) =
        NearbyPlace(id, name, amenity, latitude + northMeters / 111_195.0, longitude)

    // --- Distancia ---

    @Test
    fun `la distancia entre el mismo punto es cero`() {
        assertEquals(0.0, distanceMeters(latitude, longitude, latitude, longitude), 0.0)
    }

    @Test
    fun `la distancia de Madrid a Barcelona es la conocida`() {
        // Puerta del Sol y plaza de Cataluña: ~505 km en línea recta.
        val meters = distanceMeters(40.416775, -3.703790, 41.387015, 2.170047)
        assertEquals(505_000.0, meters, 3_000.0)
    }

    @Test
    fun `un grado de latitud son unos 111 kilometros`() {
        assertEquals(111_195.0, distanceMeters(0.0, 0.0, 1.0, 0.0), 1.0)
    }

    @Test
    fun `la distancia es simetrica`() {
        val there = distanceMeters(latitude, longitude, 40.42, -3.69)
        val back = distanceMeters(40.42, -3.69, latitude, longitude)
        assertEquals(there, back, 1e-6)
    }

    @Test
    fun `los antipodas no dan NaN`() {
        val meters = distanceMeters(0.0, 0.0, 0.0, 180.0)
        assertFalse(meters.isNaN())
        assertEquals(20_015_000.0, meters, 1_000.0)
    }

    @Test
    fun `cruzar la linea de cambio de fecha mide el camino corto`() {
        assertEquals(22_239.0, distanceMeters(0.0, 179.9, 0.0, -179.9), 5.0)
    }

    // --- Franjas ---

    @Test
    fun `de 13 a 16 es la comida`() {
        assertNull(mealTimeAt(at(12, 59), zone))
        assertEquals(MealTime.LUNCH, mealTimeAt(at(13, 0), zone))
        assertEquals(MealTime.LUNCH, mealTimeAt(at(15, 59), zone))
        assertNull(mealTimeAt(at(16, 0), zone))
    }

    @Test
    fun `de 20 a 23 es la cena`() {
        assertNull(mealTimeAt(at(19, 59), zone))
        assertEquals(MealTime.DINNER, mealTimeAt(at(20, 0), zone))
        assertEquals(MealTime.DINNER, mealTimeAt(at(22, 59), zone))
        assertNull(mealTimeAt(at(23, 0), zone))
    }

    @Test
    fun `de madrugada y por la manana no hay franja`() {
        assertNull(mealTimeAt(at(0, 0), zone))
        assertNull(mealTimeAt(at(9, 0), zone))
    }

    @Test
    fun `la franja usa la zona horaria del telefono`() {
        // Las 13:30 de Madrid son las 12:30 en UTC: en UTC aún no es la hora de comer.
        assertEquals(MealTime.LUNCH, mealTimeAt(at(13, 30), zone))
        assertNull(mealTimeAt(at(13, 30), ZoneId.of("UTC")))
    }

    @Test
    fun `la cena no incluye cafeterias`() {
        assertTrue("cafe" in MealTime.LUNCH.amenities)
        assertFalse("cafe" in MealTime.DINNER.amenities)
        assertTrue(MealTime.LUNCH.amenities.containsAll(MealTime.DINNER.amenities))
    }

    // --- El sitio más cercano ---

    @Test
    fun `gana el mas cercano y trae su distancia`() {
        val places = listOf(place("node/1", "restaurant", 200.0), place("node/2", "restaurant", 80.0))
        val result = nearestPlace(places, latitude, longitude, MealTime.LUNCH)
        assertEquals("node/2", result?.place?.id)
        assertEquals(80.0, result!!.meters, 0.5)
    }

    @Test
    fun `lo que esta mas lejos de 300 metros no cuenta`() {
        val places = listOf(place("node/1", "restaurant", 320.0))
        assertNull(nearestPlace(places, latitude, longitude, MealTime.LUNCH))
        assertEquals("node/1", nearestPlace(places, latitude, longitude, MealTime.LUNCH, maxMeters = 400.0)?.place?.id)
    }

    @Test
    fun `solo cuentan los tipos de la franja`() {
        val places =
            listOf(place("node/1", "cafe", 30.0), place("node/2", "restaurant", 150.0), place("node/3", "bank", 5.0))
        assertEquals("node/1", nearestPlace(places, latitude, longitude, MealTime.LUNCH)?.place?.id)
        assertEquals("node/2", nearestPlace(places, latitude, longitude, MealTime.DINNER)?.place?.id)
    }

    @Test
    fun `en empate de distancia gana el id menor`() {
        val places = listOf(place("node/9", "restaurant", 100.0), place("node/1", "fast_food", 100.0))
        assertEquals("node/1", nearestPlace(places, latitude, longitude, MealTime.DINNER)?.place?.id)
    }

    @Test
    fun `sin sitios no hay nada`() {
        assertNull(nearestPlace(emptyList(), latitude, longitude, MealTime.LUNCH))
    }

    @Test
    fun `la distancia del motivo se redondea`() {
        assertEquals(10, roundedMeters(0.0))
        assertEquals(10, roundedMeters(4.0))
        assertEquals(80, roundedMeters(83.0))
        assertEquals(90, roundedMeters(85.0))
        assertEquals(990, roundedMeters(994.0))
        assertEquals(1000, roundedMeters(1000.0))
        assertEquals(1200, roundedMeters(1249.0))
    }

    // --- Consulta a Overpass ---

    @Test
    fun `la consulta manda el centro de la celda y no la ubicacion`() {
        val cell = placeCell(latitude, longitude)
        val query = overpassQuery(cell)
        assertTrue(query.startsWith("[out:json]"))
        assertTrue(query.contains("around:520,"))
        assertTrue(query.contains("[timeout:5]"))
        assertTrue(query.contains(String.format(Locale.ROOT, "%.5f", cell.centerLatitude)))
        assertFalse(query.contains("40.416775"))
        assertTrue(query.contains("^(cafe|fast_food|restaurant)$"))
        assertTrue(query.endsWith("out center tags;"))
    }

    @Test
    fun `la consulta usa punto decimal en cualquier idioma`() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val query = overpassQuery(placeCell(latitude, longitude), MealTime.DINNER.amenities)
            assertTrue(Regex("""around:\d+,-?\d+\.\d{5},-?\d+\.\d{5}""").containsMatchIn(query))
            assertTrue(query.contains("^(fast_food|restaurant)$"))
        } finally {
            Locale.setDefault(saved)
        }
    }

    @Test
    fun `el radio cubre 300 metros desde cualquier punto de la celda`() {
        // Media diagonal de una celda de 300 m: ~212 m.
        assertTrue(
            overpassRadiusMeters(NEARBY_MAX_METERS) >= NEARBY_MAX_METERS + PLACE_CELL_METERS * Math.sqrt(2.0) / 2
        )
    }

    @Test
    fun `el radio de las gasolineras cubre 500 metros desde cualquier punto de la celda`() {
        val radius = overpassRadiusMeters(nearbyMaxMeters(NearbyKind.FUEL))
        assertTrue(radius >= FUEL_MAX_METERS + PLACE_CELL_METERS * Math.sqrt(2.0) / 2)
        val query = overpassQuery(placeCell(latitude, longitude), setOf(FUEL_AMENITY), FUEL_MAX_METERS)
        assertTrue(query.contains("around:720,"))
    }

    // --- Respuesta de Overpass ---

    @Test
    fun `lee nodos y vias con su centro`() {
        val json = """
            {
              "version": 0.6,
              "elements": [
                {"type": "node", "id": 123, "lat": 40.4170, "lon": -3.7040,
                 "tags": {"amenity": "restaurant", "name": "Casa Lucio", "cuisine": "spanish"}},
                {"type": "way", "id": 456, "center": {"lat": 40.4180, "lon": -3.7030},
                 "nodes": [1, 2, 3], "tags": {"amenity": "fast_food", "name": "Bocatas"}},
                {"type": "relation", "id": 789, "center": {"lat": 40.4190, "lon": -3.7020},
                 "tags": {"amenity": "cafe", "name": "Café del Mercado"}}
              ]
            }
        """.trimIndent()
        assertEquals(
            listOf(
                NearbyPlace("node/123", "Casa Lucio", "restaurant", 40.4170, -3.7040),
                NearbyPlace("way/456", "Bocatas", "fast_food", 40.4180, -3.7030),
                NearbyPlace("relation/789", "Café del Mercado", "cafe", 40.4190, -3.7020)
            ),
            parseOverpass(json)
        )
    }

    @Test
    fun `descarta lo que no tiene nombre tipo o coordenadas`() {
        val json = """
            {"elements": [
              {"type": "node", "id": 1, "lat": 40.0, "lon": -3.0, "tags": {"amenity": "restaurant"}},
              {"type": "node", "id": 2, "lat": 40.0, "lon": -3.0, "tags": {"amenity": "restaurant", "name": "  "}},
              {"type": "node", "id": 3, "lat": 40.0, "lon": -3.0, "tags": {"name": "Sin tipo"}},
              {"type": "node", "id": 4, "lat": 40.0, "lon": -3.0},
              {"type": "way", "id": 5, "tags": {"amenity": "restaurant", "name": "Sin centro"}},
              {"type": "node", "id": 6, "lat": 40.0, "tags": {"amenity": "restaurant", "name": "Sin lon"}},
              {"id": 7, "lat": 40.0, "lon": -3.0, "tags": {"amenity": "restaurant", "name": "Sin type"}},
              {"type": "node", "lat": 40.0, "lon": -3.0, "tags": {"amenity": "restaurant", "name": "Sin id"}},
              "no es un objeto",
              {"type": "node", "id": 8, "lat": 40.0, "lon": -3.0, "tags": {"amenity": "restaurant", "name": " Bueno "}}
            ]}
        """.trimIndent()
        assertEquals(listOf(NearbyPlace("node/8", "Bueno", "restaurant", 40.0, -3.0)), parseOverpass(json))
    }

    @Test
    fun `un elemento repetido sale una vez`() {
        val element =
            """{"type": "node", "id": 1, "lat": 40.0, "lon": -3.0, "tags": {"amenity": "cafe", "name": "A"}}"""
        assertEquals(1, parseOverpass("""{"elements": [$element, $element]}""")!!.size)
    }

    @Test
    fun `un id grande de OSM se conserva entero`() {
        val json = """{"elements": [{"type": "node", "id": 11234567890, "lat": 1.0, "lon": 2.0,
            "tags": {"amenity": "cafe", "name": "A"}}]}"""
        assertEquals("node/11234567890", parseOverpass(json)!!.single().id)
    }

    @Test
    fun `una respuesta rota no dice nada y una vacia no da sitios`() {
        // Sin respuesta fiable: no se guarda y la celda se vuelve a preguntar.
        assertNull(parseOverpass(""))
        assertNull(parseOverpass("<html>429 Too Many Requests</html>"))
        assertNull(parseOverpass("""{"elements": "no"}"""))
        assertNull(parseOverpass("[]"))
        // Overpass responde 200 con `remark` cuando la consulta pasa de su tiempo.
        assertNull(parseOverpass("""{"elements": [], "remark": "runtime error: Query timed out"}"""))
        assertEquals(emptyList<NearbyPlace>(), parseOverpass("""{"elements": []}"""))
    }

    @Test
    fun `de la respuesta al sitio mas cercano`() {
        val json = """
            {"elements": [
              {"type": "node", "id": 1, "lat": 40.41850, "lon": -3.70379, "tags": {"amenity": "restaurant", "name": "Lejos"}},
              {"type": "node", "id": 2, "lat": 40.41720, "lon": -3.70379, "tags": {"amenity": "restaurant", "name": "Cerca"}}
            ]}
        """.trimIndent()
        val nearest = nearestPlace(parseOverpass(json)!!, latitude, longitude, MealTime.DINNER)
        assertEquals("Cerca", nearest?.place?.name)
        assertEquals(50, roundedMeters(nearest!!.meters))
    }
}
