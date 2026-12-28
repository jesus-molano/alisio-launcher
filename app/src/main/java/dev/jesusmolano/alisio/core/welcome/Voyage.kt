package dev.jesusmolano.alisio.core.welcome

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

/**
 * El viaje de la bienvenida. El alisio es el viento que llevaba a los barcos, y aquí es la línea del Inicio:
 * escribe el nombre, da la hora y va de un paso al siguiente cruzando el mar, unas montañas y una palmera
 * hasta llegar a casa. Es un solo trazo en un mundo alargado que pasa por delante de la pantalla.
 *
 * El sitio se mide en pasos: 0 es el primero de la bienvenida, 1 el segundo… y -1, el nombre antes de
 * empezar. Entre dos está la escena que los une.
 *
 * Todo en centésimas del ancho de la pantalla, con el suelo en y = 0.
 */
class Voyage {
    /** Del nombre a la hora: pasa bajo las cifras y acaba donde empieza [journey]. */
    val prologue: VoyageStroke
    val prologueFills: List<VoyageFill>

    /** De la hora a casa. Empieza en [JOIN]: hasta ahí llega la línea que sale de la última cifra. */
    val journey: VoyageStroke
    val journeyFills: List<VoyageFill>

    /** Lo andado de [prologue] al acabar de escribir el nombre. */
    val named: Float

    // Dónde empieza cada paso en el mundo.
    private val pages = FloatArray(STEPS)
    private val entryPen: Timeline
    private val entryTail: Timeline
    private val entryCamera: Timeline
    private val pens: List<Timeline>
    private val cameras: List<Timeline>

    init {
        val first = VoyagePen(-8f, 1f)
        first.drawName()
        first.note()
        pages[0] = NAME_WIDTH + FIRST_GUST
        first.wind = ::breeze
        first.curl(NAME_WIDTH + 26f, -4f, 9f)
        first.wind = { _, _ -> Sway.Still }
        first.curve(pages[0] - 14f, 1f, pages[0] + 6f, 0f)
        first.line(pages[0] + JOIN, 0f)
        first.finish().let {
            prologue = it.stroke
            prologueFills = it.fills
            named = it.notes.first()
        }

        entryTail = Timeline(floatArrayOf(ENTRY_LEAVES, 0.5f, ENTRY_SEEN), floatArrayOf(0f, named, prologue.length))
        entryCamera = Timeline(floatArrayOf(0f, ENTRY_SEEN), floatArrayOf(NAME_LEFT, pages[0]))

        val pen = VoyagePen(pages[0] + JOIN, 0f)
        pen.line(pages[0] + OUT, 0f)
        var at = pages[0] + OUT
        val films = listOf<Pair<Float, VoyagePen.() -> Unit>>(
            120f to { drawBoat() },
            136f to { drawHills() },
            124f to { drawPalm() }
        )
        val steps = listOf<VoyagePen.() -> Unit>({ drawHeadphones() }, { drawPadlock() }, { drawHouse() })
        val views = FloatArray(films.size)
        // En cada tramo se apunta dónde acaba un paso, dónde empieza y acaba la escena y dónde empieza el siguiente.
        films.forEachIndexed { index, (width, film) ->
            pen.note()
            pen.from(0f)
            pen.wind = ::breeze
            pen.curve(at + 6f, 0f, at + GAP, 0f)
            at += GAP
            pen.from(at)
            pen.note()
            pen.film()
            pen.note()
            views[index] = at + (width - 100f) / 2
            at += width
            pen.from(0f)
            pen.wind = ::breeze
            if (index != 1) pen.curl(at + 15f, -1f, 6f)
            pen.curve(at + REST, 0f)
            at += REST
            pages[index + 1] = at
            pen.note()
            pen.from(at)
            pen.wind = { _, _ -> Sway.Still }
            steps[index](pen)
            at += OUT
        }
        val drawn = pen.finish()
        journey = drawn.stroke
        journeyFills = drawn.fills
        entryPen = Timeline(
            floatArrayOf(0f, ENTRY_DRAWN),
            floatArrayOf(named, prologue.length + drawn.notes.first())
        )
        pens = List(STEPS - 1) { leg ->
            val (from, filmStart, filmTo, next) = drawn.notes.subList(leg * 4, leg * 4 + 4)
            // La punta va por delante de la cámara: cuando esta llega a la escena, ya ha entrado en ella.
            var entered = journey.indexAt(filmStart)
            while (journey.x[entered] < views[leg] + ENTER) entered++
            val filmFrom = journey.travelled[entered]
            val rest = drawn.notes.getOrElse(leg * 4 + 4) { journey.length }
            Timeline(floatArrayOf(0f, FILM_FROM, FILM_TO, NEXT, 1f), floatArrayOf(from, filmFrom, filmTo, next, rest))
        }
        // La cámara llega a la escena, casi se para mientras se dibuja y sigue.
        cameras = List(STEPS - 1) { leg ->
            Timeline(
                floatArrayOf(0f, FILM_FROM, FILM_TO, ARRIVED),
                floatArrayOf(pages[leg], views[leg] - DRIFT, views[leg] + DRIFT, pages[leg + 1])
            )
        }
    }

    /** El borde izquierdo del primer paso en el mundo. */
    val start: Float get() = pages[0]

    /**
     * El tramo de [prologue] que se ve de camino al primer paso, con [place] de -1 a 0. La línea se borra
     * por detrás hasta [exit], de donde sale de la hora, a contar desde el borde izquierdo del primer paso.
     */
    fun prologueAt(place: Float, exit: Float): ClosedFloatingPointRange<Float> {
        val kept = (JOIN - exit).coerceAtLeast(0f) / prologue.length
        return entryTail[place + 1f] * (1f - kept)..minOf(entryPen[place + 1f], prologue.length)
    }

    /** Lo andado de [journey] con la bienvenida en [place]. */
    fun pen(place: Float): Float =
        if (place < 0f) (entryPen[place + 1f] - prologue.length).coerceAtLeast(0f) else pens.on(place)

    /** El borde izquierdo de la pantalla en el mundo, con la bienvenida en [place]. */
    fun camera(place: Float): Float = if (place < 0f) entryCamera[place + 1f] else cameras.on(place)

    private fun List<Timeline>.on(place: Float): Float {
        val leg = place.toInt().coerceIn(0, lastIndex)
        return this[leg][place - leg]
    }

    companion object {
        /** Los pasos de la bienvenida. */
        const val STEPS = 4

        /** Dónde se une con la línea que sale de la hora, desde el borde izquierdo del primer paso. */
        const val JOIN = 86f

        // El nombre va centrado en la pantalla.
        private const val NAME_LEFT = -9f
        private const val NAME_WIDTH = 108f
        private const val FIRST_GUST = 70f

        // Dónde acaba el dibujo de un paso: algo fuera de la pantalla.
        private const val OUT = 108f
        private const val GAP = 14f
        private const val REST = 32f

        // La entrada: cuándo empieza a borrarse el nombre, cuándo llega la línea a la hora y cuándo se para todo.
        private const val ENTRY_LEAVES = 0.1f
        private const val ENTRY_DRAWN = 0.8f
        private const val ENTRY_SEEN = 0.9f

        // El reparto de un tramo: la escena se lleva la mitad. La cámara llega al paso antes de que se acabe
        // de dibujar.
        private const val FILM_FROM = 0.18f
        private const val FILM_TO = 0.65f
        private const val NEXT = 0.77f
        private const val ARRIVED = 0.92f

        // Por dónde de la pantalla va la punta al llegar la cámara a una escena.
        private const val ENTER = 24f

        // Lo que la cámara se mueve a cada lado mientras se dibuja la escena.
        private const val DRIFT = 5f

        fun ease(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    }
}

private const val SEA = 0.42f

/** El mar: la ola corre con el viento. Como todo él va con el mismo ritmo, un barco encima sube y baja con ella. */
private fun sea(height: Float) = { x: Float, _: Float -> Sway(y = height, phase = -x * SEA) }

private fun breeze(x: Float, y: Float) = Sway(y = 0.7f, phase = -x * 0.06f - y * 0.02f)

private fun VoyagePen.drawName() {
    curve(
        2f, 0f, 8f, -9f, 13f, -22f, 15.4f, -26f, 17f, -22f, 18f, -10f, 18.6f, -2f, 16.8f, -.2f, 12.6f, -3f,
        8.4f, -7.6f, 8.6f, -10.2f, 12f, -10.2f, 18f, -7.8f, 23f, -7.6f
    )
    curve(28f, -13f, 31.6f, -22f, 30.4f, -26f, 28f, -23f, 27.2f, -12f, 27.6f, -3f, 29.8f, 0f, 33f, -3f, 36.4f, -11f)
    curve(35.8f, -4f, 37.8f, 0f, 41f, -2.6f, 47f, -12.6f)
    dot(37.4f, -16.2f, 1.4f)
    curve(49.4f, -6.4f, 48.4f, -1.2f, 44.6f, -.3f, 43.6f, -1.8f, 47.6f, -.3f, 52.6f, -2.6f, 56.4f, -11f)
    curve(55.8f, -4f, 57.8f, 0f, 61f, -2.4f, 64.4f, -8.4f, 68f, -11f)
    dot(57.6f, -16.2f, 1.4f)
    curve(
        64.4f, -8.6f, 63.4f, -4f, 66.8f, 0f, 71.6f, -2.6f, 72.4f, -7.4f, 69.2f, -11f, 68.2f, -8.8f, 73f, -7.6f,
        82f, -10f, 95f, -5f, 108f, -2f
    )
}

private fun VoyagePen.drawBoat() {
    wind = sea(1.6f)
    line(30f, 0f)
    // El casco y las velas cabecean de una pieza, con la ola que tienen debajo.
    wind = { _, _ -> Sway(y = 1.3f, phase = -57f * SEA) }
    curve(34f, -2f, 37f, -8.5f, after = 38f to -13f)
    curve(43f, -1.8f, 51f, 1.2f, 62f, 1.2f, 72f, -2f, 79f, -9.5f, before = 34f to -14f)
    line(57f, -8.5f, 39.5f, -13f)
    val jib = mark
    curve(48f, -26f, 57f, -49f, before = 36f to -6f, after = 64f to -70f)
    fillFrom(jib, 57f, -13.5f, 57f, -8.5f)
    curve(71f, -35f, 81f, -14.5f, before = 52f to -54f, after = 82f to -6f)
    line(57f, -13.5f, 57f, -8.5f, 79f, -9.5f)
    curve(81f, -3f, 86f, 0f, before = 78f to -14f)
    wind = sea(1.6f)
    line(120f, 0f)
}

private fun VoyagePen.drawHills() {
    wind = { _, _ -> Sway.Still }
    curve(10f, -3f, 24f, -25f, after = 28f to -34f)
    line(36f, -13f, 44f, -22f, 48f, -19f, 60f, -44f, 68f, -30f, 72f, -33f, 80f, -20f)
    curve(90f, -22f, 100f, -37f, before = 76f to -26f, after = 112f to -37f)
    arc(100f, -49f, 12f, from = 90f, to = -270f)
    dot(100f, -49f, 8f)
    curve(112f, -32f, 122f, -6f, 136f, 0f)
}

private fun VoyagePen.drawPalm() {
    val crownX = 66f
    val crownY = -43f
    wind = sea(1.4f)
    line(18f, 0f)
    // El tronco se dobla más cuanto más arriba; las hojas, además, suben y bajan por la punta.
    val trunk = { _: Float, y: Float -> Sway(x = 1.7f * (y / crownY) * (y / crownY)) }
    wind = trunk
    curve(30f, -4f, 42f, -7f)
    curve(49f, -20f, 56f, -32f, crownX, crownY, before = 38f to -4f)
    wind = { x, y ->
        val out = hypot(x - crownX, y - crownY) / 36f
        Sway(x = 1.7f + 0.8f * out, y = 1.9f * out)
    }
    for (leaf in PALM_LEAVES) leaf(crownX, crownY, leaf)
    wind = trunk
    curve(59f, -30f, 53f, -19f, 48.5f, -7.5f)
    curve(60f, -6.5f, 74f, -2f, 80f, 0f)
    dot(64f, -39.5f, 2f)
    dot(68.8f, -39.8f, 2f)
    wind = sea(1.4f)
    line(124f, 0f)
}

/** Una hoja: hasta la punta por arriba y de vuelta por debajo. [of]: punta y lo que se comba cada lado. */
private fun VoyagePen.leaf(crownX: Float, crownY: Float, of: FloatArray) {
    val (tipX, tipY, over, under) = of
    val dx = tipX - crownX
    val dy = tipY - crownY
    // Perpendicular a la hoja, siempre hacia arriba.
    val side = if (dx > 0) 1f else -1f
    val middleX = (crownX + tipX) / 2
    val middleY = (crownY + tipY) / 2
    curve(middleX + side * dy * over, middleY - side * dx * over, tipX, tipY)
    curve(middleX + side * dy * under, middleY - side * dx * under, crownX, crownY)
}

private val PALM_LEAVES =
    listOf(
        floatArrayOf(43f, -40f, .34f, .14f),
        floatArrayOf(48f, -57f, .30f, .10f),
        floatArrayOf(68f, -68f, .16f, -.04f),
        floatArrayOf(88f, -63f, .24f, .06f),
        floatArrayOf(101f, -49f, .34f, .12f),
        floatArrayOf(97f, -32f, .42f, .2f)
    )

/** Tus apps y tu música: unos auriculares que se mueven con lo que suena. */
private fun VoyagePen.drawHeadphones() {
    val beat = 2.6f
    line(3f, 0f)
    wind = { x, _ ->
        val t = (x - 3f) / 18f
        Sway(y = 9f * sin(PI.toFloat() * t.coerceIn(0f, 1f)), phase = -2 * PI.toFloat() * 3 * t, rate = beat)
    }
    line(21f, 0f)
    wind = { _, _ -> Sway(y = 0.7f, rate = beat) }
    curve(25f, -.6f, 30f, -2f, after = 34f to -2f)
    earCup(30f)
    // De la primera almohadilla a la diadema, repasando su lado de fuera.
    arc(30f, -7f, 5.5f, from = 90f, to = 180f)
    line(24.5f, -19f)
    arc(30f, -19f, 5.5f, from = 180f, to = 225f)
    arc(50f, -23f, 24f, from = 180f, to = 360f)
    arc(70f, -19f, 5.5f, from = -45f, to = 0f)
    line(75.5f, -7f)
    arc(70f, -7f, 5.5f, from = 0f, to = 90f)
    earCup(70f)
    wind = { _, _ -> Sway.Still }
    curve(78f, -.4f, 88f, 0f, 108f, 0f, before = 66f to -2f)
}

/** Una almohadilla, dando la vuelta entera desde abajo. */
private fun VoyagePen.earCup(x: Float) {
    val start = mark
    arc(x, -7f, 5.5f, from = 90f, to = 180f)
    line(x - 5.5f, -19f)
    arc(x, -19f, 5.5f, from = 180f, to = 360f)
    line(x + 5.5f, -7f)
    arc(x, -7f, 5.5f, from = 0f, to = 90f)
    fillFrom(start)
}

/** Los permisos: un candado. */
private fun VoyagePen.drawPadlock() {
    line(36f, 0f)
    arc(36f, -4f, 4f, from = 90f, to = 180f)
    line(32f, -20f)
    arc(36f, -20f, 4f, from = 180f, to = 270f)
    line(39f, -24f, 39f, -31f)
    arc(50f, -31f, 11f, from = 180f, to = 360f)
    line(61f, -24f, 56f, -24f, 56f, -31f)
    arc(50f, -31f, 6f, from = 0f, to = -180f)
    line(44f, -24f, 64f, -24f)
    arc(64f, -20f, 4f, from = -90f, to = 0f)
    line(68f, -4f)
    arc(64f, -4f, 4f, from = 0f, to = 90f)
    line(35f, 0f)
    dot(50f, -14.2f, 3.1f)
    fillOf(48.9f, -13f, 51.1f, -13f, 52f, -6.5f, 48f, -6.5f)
    line(108f, 0f)
}

/** El Inicio: la casa, con la luz de la puerta encendida. */
private fun VoyagePen.drawHouse() {
    line(
        32f, 0f, 32f, -19f, 25f, -17f, 51f, -39f, 60f, -31.4f, 60f, -39f, 66f, -39f, 66f, -26.3f, 77f, -17f,
        70f, -19f, 70f, 0f, 58f, 0f, 58f, -11f
    )
    val door = mark
    arc(52.5f, -11f, 5.5f, from = 0f, to = -180f)
    line(47f, 0f)
    fillFrom(door, 58f, 0f)
    line(70f, 0f, 108f, 0f)
}
