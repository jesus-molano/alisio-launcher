package dev.jesusmolano.alisio.core.dock

import dev.jesusmolano.alisio.core.icons.APP_ICON_DP
import dev.jesusmolano.alisio.core.icons.IconScale
import kotlin.math.floor

/** Cuántos huecos caben en la base de datos: el dock enseña de 0 a este número. */
const val MAX_DOCK_SLOTS = 8

/** Los huecos de siempre (docs/PLAN.md §3). */
const val DEFAULT_DOCK_SLOTS = 6

/**
 * Lo que mide un icono del dock con pocos huecos, y lo menos que puede medir con muchos. El máximo
 * es [APP_ICON_DP]: dock, Zonas y bitmaps salen del mismo lado y así casan.
 */
const val DOCK_ICON_MAX_DP = APP_ICON_DP
const val DOCK_ICON_MIN_DP = 36

/** Aire que cada hueco deja a los lados de su icono, para que el nombre respire. */
const val DOCK_ITEM_SPARE_DP = 8

// Con iconos mayores que los de serie cada hueco deja menos aire: así caben 6 huecos Grandes de
// verdad en el S26 en lugar de encogerse hasta casi el tamaño Normal.
private const val DOCK_ITEM_SPARE_LARGE_DP = 4

/** El aire de cada hueco con [scale]: [DOCK_ITEM_SPARE_DP] salvo con iconos mayores que los de serie. */
fun dockItemSpareDp(scale: IconScale): Int = if (scale.factor > 1f) DOCK_ITEM_SPARE_LARGE_DP else DOCK_ITEM_SPARE_DP

/** Lo que guarda la pantalla a cada lado del dock: el filo menos la mitad del aire de un hueco de serie. */
private const val DOCK_SIDE_DP = 24 - DOCK_ITEM_SPARE_DP / 2

/** Lo guardado, siempre dentro de lo que se puede enseñar. */
fun normalizeDockSlots(stored: Int?): Int = (stored ?: DEFAULT_DOCK_SLOTS).coerceIn(0, MAX_DOCK_SLOTS)

/**
 * El lado del icono para [count] huecos en una pantalla de [widthDp]: 52 dp mientras quepan con su
 * aire y, si no, el mayor número par que quepa (los iconos se dibujan nítidos en la rejilla de
 * 2 dp), sin bajar de [DOCK_ICON_MIN_DP]. En el S26 (412 dp) salen 52 con 6, 44 con 7 y 38 con 8.
 * Con otro tamaño de icono ([scale]) el máximo se escala; el mínimo solo baja (Compacto), nunca
 * sube: con Grande y 8 huecos en una pantalla estrecha un mínimo mayor sacaría el dock de la
 * pantalla. El aire de cada hueco es el de [dockItemSpareDp].
 */
fun dockIconSize(count: Int, widthDp: Float, scale: IconScale = IconScale.NORMAL): Int {
    val max = scale.sizeDp(DOCK_ICON_MAX_DP)
    if (count <= 0) return max
    val min = minOf(scale.sizeDp(DOCK_ICON_MIN_DP), DOCK_ICON_MIN_DP)
    // Compacto encoge lo que cabe con Normal: si solo bajara el máximo, con 7 u 8 huecos el ancho
    // manda y Compacto mediría lo mismo que Normal.
    if (scale.factor < 1f) return scale.sizeDp(dockIconSize(count, widthDp)).coerceIn(min, max)
    val room = (widthDp - 2 * DOCK_SIDE_DP) / count - dockItemSpareDp(scale)
    val even = (floor(room / 2f) * 2).toInt()
    return even.coerceIn(min, max)
}

/**
 * Si el dock enseña los nombres. Lo elegido manda; sin elegir, solo hasta seis huecos: con siete u
 * ocho el nombre no cabe bajo un icono más pequeño y se cortaría en casi todas las apps.
 */
fun dockLabelsShown(chosen: Boolean?, count: Int): Boolean = chosen ?: (count <= DEFAULT_DOCK_SLOTS)
