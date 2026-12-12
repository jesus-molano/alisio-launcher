package dev.jesusmolano.alisio.core.theme

/**
 * Índice de acento que dice «el color del fondo de pantalla». Es el de serie: sin `accent` guardado,
 * el acento sale del fondo; un acento que el dueño ya eligió se respeta.
 */
const val WALLPAPER_ACCENT = -2

/** De dónde sale el acento elegido: lo que marca la tesela de Ajustes → Aspecto → Acento. */
enum class AccentOrigin { WALLPAPER, PALETTE, CUSTOM }

/**
 * La fuente del acento guardado. [CUSTOM_ACCENT] sin color propio guardado (una copia incompleta) se
 * pinta con la paleta, así que cuenta como paleta.
 */
fun accentOrigin(index: Int, custom: Int?): AccentOrigin = when {
    index == WALLPAPER_ACCENT -> AccentOrigin.WALLPAPER
    index == CUSTOM_ACCENT && custom != null -> AccentOrigin.CUSTOM
    else -> AccentOrigin.PALETTE
}

/**
 * El acento que sale del fondo de pantalla: el primero de sus colores principales (el sistema los da
 * del más al menos presente) con croma bastante para no confundirse con el texto, ya legible con
 * [text] encima ([legibleAccent]). Un fondo gris o casi negro no da acento: `null`, y se usa la paleta.
 */
fun wallpaperAccent(colors: List<Int>, text: Int): Int? =
    colors.firstOrNull { chroma(it) >= MIN_WALLPAPER_CHROMA }?.let { legibleAccent(it, text) }

/**
 * El acento elegido en ARGB: el de la paleta [palette] en [index], el propio [custom] con
 * [CUSTOM_ACCENT] o el del fondo [wallpaper] ([wallpaperAccent]) con [WALLPAPER_ACCENT]. Lo que falta
 * (sin color propio, fondo sin color, índice fuera de rango) cae en el primero de la paleta.
 */
fun chosenAccent(index: Int, custom: Int?, wallpaper: Int?, palette: List<Int>): Int = when {
    index == CUSTOM_ACCENT && custom != null -> custom
    index == WALLPAPER_ACCENT && wallpaper != null -> wallpaper
    else -> palette.getOrElse(index) { palette.first() }
}

// Croma de HSV (brillo por saturación): un color oscuro puede tener mucha saturación y casi nada de
// color, y al hacerlo legible saldría un pastel que el fondo no tiene.
private fun chroma(argb: Int): Float = hsvOf(argb).let { it.saturation * it.value }

private const val MIN_WALLPAPER_CHROMA = 0.08f
