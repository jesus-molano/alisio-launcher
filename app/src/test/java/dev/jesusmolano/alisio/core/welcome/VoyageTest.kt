package dev.jesusmolano.alisio.core.welcome

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoyageTest {
    private val voyage = Voyage()

    @Test
    fun `la linea no se corta en ningun punto`() {
        listOf(voyage.prologue, voyage.journey).forEach { stroke ->
            for (time in listOf(0f, 3f, 40f)) {
                for (i in 1 until stroke.size) {
                    val gap =
                        hypot(
                            stroke.xAt(i, time) - stroke.xAt(i - 1, time),
                            stroke.yAt(i, time) - stroke.yAt(i - 1, time)
                        )
                    assertTrue("salto de $gap en $i (x ${stroke.x[i]}) a los $time", gap < 6.5f)
                }
            }
        }
    }

    @Test
    fun `el prologo acaba donde sale la linea de la hora`() {
        assertEquals(voyage.journey.x.first(), voyage.prologue.x.last(), 0.01f)
        assertEquals(voyage.journey.y.first(), voyage.prologue.y.last(), 0.01f)
    }

    @Test
    fun `la camara solo avanza y para en cada paso`() {
        var before = Float.NEGATIVE_INFINITY
        for (i in -200..600) {
            val now = voyage.camera(i / 200f)
            assertTrue("retrocede en ${i / 200f}", now >= before - 0.001f)
            assertTrue("salta ${now - before} en ${i / 200f}", i == -200 || now - before < 8f)
            before = now
        }
    }

    @Test
    fun `de un paso a otro la punta de la linea se ve en todo momento`() {
        for (leg in 0 until Voyage.STEPS - 1) {
            for (i in 0..100) {
                val place = leg + i / 100f
                val tip = voyage.journey.x[voyage.journey.indexAt(voyage.pen(place))] - voyage.camera(place)
                // Al acabar una escena se asoma un poco por la derecha: el dibujo entero se queda un momento.
                assertTrue("en $place la punta va a $tip", tip in 20f..120f)
            }
        }
    }

    @Test
    fun `del nombre a la hora la linea sigue entera`() {
        val exit = 20f
        for (i in 0..100) {
            val seen = voyage.prologueAt(i / 100f - 1f, exit)
            assertTrue(seen.start <= voyage.prologue.length - (Voyage.JOIN - exit) + 0.01f)
            if (voyage.pen(i / 100f - 1f) > 0f) assertEquals(voyage.prologue.length, seen.endInclusive, 0.01f)
        }
        assertEquals(voyage.pen(0f), voyage.pen(-0.001f), 0.5f)
    }

    @Test
    fun `la camara casi no se mueve mientras se dibuja una escena`() {
        for (leg in 0 until Voyage.STEPS - 1) {
            assertTrue(voyage.camera(leg + 0.6f) - voyage.camera(leg + 0.2f) < 12f)
        }
    }

    @Test
    fun `la linea nunca retrocede`() {
        for (i in 1..900) assertTrue(voyage.pen(i / 300f) >= voyage.pen((i - 1) / 300f))
    }

    @Test
    fun `en cada paso su dibujo ya esta entero y el siguiente sin empezar`() {
        val drawn = (0 until Voyage.STEPS).map { step ->
            voyage.journeyFills.count {
                it.from <=
                    voyage.pen(step.toFloat())
            }
        }
        // La vela y las dos almohadillas; el sol y el ojo del candado; los dos cocos y la puerta.
        assertEquals(listOf(0, 3, 6, 9), drawn)
    }
}
