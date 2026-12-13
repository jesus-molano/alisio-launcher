package dev.jesusmolano.alisio.core.scene

/** Cómo se pintan los iconos de app en la escena Noche (`Prefs.nightIcons`). */
enum class NightIcons(val id: String) {
    GRAY("gray"),
    DIM("dim"),
    COLOR("color");

    companion object {
        /** Sin valor (o uno desconocido), en grises: lo que hacía la Noche antes de poder elegirlo. */
        fun parse(id: String?): NightIcons = entries.firstOrNull { it.id == id } ?: GRAY
    }
}

/** Lo más que «Atenuar el Inicio» oscurece el fondo de noche, en %. */
const val NIGHT_DIM_MAX = 80

/** El paso del deslizador de «Atenuar el Inicio», en %. */
const val NIGHT_DIM_STEP = 10

/** Un valor guardado de «Atenuar el Inicio» dentro de 0…[NIGHT_DIM_MAX]; sin valor, 0 (no atenúa). */
fun normalizeNightDim(percent: Int?): Int = (percent ?: 0).coerceIn(0, NIGHT_DIM_MAX)

/**
 * El aspecto del Inicio en la escena Noche, tal como lo eligió el dueño en Escenas › Noche.
 *
 * @param softAccent si el acento pasa al tono de la noche apagado (`calmAccent`).
 * @param dimPercent cuánto se oscurece el fondo de pantalla del Inicio, de 0 a [NIGHT_DIM_MAX].
 * @param hideDots si el dock y Zonas dejan de enseñar los puntos de no leído.
 */
data class NightLook(
    val icons: NightIcons = NightIcons.GRAY,
    val softAccent: Boolean = true,
    val dimPercent: Int = 0,
    val hideDots: Boolean = false
) {
    /** [dimPercent] como alfa del velo de noche, de 0 a 1. */
    val dim: Float get() = normalizeNightDim(dimPercent) / 100f
}

// Pesos de luminancia de Rec. 709: los mismos que `ColorMatrix.setToSaturation` de Compose, para que
// «En grises» se vea igual que el filtro de saturación 0 de antes.
private const val LUMA_R = 0.213f
private const val LUMA_G = 0.715f
private const val LUMA_B = 0.072f

// «Tenues»: conservan algo de color para reconocerlos, pero sin el brillo de día. Lo bastante lejos de
// «A color» y de «En grises» para que las tres teselas se distingan a simple vista.
private const val DIM_SATURATION = 0.3f
private const val DIM_BRIGHTNESS = 0.55f

/**
 * La matriz de color 4×5 (por filas, la de `ColorMatrix`) que aplica [icons] a un icono; `null` si
 * va a color sin filtro. Es lógica pura para poder probarla; `AppIcon` la convierte en el filtro.
 */
fun nightIconMatrix(icons: NightIcons): FloatArray? = when (icons) {
    NightIcons.GRAY -> saturationMatrix(0f, 1f)
    NightIcons.DIM -> saturationMatrix(DIM_SATURATION, DIM_BRIGHTNESS)
    NightIcons.COLOR -> null
}

/** Mezcla cada canal con la luminancia ([saturation] 1 lo deja igual) y lo escala por [brightness]. */
internal fun saturationMatrix(saturation: Float, brightness: Float): FloatArray {
    val gray = 1f - saturation
    val r = LUMA_R * gray
    val g = LUMA_G * gray
    val b = LUMA_B * gray
    return floatArrayOf(
        (r + saturation) * brightness, g * brightness, b * brightness, 0f, 0f,
        r * brightness, (g + saturation) * brightness, b * brightness, 0f, 0f,
        r * brightness, g * brightness, (b + saturation) * brightness, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )
}

/** Lo que cambia la escena Noche, para contarlo en su hoja y en el secundario de su interruptor. */
enum class NightEffect {
    GRAY_ICONS,
    DIM_ICONS,
    SOFT_ACCENT,
    DIM_HOME,
    NO_DOTS,
    HIDDEN_ISLANDS,
    NIGHT_DOCK,
    NEXT_ALARM,
    CHARGE,
    FAVORITE_MESSAGES,
    DO_NOT_DISTURB
}

/**
 * Lo que la Noche hace además del aspecto (Escenas › Noche), para contarlo con [nightEffects].
 *
 * @param favoriteMessages si la placa de respuesta solo enseña mensajes de favoritas.
 * @param doNotDisturb si la Noche enciende «No molestar» al entrar.
 */
data class NightExtras(
    val dock: Boolean = false,
    val alarm: Boolean = false,
    val charge: Boolean = false,
    val favoriteMessages: Boolean = false,
    val doNotDisturb: Boolean = false
)

/**
 * Los efectos de [look] y de [extras], en el orden en que se cuentan. [hiddenIslands] es si hay
 * alguna isla elegida para ocultarse de noche. Una lista vacía: la Noche no cambia nada.
 */
fun nightEffects(look: NightLook, hiddenIslands: Boolean, extras: NightExtras = NightExtras()): List<NightEffect> =
    buildList {
        when (look.icons) {
            NightIcons.GRAY -> add(NightEffect.GRAY_ICONS)
            NightIcons.DIM -> add(NightEffect.DIM_ICONS)
            NightIcons.COLOR -> Unit
        }
        if (look.softAccent) add(NightEffect.SOFT_ACCENT)
        if (look.dim > 0f) add(NightEffect.DIM_HOME)
        if (look.hideDots) add(NightEffect.NO_DOTS)
        if (hiddenIslands) add(NightEffect.HIDDEN_ISLANDS)
        if (extras.dock) add(NightEffect.NIGHT_DOCK)
        if (extras.alarm) add(NightEffect.NEXT_ALARM)
        if (extras.charge) add(NightEffect.CHARGE)
        if (extras.favoriteMessages) add(NightEffect.FAVORITE_MESSAGES)
        if (extras.doNotDisturb) add(NightEffect.DO_NOT_DISTURB)
    }

/**
 * Une [items] como una enumeración: «a», «a y b», «a, b y c». [and] es la conjunción con sus espacios
 * (« y », " and "): va entre los dos últimos y el resto lleva [comma].
 */
fun joinAsList(items: List<String>, and: String, comma: String = ", "): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(comma) + and + items.last()
}
