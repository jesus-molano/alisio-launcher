package dev.jesusmolano.alisio.core.settings

import dev.jesusmolano.alisio.core.backup.PrefValue
import dev.jesusmolano.alisio.core.backup.decodePref
import dev.jesusmolano.alisio.core.backup.encode
import dev.jesusmolano.alisio.core.json.JsonException
import dev.jesusmolano.alisio.core.json.parseJson
import dev.jesusmolano.alisio.core.json.toJson

/**
 * Las claves de DataStore que forman un estilo (docs/AJUSTES.md §3.13): el aspecto de Aspecto, los
 * iconos, la hora y la fecha, y el aspecto del dock y de Zonas. No lleva funciones, permisos, listas,
 * el fondo de pantalla ni la carpeta de fondos.
 */
val STYLE_KEYS: Set<String> =
    setOf(
        "accent",
        "custom_accent",
        "day_accent",
        "night_accent",
        "custom_night_accent",
        "wallpaper_dim",
        "surface_tone",
        "surface_tint",
        "plate_opacity",
        "line_tint",
        "line_custom",
        "line_width",
        "plate_density",
        "font",
        "motion",
        "hide_status_bar",
        "icon_style",
        "mono_tint",
        "pack_fallback",
        "icon_shape",
        "icon_scale",
        "live_icons",
        "clock_weight",
        "clock_size",
        "clock_format",
        "clock_align",
        "clock_layout",
        "clock_animate",
        "date_style",
        "show_search_pill",
        "dock_plate",
        "dock_labels",
        "unread_style",
        "zones_labels",
        "zones_plate",
        "zones_icon_scale"
    )

/** Lo más largo que puede ser el nombre de un estilo propio: cabe en su tesela y en la portada. */
const val STYLE_NAME_MAX = 40

/**
 * Un estilo: una instantánea con nombre de las claves de [STYLE_KEYS]. Solo guarda las que estaban
 * escritas; las que faltan valen lo de serie también al aplicarlo.
 *
 * @param name el nombre que eligió el dueño; vacío en los de serie, que lo traen de la interfaz.
 */
data class SavedStyle(val id: String, val name: String, val values: Map<String, PrefValue>) {
    /** Los de serie no se renombran ni se borran. */
    val builtIn: Boolean get() = BUILT_IN_STYLES.any { it.id == id }
}

const val STYLE_DEFAULTS = "defaults"
const val STYLE_PURE_BLACK = "pure_black"
const val STYLE_LARGE = "large"

// Los ids que se guardan con cada valor: los de SurfaceTone, IconStyle, IconScale y ClockSize, y el
// ordinal de PlateOpacity.LOW («Ligero»), que es como se escribe esa clave.
private const val PLATE_LIGHT_ORDINAL = 2

/**
 * Los tres estilos de serie (docs/AJUSTES.md §3.13). Van en el código, no en `saved_styles`: así una
 * copia o un estilo propio no los pueden borrar ni cambiar.
 */
val BUILT_IN_STYLES: List<SavedStyle> =
    listOf(
        SavedStyle(STYLE_DEFAULTS, "", emptyMap()),
        SavedStyle(
            STYLE_PURE_BLACK,
            "",
            mapOf(
                "surface_tone" to PrefValue.Text("black"),
                "icon_style" to PrefValue.Text("mono"),
                "plate_opacity" to PrefValue.Whole(PLATE_LIGHT_ORDINAL)
            )
        ),
        SavedStyle(
            STYLE_LARGE,
            "",
            // Iconos Grandes (64 dp) con sus nombres y la hora más gruesa. La hora no crece: «large» es
            // ya su tamaño de serie y el mayor que hay; aquí solo la devuelve a él si se había reducido.
            mapOf(
                "clock_size" to PrefValue.Text("large"),
                "clock_weight" to PrefValue.Text("regular"),
                "icon_scale" to PrefValue.Text("large"),
                "dock_labels" to PrefValue.Bool(true)
            )
        )
    )

/** Lo que guarda un estilo de lo escrito ahora: solo las claves de [STYLE_KEYS]. */
fun lookOf(values: Map<String, PrefValue>): Map<String, PrefValue> = values.filterKeys { it in STYLE_KEYS }

/**
 * Lo escrito tras aplicar [style] a [values]: las claves de [STYLE_KEYS] pasan a ser las del estilo
 * (las que el estilo no trae se borran, es decir, vuelven a lo de serie) y el resto no cambia.
 */
fun withStyle(values: Map<String, PrefValue>, style: SavedStyle): Map<String, PrefValue> =
    values.filterKeys { it !in STYLE_KEYS } + lookOf(style.values)

/** Lo escrito sin [keys]: así quedan esas opciones con su valor de serie. */
fun withoutKeys(values: Map<String, PrefValue>, keys: Set<String>): Map<String, PrefValue> =
    values.filterKeys { it !in keys }

/**
 * El primer estilo de [styles] con el que se ve igual que ahora, o `null` («Estilo propio»). Se
 * compara lo que se lee ([read], las `Prefs`), no lo escrito: un valor escrito igual al de serie y
 * uno sin escribir se ven igual.
 */
fun <T> matchingStyle(
    values: Map<String, PrefValue>,
    styles: List<SavedStyle>,
    read: (Map<String, PrefValue>) -> T
): SavedStyle? {
    val now = read(values)
    return styles.firstOrNull { read(withStyle(values, it)) == now }
}

/** [name] listo para guardarse: sin espacios en los bordes y con [STYLE_NAME_MAX] letras como mucho. */
fun styleName(name: String): String = name.trim().take(STYLE_NAME_MAX)

/**
 * Los estilos propios con uno nuevo al final, con el aspecto de [values] y [name]. Su id no se repite
 * aunque se hayan borrado otros: es uno más que el mayor. Un nombre en blanco no crea nada.
 */
fun addStyle(styles: List<SavedStyle>, name: String, values: Map<String, PrefValue>): List<SavedStyle> {
    val clean = styleName(name)
    if (clean.isEmpty()) return styles
    val next = (styles.mapNotNull { it.id.removePrefix(OWN_PREFIX).toIntOrNull() }.maxOrNull() ?: 0) + 1
    return styles + SavedStyle("$OWN_PREFIX$next", clean, lookOf(values))
}

/** Cambia el nombre del estilo propio [id]; en blanco o de serie, nada cambia. */
fun renameStyle(styles: List<SavedStyle>, id: String, name: String): List<SavedStyle> {
    val clean = styleName(name)
    if (clean.isEmpty()) return styles
    return styles.map { if (it.id == id && !it.builtIn) it.copy(name = clean) else it }
}

/** Quita el estilo propio [id]; los de serie no se quitan. */
fun removeStyle(styles: List<SavedStyle>, id: String): List<SavedStyle> =
    styles.filterNot { it.id == id && !it.builtIn }

/**
 * El nombre del próximo estilo propio: [format] con el primer número que no da un nombre ya usado
 * («Mi estilo 1», «Mi estilo 2»…).
 */
fun nextStyleName(styles: List<SavedStyle>, format: (Int) -> String): String {
    val used = styles.mapTo(HashSet()) { it.name }
    return generateSequence(1) { it + 1 }.map(format).first { it !in used }
}

private const val OWN_PREFIX = "own_"

/**
 * Los estilos propios como texto JSON, para `saved_styles`: una lista con id, nombre y valores, con
 * el tipo de cada valor como en la copia (`encodeBackup`). Los de serie no se escriben.
 */
fun encodeStyles(styles: List<SavedStyle>): String = toJson(
    styles.filterNot { it.builtIn }.map { style ->
        linkedMapOf(
            "id" to style.id,
            "name" to style.name,
            "values" to lookOf(style.values).toSortedMap().mapValues { (_, value) -> value.encode() }
        )
    }
)

/**
 * Lee lo escrito por [encodeStyles]. Un texto dañado da la lista vacía, y un estilo sin id o sin
 * nombre, o con un id de serie o repetido, se salta: no se puede perder el resto por uno.
 */
fun decodeStyles(text: String?): List<SavedStyle> {
    if (text.isNullOrBlank()) return emptyList()
    val rows =
        try {
            parseJson(text) as? List<*>
        } catch (_: JsonException) {
            null
        } ?: return emptyList()
    val seen = HashSet<String>()
    return rows.filterIsInstance<Map<*, *>>().mapNotNull { row ->
        val id = row["id"] as? String ?: return@mapNotNull null
        val name = (row["name"] as? String)?.let(::styleName)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        if (BUILT_IN_STYLES.any { it.id == id } || !seen.add(id)) return@mapNotNull null
        val values =
            (row["values"] as? Map<*, *>).orEmpty().mapNotNull { (key, value) ->
                val pref = key as? String ?: return@mapNotNull null
                decodePref(value)?.takeIf { pref in STYLE_KEYS }?.let { pref to it }
            }.toMap()
        SavedStyle(id, name, values)
    }
}
