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

    // Prompt

    @Test
    fun `el prompt numera islas y apps y pide los nombres nuevos en el idioma del sistema`() {
        val prompt = zoneSortPrompt(batch, islands, emptyList(), "es")
        assertTrue(prompt.contains("1 Dev\n2 Dinero\n"))
        assertTrue(prompt.contains("\n1 Revolut (pkg.revolut)"))
        assertTrue(prompt.contains("\n3 Booking (pkg.booking)"))
        assertTrue(prompt.contains("code 'es'"))
    }

    @Test
    fun `con el tope de islas nuevas alcanzado el prompt ya no las ofrece`() {
        val prompt = zoneSortPrompt(batch, islands, listOf("Viajes", "Juegos"), "es")
        assertTrue(prompt.contains("Viajes, Juegos"))
        assertFalse(prompt.contains("code 'es'"))
    }

    // Lectura de la respuesta

    @Test
    fun `lee islas existentes y descarta lineas basura`() {
        val raw = "Sure! Here you go:\n1=2\n2 = 1\nnot a line\n3=-"
        val result = parseZoneProposal(raw, batch, islands)
        assertEquals(
            mapOf(revolut.key to ZoneTarget.Existing(ZoneId.Custom(7)), termux.key to ZoneTarget.Existing(ZoneId.Dev)),
            result.moves
        )
    }

    @Test
    fun `un numero repetido se queda con el primero`() {
        val result = parseZoneProposal("1=2\n1=1", batch, islands)
        assertEquals(ZoneTarget.Existing(ZoneId.Custom(7)), result.moves[revolut.key])
    }

    @Test
    fun `numeros fuera del lote o de las islas se ignoran`() {
        val result = parseZoneProposal("0=1\n4=1\n1=9\n2=0", batch, islands)
        assertTrue(result.moves.isEmpty())
    }

    @Test
    fun `una isla nueva igual a una existente es esa isla`() {
        val result = parseZoneProposal("1=new: dinero.", batch, islands)
        assertEquals(ZoneTarget.Existing(ZoneId.Custom(7)), result.moves[revolut.key])
        assertTrue(result.newNames.isEmpty())
    }

    @Test
    fun `una isla nueva ya propuesta se reutiliza con su nombre`() {
        val result = parseZoneProposal("3=new:VIAJES", batch, islands, proposedNew = listOf("Viajes"))
        assertEquals(ZoneTarget.New("Viajes"), result.moves[booking.key])
        assertEquals(listOf("Viajes"), result.newNames)
    }

    @Test
    fun `pasado el tope de islas nuevas el resto queda sin cambio`() {
        val result = parseZoneProposal("1=new:Uno\n2=new:Dos\n3=new:Tres", batch, islands, maxNew = 2)
        assertEquals(listOf("Uno", "Dos"), result.newNames)
        assertFalse(result.moves.containsKey(booking.key))
    }

    @Test
    fun `un nombre nuevo sin letras se ignora`() {
        val result = parseZoneProposal("1=new:123", batch, islands)
        assertTrue(result.moves.isEmpty())
        assertTrue(result.newNames.isEmpty())
    }

    @Test
    fun `una app que ya esta en la isla propuesta no se mueve`() {
        val inDev = listOf(candidate(termux, ZoneId.Dev, manual = true))
        assertTrue(parseZoneProposal("1=1", inDev, islands).moves.isEmpty())
    }

    @Test
    fun `una salida vacia no propone nada`() {
        val result = parseZoneProposal("", batch, islands)
        assertTrue(result.moves.isEmpty())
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

    @Test
    fun `la huella cambia con las islas y con las apps`() {
        val base = sortKey(batch, islands, includeManual = false)
        assertEquals(base, sortKey(batch, islands, includeManual = false))
        assertNotEquals(base, sortKey(batch, sortIslands(listOf(money, CustomZone(8, "Viajes")), "Dev"), false))
        assertNotEquals(base, sortKey(batch.drop(1), islands, false))
        assertNotEquals(base, sortKey(batch, islands, includeManual = true))
    }
}
