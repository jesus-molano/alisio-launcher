package dev.jesusmolano.alisio.core.icons

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Forma de los iconos de app, elegible en los ajustes de Alisio. [id] es lo que se guarda.
 *
 * La silueta se describe aquí con [PathOp] abstractas para que el recorte del bitmap
 * (`android.graphics.Path`) y la forma de Compose (`GenericShape`) salgan de la misma
 * geometría: si cada lado calculara la suya, el icono y su fondo o selección no casarían.
 */
enum class IconShape(val id: String) {
    /** Cuadrado redondeado: la forma de siempre de Alisio. */
    ROUNDED("rounded"),

    /** Superelipse (squircle): sin el salto de curvatura entre lado recto y esquina. */
    SOFT("soft"),

    /** Círculo; en un rectángulo no cuadrado, una píldora. */
    CIRCLE("circle")
    ;

    /**
     * Radio de esquina como fracción del lado corto. Sirve a quien solo sabe dibujar
     * rectángulos redondeados (bordes, sombras). En [SOFT] es una aproximación: la
     * superelipse no tiene un radio constante.
     */
    val cornerFraction: Float
        get() = when (this) {
            ROUNDED -> ROUNDED_CORNER_FRACTION
            SOFT -> SOFT_CORNER_FRACTION
            CIRCLE -> CIRCLE_CORNER_FRACTION
        }

    /**
     * Contorno cerrado de la forma inscrita en el rectángulo dado, en sentido horario
     * (con la y hacia abajo, como en Android). Todos los puntos, también los de control,
     * quedan dentro del rectángulo, así que el recorte nunca se sale del icono.
     */
    fun outline(width: Float, height: Float = width, left: Float = 0f, top: Float = 0f): List<PathOp> {
        require(width >= 0f && height >= 0f) { "Tamaño negativo: $width × $height" }
        return when (this) {
            ROUNDED, CIRCLE -> roundedRect(left, top, width, height, min(width, height) * cornerFraction)
            SOFT -> superellipse(left, top, width, height)
        }
    }

    /**
     * Si el punto (x, y) cae dentro de la forma inscrita en el rectángulo. Es la definición
     * exacta de la silueta, la misma que aproxima [outline]; sirve para comprobarla.
     */
    fun contains(x: Float, y: Float, width: Float, height: Float = width, left: Float = 0f, top: Float = 0f): Boolean {
        if (x < left || y < top || x > left + width || y > top + height) return false
        return when (this) {
            ROUNDED, CIRCLE -> {
                val radius = min(width, height) * cornerFraction
                // Distancia al rectángulo interior que queda al quitar el radio a cada lado.
                val dx = maxOf(left + radius - x, 0f, x - (left + width - radius))
                val dy = maxOf(top + radius - y, 0f, y - (top + height - radius))
                dx * dx + dy * dy <= radius * radius * (1f + EPSILON)
            }

            SOFT -> {
                if (width == 0f || height == 0f) return false
                val nx = abs((x - left) / width * 2f - 1f).toDouble()
                val ny = abs((y - top) / height * 2f - 1f).toDouble()
                nx.pow(SOFT_EXPONENT) + ny.pow(SOFT_EXPONENT) <= 1.0 + EPSILON
            }
        }
    }

    companion object {
        /** Lo guardado puede faltar o venir de una versión anterior: lo que no se reconoce es [ROUNDED]. */
        fun parse(id: String?): IconShape = entries.firstOrNull { it.id == id } ?: ROUNDED
    }
}

/** Orden de dibujo independiente de Android; quien la consume la traduce a su `Path`. */
sealed interface PathOp {
    data class MoveTo(val x: Float, val y: Float) : PathOp

    data class LineTo(val x: Float, val y: Float) : PathOp

    /** Curva de Bézier cúbica con dos puntos de control hasta (x, y). */
    data class CubicTo(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : PathOp

    data object Close : PathOp
}

/**
 * Rectángulo redondeado con cuartos de círculo hechos de cúbicas, como hace
 * `Path.addRoundRect`. Con el radio a la mitad del lado corto da el círculo o la píldora.
 */
private fun roundedRect(left: Float, top: Float, width: Float, height: Float, radius: Float): List<PathOp> {
    val right = left + width
    val bottom = top + height
    val r = radius.coerceIn(0f, min(width, height) / 2f)
    val k = r * BEZIER_CIRCLE
    val ops = mutableListOf<PathOp>(PathOp.MoveTo(left + r, top))
    // Con el radio a la mitad, los lados rectos miden cero: se omiten para no dejar segmentos vacíos.
    if (width > 2 * r) ops += PathOp.LineTo(right - r, top)
    ops += PathOp.CubicTo(right - r + k, top, right, top + r - k, right, top + r)
    if (height > 2 * r) ops += PathOp.LineTo(right, bottom - r)
    ops += PathOp.CubicTo(right, bottom - r + k, right - r + k, bottom, right - r, bottom)
    if (width > 2 * r) ops += PathOp.LineTo(left + r, bottom)
    ops += PathOp.CubicTo(left + r - k, bottom, left, bottom - r + k, left, bottom - r)
    if (height > 2 * r) ops += PathOp.LineTo(left, top + r)
    ops += PathOp.CubicTo(left, top + r - k, left + r - k, top, left + r, top)
    ops += PathOp.Close
    return ops
}

/**
 * Superelipse |x|^n + |y|^n = 1 muestreada en [SOFT_SEGMENTS] tramos rectos. El número es
 * múltiplo de 4 para que caigan puntos justo en los ejes y la forma sea simétrica.
 * Se reparte por ángulo polar, no por el parámetro clásico (|cos|^(2/n)): ese concentra
 * los puntos en las esquinas y deja tramos largos junto a los ejes.
 */
private fun superellipse(left: Float, top: Float, width: Float, height: Float): List<PathOp> {
    val cx = left + width / 2f
    val cy = top + height / 2f
    val ops = ArrayList<PathOp>(SOFT_SEGMENTS + 1)
    for (i in 0 until SOFT_SEGMENTS) {
        // Se empieza arriba (ángulo -90°) para que el contorno arranque como el redondeado.
        val angle = 2.0 * PI * i / SOFT_SEGMENTS - PI / 2.0
        val c = cos(angle)
        val s = sin(angle)
        // Distancia al borde en esa dirección: la r que cumple (r|cos|)^n + (r|sin|)^n = 1.
        val r = (abs(c).pow(SOFT_EXPONENT) + abs(s).pow(SOFT_EXPONENT)).pow(-1.0 / SOFT_EXPONENT)
        val x = cx + (width / 2f) * (r * c).toFloat()
        val y = cy + (height / 2f) * (r * s).toFloat()
        ops += if (i == 0) PathOp.MoveTo(x, y) else PathOp.LineTo(x, y)
    }
    ops += PathOp.Close
    return ops
}

/** El mismo radio que usa hoy el recorte fijo de `AppIcons` (`CORNER_FRACTION`). */
private const val ROUNDED_CORNER_FRACTION = 0.33f
private const val CIRCLE_CORNER_FRACTION = 0.5f
private const val SOFT_CORNER_FRACTION = 0.4f

/** Exponente de la superelipse: 4 da un squircle sin parecerse ni a un cuadrado ni a un círculo. */
private const val SOFT_EXPONENT = 4.0
private const val SOFT_SEGMENTS = 128

/** Distancia de los puntos de control que aproxima un cuarto de círculo con una cúbica: 4(√2 − 1)/3. */
private val BEZIER_CIRCLE = (4.0 * (sqrt(2.0) - 1.0) / 3.0).toFloat()

/** Margen para los errores de redondeo de Float al comprobar si un punto del borde está dentro. */
private const val EPSILON = 1e-4f
