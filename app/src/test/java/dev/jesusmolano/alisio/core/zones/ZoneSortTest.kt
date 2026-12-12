package dev.jesusmolano.alisio.core.zones

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoneSortTest {
    private fun app(name: String, packageName: String = "pkg.${name.lowercase()}") =
        ZoneApp("$packageName/.Main#0", name, packageName)

    private val revolut = app("Revolut")
    private val termux = app("Termux")
    private val booking = app("Booking")
    private val airbnb = app("Airbnb")
    private val skyscanner = app("Skyscanner")
    private val claude = app("Claude")
    private val settings = app("Ajustes", "com.android.settings")
    private val bank = app("Banco")
    private val secret = app("Secreto")

    private val money = CustomZone(7, "Dinero")
    private val islands = sortIslands(listOf(money), "Dev")

    private fun input(assignments: Map<String, ZoneId> = emptyMap(), apps: List<ZoneApp>? = null) = ZoneInput(
        apps = apps ?: listOf(revolut, termux, booking, airbnb, skyscanner, claude, settings, bank),
        dockApps = listOf(claude.key),
        stacks = listOf(ZoneStack(5, "Pila", listOf(bank.key))),
        custom = listOf(money),
        assignments = assignments,
        systemPackages = setOf(settings.packageName)
    )

    private fun candidate(app: ZoneApp, current: ZoneId = ZoneId.Rest, manual: Boolean = false) =
        SortCandidate(app, current, manual)

    private val batch = listOf(candidate(revolut), candidate(termux), candidate(booking))

    // Candidatas

    @Test
    fun `solo entran las de Resto sin asignacion, sin dock, pilas ni Sistema`() {
        val keys = sortCandidates(input()).map { it.app.label }
        assertEquals(listOf("Airbnb", "Booking", "Revolut", "Skyscanner", "Termux"), keys)
    }

    @Test
    fun `las ocultas nunca entran, aunque Zonas las tuviera`() {
        val withSecret = input(apps = listOf(revolut, secret))
        val keys = sortCandidates(withSecret, includeManual = true, hidden = setOf(secret.key)).map { it.app }
        assertEquals(listOf(revolut), keys)
    }

    @Test
    fun `las asignadas a mano solo entran con includeManual y marcadas como manuales`() {
        val assigned = input(mapOf(termux.key to ZoneId.Dev))
        assertFalse(sortCandidates(assigned).any { it.app == termux })
        val manual = sortCandidates(assigned, includeManual = true).first { it.app == termux }
        assertTrue(manual.manual)
        assertEquals(ZoneId.Dev, manual.current)
    }

    @Test
    fun `una app de Sistema llevada a mano a otra isla no entra nunca`() {
        val assigned = input(mapOf(settings.key to ZoneId.Dev))
        assertFalse(sortCandidates(assigned, includeManual = true).any { it.app == settings })
    }

    // Lotes

    @Test
    fun `los lotes respetan el tope de apps y no dejan ninguno vacio`() {
        val many = (1..95).map { candidate(app("App$it")) }
        val batches = zoneBatches(many, maxApps = 40)
        assertEquals(listOf(40, 40, 15), batches.map { it.size })
        assertEquals(many, batches.flatten())
    }

    @Test
    fun `los lotes respetan el tope de caracteres`() {
        val long = (1..10).map { candidate(app("App$it", "com.example.a.very.long.package.name$it")) }
        val batches = zoneBatches(long, maxApps = 40, maxChars = 120)
        assertTrue(batches.size > 1)
        assertEquals(long, batches.flatten())
    }

    @Test
    fun `sin candidatas no hay lotes`() {
        assertTrue(zoneBatches(emptyList()).isEmpty())
    }

    // Fase 1: colocar

    @Test
    fun `el prompt de colocar numera islas y apps y no pide islas nuevas`() {
        val prompt = zonePlacePrompt(batch, islands)
        assertTrue(prompt.contains("1 Dev\n2 Dinero\n"))
        assertTrue(prompt.contains("\n1 Revolut (pkg.revolut)"))
        assertTrue(prompt.contains("\n3 Booking (pkg.booking)"))
        assertFalse(prompt.contains("new"))
    }

    @Test
    fun `el prompt de colocar lleva ejemplos de cada isla y nunca ocultas`() {
        val zones =
            listOf(
                Zone(ZoneId.Dev, null, listOf(termux, secret, claude, skyscanner, airbnb)),
                Zone(ZoneId.Custom(7), "Dinero", listOf(revolut))
            )
        val withExamples = sortIslands(listOf(money), "Dev", zones, hidden = setOf(secret.key))
        val prompt = zonePlacePrompt(batch, withExamples)
        assertTrue(prompt.contains("1 Dev (Termux, Claude, Skyscanner)\n"))
        assertTrue(prompt.contains("2 Dinero (Revolut)\n"))
        assertFalse(prompt.contains("Secreto"))
    }

    @Test
    fun `la fase de colocar solo acepta islas existentes y menos`() {
        val raw = "1=new:Viajes\n2=1\n3=-\n1=2"
        val result = parsePlacement(raw, batch, islands)
        assertEquals(
            mapOf(termux.key to ZoneTarget.Existing(ZoneId.Dev), revolut.key to ZoneTarget.Existing(ZoneId.Custom(7))),
            result.moves
        )
        assertEquals(setOf(termux.key, revolut.key), result.placed)
    }

    @Test
    fun `lee islas existentes y descarta lineas basura`() {
        val raw = "Sure! Here you go:\n1=2\n2 = 1\nnot a line\n3=-"
        val result = parsePlacement(raw, batch, islands)
        assertEquals(
            mapOf(revolut.key to ZoneTarget.Existing(ZoneId.Custom(7)), termux.key to ZoneTarget.Existing(ZoneId.Dev)),
            result.moves
        )
        assertFalse(booking.key in result.placed)
    }

    @Test
    fun `un numero repetido se queda con el primero`() {
        val result = parsePlacement("1=2\n1=1", batch, islands)
        assertEquals(ZoneTarget.Existing(ZoneId.Custom(7)), result.moves[revolut.key])
    }

    @Test
    fun `numeros fuera del lote o de las islas se ignoran`() {
        val result = parsePlacement("0=1\n4=1\n1=9\n2=0", batch, islands)
        assertTrue(result.moves.isEmpty())
        assertTrue(result.placed.isEmpty())
    }

    @Test
    fun `una app que ya esta en la isla propuesta no se mueve pero queda colocada`() {
        val inDev = listOf(candidate(termux, ZoneId.Dev, manual = true))
        val result = parsePlacement("1=1", inDev, islands)
        assertTrue(result.moves.isEmpty())
        assertEquals(setOf(termux.key), result.placed)
    }

    @Test
    fun `una salida vacia no propone nada`() {
        assertTrue(parsePlacement("", batch, islands).moves.isEmpty())
        assertTrue(parseZoneGroups("", batch, islands).moves.isEmpty())
    }

    // Fase 2: islas nuevas

    private val travelBatch = listOf(candidate(booking), candidate(airbnb), candidate(skyscanner), candidate(revolut))

    @Test
    fun `el prompt de islas nuevas pide nombres en el idioma del sistema`() {
        val prompt = zoneGroupPrompt(travelBatch, islands, emptyList(), "es")
        assertTrue(prompt.contains("do not create them again: Dev, Dinero."))
        assertTrue(prompt.contains("code 'es'"))
        assertTrue(prompt.contains("\n3 Skyscanner (pkg.skyscanner)"))
    }

    @Test
    fun `con el tope de nombres alcanzado el prompt ya no pide nombres nuevos`() {
        val prompt = zoneGroupPrompt(travelBatch, islands, listOf("Viajes", "Juegos"), "es", maxNames = 2)
        assertTrue(prompt.contains("Viajes, Juegos"))
        assertFalse(prompt.contains("code 'es'"))
    }

    @Test
    fun `lee grupos Nombre n n n y descarta basura`() {
        val raw = "Here are the groups:\n- **Viajes**: 1, 2 3\nnot a line\n4=1\n7: 1, 2"
        val result = parseZoneGroups(raw, travelBatch, islands)
        assertEquals(listOf("Viajes"), result.newNames)
        assertEquals(
            mapOf(
                booking.key to ZoneTarget.New("Viajes"),
                airbnb.key to ZoneTarget.New("Viajes"),
                skyscanner.key to ZoneTarget.New("Viajes")
            ),
            result.moves
        )
    }

    @Test
    fun `un nombre sin letras o numeros fuera del lote se ignoran`() {
        val result = parseZoneGroups("--: 1, 2, 3\nViajes: 0, 9", travelBatch, islands)
        assertTrue(result.moves.isEmpty())
        assertTrue(result.newNames.isEmpty())
    }

    @Test
    fun `un grupo con el nombre de una isla existente mueve a esa isla`() {
        val result = parseZoneGroups("dinero.: 4", travelBatch, islands)
        assertEquals(mapOf(revolut.key to ZoneTarget.Existing(ZoneId.Custom(7))), result.moves)
        assertTrue(result.newNames.isEmpty())
    }

    @Test
    fun `una app en dos grupos se queda en el primero`() {
        val result = parseZoneGroups("Viajes: 1, 2, 3\nReservas: 1, 2, 4", travelBatch, islands)
        assertEquals(ZoneTarget.New("Viajes"), result.moves[booking.key])
        assertEquals(ZoneTarget.New("Reservas"), result.moves[revolut.key])
        assertEquals(ZoneTarget.New("Viajes"), result.moves[airbnb.key])
    }

    @Test
    fun `un grupo que es una isla existente se descarta`() {
        val fromMoney =
            listOf(
                candidate(revolut, ZoneId.Custom(7), manual = true),
                candidate(bank, ZoneId.Custom(7), manual = true),
                candidate(booking)
            )
        val result = parseZoneGroups("Finanzas: 1, 2", fromMoney, islands)
        assertTrue(result.moves.isEmpty())
        assertTrue(result.newNames.isEmpty())
    }

    @Test
    fun `con none no hay grupos`() {
        val result = parseZoneGroups("none", travelBatch, islands)
        assertTrue(result.moves.isEmpty())
        assertTrue(result.newNames.isEmpty())
    }

    @Test
    fun `el lote 2 amplia un grupo del lote 1`() {
        val result = parseZoneGroups("VIAJES: 2", travelBatch, islands, proposed = listOf("Viajes"))
        assertEquals(mapOf(airbnb.key to ZoneTarget.New("Viajes")), result.moves)
        assertEquals(listOf("Viajes"), result.newNames)
    }

    @Test
    fun `pasado el tope de nombres los nuevos se ignoran`() {
        val result = parseZoneGroups("Uno: 1\nDos: 2\nTres: 3", travelBatch, islands, maxNames = 2)
        assertEquals(listOf("Uno", "Dos"), result.newNames)
        assertFalse(result.moves.containsKey(skyscanner.key))
    }

    @Test
    fun `groupPool con y sin regroup`() {
        val candidates =
            listOf(
                candidate(booking),
                candidate(airbnb),
                candidate(termux, ZoneId.Dev, manual = true),
                candidate(revolut, ZoneId.Custom(7), manual = true),
                candidate(settings, ZoneId.System, manual = true)
            )
        val placed = setOf(airbnb.key)
        assertEquals(listOf(booking), groupPool(candidates, placed, regroup = false).map { it.app })
        assertEquals(listOf(booking, termux, revolut), groupPool(candidates, placed, regroup = true).map { it.app })
    }

    @Test
    fun `groupBatches no parte una isla`() {
        val rest = (1..4).map { candidate(app("Rest$it")) }
        val dev = (1..3).map { candidate(app("Dev$it"), ZoneId.Dev, manual = true) }
        val batches = groupBatches(rest + dev, maxApps = 5)
        assertEquals(listOf(4, 3), batches.map { it.size })
        assertTrue(batches[1].all { it.current == ZoneId.Dev })
        // Una isla que no cabe en un lote se reparte como siempre.
        val big = (1..7).map { candidate(app("Big$it")) }
        assertEquals(listOf(5, 2), groupBatches(big, maxApps = 5).map { it.size })
    }

    // Plan

    @Test
    fun `una isla nueva con menos de tres apps se quita`() {
        val moves =
            linkedMapOf(
                revolut.key to ZoneTarget.Existing(ZoneId.Custom(7)),
                booking.key to ZoneTarget.New("Viajes"),
                airbnb.key to ZoneTarget.New("Viajes"),
                termux.key to ZoneTarget.New("Código"),
                skyscanner.key to ZoneTarget.New("Viajes")
            )
        val plan = finishPlan(moves)
        assertEquals(listOf("Viajes"), plan.newZones)
        assertFalse(plan.moves.containsKey(termux.key))
        assertEquals(4, plan.moves.size)
    }

    private fun group(name: String, size: Int) = (1..size).associate { "$name$it" to ZoneTarget.New(name) }

    @Test
    fun `finishPlan se queda con las tres mayores`() {
        val moves = LinkedHashMap<String, ZoneTarget>()
        moves += group("A", 3)
        moves += group("B", 5)
        moves += group("C", 4)
        moves += group("D", 3)
        val plan = finishPlan(moves)
        // Empate entre A y D: gana A, propuesta antes.
        assertEquals(listOf("A", "B", "C"), plan.newZones)
        assertFalse(plan.moves.keys.any { it.startsWith("D") })
        assertEquals(12, plan.moves.size)
    }

    @Test
    fun `un nombre descartado por pequeno no gasta hueco`() {
        val moves = LinkedHashMap<String, ZoneTarget>()
        moves += group("Small", 2)
        moves += group("A", 3)
        moves += group("B", 3)
        moves += group("C", 3)
        assertEquals(listOf("A", "B", "C"), finishPlan(moves).newZones)
    }

    @Test
    fun `la revision aplica solo lo marcado, con sus cambios y nombres`() {
        val plan =
            ZonePlan(
                listOf("Viajes"),
                linkedMapOf(
                    revolut.key to ZoneTarget.Existing(ZoneId.Custom(7)),
                    booking.key to ZoneTarget.New("Viajes"),
                    airbnb.key to ZoneTarget.New("Viajes"),
                    termux.key to ZoneTarget.Existing(ZoneId.Dev)
                )
            )
        val reviewed =
            reviewedPlan(
                plan,
                chosen = setOf(booking.key, airbnb.key, termux.key),
                targets = mapOf(termux.key to ZoneTarget.Existing(ZoneId.Custom(7))),
                renames = mapOf("Viajes" to " Escapadas "),
                islands = islands
            )
        assertEquals(listOf("Escapadas"), reviewed.newZones)
        assertEquals(ZoneTarget.New("Escapadas"), reviewed.moves[booking.key])
        assertEquals(ZoneTarget.Existing(ZoneId.Custom(7)), reviewed.moves[termux.key])
        assertFalse(reviewed.moves.containsKey(revolut.key))
    }

    @Test
    fun `renombrar una nueva como una existente lleva sus apps alli y no la crea`() {
        val plan = ZonePlan(listOf("Viajes"), linkedMapOf(booking.key to ZoneTarget.New("Viajes")))
        val reviewed = reviewedPlan(plan, setOf(booking.key), renames = mapOf("Viajes" to "dinero"), islands = islands)
        assertTrue(reviewed.newZones.isEmpty())
        assertEquals(ZoneTarget.Existing(ZoneId.Custom(7)), reviewed.moves[booking.key])
    }

    @Test
    fun `una isla nueva sin apps marcadas no se crea`() {
        val plan = ZonePlan(listOf("Viajes"), linkedMapOf(booking.key to ZoneTarget.New("Viajes")))
        assertTrue(reviewedPlan(plan, emptySet()).isEmpty)
        assertTrue(reviewedPlan(plan, emptySet()).newZones.isEmpty())
    }

    private val twoNew =
        ZonePlan(
            listOf("Viajes", "Juegos"),
            linkedMapOf(
                booking.key to ZoneTarget.New("Viajes"),
                airbnb.key to ZoneTarget.New("Viajes"),
                termux.key to ZoneTarget.New("Juegos"),
                revolut.key to ZoneTarget.Existing(ZoneId.Custom(7))
            )
        )

    @Test
    fun `con created una app de una isla no aceptada se queda donde estaba aunque este marcada`() {
        val reviewed = reviewedPlan(twoNew, twoNew.moves.keys, islands = islands, created = setOf("Viajes"))
        assertFalse(reviewed.moves.containsKey(termux.key))
        assertEquals(ZoneTarget.Existing(ZoneId.Custom(7)), reviewed.moves[revolut.key])
    }

    @Test
    fun `con created solo se crean las aceptadas`() {
        val reviewed = reviewedPlan(twoNew, twoNew.moves.keys, islands = islands, created = setOf("Viajes"))
        assertEquals(listOf("Viajes"), reviewed.newZones)
        assertEquals(ZoneTarget.New("Viajes"), reviewed.moves[booking.key])
    }

    @Test
    fun `con created una aceptada sin apps marcadas no se crea`() {
        val reviewed = reviewedPlan(twoNew, setOf(revolut.key), islands = islands, created = setOf("Viajes", "Juegos"))
        assertTrue(reviewed.newZones.isEmpty())
        assertEquals(setOf(revolut.key), reviewed.moves.keys)
    }

    @Test
    fun `con created aceptar y renombrar como una existente la junta`() {
        val reviewed =
            reviewedPlan(
                twoNew,
                twoNew.moves.keys,
                renames = mapOf("Viajes" to "Dinero"),
                islands = islands,
                created = setOf("Viajes")
            )
        assertTrue(reviewed.newZones.isEmpty())
        assertEquals(ZoneTarget.Existing(ZoneId.Custom(7)), reviewed.moves[booking.key])
        assertEquals(ZoneTarget.Existing(ZoneId.Custom(7)), reviewed.moves[airbnb.key])
    }

    @Test
    fun `la huella cambia con las islas y con las apps`() {
        val base = sortKey(batch, islands, includeManual = false)
        assertEquals(base, sortKey(batch, islands, includeManual = false))
        assertNotEquals(base, sortKey(batch, sortIslands(listOf(money, CustomZone(8, "Viajes")), "Dev"), false))
        assertNotEquals(base, sortKey(batch.drop(1), islands, false))
        assertNotEquals(base, sortKey(batch, islands, includeManual = true))
    }

    @Test
    fun `la huella cambia con newIslands`() {
        assertNotEquals(
            sortKey(batch, islands, includeManual = false, newIslands = false),
            sortKey(batch, islands, includeManual = false, newIslands = true)
        )
    }
}
