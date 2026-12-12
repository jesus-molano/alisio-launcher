package dev.jesusmolano.alisio.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchIndexTest {
    private fun items(vararg labels: String) = labels.map { IndexItem(key = it, label = it, payload = it) }

    private fun labels(hits: List<SearchHit<String>>) = hits.map { it.item.label }

    @Test
    fun `ordena por calidad`() {
        val hits = search(items("Google Maps", "Maps", "Mapas del metro", "YouTube"), "maps", Usage.NONE)
        assertEquals(listOf("Maps", "Google Maps", "Mapas del metro"), labels(hits))
    }

    @Test
    fun `no distingue acentos ni mayusculas`() {
        assertEquals(listOf("Cámara"), labels(search(items("Cámara", "Reloj"), "CAMARA", Usage.NONE)))
    }

    @Test
    fun `la frecencia adelanta a una coincidencia igual`() {
        val usage = Usage(frecency = mapOf("Spotify" to 4.0), hourBonus = emptyMap())
        assertEquals(listOf("Spotify", "Spark"), labels(search(items("Spark", "Spotify"), "sp", usage)))
    }

    @Test
    fun `una errata muy usada no gana al nombre exacto`() {
        // «email» está a una sustitución de «gmail».
        val usage = Usage(frecency = mapOf("Gmail" to 10.0), hourBonus = mapOf("Gmail" to 0.3))
        assertEquals(listOf("Email", "Gmail"), labels(search(items("Gmail", "Email"), "email", usage)))
    }

    @Test
    fun `letras en orden muy usadas no ganan a un prefijo`() {
        val usage = Usage(frecency = mapOf("WhatsApp" to 20.0), hourBonus = emptyMap())
        assertEquals(listOf("Wapple", "WhatsApp"), labels(search(items("WhatsApp", "Wapple"), "wap", usage)))
    }

    @Test
    fun `los niveles de coincidencia`() {
        assertEquals(0, matchTier(QUALITY_EXACT))
        assertEquals(1, matchTier(QUALITY_PREFIX))
        assertEquals(1, matchTier(QUALITY_INITIALS))
        assertEquals(2, matchTier(QUALITY_SUBSEQUENCE))
        assertEquals(2, matchTier(QUALITY_TYPO))
    }

    @Test
    fun `en empate gana el nombre mas corto y despues el alfabeto`() {
        val hits = search(items("Notas de voz", "Notion", "Notas"), "not", Usage.NONE)
        assertEquals(listOf("Notas", "Notion", "Notas de voz"), labels(hits))
    }

    @Test
    fun `los sinonimos encuentran y el peso deja pasar a la app`() {
        val setting = IndexItem("s", "Wi-Fi", "ajuste", synonyms = listOf("red", "internet"), weight = 0.85)
        val app = IndexItem("a", "Red", "app")
        val hits = search(listOf(setting, app), "red", Usage.NONE)
        assertEquals(listOf("app", "ajuste"), hits.map { it.item.payload })
        assertTrue(hits[1].positions.isEmpty())
    }

    @Test
    fun `un sinonimo exacto de un ajuste no gana a una app usada que empieza por la palabra`() {
        val setting = IndexItem("s", "Inicio", "ajuste", synonyms = listOf("notas", "reloj"), weight = 0.8)
        val app = IndexItem("a", "Keep Notas", "app")
        val usage = Usage(frecency = mapOf("a" to 3.0), hourBonus = emptyMap())
        val hits = search(listOf(setting, app), "notas", usage)
        assertEquals(listOf("app", "ajuste"), hits.map { it.item.payload })
        assertEquals(1, hits[1].tier)
    }

    @Test
    fun `un nombre de siempre exacto sigue en el primer nivel`() {
        val app = IndexItem("a", "Mensajes", "app", synonyms = listOf("sms"), synonymsAreNames = true)
        assertEquals(0, search(listOf(app), "sms", Usage.NONE).single().tier)
    }

    @Test
    fun `consulta vacia no devuelve nada`() {
        assertTrue(search(items("Maps"), "  ", Usage.NONE).isEmpty())
    }

    @Test
    fun `trescientas apps y mil contactos en menos de cincuenta milisegundos`() {
        val syllables = listOf("ma", "ri", "so", "te", "lu", "can", "pe", "dro", "go", "fi", "ne", "tu", "bla", "cha")
        val names =
            List(1300) { index ->
                val first = List(3) { syllables[(index * (it + 3) + it) % syllables.size] }.joinToString("")
                val second = List(2) { syllables[(index * (it + 5) + 7) % syllables.size] }.joinToString("")
                "$first $second $index"
            }
        val index = names.map { IndexItem(key = it, label = it, payload = it) }
        val usage = Usage(frecency = names.take(200).associateWith { 2.0 }, hourBonus = emptyMap())
        val queries = listOf("m", "ma", "mar", "mari", "pedr", "luca", "zz", "ts", "goofi", "cha 12")
        // Calentamiento: la primera pasada paga la carga de clases y el JIT.
        repeat(20) { queries.forEach { search(index, it, usage) } }
        val worst =
            queries.maxOf { query ->
                val start = System.nanoTime()
                search(index, query, usage)
                (System.nanoTime() - start) / 1_000_000.0
            }
        assertTrue("La peor consulta tardó $worst ms", worst < 50.0)
    }

    @Test
    fun `lo oculto solo sale con su nombre entero o un sinonimo entero`() {
        val hidden = IndexItem("h", "Banco", "oculta", synonyms = listOf("Mi Banco"), exactOnly = true)
        val items = listOf(hidden, IndexItem("b", "Bandcamp", "app"))
        assertEquals(listOf("app"), search(items, "ban", Usage.NONE).map { it.item.payload })
        assertEquals(listOf("oculta"), search(items, "banco", Usage.NONE).map { it.item.payload })
        assertEquals(listOf("oculta"), search(items, "mi banco", Usage.NONE).map { it.item.payload })
    }

    @Test
    fun `el nombre original encuentra una app renombrada`() {
        val renamed = IndexItem("w", "Chat", "app", synonyms = listOf("WhatsApp"))
        assertEquals(listOf("app"), search(listOf(renamed), "whats", Usage.NONE).map { it.item.payload })
    }

    @Test
    fun `un sinonimo descriptivo no vale por letras sueltas`() {
        val gestures = IndexItem("g", "Gestos", "ajuste", synonyms = listOf("pull down notifications"))
        val wifi = IndexItem("w", "Wi-Fi", "wifi", synonyms = listOf("wifi"))
        assertEquals(listOf("wifi"), search(listOf(gestures, wifi), "wifi", Usage.NONE).map { it.item.payload })
        assertEquals(listOf("ajuste"), search(listOf(gestures), "notif", Usage.NONE).map { it.item.payload })
    }

    @Test
    fun `el nombre de siempre vale con todas las reglas`() {
        val renamed = IndexItem("w", "Chat", "app", synonyms = listOf("WhatsApp"), synonymsAreNames = true)
        val described = IndexItem("d", "Chat", "frase", synonyms = listOf("WhatsApp"))
        assertEquals(listOf("app"), search(listOf(renamed, described), "wapp", Usage.NONE).map { it.item.payload })
    }

    @Test
    fun `dice qué sinónimo coincidió, tal como se escribió`() {
        val veil = IndexItem("v", "Detrás de la barra", "barra", synonyms = listOf("Teclado", "Velo"))
        assertEquals("Velo", search(listOf(veil), "velo", Usage.NONE).single().matched)
    }

    @Test
    fun `si gana la etiqueta no hay sinónimo que contar`() {
        val keyboard = IndexItem("k", "Teclado", "teclado", synonyms = listOf("Teclado al abrir"))
        assertEquals(null, search(listOf(keyboard), "teclado", Usage.NONE).single().matched)
    }
}
