package dev.jesusmolano.alisio.core.theme

import kotlin.math.roundToInt

/**
 * El tono de las superficies opacas de Alisio: hojas, ajustes, barra, placas y velos. [GRAPHITE] es
 * el de siempre (DISENO §2.4); [BLACK] pone el fondo en negro puro para el panel AMOLED y baja la
 * superficie un escalón. [id] es lo que se guarda.
 */
enum class SurfaceTone(val id: String) {
    GRAPHITE("graphite"),
    BLACK("black");

    companion object {
        fun parse(id: String?): SurfaceTone = entries.firstOrNull { it.id == id } ?: GRAPHITE
    }
}

/** El color de los iconos en estilo Monocromo: [LIGHT] es el blanco de siempre. [id] es lo que se guarda. */
enum class MonoTint(val id: String) {
    LIGHT("light"),
    ACCENT("accent");

    companion object {
        fun parse(id: String?): MonoTint = entries.firstOrNull { it.id == id } ?: LIGHT
    }
}

/** El fondo opaco y la superficie (hoja, placa) en ARGB. */
data class SurfaceColors(val background: Int, val surface: Int)

/** Los colores base de Grafito (DISENO §2.4): salto tonal claro para distinguir placas y bloques. */
const val GRAPHITE_BACKGROUND = 0xFF090C10.toInt()
const val GRAPHITE_SURFACE = 0xFF1A2230.toInt()

private const val BLACK_BACKGROUND = 0xFF000000.toInt()

// Un escalón por debajo de Grafito: la hoja y las placas se separan del negro puro sin encender el panel.
private const val BLACK_SURFACE = 0xFF131822.toInt()

/**
 * Alfa del fondo opaco en el velo de la barra (`Prefs.searchVeil`). Es el mínimo, con margen, con el
 * que el texto secundario de la barra se lee a 4,5:1 sobre un fondo de pantalla blanco con cualquier
 * tono y tinte ([searchVeilOver]). La barra no sabe qué fondo hay detrás: Android no deja leerlo sin
 * permiso, así que vale para el peor caso. El velo de Zonas (0,70) no basta: sus filas van en placas.
 */
const val SEARCH_VEIL_ALPHA = 0.88f

/** El color que queda con el velo de la barra sobre [wallpaper]: [background] a [SEARCH_VEIL_ALPHA]. */
fun searchVeilOver(wallpaper: Int, background: Int): Int = mixArgb(wallpaper, background, SEARCH_VEIL_ALPHA)

/**
 * Cuánto acento lleva la superficie teñida: se nota a simple vista sin pasar a «acento decorativo».
 * El texto sigue a 4,5:1 sobre ella con los cuatro acentos de serie (SurfacesTest).
 */
const val SURFACE_TINT = 0.14f

// El fondo se tiñe algo más de la mitad: es lo que más área ocupa.
private const val BACKGROUND_TINT = 0.08f

/**
 * Las superficies de [tone]. Con [tintAccent] la superficie y el fondo Grafito se mezclan un poco con
 * ese acento; el fondo Negro sigue negro puro, que es la razón de elegirlo (píxeles apagados).
 */
fun surfaceColors(tone: SurfaceTone, tintAccent: Int? = null): SurfaceColors {
    val base =
        when (tone) {
            SurfaceTone.GRAPHITE -> SurfaceColors(GRAPHITE_BACKGROUND, GRAPHITE_SURFACE)
            SurfaceTone.BLACK -> SurfaceColors(BLACK_BACKGROUND, BLACK_SURFACE)
        }
    if (tintAccent == null) return base
    val black = tone == SurfaceTone.BLACK
    val background = if (black) base.background else mixArgb(base.background, tintAccent, BACKGROUND_TINT)
    return SurfaceColors(background, mixArgb(base.surface, tintAccent, SURFACE_TINT))
}

/** Colores del icono Monocromo (`renderIcon`): la capa y la superficie sobre la que va. */
data class MonoColors(val tint: Int, val surface: Int)

// Tokens «Texto» y «Superficie elevada» de docs/DISENO.md §2.4: el Monocromo de siempre.
private const val MONO_LIGHT_TINT = 0xFFEEF1F6.toInt()
const val MONO_SURFACE = 0xFF171E28.toInt()

// Con el acento, la superficie lleva este poco de él: el icono se conjunta sin perder contraste.
private const val MONO_ACCENT_SURFACE_TINT = 0.25f

/**
 * Los colores del Monocromo: blanco sobre grafito o, con [MonoTint.ACCENT], la capa en [accent] sobre
 * la superficie mezclada con un 25 % de él. Los acentos ya son legibles con texto oscuro encima
 * (`legibleAccent`), así que también se leen sobre esta superficie.
 */
fun monoColors(tint: MonoTint, accent: Int): MonoColors = when (tint) {
    MonoTint.LIGHT -> MonoColors(MONO_LIGHT_TINT, MONO_SURFACE)
    MonoTint.ACCENT -> MonoColors(accent or OPAQUE_ALPHA, mixArgb(MONO_SURFACE, accent, MONO_ACCENT_SURFACE_TINT))
}

/** [from] con [amount] (0 a 1) de [to], canal a canal; siempre opaco. */
fun mixArgb(from: Int, to: Int, amount: Float): Int {
    fun channel(shift: Int): Int {
        val a = (from shr shift) and BYTE
        val b = (to shr shift) and BYTE
        return (a + (b - a) * amount).roundToInt().coerceIn(0, BYTE) shl shift
    }
    return OPAQUE_ALPHA or channel(16) or channel(8) or channel(0)
}

private const val BYTE = 0xFF
private const val OPAQUE_ALPHA = 0xFF shl 24
