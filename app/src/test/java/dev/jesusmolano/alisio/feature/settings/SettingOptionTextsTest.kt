package dev.jesusmolano.alisio.feature.settings

import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.settings.SETTING_GROUPS
import dev.jesusmolano.alisio.core.settings.SETTING_OPTIONS
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.settings.settingDestination
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class SettingOptionTextsTest {
    // Las pruebas de unidad corren en la carpeta del módulo.
    private val locales = listOf("values", "values-es")

    private val prefix = "settings_syn_"

    /** Los `string-array` de sinónimos de un idioma: nombre → palabras. */
    private fun synonymArrays(folder: String): Map<String, List<String>> {
        val file = File("src/main/res/$folder/strings.xml")
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val arrays = document.getElementsByTagName("string-array")
        return (0 until arrays.length)
            .map { arrays.item(it) as Element }
            .filter { it.getAttribute("name").startsWith(prefix) }
            .associate { array ->
                val items = array.getElementsByTagName("item")
                array.getAttribute("name") to (0 until items.length).map { items.item(it).textContent.trim() }
            }
    }

    private fun arrayId(name: String): Int? =
        runCatching { R.array::class.java.getField(name).getInt(null) }.getOrNull()

    private fun resourceName(id: String) = prefix + id.replace('.', '_')

    private fun pageResourceName(page: SettingsDestination) = prefix + "page_" + page.id

    @Test
    fun `cada opción tiene título y no sobra ninguno`() {
        val options = SETTING_OPTIONS.map { it.id }.toSet()
        assertEquals(options, SETTING_OPTION_TITLES.keys)
        assertTrue(SETTING_GROUP_TITLES.keys.all { id -> SETTING_GROUPS.any { it.id == id } })
    }

    @Test
    fun `cada lista de sinónimos se llama como su id`() {
        SETTING_OPTION_SYNONYMS.forEach { (id, array) ->
            assertTrue("$id no es una opción", SETTING_OPTIONS.any { it.id == id })
            assertEquals(id, arrayId(resourceName(id)), array)
        }
        SETTING_PAGE_SYNONYMS.forEach { (page, array) ->
            assertEquals(page.id, arrayId(pageResourceName(page)), array)
        }
    }

    @Test
    fun `los dos idiomas tienen las mismas listas, todas usadas y con palabras`() {
        val used =
            SETTING_OPTION_SYNONYMS.keys.map(::resourceName) + SETTING_PAGE_SYNONYMS.keys.map(::pageResourceName)
        locales.forEach { folder ->
            val arrays = synonymArrays(folder)
            assertEquals(folder, used.toSet(), arrays.keys)
            assertTrue(folder, arrays.values.all { it.isNotEmpty() })
        }
    }

    /** Los `string` de un idioma: nombre → texto. */
    private val stringsByFolder = HashMap<String, Map<String, String>>()

    private fun strings(folder: String): Map<String, String> = stringsByFolder.getOrPut(folder) { readStrings(folder) }

    private fun readStrings(folder: String): Map<String, String> {
        val file = File("src/main/res/$folder/strings.xml")
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val strings = document.getElementsByTagName("string")
        return (0 until strings.length)
            .map { strings.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent.trim() }
    }

    private val stringNames: Map<Int, String> by lazy {
        R.string::class.java.fields.associate { it.getInt(null) to it.name }
    }

    // Lo que no se traduce (`translatable="false"`) solo está en `values`, como en el teléfono.
    private fun text(folder: String, id: Int): String {
        val name = stringNames.getValue(id)
        return strings(folder)[name] ?: strings("values").getValue(name)
    }

    // Lo que se escribe para buscar otra cosa (mapas, agenda, una canción): si un ajuste se llamara
    // así, Intro abriría Ajustes en vez de la web o el asistente.
    private val searchWords =
        setOf(
            "ruta", "route", "indicaciones", "directions", "música", "music", "canción", "song",
            "mañana", "tomorrow", "hoy", "today"
        )

    @Test
    fun `ningún título ni sinónimo es una búsqueda de otra cosa`() {
        val titles =
            SETTING_OPTION_TITLES.values +
                SETTING_GROUP_TITLES.filterKeys { it !in SETTING_GROUPS_NOT_SEARCHED }.values +
                SettingsDestination.entries.map { it.title() }
        locales.forEach { folder ->
            val words =
                titles.map { text(folder, it) } + synonymArrays(folder).values.flatten()
            val clashes = words.filter { it.lowercase() in searchWords }
            assertEquals(folder, emptyList<String>(), clashes)
        }
    }

    @Test
    fun `una opción que se llama como su página lo hace en los dos idiomas`() {
        // El índice pliega en la página la opción con su mismo nombre; si solo coincidiera en un
        // idioma, en el otro saldrían dos resultados.
        val named =
            locales.map { folder ->
                SETTING_OPTIONS
                    .filter {
                        text(folder, SETTING_OPTION_TITLES.getValue(it.id)) == text(folder, it.destination.title())
                    }.map { it.id }
                    .toSet()
            }
        assertEquals(named[0], named[1])
        assertTrue("now.enabled" in named[0])
    }

    @Test
    fun `ningún sinónimo lleva a dos páginas`() {
        val byName =
            SETTING_OPTION_SYNONYMS.keys.associate { resourceName(it) to settingDestination(it) } +
                SETTING_PAGE_SYNONYMS.keys.associate { pageResourceName(it) to it }
        val pages = HashMap<String, MutableSet<SettingsDestination?>>()
        locales.forEach { folder ->
            synonymArrays(folder).forEach { (name, words) ->
                words.forEach { pages.getOrPut(it.lowercase()) { HashSet() } += byName[name] }
            }
        }
        assertEquals(emptyMap<String, Set<SettingsDestination?>>(), pages.filterValues { it.size > 1 })
    }
}
