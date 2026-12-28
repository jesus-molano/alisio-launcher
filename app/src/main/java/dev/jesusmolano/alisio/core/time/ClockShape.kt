package dev.jesusmolano.alisio.core.time

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** Puntos de cada trazo. Todas las cifras llevan los mismos: así una se transforma en otra punto a punto. */
const val STROKE_POINTS = 96

// Caja de una cifra en sus unidades: 60 de ancho por 100 de alto, apoyada en la línea.
private const val DIGIT_WIDTH = 60f
private const val DIGIT_HEIGHT = 100f
private const val DIGIT_GAP = 13f
private const val COLON_WIDTH = 14f
private const val COLON_LOW = 30f
private const val COLON_HIGH = 68f

// Los puntos de la hora, algo más gruesos que el trazo para que pesen lo mismo a la vista.
private const val COLON_DOT = 5f

/** Lo que mide cada renglón de la hora apilada frente a la hora en línea. */
const val STACKED_SCALE = 0.78f
private const val STACKED_LINE = 1.24f

// Cada cifra es una sola línea sin levantar el lápiz: es lo que permite escribirla y deshacerla.
private val DigitOutlines =
    listOf(
        "M30 100C12 100 4 78 4 50S12 0 30 0 56 22 56 50 48 100 30 100",
        "M10 22L34 0V100",
        "M5 27C5 10 15 0 30 0S55 10 55 27C55 50 18 74 4 100H60",
        "M6 16C11 5 20 0 30 0 46 0 54 11 54 24 54 39 43 46 27 46 46 46 58 56 58 72 58 90 46 100 30 100 17 100 9 95 4 86",
        "M60 70H4L46 0V100",
        "M52 0H14L10 44C16 38 23 36 31 36 48 36 58 50 58 67 58 88 46 100 30 100 17 100 9 95 4 86",
        "M46 2C18 14 4 42 4 66 4 88 14 100 30 100S56 86 56 68 46 40 31 40 6 50 4 66C4 88 14 100 30 100",
        "M4 0H56C40 28 30 54 30 100",
        "M30 100C46 100 56 88 56 73S46 46 30 46C16 46 8 36 8 23S16 0 30 0 52 10 52 23 44 46 30 46C14 46 4 58 4 73S14 100 30 100",
        "M56 32C56 50 46 61 30 61S4 50 4 31 14 0 30 0 56 12 56 32V100"
    )

// Las cifras que acaban de pie doblan hacia la línea cuando son la última: así la hora no se posa en
// el hilo, sale de ella. Las demás ya llegan a la línea en horizontal.
private val ExitOutlines =
    mapOf(
        1 to "M10 22L34 0V84C34 94 40 100 50 100",
        4 to "M60 70H4L46 0V84C46 94 52 100 62 100",
        7 to "M4 0H56C40 28 30 54 30 84C30 94 36 100 46 100",
        9 to "M56 32C56 50 46 61 30 61S4 50 4 31 14 0 30 0 56 12 56 32V84C56 94 62 100 72 100"
    )

// Por dónde deja la línea cada cifra: la x en su caja del punto del trazo del que sigue el hilo.
private val DigitExit = floatArrayOf(30f, 50f, 60f, 30f, 62f, 30f, 30f, 46f, 30f, 72f)

private val DigitPoints: List<FloatArray> by lazy { DigitOutlines.map(::strokePoints) }

private val LastDigitPoints: List<FloatArray> by lazy {
    DigitPoints.mapIndexed { digit, points -> ExitOutlines[digit]?.let(::strokePoints) ?: points }
}

// El punto de cada cifra final del que sigue el hilo; el último si pasa dos veces por él (0, 6 y 8).
private val ExitPoints: List<Int> by lazy {
    LastDigitPoints.mapIndexed { digit, points ->
        (0 until STROKE_POINTS).last {
            abs(points[it * 2] - DigitExit[digit]) < EXIT_MATCH && abs(points[it * 2 + 1] - DIGIT_HEIGHT) < EXIT_MATCH
        }
    }
}
private const val EXIT_MATCH = 0.01f

/** El sitio de la última cifra de los minutos, de la que sale el hilo. */
private const val LAST_DIGIT = "m0"

/**
 * Un trazo de la hora, ya colocado.
 *
 * @param id el sitio que ocupa, contado desde el final (la última cifra de los minutos es siempre la
 *   misma): con él se sabe qué trazo se transforma en cuál.
 * @param points [STROKE_POINTS] pares x, y. Un punto de la hora es un trazo con todos sus puntos iguales.
 * @param width el grosor.
 * @param drawn qué parte del trazo está escrita, de 0 a 1.
 */
class ClockStroke(val id: String, val points: FloatArray, val width: Float, val drawn: Float = 1f)

/**
 * La hora entera como trazos.
 *
 * @param baseline la altura de la línea en la que se apoya la última fila de cifras: por ahí sigue el hilo.
 * @param left dónde empieza la tinta y [width] lo que ocupa: la zona que se toca.
 * @param exit el punto de la última cifra del que sale el hilo, contado sobre su trazo. Con decimales a
 *   medio cambio: así, pase por la forma que pase, la línea nace siempre de la cifra.
 */
class ClockShape(
    val strokes: List<ClockStroke>,
    val baseline: Float,
    val left: Float,
    val width: Float,
    val exit: Float
) {
    private val last = strokes.firstOrNull { it.id == LAST_DIGIT }

    /** Dónde sale el hilo y con qué grosor: el del trazo que continúa. */
    val exitX: Float = last?.at(exit, 0) ?: (left + width)
    val exitY: Float = last?.at(exit, 1) ?: baseline
    val exitWidth: Float = last?.width ?: 0f

    /** En qué parte de [stroke], de 0 a 1, nace el hilo; `null` si no es la última cifra. */
    fun exitOf(stroke: ClockStroke): Float? = if (stroke === last) exit / (STROKE_POINTS - 1) else null

    private fun ClockStroke.at(point: Float, axis: Int): Float {
        val before = point.toInt().coerceIn(0, STROKE_POINTS - 1)
        val after = min(before + 1, STROKE_POINTS - 1)
        return mix(points[before * 2 + axis], points[after * 2 + axis], point - before)
    }
}

/** El tamaño de la hora apilada, sin componerla: decide si al lado cabe la información. */
class StackedClockSize(val width: Float, val baseline: Float)

/** Lo que ocupa la hora apilada con las medidas de [clockShape]; no depende de la hora que sea. */
fun stackedClockSize(height: Float, maxWidth: Float, widest: Float): StackedClockSize {
    val unit = digitUnit(height * STACKED_SCALE, rowWidth(2), maxWidth - widest)
    return StackedClockSize(rowWidth(2) * unit + widest, widest / 2 + DIGIT_HEIGHT * unit * (1 + STACKED_LINE))
}

private fun digitUnit(height: Float, template: Float, room: Float): Float =
    (min(height, room * DIGIT_HEIGHT / template) / DIGIT_HEIGHT).coerceAtLeast(0f)

/**
 * Coloca la hora. Las cifras tienen caja fija, y el alto se ajusta para que quepan siempre cuatro:
 * así pasar de 9:59 a 10:00 no cambia el tamaño.
 *
 * @param height alto de las cifras en línea; la apilada usa [STACKED_SCALE].
 * @param center si llega, la hora va centrada en esa x; si no, su tinta empieza en 0.
 */
fun clockShape(
    hour: String,
    minute: String,
    stacked: Boolean,
    height: Float,
    maxWidth: Float,
    hourWidth: Float,
    minuteWidth: Float,
    center: Float? = null
): ClockShape {
    val widest = maxOf(hourWidth, minuteWidth)
    val template = if (stacked) rowWidth(2) else rowWidth(2) + colonAdvance() + rowWidth(2)
    val wanted = if (stacked) height * STACKED_SCALE else height
    val unit = digitUnit(wanted, template, maxWidth - widest)
    val exit = minute.lastOrNull()?.digitToIntOrNull()?.let { ExitPoints[it] }?.toFloat() ?: 0f
    val top = widest / 2
    val hourInk = rowWidth(hour.length) * unit
    val minuteInk = rowWidth(minute.length) * unit
    val strokes = mutableListOf<ClockStroke>()

    fun row(text: String, name: Char, startX: Float, baseline: Float, width: Float) {
        text.forEachIndexed { index, char ->
            val digit = char.digitToIntOrNull() ?: return@forEachIndexed
            val x = startX + index * (DIGIT_WIDTH + DIGIT_GAP) * unit
            val id = "$name${text.length - 1 - index}"
            val points = (if (id == LAST_DIGIT) LastDigitPoints else DigitPoints)[digit]
            strokes += ClockStroke(id, points.placed(x, baseline, unit), width)
        }
    }

    if (stacked) {
        val hourBase = top + DIGIT_HEIGHT * unit
        val minuteBase = hourBase + DIGIT_HEIGHT * unit * STACKED_LINE
        val ink = maxOf(hourInk, minuteInk)
        row(hour, 'h', center?.minus(hourInk / 2) ?: (widest / 2), hourBase, hourWidth)
        row(minute, 'm', center?.minus(minuteInk / 2) ?: (widest / 2), minuteBase, minuteWidth)
        val left = center?.minus(ink / 2 + widest / 2) ?: 0f
        return ClockShape(strokes, minuteBase, left, ink + widest, exit)
    }
    val baseline = top + DIGIT_HEIGHT * unit
    val ink = hourInk + colonAdvance() * unit + minuteInk
    val start = center?.minus(ink / 2) ?: (widest / 2)
    row(hour, 'h', start, baseline, hourWidth)
    val dotX = start + hourInk + (DIGIT_GAP + COLON_WIDTH / 2) * unit
    val dot = widest + COLON_DOT * unit
    strokes += ClockStroke("dot-low", dotPoints(dotX, baseline - COLON_LOW * unit), dot)
    strokes += ClockStroke("dot-high", dotPoints(dotX, baseline - COLON_HIGH * unit), dot)
    row(minute, 'm', start + hourInk + colonAdvance() * unit, baseline, minuteWidth)
    return ClockShape(strokes, baseline, start - widest / 2, ink + widest, exit)
}

/**
 * La hora a medio camino entre [from] y [to]. Los trazos que siguen se transforman (forma, sitio,
 * tamaño y grosor a la vez), uno nuevo se escribe de principio a fin y uno que sobra se deshace; los
 * dos puntos, que no tienen recorrido, crecen o se encogen.
 */
fun blendClock(from: ClockShape, to: ClockShape, t: Float): ClockShape {
    if (t <= 0f) return from
    if (t >= 1f) return to
    val old = from.strokes.associateBy { it.id }
    val new = to.strokes.associateBy { it.id }
    val strokes =
        (old.keys + new.keys).map { id ->
            val a = old[id]
            val b = new[id]
            when {
                a != null && b != null ->
                    ClockStroke(
                        id,
                        FloatArray(a.points.size) { mix(a.points[it], b.points[it], t) },
                        mix(a.width, b.width, t),
                        mix(a.drawn, b.drawn, t)
                    )

                a != null -> a.fading(1f - t)

                else -> requireNotNull(b).fading(t)
            }
        }
    return ClockShape(
        strokes,
        mix(from.baseline, to.baseline, t),
        mix(from.left, to.left, t),
        mix(from.width, to.width, t),
        mix(from.exit, to.exit, t)
    )
}

private fun ClockStroke.fading(part: Float): ClockStroke = if (id.startsWith("dot")) {
    ClockStroke(id, points, width * part, drawn)
} else {
    ClockStroke(id, points, width, drawn * part)
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

private fun rowWidth(digits: Int): Float = (digits * (DIGIT_WIDTH + DIGIT_GAP) - DIGIT_GAP).coerceAtLeast(0f)

private fun colonAdvance() = COLON_WIDTH + 2 * DIGIT_GAP

private fun FloatArray.placed(x: Float, baseline: Float, unit: Float) = FloatArray(size) {
    if (it % 2 == 0) x + this[it] * unit else baseline + (this[it] - DIGIT_HEIGHT) * unit
}

private fun dotPoints(x: Float, y: Float) = FloatArray(STROKE_POINTS * 2) { if (it % 2 == 0) x else y }

private const val CURVE_STEPS = 24

/**
 * Reparte [STROKE_POINTS] puntos a la misma distancia sobre un trazo escrito con las órdenes M, L, H,
 * V, C y S de SVG. En cada unión de tramos cae siempre un punto: sin él, las esquinas del 4 o del 7
 * saldrían matadas.
 */
internal fun strokePoints(outline: String): FloatArray {
    val xs = mutableListOf<Float>()
    val ys = mutableListOf<Float>()
    val joints = mutableListOf<Int>()
    flatten(outline) { x, y, joint ->
        xs += x
        ys += y
        if (joint) joints += xs.lastIndex
    }
    val reached = FloatArray(xs.size)
    for (i in 1 until xs.size) reached[i] = reached[i - 1] + hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
    val total = reached.last()
    val at = FloatArray(STROKE_POINTS) { total * it / (STROKE_POINTS - 1) }
    joints.forEach { joint ->
        val nearest = at.indices.minBy { abs(at[it] - reached[joint]) }
        at[nearest] = reached[joint]
    }
    val points = FloatArray(STROKE_POINTS * 2)
    var piece = 1
    at.forEachIndexed { index, distance ->
        while (piece < reached.lastIndex && reached[piece] < distance) piece++
        val length = reached[piece] - reached[piece - 1]
        val t = if (length == 0f) 0f else ((distance - reached[piece - 1]) / length).coerceIn(0f, 1f)
        points[index * 2] = mix(xs[piece - 1], xs[piece], t)
        points[index * 2 + 1] = mix(ys[piece - 1], ys[piece], t)
    }
    return points
}

private val OutlineTokens = Regex("[A-Z]|-?\\d+(?:\\.\\d+)?")

private fun flatten(outline: String, add: (x: Float, y: Float, joint: Boolean) -> Unit) {
    val tokens = OutlineTokens.findAll(outline).map { it.value }.toList()
    var next = 0
    var command = 'M'
    var x = 0f
    var y = 0f
    // El segundo control de la última curva: S empieza con su reflejo.
    var controlX = 0f
    var controlY = 0f

    fun number() = tokens[next++].toFloat()

    fun curve(x1: Float, y1: Float, x2: Float, y2: Float, endX: Float, endY: Float) {
        for (step in 1..CURVE_STEPS) {
            val t = step / CURVE_STEPS.toFloat()
            val u = 1 - t
            add(
                u * u * u * x + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * endX,
                u * u * u * y + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * endY,
                step == CURVE_STEPS
            )
        }
        controlX = x2
        controlY = y2
        x = endX
        y = endY
    }
    while (next < tokens.size) {
        if (tokens[next][0].isLetter()) command = tokens[next++][0]
        when (command) {
            'C' -> curve(number(), number(), number(), number(), number(), number())

            'S' -> curve(2 * x - controlX, 2 * y - controlY, number(), number(), number(), number())

            else -> {
                if (command != 'V') x = number()
                if (command != 'H') y = number()
                add(x, y, true)
            }
        }
    }
}
