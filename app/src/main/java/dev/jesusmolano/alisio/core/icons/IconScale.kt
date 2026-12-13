package dev.jesusmolano.alisio.core.icons

import kotlin.math.roundToInt

/** Lado de un icono de app con el tamaño de serie: el del dock con pocos huecos y el de Zonas. */
const val APP_ICON_DP = 52

/**
 * Tamaño de los iconos de app, elegible en los ajustes de Alisio. [id] es lo que se guarda y
 * [factor] multiplica cada lado de icono que depende de él (dock, Zonas y Trazo).
 */
enum class IconScale(val id: String, val factor: Float) {
    // 42 dp y 64 dp con el lado de serie: un salto que se ve, no un par de píxeles.
    COMPACT("compact", 0.80f),

    /** El tamaño de siempre. */
    NORMAL("normal", 1f),
    LARGE("large", 1.24f)
    ;

    /**
     * [baseDp] a esta escala, redondeado al par más cercano: los iconos se dibujan nítidos en la
     * rejilla de 2 dp (ver `dockIconSize`). A escala normal devuelve [baseDp] si ya es par.
     */
    fun sizeDp(baseDp: Int): Int = ((baseDp * factor) / 2f).roundToInt() * 2

    companion object {
        /** Lo guardado puede faltar o venir de una versión anterior: lo que no se reconoce es [NORMAL]. */
        fun parse(id: String?): IconScale = entries.firstOrNull { it.id == id } ?: NORMAL

        /** La escala más grande: lo elegido a mano se guarda a su lado para verse nítido con cualquiera. */
        val LARGEST: IconScale = entries.maxBy { it.factor }
    }
}
