package dev.jesusmolano.alisio.core.icons

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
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
 *
 * En un rectángulo no cuadrado hay dos reglas. Las formas de esquinas ([ROUNDED], [CIRCLE],
 * [SQUARE] y [TEARDROP]) miden sus radios con el lado corto y alargan los lados rectos: el
 * círculo se vuelve píldora. Las de contorno polar ([SOFT] y [COOKIE]) se estiran con el
 * rectángulo: la galleta se vuelve una elipse festoneada, con los lóbulos en los mismos ángulos.
 */
enum class IconShape(val id: String) {
    /** Cuadrado redondeado: la forma de siempre de Alisio. */
    ROUNDED("rounded"),

    /** Superelipse (squircle): sin el salto de curvatura entre lado recto y esquina. */
    SOFT("soft"),

    /** Círculo; en un rectángulo no cuadrado, una píldora. */
    CIRCLE("circle"),

    /** Cuadrado con las esquinas apenas redondeadas. */
    SQUARE("square"),

    /** Gota: tres esquinas de círculo y la de abajo a la derecha más cerrada. */
    TEARDROP("teardrop"),

    /** Galleta: círculo festoneado de [COOKIE_LOBES] lóbulos. */
    COOKIE("cookie")
    ;

    /**
     * Radio de esquina como fracción del lado corto. Sirve a quien solo sabe dibujar
     * rectángulos redondeados (bordes, sombras). En [SOFT], [TEARDROP] y [COOKIE] es una
     * aproximación: la superelipse y la galleta no tienen un radio constante, y la gota
     * devuelve el radio de sus tres esquinas grandes.
     */
    val cornerFraction: Float
        get() = when (this) {
            ROUNDED -> ROUNDED_CORNER_FRACTION
            SOFT -> SOFT_CORNER_FRACTION
            CIRCLE, TEARDROP, COOKIE -> CIRCLE_CORNER_FRACTION
            SQUARE -> SQUARE_CORNER_FRACTION
        }

    /**
     * Radios de las esquinas (arriba a la izquierda, arriba a la derecha, abajo a la derecha y
     * abajo a la izquierda) de las formas de esquinas, medidos con el lado corto.
     */
    private fun cornerRadii(width: Float, height: Float): Corners {
        val side = min(width, height)
        val radius = side * cornerFraction
        return if (this == TEARDROP) {
            Corners(radius, radius, side * TEARDROP_TIP_FRACTION, radius)
        } else {
            Corners(radius, radius, radius, radius)
        }
    }

    /**
     * Contorno cerrado de la forma inscrita en el rectángulo dado, en sentido horario
     * (con la y hacia abajo, como en Android). Todos los puntos, también los de control,
     * quedan dentro del rectángulo, así que el recorte nunca se sale del icono.
     */
    fun outline(width: Float, height: Float = width, left: Float = 0f, top: Float = 0f): List<PathOp> {
        require(width >= 0f && height >= 0f) { "Tamaño negativo: $width × $height" }
        return when (this) {
            ROUNDED, CIRCLE, SQUARE, TEARDROP -> roundedRect(left, top, width, height, cornerRadii(width, height))
            SOFT -> superellipse(left, top, width, height)
            COOKIE -> cookie(left, top, width, height)
        }
    }

    /**
     * Si el punto (x, y) cae dentro de la forma inscrita en el rectángulo. Es la definición
     * exacta de la silueta, la misma que aproxima [outline]; sirve para comprobarla.
     */
    fun contains(x: Float, y: Float, width: Float, height: Float = width, left: Float = 0f, top: Float = 0f): Boolean {
        if (x < left || y < top || x > left + width || y > top + height) return false
        return when (this) {
            ROUNDED, CIRCLE, SQUARE, TEARDROP -> {
                val corners = cornerRadii(width, height)
                val onLeft = x < left + width / 2f
                val onTop = y < top + height / 2f
                // Cada mitad del rectángulo solo puede caer en la esquina de su cuadrante: los
                // radios no pasan de la mitad del lado corto, así que las esquinas no se pisan.
                val radius = when {
                    onTop && onLeft -> corners.topLeft
                    onTop -> corners.topRight
                    onLeft -> corners.bottomLeft
                    else -> corners.bottomRight
                }.coerceIn(0f, min(width, height) / 2f)
                // Distancia al centro de esa esquina, o cero fuera de su recuadro.
                val dx = if (onLeft) maxOf(left + radius - x, 0f) else maxOf(x - (left + width - radius), 0f)
                val dy = if (onTop) maxOf(top + radius - y, 0f) else maxOf(y - (top + height - radius), 0f)
                dx * dx + dy * dy <= radius * radius * (1f + EPSILON)
            }

            SOFT -> {
                if (width == 0f || height == 0f) return false
                val nx = abs((x - left) / width * 2f - 1f).toDouble()
                val ny = abs((y - top) / height * 2f - 1f).toDouble()
                nx.pow(SOFT_EXPONENT) + ny.pow(SOFT_EXPONENT) <= 1.0 + EPSILON
            }

            COOKIE -> {
                if (width == 0f || height == 0f) return false
                val nx = ((x - left) / width * 2f - 1f).toDouble()
                val ny = ((y - top) / height * 2f - 1f).toDouble()
                hypot(nx, ny) <= cookieRadius(atan2(ny, nx)) * (1.0 + EPSILON)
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

/** Radios de las cuatro esquinas, en el sentido del contorno empezando arriba a la izquierda. */
private data class Corners(val topLeft: Float, val topRight: Float, val bottomRight: Float, val bottomLeft: Float)

/**
 * Rectángulo redondeado con cuartos de círculo hechos de cúbicas, como hace
 * `Path.addRoundRect`, con un radio por esquina. Con todos a la mitad del lado corto da el
 * círculo o la píldora.
 */
private fun roundedRect(left: Float, top: Float, width: Float, height: Float, corners: Corners): List<PathOp> {
    val right = left + width
    val bottom = top + height
    val half = min(width, height) / 2f
    val tl = corners.topLeft.coerceIn(0f, half)
    val tr = corners.topRight.coerceIn(0f, half)
    val br = corners.bottomRight.coerceIn(0f, half)
    val bl = corners.bottomLeft.coerceIn(0f, half)
    val ops = mutableListOf<PathOp>(PathOp.MoveTo(left + tl, top))
    // Si dos esquinas seguidas llenan el lado, ese lado recto mide cero: se omite para no dejar
    // segmentos vacíos.
    if (width > tl + tr) ops += PathOp.LineTo(right - tr, top)
    ops += PathOp.CubicTo(right - tr + tr * BEZIER_CIRCLE, top, right, top + tr - tr * BEZIER_CIRCLE, right, top + tr)
    if (height > tr + br) ops += PathOp.LineTo(right, bottom - br)
    ops +=
        PathOp.CubicTo(
            right,
            bottom - br + br * BEZIER_CIRCLE,
            right - br + br * BEZIER_CIRCLE,
            bottom,
            right - br,
            bottom
        )
    if (width > br + bl) ops += PathOp.LineTo(left + bl, bottom)
    ops +=
        PathOp.CubicTo(
            left + bl - bl * BEZIER_CIRCLE,
            bottom,
            left,
            bottom - bl + bl * BEZIER_CIRCLE,
            left,
            bottom - bl
        )
    if (height > bl + tl) ops += PathOp.LineTo(left, top + tl)
    ops += PathOp.CubicTo(left, top + tl - tl * BEZIER_CIRCLE, left + tl - tl * BEZIER_CIRCLE, top, left + tl, top)
    ops += PathOp.Close
    return ops
}

/**
 * Distancia del centro al borde de la galleta en el ángulo dado, con el radio exterior en 1.
 * Un coseno de [COOKIE_LOBES] periodos: con un número múltiplo de 4, los ángulos de los ejes
 * (arriba, derecha, abajo, izquierda) caen en la punta de un lóbulo y la forma toca los cuatro lados.
 */
private fun cookieRadius(angle: Double): Double = 1.0 - COOKIE_DEPTH * (1.0 - cos(COOKIE_LOBES * angle)) / 2.0

/**
 * Galleta muestreada en [COOKIE_SEGMENTS] tramos rectos, repartidos por ángulo polar como la
 * superelipse y empezando arriba, en la punta de un lóbulo.
 */
private fun cookie(left: Float, top: Float, width: Float, height: Float): List<PathOp> {
    val cx = left + width / 2f
    val cy = top + height / 2f
    val ops = ArrayList<PathOp>(COOKIE_SEGMENTS + 1)
    for (i in 0 until COOKIE_SEGMENTS) {
        val angle = 2.0 * PI * i / COOKIE_SEGMENTS - PI / 2.0
        val r = cookieRadius(angle)
        val x = cx + (width / 2f) * (r * cos(angle)).toFloat()
        val y = cy + (height / 2f) * (r * sin(angle)).toFloat()
        ops += if (i == 0) PathOp.MoveTo(x, y) else PathOp.LineTo(x, y)
    }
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
private const val SQUARE_CORNER_FRACTION = 0.12f

/**
 * Radio de la esquina cerrada de la gota, como fracción del lado corto: casi en punta, para que a
 * tamaño de icono se distinga de la redondeada.
 */
internal const val TEARDROP_TIP_FRACTION = 0.06f

/**
 * Lóbulos de la galleta: múltiplo de 4 para que toque los cuatro lados y sea simétrica. Con pocos
 * lóbulos hondos el festón se ve en un icono de 40 dp; con 12 finos parecía un círculo.
 */
internal const val COOKIE_LOBES = 8

/** Hondura de cada festón, como fracción del radio exterior. */
internal const val COOKIE_DEPTH = 0.16

/** Tramos de la galleta: 16 por lóbulo, múltiplo de 4 como en la superelipse. */
private const val COOKIE_SEGMENTS = COOKIE_LOBES * 16

/**
 * Exponente de la superelipse: 5 da un squircle de lados más rectos que la redondeada, sin llegar a
 * cuadrado; con 4 casi no se distinguía de ella.
 */
internal const val SOFT_EXPONENT = 5.0
private const val SOFT_SEGMENTS = 128

/** Distancia de los puntos de control que aproxima un cuarto de círculo con una cúbica: 4(√2 − 1)/3. */
private val BEZIER_CIRCLE = (4.0 * (sqrt(2.0) - 1.0) / 3.0).toFloat()

/** Margen para los errores de redondeo de Float al comprobar si un punto del borde está dentro. */
private const val EPSILON = 1e-4f
