package dev.jesusmolano.alisio.core.notify

import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.lock.LockTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DigestTest {
    private val now = 1_000_000_000L
    private val chat = LockTarget("com.whatsapp", 0L)
    private val mail = LockTarget("com.google.android.gm", 0L)
    private val bank = LockTarget("es.bank", 0L)

    private fun signals(
        key: String,
        target: LockTarget = chat,
        label: String = "WhatsApp",
        title: String? = "Sam",
        text: String? = "¿Quedamos esta noche?",
        postedAt: Long = now - 60_000L,
        isMessage: Boolean = true,
        secret: Boolean = false,
        ongoing: Boolean = false,
        groupSummary: Boolean = false
    ) = DigestSignals(
        key = key,
        target = target,
        appLabel = label,
        title = title,
        text = text,
        postedAt = postedAt,
        facts = NotificationFacts(target.packageName, ongoing = ongoing, groupSummary = groupSummary),
        isMessage = isMessage,
        secret = secret
    )

    private fun mailItem(key: String, postedAt: Long) =
        signals(key, mail, "Gmail", "Factura", "Tu factura de diciembre", postedAt, isMessage = false)

    private fun digest(
        list: List<DigestSignals>,
        excluded: Set<String> = emptySet(),
        lockEnabled: Boolean = false,
        locked: Set<LockTarget> = emptySet(),
        lockKnown: Boolean = true,
        skipKey: String? = null
    ) = digestItems(list, excluded, lockEnabled, locked, lockKnown, skipKey)

    @Test
    fun groupsMessagesBySenderAndTheRestByApp() {
        val result =
            digest(
                listOf(
                    signals("a", postedAt = now - 5_000),
                    signals("b", title = "Ana", text = "Llego tarde", postedAt = now - 4_000),
                    mailItem("c", now - 3_000),
                    mailItem("d", now - 2_000)
                )
            )
        assertEquals(3, result.items.size)
        // Del más nuevo al más viejo.
        assertEquals("Gmail", result.items[0].appLabel)
        assertNull(result.items[0].sender)
        assertEquals(2, result.items[0].count)
        assertEquals("Ana", result.items[1].sender)
        assertEquals("Sam", result.items[2].sender)
        assertEquals(
            setOf("a@${now - 5_000}", "b@${now - 4_000}", "c@${now - 3_000}", "d@${now - 2_000}"),
            result.signature
        )
    }

    @Test
    fun leavesOutWhatDoesNotCountAsUnread() {
        val result =
            digest(listOf(signals("a", ongoing = true), signals("b", groupSummary = true), mailItem("c", now)))
        assertEquals(listOf("Gmail"), result.items.map { it.appLabel })
    }

    @Test
    fun excludedAndLockedAppsAreNotEvenCounted() {
        val list = listOf(signals("a"), mailItem("b", now))
        assertEquals(listOf("Gmail"), digest(list, excluded = setOf(chat.packageName)).items.map { it.appLabel })
        // Con el candado encendido, la app oculta no se lee aunque esté desbloqueada.
        assertEquals(listOf("Gmail"), digest(list, lockEnabled = true, locked = setOf(chat)).items.map { it.appLabel })
        // Con el candado apagado, la lista de ocultas no cuenta.
        assertEquals(2, digest(list, lockEnabled = false, locked = setOf(chat)).items.size)
    }

    @Test
    fun withTheLockOnNothingIsReadUntilTheAppsHaveLoaded() {
        val list = listOf(signals("a"), mailItem("b", now))
        // Arranque en frío: la lista de ocultas sale vacía hasta que cargan las apps.
        assertTrue(digest(list, lockEnabled = true, lockKnown = false).isEmpty)
        assertEquals(2, digest(list, lockEnabled = false, lockKnown = false).items.size)
    }

    @Test
    fun skipsTheConversationOnTheReplyPlate() {
        val result = digest(listOf(signals("a"), mailItem("b", now)), skipKey = "a")
        assertEquals(listOf("Gmail"), result.items.map { it.appLabel })
        assertEquals(setOf("b@$now"), result.signature)
    }

    @Test
    fun secretsAndCodesCountWithoutText() {
        val result =
            digest(
                listOf(
                    signals("a", bank, "Banco", "Código", "Tu código es 123456", now - 2_000, isMessage = false),
                    signals("b", title = "Sam", text = "Hola", postedAt = now - 1_000, secret = true)
                )
            )
        val secret = result.items.first { it.target == chat }
        assertNull(secret.sender)
        assertNull(secret.latestTitle)
        assertNull(secret.latestText)
        val code = result.items.first { it.target == bank }
        assertEquals("Código", code.latestTitle)
        assertNull(code.latestText)
    }

    @Test
    fun keepsAtMostTwelveGroups() {
        val list = (1..20).map { signals("k$it", title = "Persona $it", postedAt = now - it * 1_000L) }
        val result = digest(list)
        assertEquals(DIGEST_MAX_ITEMS, result.items.size)
        assertEquals("Persona 1", result.items.first().sender)
        // La firma solo lleva los avisos de los grupos que han entrado.
        assertEquals(DIGEST_MAX_ITEMS, result.signature.size)
    }

    @Test
    fun plainDigestNamesPeopleAndAppsWithCounts() {
        val result =
            digest(
                listOf(
                    signals("a", postedAt = now - 5_000),
                    mailItem("c", now - 3_000),
                    mailItem("d", now - 2_000)
                )
            )
        assertEquals("Gmail (2) · Sam", plainDigest(result.items))
    }

    @Test
    fun plainDigestWithOneNoticeSaysWhoAndWhat() {
        assertEquals("Sam: ¿Quedamos esta noche?", plainDigest(digest(listOf(signals("a"))).items))
        assertEquals("Gmail: Factura", plainDigest(digest(listOf(mailItem("b", now))).items))
        assertEquals("", plainDigest(emptyList()))
    }

    @Test
    fun plainDigestFoldsTheRestIntoPlusN() {
        val list = (1..6).map { signals("k$it", title = "P$it", postedAt = now - it * 1_000L) }
        assertEquals("P1 · P2 · P3 · P4 · +2", plainDigest(digest(list).items))
    }

    @Test
    fun digestDueNeedsTwoGroupsAndACooldown() {
        assertTrue(digestDue(lastAt = null, now = now, items = 2))
        assertFalse(digestDue(lastAt = null, now = now, items = 1))
        assertFalse(digestDue(lastAt = now - 60_000L, now = now, items = 3))
        assertTrue(digestDue(lastAt = now - DIGEST_COOLDOWN_MILLIS, now = now, items = 3))
    }

    @Test
    fun hiddenUntilSomethingNewArrives() {
        val hidden = setOf("a@1", "b@2")
        assertFalse(digestHidden(hidden, null))
        assertTrue(digestHidden(hidden, hidden))
        // Que se vaya uno no lo vuelve a enseñar; que llegue otro, sí.
        assertTrue(digestHidden(setOf("a@1"), hidden))
        assertFalse(digestHidden(setOf("a@1", "c@3"), hidden))
        // El mismo aviso puesto al día cambia su hora: cuenta como nuevo.
        assertFalse(digestHidden(setOf("a@5", "b@2"), hidden))
    }

    @Test
    fun promptListsEachGroupAndFitsTheBudget() {
        val result = digest(listOf(signals("a"), mailItem("b", now)))
        val prompt = digestPrompt(result.items, "es")
        assertTrue(prompt.contains("'es'"))
        assertTrue(prompt.contains("- WhatsApp · Sam (1): ¿Quedamos esta noche?"))
        assertTrue(prompt.contains("- Gmail (1): Factura — Tu factura de diciembre"))
        val many = digest((1..12).map { signals("k$it", title = "P$it", text = "x".repeat(140)) })
        assertTrue(digestPrompt(many.items, "es").length < specOf(GeminiTask.DIGEST).maxInputChars + 400)
    }

    private val sample =
        digestItems(
            listOf(
                DigestSignals(
                    "a",
                    chat,
                    "WhatsApp",
                    "Sam",
                    "¿Quedamos esta noche?",
                    now,
                    NotificationFacts(chat.packageName),
                    isMessage = true
                ),
                DigestSignals("b", mail, "Gmail", "Banco", "Recibo", now - 1, NotificationFacts(mail.packageName)),
                DigestSignals("c", mail, "Gmail", "Banco", "Aviso", now - 2, NotificationFacts(mail.packageName))
            ),
            emptySet(),
            false,
            emptySet(),
            true
        ).items

    @Test
    fun validDigestKeepsAGoodSentence() {
        assertEquals(
            "Sam quiere quedar esta noche y tienes 2 correos en Gmail.",
            validDigest("Sam quiere quedar esta noche y tienes 2 correos en Gmail.", sample)
        )
        // La etiqueta y los saltos de línea se quitan.
        assertEquals(
            "Sam quiere quedar. Hay 2 correos en Gmail.",
            validDigest("Resumen: Sam quiere quedar.\nHay 2 correos en Gmail.", sample)
        )
        // Sin tildes ni mayúsculas, el nombre sigue contando.
        assertEquals("sam pregunta por esta noche.", validDigest("sam pregunta por esta noche.", sample))
    }

    @Test
    fun validDigestRejectsInventedNumbersAndStrangers() {
        assertNull(validDigest("Sam quiere quedar a las 9 y tienes 2 correos.", sample))
        assertNull(validDigest("Tienes 5 correos nuevos de Gmail.", sample))
        assertNull(validDigest("Tienes mensajes pendientes.", sample))
    }

    @Test
    fun validDigestRejectsPreamblesLongTextAndTooManySentences() {
        assertNull(validDigest("Aquí tienes el resumen: Sam quiere quedar.", sample))
        assertNull(validDigest("Sam quiere quedar. Gmail tiene correos. Nada más.", sample))
        assertNull(validDigest("Sam " + "muy ".repeat(60), sample))
        assertNull(validDigest("   ", sample))
    }

    @Test
    fun signatureChangesWhenANoticeIsUpdated() {
        val before = digest(listOf(signals("a", postedAt = now - 2_000)))
        val after = digest(listOf(signals("a", postedAt = now - 1_000)))
        assertNotEquals(before.signature, after.signature)
    }
}
