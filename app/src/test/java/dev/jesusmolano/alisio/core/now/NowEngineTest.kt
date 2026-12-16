package dev.jesusmolano.alisio.core.now

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NowEngineTest {
    private val zone = ZoneOffset.UTC

    // Miércoles 11 de noviembre de 2026, 09:00.
    private val now = at(2026, 11, 11, 9, 0)
    private val hour = 60L * 60 * 1000

    // El coche, conectado hace un minuto.
    private val justConnected = ConnectedAudio("Coche", now - 60_000, car = true)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).toInstant(zone).toEpochMilli()

    private fun input(
        apps: List<NowApp> = listOf(NowApp("gym", 0), NowApp("news", 0), NowApp("music", 0)),
        openings: Map<String, List<Long>> = emptyMap(),
        dockKeys: Set<String> = emptySet(),
        bluetooth: ConnectedAudio? = null,
        bluetoothOpenings: Map<String, Map<String, Int>> = emptyMap(),
        feedback: Map<Pair<NowRule, String>, NowFeedback> = emptyMap(),
        seenAt: Map<String, Long> = emptyMap(),
        inUse: Set<String> = emptySet(),
        playerShown: Boolean = false,
        playedAt: Map<String, Long> = emptyMap()
    ) = NowInput(
        now,
        zone,
        apps,
        openings,
        dockKeys,
        bluetooth,
        bluetoothOpenings,
        feedback,
        seenAt = seenAt,
        inUse = inUse,
        playerShown = playerShown,
        playedAt = playedAt
    )

    /** Aperturas a las 09:10 en los laborables anteriores que se indiquen (1 = ayer laborable). */
    private fun weekdayMornings(vararg daysAgo: Int): List<Long> = daysAgo.map { at(2026, 11, 11 - it, 9, 10) }

    @Test
    fun `sin datos no sugiere nada`() {
        assertNull(suggest(input()))
    }

    @Test
    fun `con la costumbre horaria apagada no sugiere apps por hora`() {
        val openings = mapOf("gym" to weekdayMornings(1, 2, 5))
        assertNull(suggest(input(openings = openings).copy(habitEnabled = false)))
    }

    @Test
    fun `una version nueva de menos de un dia se sugiere con su hora`() {
        val updated = now - 2 * hour
        val apps = listOf(NowApp("gym", updated), NowApp("news", now - 30 * hour))
        assertEquals(NowSuggestion(NowRule.NEW_VERSION, "gym", since = updated), suggest(input(apps = apps)))
    }

    @Test
    fun `entre dos versiones nuevas gana la mas reciente`() {
        val apps = listOf(NowApp("gym", now - 5 * hour), NowApp("news", now - hour))
        assertEquals("news", suggest(input(apps = apps))?.appKey)
    }

    @Test
    fun `una version nueva ya abierta deja de sugerirse`() {
        val updated = now - 2 * hour
        val apps = listOf(NowApp("gym", updated))
        assertNull(suggest(input(apps = apps, openings = mapOf("gym" to listOf(updated + hour)))))
        // Haberla abierto antes de actualizar no cuenta.
        assertEquals("gym", suggest(input(apps = apps, openings = mapOf("gym" to listOf(updated - hour))))?.appKey)
    }

    @Test
    fun `con un dispositivo conectado gana la app que mas se abre con el`() {
        val cases = mapOf("Coche" to mapOf("music" to 5, "news" to 3, "gym" to 2), "Cascos" to mapOf("gym" to 9))
        val suggestion = suggest(input(bluetooth = justConnected, bluetoothOpenings = cases))
        assertEquals(NowSuggestion(NowRule.BLUETOOTH, "music", device = "Coche", evidence = 5), suggestion)
    }

    @Test
    fun `menos de tres casos con el dispositivo no bastan`() {
        assertNull(suggest(input(bluetooth = justConnected, bluetoothOpenings = mapOf("Coche" to mapOf("music" to 2)))))
    }

    @Test
    fun `pasado un rato desde la conexion el dispositivo deja de sugerir y pasa la costumbre`() {
        val cases = mapOf("Coche" to mapOf("music" to 5))
        val habit = mapOf("gym" to weekdayMornings(1, 2, 5))
        val lastMinute = ConnectedAudio("Coche", now - BLUETOOTH_SUGGEST_MILLIS + 1, car = true)
        assertEquals(
            "music",
            suggest(input(openings = habit, bluetooth = lastMinute, bluetoothOpenings = cases))?.appKey
        )
        val longAgo = ConnectedAudio("Coche", now - BLUETOOTH_SUGGEST_MILLIS, car = true)
        assertEquals(
            NowSuggestion(NowRule.HABIT, "gym", evidence = 3),
            suggest(input(openings = habit, bluetooth = longAgo, bluetoothOpenings = cases))
        )
    }

    @Test
    fun `la app ya abierta en esta conexion deja paso a la siguiente`() {
        val cases = mapOf("Coche" to mapOf("music" to 5, "news" to 3))
        val opened = mapOf("music" to listOf(justConnected.since + 1000))
        assertEquals(
            "news",
            suggest(input(openings = opened, bluetooth = justConnected, bluetoothOpenings = cases))?.appKey
        )
        // Haberla abierto antes de conectar no cuenta.
        val before = mapOf("music" to listOf(justConnected.since - hour))
        assertEquals(
            "music",
            suggest(input(openings = before, bluetooth = justConnected, bluetoothOpenings = cases))?.appKey
        )
    }

    @Test
    fun `una app abierta a esta hora tres laborables de los ultimos cinco se sugiere`() {
        // Hoy es miércoles: los cinco laborables anteriores son martes, lunes, viernes, jueves y miércoles.
        val openings = mapOf("gym" to weekdayMornings(1, 2, 5))
        assertEquals(NowSuggestion(NowRule.HABIT, "gym", evidence = 3), suggest(input(openings = openings)))
    }

    @Test
    fun `version nueva solo para las apps elegidas`() {
        val apps = listOf(NowApp("gym", now - hour), NowApp("news", now - 2 * hour))
        val dev = NowInput(now, zone, apps, emptyMap(), emptySet(), newVersionKeys = setOf("news"))
        assertEquals("news", suggest(dev)?.appKey)
        val none = NowInput(now, zone, apps, emptyMap(), emptySet(), newVersionKeys = emptySet())
        assertNull(suggest(none))
    }

    @Test
    fun `lo abierto fuera de Alisio cuenta como visto`() {
        val updated = now - 2 * hour
        val apps = listOf(NowApp("gym", updated))
        val seen = NowInput(now, zone, apps, emptyMap(), emptySet(), seenAt = mapOf("gym" to updated + 60_000))
        assertNull(suggest(seen))
        // La costumbre tampoco propone lo que ya se ha usado hoy desde recientes.
        val habit = mapOf("gym" to weekdayMornings(1, 2, 5))
        val today = NowInput(now, zone, apps, habit, emptySet(), seenAt = mapOf("gym" to now - 30 * 60_000))
        assertNull(suggest(today))
    }

    @Test
    fun `olvidar una costumbre deja fuera lo anterior y se vuelve a aprender`() {
        val openings = mapOf("gym" to weekdayMornings(1, 2, 5))
        val forgotten = mapOf((NowRule.HABIT to "gym") to at(2026, 11, 9, 0, 0))
        assertNull(suggest(input(openings = openings).copyForgotten(forgotten)))
        // Tres mañanas nuevas después de olvidarla vuelven a hacerla costumbre.
        val again = mapOf("gym" to weekdayMornings(1, 2, 5) + at(2026, 11, 9, 9, 0))
        val forgotLong = mapOf((NowRule.HABIT to "gym") to at(2026, 11, 4, 12, 0))
        assertEquals("gym", suggest(input(openings = again).copyForgotten(forgotLong))?.appKey)
    }

    @Test
    fun `las reglas se guardan por un id estable`() {
        assertEquals(NowRule.NEW_VERSION, NowRule.parse("new-version"))
        assertEquals(NowRule.HABIT, NowRule.parse("habit"))
        assertNull(NowRule.parse("HABIT"))
    }

    private fun NowInput.copyForgotten(forgotten: Map<Pair<NowRule, String>, Long>) =
        NowInput(now, zone, apps, openings, dockKeys, bluetooth, bluetoothOpenings, feedback, forgotten = forgotten)

    @Test
    fun `el fin de semana no cuenta para un laborable`() {
        // Sábado 7 y domingo 8 no son días como hoy; solo queda el martes.
        val openings = mapOf("gym" to listOf(at(2026, 11, 7, 9, 0), at(2026, 11, 8, 9, 0), at(2026, 11, 10, 9, 0)))
        assertNull(suggest(input(openings = openings)))
    }

    @Test
    fun `dos dias, otra hora, ya abierta hoy o en el dock no se sugieren`() {
        assertNull(suggest(input(openings = mapOf("gym" to weekdayMornings(1, 2)))))
        val evenings = listOf(1, 2, 5).map { at(2026, 11, 11 - it, 18, 0) }
        assertNull(suggest(input(openings = mapOf("gym" to evenings))))
        val openedToday = weekdayMornings(1, 2, 5) + at(2026, 11, 11, 7, 0)
        assertNull(suggest(input(openings = mapOf("gym" to openedToday))))
        assertNull(suggest(input(openings = mapOf("gym" to weekdayMornings(1, 2, 5)), dockKeys = setOf("gym"))))
    }

    @Test
    fun `varias aperturas el mismo dia cuentan como un dia`() {
        val sameDay = listOf(at(2026, 11, 10, 8, 50), at(2026, 11, 10, 9, 5), at(2026, 11, 10, 9, 20))
        assertNull(suggest(input(openings = mapOf("gym" to sameDay))))
    }

    @Test
    fun `las reglas van por prioridad`() {
        val everything =
            input(
                apps = listOf(NowApp("gym", now - hour), NowApp("news", 0), NowApp("music", 0)),
                openings = mapOf("news" to weekdayMornings(1, 2, 5)),
                bluetooth = justConnected,
                bluetoothOpenings = mapOf("Coche" to mapOf("music" to 4))
            )
        assertEquals(NowRule.NEW_VERSION, suggest(everything)?.rule)
    }

    @Test
    fun `descartar una version nueva la oculta hasta la siguiente y deja pasar a la regla siguiente`() {
        val openings = mapOf("news" to weekdayMornings(1, 2, 5))
        val apps = listOf(NowApp("gym", now - 5 * hour), NowApp("news", 0))
        // Vista esta versión hace tres horas: no vuelve.
        val seen = mapOf((NowRule.NEW_VERSION to "gym") to NowFeedback(0, now - 3 * hour))
        assertEquals("news", suggest(input(apps = apps, openings = openings, feedback = seen))?.appKey)
        // Descartada la versión anterior: esta es otra vez.
        val before = mapOf((NowRule.NEW_VERSION to "gym") to NowFeedback(0, now - 7 * hour))
        assertEquals("gym", suggest(input(apps = apps, openings = openings, feedback = before))?.appKey)
    }

    @Test
    fun `la X de la costumbre solo dura esta vez y nunca silencia`() {
        val openings = mapOf("gym" to weekdayMornings(1, 2, 5))
        val now30 = mapOf((NowRule.HABIT to "gym") to NowFeedback(0, now - hour / 2))
        assertNull(suggest(input(openings = openings, feedback = now30)))
        // Al día siguiente, a la misma hora, vuelve aunque se haya descartado muchas veces.
        val yesterday = mapOf((NowRule.HABIT to "gym") to NowFeedback(2, now - 24 * hour))
        assertEquals("gym", suggest(input(openings = openings, feedback = yesterday))?.appKey)
    }

    @Test
    fun `no volver a sugerirla la silencia para siempre`() {
        val openings = mapOf("gym" to weekdayMornings(1, 2, 5))
        val silenced = mapOf((NowRule.HABIT to "gym") to NowFeedback(SILENCED_DISMISSALS, now - 100 * hour))
        assertNull(suggest(input(openings = openings, feedback = silenced)))
    }

    @Test
    fun `una app desinstalada no se sugiere`() {
        val openings = mapOf("borrada" to weekdayMornings(1, 2, 5))
        assertNull(suggest(input(openings = openings)))
        assertNull(
            suggest(input(bluetooth = justConnected, bluetoothOpenings = mapOf("Coche" to mapOf("borrada" to 9))))
        )
    }

    @Test
    fun `la app que suena no se sugiere por costumbre y pasa la siguiente`() {
        // «gym» es la costumbre más fuerte (4 días); si suena, sale «news» con sus 3 días.
        val openings = mapOf("gym" to weekdayMornings(1, 2, 5, 6), "news" to weekdayMornings(1, 2, 5))
        assertEquals("gym", suggest(input(openings = openings))?.appKey)
        assertEquals(
            NowSuggestion(NowRule.HABIT, "news", evidence = 3),
            suggest(input(openings = openings, inUse = setOf("gym")))
        )
    }

    @Test
    fun `la app en pausa en el reproductor no se sugiere`() {
        val openings = mapOf("music" to weekdayMornings(1, 2, 5))
        assertNull(suggest(input(openings = openings, inUse = setOf("music"), playerShown = true)))
    }

    @Test
    fun `si la unica candidata esta tapada el hueco queda vacio`() {
        // «news» tiene solo dos días: no llega al mínimo por estar tapada la otra.
        val openings = mapOf("gym" to weekdayMornings(1, 2, 5), "news" to weekdayMornings(1, 2))
        assertNull(suggest(input(openings = openings, inUse = setOf("gym"))))
    }

    @Test
    fun `bluetooth no sugiere la app que el coche ya ha puesto`() {
        val cases = mapOf("Coche" to mapOf("music" to 5, "news" to 3))
        assertEquals(
            "news",
            suggest(input(bluetooth = justConnected, bluetoothOpenings = cases, inUse = setOf("music")))?.appKey
        )
        // Puesta y parada ya en esta conexión, tampoco: ha sonado después de conectar.
        val playedAt = mapOf("music" to justConnected.since + 10_000)
        val stopped = input(bluetooth = justConnected, bluetoothOpenings = cases, playedAt = playedAt)
        assertEquals("news", suggest(stopped)?.appKey)
    }

    @Test
    fun `una app abierta antes y sin reproductor se sigue sugiriendo`() {
        // Stremio vista ayer por el sistema y ahora en segundo plano, sin sesión a la vista ni sonando:
        // el reproductor enseña otra app, y eso no la tapa.
        val openings = mapOf("gym" to weekdayMornings(1, 2, 5))
        val seenAt = mapOf("gym" to now - 24 * hour)
        val apart = input(openings = openings, seenAt = seenAt, inUse = setOf("news"), playerShown = true)
        assertEquals("gym", suggest(apart)?.appKey)
    }

    @Test
    fun `lo que sono hace un momento no se sugiere tras apartar el reproductor`() {
        val openings = mapOf("music" to weekdayMornings(1, 2, 5))
        val justStopped = input(openings = openings, playedAt = mapOf("music" to now - 5 * 60_000))
        assertNull(suggest(justStopped))
        // Lo que sonó ayer no cuenta como usado hoy.
        val yesterday = input(openings = openings, playedAt = mapOf("music" to now - 24 * hour))
        assertEquals("music", suggest(yesterday)?.appKey)
    }

    @Test
    fun `una version nueva que ya suena no se avisa y pasa la siguiente`() {
        // «gym» es la más reciente; si suena, se avisa de «news».
        val apps = listOf(NowApp("gym", now - hour), NowApp("news", now - 3 * hour))
        assertEquals("gym", suggest(input(apps = apps))?.appKey)
        assertEquals("news", suggest(input(apps = apps, inUse = setOf("gym")))?.appKey)
    }

    @Test
    fun `pasada la medianoche no se sugiere lo abierto un rato antes`() {
        // Jueves 12 a las 00:10; las aperturas son a las 23:50 de los laborables anteriores.
        val midnight = at(2026, 11, 12, 0, 10)
        val lateNights = listOf(11, 10, 9, 6).map { at(2026, 11, it, 23, 50) }
        val apps = listOf(NowApp("gym", 0))
        assertNull(suggest(NowInput(midnight, zone, apps, mapOf("gym" to lateNights), emptySet())))
        // Sin la apertura de anoche sí toca: tres noches de las últimas cinco.
        val earlier = lateNights.drop(1)
        assertEquals("gym", suggest(NowInput(midnight, zone, apps, mapOf("gym" to earlier), emptySet()))?.appKey)
    }

    @Test
    fun `descartar la costumbre de una app la oculta tambien por bluetooth`() {
        val cases = mapOf("Coche" to mapOf("music" to 5, "news" to 3))
        val dismissed = mapOf((NowRule.HABIT to "music") to NowFeedback(1, now - hour / 2))
        // Sale la siguiente app del coche, no la misma que se acaba de quitar.
        val suggestion = suggest(input(bluetooth = justConnected, bluetoothOpenings = cases, feedback = dismissed))
        assertEquals("news", suggestion?.appKey)
    }

    @Test
    fun `la bluetooth se retira al pasar su ventana`() {
        val shown = input(bluetooth = justConnected, bluetoothOpenings = mapOf("Coche" to mapOf("music" to 5)))
        val suggestion = suggest(shown)!!
        assertTrue(stillSuggested(shown, suggestion, now + 5 * 60_000))
        assertFalse(stillSuggested(shown, suggestion, justConnected.since + BLUETOOTH_SUGGEST_MILLIS))
    }

    @Test
    fun `la costumbre se retira al salir de su franja`() {
        val shown = input(openings = mapOf("gym" to weekdayMornings(1, 2, 5)))
        val suggestion = suggest(shown)!!
        // Las aperturas son a las 09:10: a las 09:40 aún vale, a las 09:41 ya no.
        assertTrue(stillSuggested(shown, suggestion, now + 40 * 60_000))
        assertFalse(stillSuggested(shown, suggestion, now + 41 * 60_000))
    }

    @Test
    fun `el tic no cambia una placa por otra`() {
        // Pasada la ventana del coche saldría la costumbre de «news»: el tic retira, no la pone.
        val shown =
            input(
                openings = mapOf("news" to weekdayMornings(1, 2, 5)),
                bluetooth = justConnected,
                bluetoothOpenings = mapOf("Coche" to mapOf("music" to 5))
            )
        val suggestion = suggest(shown)!!
        assertEquals(NowRule.BLUETOOTH, suggestion.rule)
        assertFalse(stillSuggested(shown, suggestion, justConnected.since + BLUETOOTH_SUGGEST_MILLIS))
        // Una hora anterior a la del cálculo no retira nada (el tic aún no ha corrido).
        assertTrue(stillSuggested(shown, suggestion, 0))
    }

    @Test
    fun `una X con otra regla oculta la misma app solo una hora`() {
        val cases = mapOf("Coche" to mapOf("music" to 5, "news" to 3))
        val older = mapOf((NowRule.HABIT to "music") to NowFeedback(1, now - hour))
        val suggestion = suggest(input(bluetooth = justConnected, bluetoothOpenings = cases, feedback = older))
        assertEquals("music", suggestion?.appKey)
    }

    @Test
    fun `la X de bluetooth dura esta conexion`() {
        val cases = mapOf("Coche" to mapOf("music" to 5))
        val thisDrive = mapOf((NowRule.BLUETOOTH to "music") to NowFeedback(0, justConnected.since + 1))
        assertNull(
            suggest(input(bluetooth = justConnected, bluetoothOpenings = cases, feedback = thisDrive))?.takeIf {
                it.rule == NowRule.BLUETOOTH
            }
        )
        val lastDrive = mapOf((NowRule.BLUETOOTH to "music") to NowFeedback(0, justConnected.since - 2 * hour))
        val again = suggest(input(bluetooth = justConnected, bluetoothOpenings = cases, feedback = lastDrive))
        assertEquals(NowRule.BLUETOOTH, again?.rule)
    }
}
