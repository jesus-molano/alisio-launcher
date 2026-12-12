package dev.jesusmolano.alisio.core.icons

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Cómo se dibujan, con un paquete de iconos elegido, las apps que el paquete no trae. [id] es lo
 * que se guarda.
 */
enum class PackFallback(val id: String) {
    /** Vestidas con el fondo, la máscara y la capa superior del paquete, si las trae. */
    PACK("pack"),

    /** A color con la forma elegida: lo de siempre. */
    ORIGINAL("original")
    ;

    companion object {
        /** Lo guardado puede faltar o venir de una versión anterior: lo que no se reconoce es [ORIGINAL]. */
        fun parse(id: String?): PackFallback = entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}

/**
 * Lo que un `appfilter.xml` dice para vestir las apps que no cubre, al estilo de ADW y Nova: dibujos
 * de fondo (`iconback`, uno o varios), la máscara que recorta el icono (`iconmask`), la capa que va
 * encima (`iconupon`) y a qué escala se encoge el icono original (`scale`).
 */
data class AppFilterTheme(
    val backs: List<String> = emptyList(),
    val mask: String? = null,
    val upon: String? = null,
    val scale: Float = 1f
) {
    /** Sin fondo, máscara ni capa superior no hay con qué vestir: la app sale como si no hubiera paquete. */
    val isEmpty: Boolean get() = backs.isEmpty() && mask == null && upon == null

    /**
     * El fondo para una actividad (`paquete/actividad`). Con varios, cada app se queda siempre con el
     * mismo, para que no cambie de una carga a otra.
     */
    fun backFor(component: String): String? =
        if (backs.isEmpty()) null else backs[abs(component.hashCode() % backs.size)]

    /**
     * Junta las etiquetas del appfilter según se leen. Vive aquí, sin el lector de XML de Android,
     * para poder probarlo.
     */
    class Builder {
        private val backs = ArrayList<String>()
        private var mask: String? = null
        private var upon: String? = null
        private var scale = 1f

        /** Una etiqueta del appfilter con sus atributos; las que no visten apps se ignoran. */
        fun tag(name: String, attributes: Map<String, String>) {
            when (name) {
                // Los paquetes numeran sus dibujos (img1, img2…) y se toman por ese número.
                "iconback" -> backs += imageAttributes(attributes)

                "iconmask" -> mask = mask ?: imageAttributes(attributes).firstOrNull()

                "iconupon" -> upon = upon ?: imageAttributes(attributes).firstOrNull()

                "scale" -> scale = packScale(attributes["factor"])
            }
        }

        fun build(): AppFilterTheme = AppFilterTheme(backs.distinct(), mask, upon, scale)

        private fun imageAttributes(attributes: Map<String, String>): List<String> = attributes
            .filterKeys { it.startsWith("img") }
            .entries
            .sortedBy { it.key.removePrefix("img").toIntOrNull() ?: Int.MAX_VALUE }
            .map { it.value }
            .filter { it.isNotBlank() }
    }
}

/**
 * El factor de `<scale factor="…"/>`. Un valor ilegible o absurdo deja el icono a su tamaño: un
 * paquete mal escrito no puede dejar el icono invisible ni desbordar el fondo.
 */
fun packScale(raw: String?): Float {
    val value = raw?.trim()?.toFloatOrNull() ?: return 1f
    return if (value.isFinite() && value > 0f && value <= MAX_PACK_SCALE) value else 1f
}

/** Margen por lado, en píxeles, para encoger a [scale] un icono de [sizePx] y dejarlo centrado. */
fun packInset(sizePx: Int, scale: Float): Int = ((sizePx - sizePx * scale) / 2f).roundToInt()

private const val MAX_PACK_SCALE = 1.5f
