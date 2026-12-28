package dev.jesusmolano.alisio.core.welcome

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Cómo mueve el viento un punto: se aparta ([x], [y]) · sin(tiempo · [rate] + [phase]). Lo que comparte
 * [phase] se mueve de una pieza.
 */
data class Sway(val x: Float = 0f, val y: Float = 0f, val phase: Float = 0f, val rate: Float = 1f) {
    companion object {
        val Still = Sway()
    }
}

/**
 * Un [Sway] partido en seno y coseno. Así se puede promediar: entre dos fases que se llevan varias vueltas,
 * promediar la fase daría esas vueltas en un palmo y la línea saldría rizada.
 */
internal class Gust(val xSin: Float, val xCos: Float, val ySin: Float, val yCos: Float, val rate: Float) {
    val still: Boolean get() = xSin == 0f && xCos == 0f && ySin == 0f && yCos == 0f
}

private fun Sway.gust() = Gust(x * cos(phase), x * sin(phase), y * cos(phase), y * sin(phase), rate)

/**
 * Un trazo del viaje, ya suavizado: puntos seguidos en centésimas del ancho de la pantalla, con la y hacia
 * abajo y el suelo en 0.
 *
 * @property travelled lo andado hasta cada punto, con el viento en calma.
 */
class VoyageStroke internal constructor(
    val x: FloatArray,
    val y: FloatArray,
    val travelled: FloatArray,
    private val gusts: List<Gust>
) {
    val size: Int get() = x.size
    val length: Float get() = travelled.last()

    fun xAt(index: Int, time: Float): Float =
        x[index] + gusts[index].let { it.xSin * sin(time * it.rate) + it.xCos * cos(time * it.rate) }

    fun yAt(index: Int, time: Float): Float =
        y[index] + gusts[index].let { it.ySin * sin(time * it.rate) + it.yCos * cos(time * it.rate) }

    /** El primer punto al que se llega tras andar [distance]. */
    fun indexAt(distance: Float): Int {
        val found = travelled.binarySearch(distance)
        return (if (found >= 0) found else -found - 1).coerceIn(0, size - 1)
    }
}

/** Una mancha de color dentro del dibujo, que sale cuando la línea ha andado [from]. */
class VoyageFill(val from: Float, val shape: VoyageStroke)

/** Un trazo acabado, con sus manchas y lo andado en cada [VoyagePen.note]. */
class VoyageDrawing(val stroke: VoyageStroke, val fills: List<VoyageFill>, val notes: List<Float>)

/**
 * La mano que dibuja el viaje de la bienvenida sin levantar el lápiz. Las esquinas se redondean todas igual
 * al acabar ([stroke]), así que aquí se puede dibujar a pico.
 */
class VoyagePen(x: Float, y: Float) {
    private class Point(val x: Float, val y: Float, val gust: Gust) {
        constructor(x: Float, y: Float, sway: Sway) : this(x, y, sway.gust())
    }

    private val points = arrayListOf(Point(x, y, Sway.Still))
    private val fills = ArrayList<Pair<Int, List<Point>>>()
    private val notes = ArrayList<Int>()
    private var shiftX = 0f

    /** El viento de lo que se dibuje a partir de aquí, según dónde. */
    var wind: (x: Float, y: Float) -> Sway = { _, _ -> Sway.Still }

    /** Apunta por dónde va el lápiz: sale en [VoyageDrawing.notes]. */
    fun note() {
        notes += mark
    }

    /** Dónde está el lápiz, en el recorrido. Sirve para [fillFrom]. */
    val mark: Int get() = points.size - 1

    /** Lo siguiente se dibuja con su origen en [x]. */
    fun from(x: Float) {
        shiftX = x
    }

    private fun put(x: Float, y: Float) {
        points += Point(x + shiftX, y, wind(x, y))
    }

    fun line(vararg to: Float) {
        for (i in to.indices step 2) {
            val fromX = points.last().x - shiftX
            val fromY = points.last().y
            val steps = maxOf(1, hypot(to[i] - fromX, to[i + 1] - fromY).toInt())
            for (step in 1..steps) {
                val t = step / steps.toFloat()
                put(fromX + (to[i] - fromX) * t, fromY + (to[i + 1] - fromY) * t)
            }
        }
    }

    /**
     * Una curva que pasa por [through] (Catmull-Rom centrípeta: no hace bucles que no se pidan).
     *
     * @param before de dónde parece venir, para fijar cómo arranca; sin él, sigue recta.
     * @param after hacia dónde parece ir al acabar.
     */
    fun curve(vararg through: Float, before: Pair<Float, Float>? = null, after: Pair<Float, Float>? = null) {
        val stops = ArrayList<Pair<Float, Float>>()
        stops += (points.last().x - shiftX) to points.last().y
        for (i in through.indices step 2) stops += through[i] to through[i + 1]
        stops.add(0, before ?: mirror(stops[0], stops[1]))
        stops += after ?: mirror(stops[stops.lastIndex], stops[stops.lastIndex - 1])
        for (i in 1 until stops.size - 2) segment(stops[i - 1], stops[i], stops[i + 1], stops[i + 2])
    }

    private fun mirror(at: Pair<Float, Float>, next: Pair<Float, Float>) =
        (2 * at.first - next.first) to (2 * at.second - next.second)

    private fun segment(
        p0: Pair<Float, Float>,
        p1: Pair<Float, Float>,
        p2: Pair<Float, Float>,
        p3: Pair<Float, Float>
    ) {
        fun gap(a: Pair<Float, Float>, b: Pair<Float, Float>) =
            sqrt(hypot(a.first - b.first, a.second - b.second)).coerceAtLeast(1e-3f)
        val t1 = gap(p0, p1)
        val t2 = t1 + gap(p1, p2)
        val t3 = t2 + gap(p2, p3)
        val steps = maxOf(4, (hypot(p2.first - p1.first, p2.second - p1.second) / STEP).toInt())
        for (step in 1..steps) {
            val t = t1 + (t2 - t1) * step / steps
            fun axis(of: (Pair<Float, Float>) -> Float): Float {
                val a1 = ((t1 - t) * of(p0) + t * of(p1)) / t1
                val a2 = ((t2 - t) * of(p1) + (t - t1) * of(p2)) / (t2 - t1)
                val a3 = ((t3 - t) * of(p2) + (t - t2) * of(p3)) / (t3 - t2)
                val b1 = ((t2 - t) * a1 + t * a2) / t2
                val b2 = ((t3 - t) * a2 + (t - t1) * a3) / (t3 - t1)
                return ((t2 - t) * b1 + (t - t1) * b2) / (t2 - t1)
            }
            put(axis { it.first }, axis { it.second })
        }
    }

    /** Un arco en grados, con la y hacia abajo: crece en el sentido del reloj. [endRadius] lo hace espiral. */
    fun arc(cx: Float, cy: Float, radius: Float, from: Float, to: Float, endRadius: Float = radius) {
        val steps = maxOf(8, (abs(to - from) / ARC_STEP).toInt())
        for (step in 0..steps) {
            val t = step / steps.toFloat()
            val angle = (from + (to - from) * t) * PI.toFloat() / 180f
            val r = radius + (endRadius - radius) * t
            put(cx + r * cos(angle), cy + r * sin(angle))
        }
    }

    /** Un rizo de viento: llega llana a ([x], [y]), da una vuelta por arriba y sigue. */
    fun curl(x: Float, y: Float, radius: Float) {
        // Sigue hacia donde iba: si no, el rizo empezaría con un pico.
        val behind = points[(points.lastIndex - TANGENT).coerceAtLeast(0)]
        curve(x, y, before = (behind.x - shiftX) to behind.y, after = (x + radius) to y)
        arc(x, y - radius, radius, from = 90f, to = -270f)
    }

    /** Una mancha con lo dibujado desde [mark] y, si faltan para cerrarla, las esquinas de [corners]. */
    fun fillFrom(mark: Int, vararg corners: Float) {
        val outline = points.subList(mark, points.size).toMutableList()
        for (i in corners.indices step 2) {
            outline += Point(corners[i] + shiftX, corners[i + 1], wind(corners[i], corners[i + 1]))
        }
        fills += this.mark to outline
    }

    /** Una mancha suelta con estas esquinas. */
    fun fillOf(vararg corners: Float) {
        fills += mark to List(corners.size / 2) {
            val x = corners[it * 2]
            val y = corners[it * 2 + 1]
            Point(x + shiftX, y, wind(x, y))
        }
    }

    /** Una mancha redonda. */
    fun dot(cx: Float, cy: Float, radius: Float) {
        // Una pieza suelta se mueve entera, como su centro.
        val sway = wind(cx, cy)
        fills += mark to
            List(DOT_POINTS) {
                val angle = 2 * PI.toFloat() * it / DOT_POINTS
                Point(cx + shiftX + radius * cos(angle), cy + radius * sin(angle), sway)
            }
    }

    fun finish(): VoyageDrawing {
        val raw = measure(points)
        val stroke = soften(points, raw)
        // Al redondear, el recorrido encoge un poco: lo andado se pasa a la medida nueva.
        val scale = stroke.length / raw.last()
        return VoyageDrawing(
            stroke = stroke,
            fills = fills.map { (at, outline) -> VoyageFill(raw[at] * scale, strokeOf(outline)) },
            notes = notes.map { raw[it] * scale }
        )
    }

    private fun strokeOf(of: List<Point>) = VoyageStroke(
        x = FloatArray(of.size) { of[it].x },
        y = FloatArray(of.size) { of[it].y },
        travelled = measure(of),
        gusts = of.map { it.gust }
    )

    private fun measure(of: List<Point>): FloatArray {
        val out = FloatArray(of.size)
        for (i in 1 until of.size) out[i] = out[i - 1] + hypot(of[i].x - of[i - 1].x, of[i].y - of[i - 1].y)
        return out
    }

    /** Reparte los puntos por igual y los promedia con sus vecinos. */
    private fun soften(of: List<Point>, travelled: FloatArray): VoyageStroke {
        val count = (travelled.last() / STEP).roundToInt().coerceAtLeast(2)
        var j = 0
        val even =
            List(count + 1) { i ->
                val at = travelled.last() * i / count
                while (j < of.size - 2 && travelled[j + 1] < at) j++
                val span = (travelled[j + 1] - travelled[j]).coerceAtLeast(1e-4f)
                val t = ((at - travelled[j]) / span).coerceIn(0f, 1f)
                val a = of[j]
                val b = of[j + 1]
                Point(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, if (t < 0.5f) a.gust else b.gust)
            }
        val rates = rates(even)
        val shape = kernel(CORNER)
        val gust = kernel(GUST)
        return strokeOf(
            List(even.size) { i ->
                Point(
                    blend(even, i, shape) { it.x },
                    blend(even, i, shape) { it.y },
                    Gust(
                        blend(even, i, gust) { it.gust.xSin },
                        blend(even, i, gust) { it.gust.xCos },
                        blend(even, i, gust) { it.gust.ySin },
                        blend(even, i, gust) { it.gust.yCos },
                        rates[i]
                    )
                )
            }
        )
    }

    /**
     * El ritmo de cada punto. No se promedia: dos ritmos mezclados se separan sin fin con el tiempo. Donde
     * no sopla vale el del viento más cercano, que es el que le llega al promediar.
     */
    private fun rates(of: List<Point>): FloatArray {
        val out = FloatArray(of.size) { if (of[it].gust.still) Float.NaN else of[it].gust.rate }
        val near = IntArray(of.size) { Int.MAX_VALUE }
        fun sweep(indices: IntProgression) {
            var rate = 1f
            var away = of.size
            for (i in indices) {
                if (of[i].gust.still) {
                    away++
                } else {
                    rate = of[i].gust.rate
                    away = 0
                }
                if (away < near[i]) {
                    near[i] = away
                    out[i] = rate
                }
            }
        }
        sweep(of.indices)
        sweep(of.indices.reversed())
        return out
    }

    private fun kernel(spread: Float) = FloatArray((3 * spread / STEP).toInt() + 1) {
        exp(-(it * STEP / spread) * (it * STEP / spread) / 2)
    }

    private inline fun blend(of: List<Point>, at: Int, weights: FloatArray, value: (Point) -> Float): Float {
        val reach = minOf(weights.lastIndex, at, of.lastIndex - at)
        var sum = value(of[at]) * weights[0]
        var total = weights[0]
        for (k in 1..reach) {
            sum += (value(of[at - k]) + value(of[at + k])) * weights[k]
            total += 2 * weights[k]
        }
        return sum / total
    }

    private companion object {
        const val STEP = 0.5f
        const val ARC_STEP = 6f
        const val DOT_POINTS = 40

        // Cuántos puntos atrás se mira para saber hacia dónde iba la línea.
        const val TANGENT = 10

        // Lo que se redondea una esquina, y a lo largo de cuánto un movimiento pasa a otro.
        const val CORNER = 0.9f
        const val GUST = 1.2f
    }
}
