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
    private val spotify = app("Spotify")
    private val netflix = app("Netflix")
    private val beats = app("Beats")

    private val money = CustomZone(7, "Dinero")
    private val islands = sortIslands(listOf(money), "Dev")

    private val names =
        mapOf(
            ZoneKind.MONEY to "Dinero",
            ZoneKind.TRAVEL to "Viajes",
            ZoneKind.MUSIC to "Música",
            ZoneKind.VIDEO to "Vídeo",
            ZoneKind.WORK to "Trabajo",
            ZoneKind.TOOLS to "Herramientas"
        )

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

    // Islas y apps que se clasifican

    @Test
    fun `las islas llevan sus apps mas usadas y nunca ocultas`() {
        val zones =
            listOf(
                Zone(ZoneId.Dev, null, listOf(termux, secret, claude)),
                Zone(ZoneId.Custom(7), "Dinero", listOf(revolut))
            )
        val withMembers = sortIslands(listOf(money), "Dev", zones, hidden = setOf(secret.key))
        assertEquals(listOf(termux, claude), withMembers[0].members)
        assertEquals(listOf(revolut), withMembers[1].members)
    }

    @Test
    fun `se clasifican las candidatas y despues las apps de las islas propias, una vez cada una`() {
        val media = SortIsland(ZoneId.Custom(1), "Media", listOf(spotify, booking))
        val dev = SortIsland(ZoneId.Dev, "Dev", listOf(termux))
        val apps = sortApps(listOf(candidate(booking), candidate(airbnb)), listOf(dev, media))
        // Las de Dev no hacen falta: Dev es siempre Desarrollo.
        assertEquals(listOf(booking, airbnb, spotify), apps)
    }

    // Lotes

    @Test
    fun `los lotes respetan el tope de apps y no dejan ninguno vacio`() {
        val many = (1..95).map { app("App$it") }
        val batches = zoneBatches(many, maxApps = 40)
        assertEquals(listOf(40, 40, 15), batches.map { it.size })
        assertEquals(many, batches.flatten())
    }

    @Test
    fun `los lotes respetan el tope de caracteres`() {
        val long = (1..10).map { app("App$it", "com.example.a.very.long.package.name$it") }
        val batches = zoneBatches(long, maxApps = 40, maxChars = 120)
        assertTrue(batches.size > 1)
        assertEquals(long, batches.flatten())
    }

    @Test
    fun `sin apps no hay lotes`() {
        assertTrue(zoneBatches(emptyList()).isEmpty())
    }

    // Propósito de cada app

    @Test
    fun `el prompt numera los propositos y las apps y no nombra islas`() {
        val prompt = zoneKindPrompt(listOf(revolut, booking))
        assertTrue(prompt.contains("\n1 Development: "))
        assertTrue(prompt.contains("\n${ZoneKind.TOOLS.ordinal + 1} Tools: "))
        assertTrue(prompt.contains("\n1 Revolut (pkg.revolut)"))
        assertTrue(prompt.contains("\n2 Booking (pkg.booking)"))
        assertFalse(prompt.contains("Dinero"))
    }

    @Test
    fun `una web instalada no ensena su paquete`() {
        val web = app("P33 Control", "org.chromium.webapk.abcd1cd6a38732adc_v2")
        assertTrue(zoneKindPrompt(listOf(web)).contains("\n1 P33 Control (web app)"))
    }

    private fun kindNumber(kind: ZoneKind) = kind.ordinal + 1

    @Test
    fun `lee N=P, N=- y descarta basura`() {
        val raw = "Here you go:\n1=${kindNumber(ZoneKind.MONEY)}\n2 = -\nnot a line\n3=${kindNumber(ZoneKind.TRAVEL)}"
        val kinds = parseKinds(raw, listOf(revolut, termux, booking))
        assertEquals(mapOf(revolut.key to ZoneKind.MONEY, booking.key to ZoneKind.TRAVEL), kinds)
    }

    @Test
    fun `lee las formas raras que da Nano con un prompt largo`() {
        val raw =
            "1 N=${kindNumber(ZoneKind.MONEY)}\n" +
                "2 Termux (com.termux) - ${kindNumber(ZoneKind.DEV)}\n" +
                "3 Booking (pkg.booking) - Travel"
        val kinds = parseKinds(raw, listOf(revolut, termux, booking))
        assertEquals(
            mapOf(revolut.key to ZoneKind.MONEY, termux.key to ZoneKind.DEV, booking.key to ZoneKind.TRAVEL),
            kinds
        )
    }

    @Test
    fun `una app repetida se queda con la primera y los numeros fuera se ignoran`() {
        val raw = "1=${kindNumber(ZoneKind.MONEY)}\n1=${kindNumber(ZoneKind.GAMES)}\n0=1\n9=1\n2=99"
        assertEquals(mapOf(revolut.key to ZoneKind.MONEY), parseKinds(raw, listOf(revolut, termux)))
    }

    @Test
    fun `varios pares en una linea se leen uno a uno`() {
        val raw = "1=${kindNumber(ZoneKind.MONEY)}, 2=-, 3=${kindNumber(ZoneKind.TRAVEL)}"
        val kinds = parseKinds(raw, listOf(revolut, termux, booking))
        assertEquals(mapOf(revolut.key to ZoneKind.MONEY, booking.key to ZoneKind.TRAVEL), kinds)
    }

    @Test
    fun `una linea repetida tal cual no da proposito ni tapa la respuesta`() {
        val auth = app("Authenticator", "com.google.android.apps.authenticator2")
        val raw =
            "1 Authenticator (com.google.android.apps.authenticator2)\n" +
                "1=${kindNumber(ZoneKind.SECURITY)}\n" +
                "2 Development: programming, code editors, terminals, developer tools\n" +
                "3 Booking (pkg.booking) - -"
        val kinds = parseKinds(raw, listOf(auth, termux, booking))
        assertEquals(mapOf(auth.key to ZoneKind.SECURITY), kinds)
    }

    @Test
    fun `un nombre que empieza como un proposito no es ese proposito`() {
        val kinds = parseKinds("1=Airline\n2=Workout\n3=video streaming", listOf(revolut, termux, booking))
        assertEquals(mapOf(booking.key to ZoneKind.VIDEO), kinds)
    }

    @Test
    fun `una salida vacia no da nada`() {
        assertTrue(parseKinds("", listOf(revolut)).isEmpty())
    }

    // Islas de cada propósito

    @Test
    fun `Desarrollo va siempre a Dev`() {
        assertEquals(ZoneId.Dev, kindIslands(islands, emptyMap(), names)[ZoneKind.DEV])
    }

    @Test
    fun `una isla que se llama como un proposito es la suya`() {
        assertEquals(ZoneId.Custom(7), kindIslands(islands, emptyMap(), names)[ZoneKind.MONEY])
        val english = listOf(SortIsland(ZoneId.Custom(3), "travel"))
        assertEquals(ZoneId.Custom(3), kindIslands(english, emptyMap(), names)[ZoneKind.TRAVEL])
    }

    @Test
    fun `una isla se queda los propositos de sus apps, pero no los de una app suelta`() {
        val media = SortIsland(ZoneId.Custom(1), "Media", listOf(spotify, netflix, beats, airbnb, skyscanner))
        val kinds =
            mapOf(
                spotify.key to ZoneKind.MUSIC,
                netflix.key to ZoneKind.VIDEO,
                airbnb.key to ZoneKind.VIDEO,
                beats.key to ZoneKind.WORK,
                skyscanner.key to ZoneKind.MUSIC
            )
        val result = kindIslands(listOf(media), kinds, names)
        assertEquals(ZoneId.Custom(1), result[ZoneKind.MUSIC])
        assertEquals(ZoneId.Custom(1), result[ZoneKind.VIDEO])
        // Beats, sola, no convierte Media en la isla del trabajo.
        assertFalse(ZoneKind.WORK in result)
    }

    @Test
    fun `en una isla pequena basta la mitad`() {
        val tiny = SortIsland(ZoneId.Custom(2), "Cosas", listOf(spotify))
        assertEquals(
            ZoneId.Custom(2),
            kindIslands(listOf(tiny), mapOf(spotify.key to ZoneKind.MUSIC), names)[ZoneKind.MUSIC]
        )
    }

    @Test
    fun `dos islas con el mismo proposito, gana la que tiene mas`() {
        val a = SortIsland(ZoneId.Custom(1), "A", listOf(spotify, booking, airbnb))
        val b = SortIsland(ZoneId.Custom(2), "B", listOf(netflix, beats, skyscanner))
        val kinds =
            mapOf(
                spotify.key to ZoneKind.MUSIC,
                booking.key to ZoneKind.MUSIC,
                airbnb.key to ZoneKind.TRAVEL,
                netflix.key to ZoneKind.MUSIC,
                beats.key to ZoneKind.MUSIC,
                skyscanner.key to ZoneKind.MUSIC
            )
        assertEquals(ZoneId.Custom(2), kindIslands(listOf(a, b), kinds, names)[ZoneKind.MUSIC])
    }

    // Plan por propósito

    private val kindsOfBatch =
        mapOf(
            revolut.key to ZoneKind.MONEY,
            termux.key to ZoneKind.DEV,
            booking.key to ZoneKind.TRAVEL
        )

    @Test
    fun `cada app va a la isla de su proposito o a una nueva`() {
        val targets = kindIslands(islands, kindsOfBatch, names)
        val moves = kindPlan(batch, kindsOfBatch, targets, names, newIslands = true)
        assertEquals(
            mapOf(
                revolut.key to ZoneTarget.Existing(ZoneId.Custom(7)),
                termux.key to ZoneTarget.Existing(ZoneId.Dev),
                booking.key to ZoneTarget.New("Viajes")
            ),
            moves
        )
    }

    @Test
    fun `sin islas nuevas lo que no tiene isla se queda`() {
        val targets = kindIslands(islands, kindsOfBatch, names)
        val moves = kindPlan(batch, kindsOfBatch, targets, names, newIslands = false)
        assertFalse(booking.key in moves)
    }

    @Test
    fun `una app sin proposito o ya en su isla no se mueve`() {
        val inDev = listOf(candidate(termux, ZoneId.Dev, manual = true), candidate(airbnb))
        val targets = kindIslands(islands, kindsOfBatch, names)
        assertTrue(kindPlan(inDev, kindsOfBatch, targets, names, newIslands = true).isEmpty())
    }

    // Segunda mirada

    @Test
    fun `se revisan los grupos que mueven algo, y los nuevos solo si llegan al minimo`() {
        val candidates =
            listOf(candidate(revolut), candidate(booking), candidate(airbnb), candidate(termux, ZoneId.Dev))
        val kinds =
            mapOf(
                revolut.key to ZoneKind.MONEY,
                booking.key to ZoneKind.TRAVEL,
                airbnb.key to ZoneKind.TRAVEL,
                termux.key to ZoneKind.DEV
            )
        val targets = kindIslands(islands, kinds, names)
        val groups = checkGroups(candidates, kinds, targets, newIslands = true)
        // Viajes tiene dos apps (menos del mínimo) y Termux ya está en Dev.
        assertEquals(mapOf(ZoneKind.MONEY to listOf(revolut)), groups)
    }

    @Test
    fun `el prompt de revision pide solo las apps seguras`() {
        val prompt = zoneCheckPrompt(ZoneKind.MONEY, listOf(revolut, booking))
        assertTrue(prompt.contains(ZoneKind.MONEY.prompt))
        assertTrue(prompt.contains("clearly"))
        assertTrue(prompt.contains("\n2 Booking (pkg.booking)"))
    }

    @Test
    fun `lee las confirmadas y no confunde un numero pegado a un nombre`() {
        val apps = listOf(revolut, booking, airbnb)
        assertEquals(setOf(revolut.key, airbnb.key), parseConfirmed("1, 3", apps))
        assertEquals(setOf(booking.key), parseConfirmed("Performance33 no; 2", apps))
        assertTrue(parseConfirmed("none", apps).isEmpty())
        assertTrue(parseConfirmed("7, 0", apps).isEmpty())
        assertTrue(parseConfirmed("None of these 3", apps).isEmpty())
    }

    @Test
    fun `en una linea con el nombre de una app solo cuenta su numero`() {
        val f1 = app("Formula 1")
        val apps = listOf(revolut, booking, f1)
        assertEquals(setOf(f1.key), parseConfirmed("3 Formula 1 (pkg.formula 1)", apps))
    }

    @Test
    fun `una sola app conocida no decide una isla grande`() {
        val things = SortIsland(ZoneId.Custom(4), "Cosas", listOf(beats, spotify, netflix, airbnb))
        val result = kindIslands(listOf(things), mapOf(beats.key to ZoneKind.WORK), names)
        assertFalse(ZoneKind.WORK in result)
    }

    @Test
    fun `la huella cambia con las apps de una isla, no con su orden`() {
        val a = listOf(SortIsland(ZoneId.Custom(1), "Media", listOf(spotify, netflix)))
        val b = listOf(SortIsland(ZoneId.Custom(1), "Media", listOf(netflix, spotify)))
        val c = listOf(SortIsland(ZoneId.Custom(1), "Media", listOf(spotify)))
        assertEquals(sortKey(batch, a, false), sortKey(batch, b, false))
        assertNotEquals(sortKey(batch, a, false), sortKey(batch, c, false))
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
    fun `finishPlan se queda con las mayores hasta el tope`() {
        val moves = LinkedHashMap<String, ZoneTarget>()
        moves += group("A", 3)
        moves += group("B", 5)
        moves += group("C", 4)
        moves += group("D", 3)
        val plan = finishPlan(moves, maxNew = 3)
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
        assertEquals(listOf("A", "B", "C"), finishPlan(moves, maxNew = 3).newZones)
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
