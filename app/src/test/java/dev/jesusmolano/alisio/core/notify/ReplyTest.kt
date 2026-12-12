package dev.jesusmolano.alisio.core.notify

import dev.jesusmolano.alisio.core.lock.LockTarget
import dev.jesusmolano.alisio.core.lock.conceals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyTest {
    private val now = 1_000_000_000L
    private val chat = "com.whatsapp"
    private val sms = "com.google.android.apps.messaging"

    private fun message(
        key: String = "a",
        packageName: String = chat,
        postedAt: Long = now - 60_000L,
        group: Boolean = false,
        lastFromOwner: Boolean = false,
        lastText: String? = "¿Quedamos esta noche?",
        choices: List<String> = listOf("Vale", "Ahora no"),
        smartReplies: List<String> = emptyList()
    ) = MessageSignals(
        key = key,
        packageName = packageName,
        userSerial = 0L,
        postedAt = postedAt,
        group = group,
        lastFromOwner = lastFromOwner,
        lastText = lastText,
        choices = choices,
        smartReplies = smartReplies
    )

    private fun candidate(
        items: List<MessageSignals>,
        excluded: Set<String> = emptySet(),
        lockEnabled: Boolean = false,
        locked: Set<LockTarget> = emptySet(),
        lockKnown: Boolean = true,
        dismissed: Map<String, Long> = emptyMap(),
        groups: Boolean = false
    ) = replyCandidate(items, now, excluded, lockEnabled, locked, lockKnown, dismissed, groups)

    @Test
    fun `elige la conversacion mas reciente`() {
        val older = message(key = "viejo", postedAt = now - 30 * 60_000L)
        val newer = message(key = "nuevo", postedAt = now - 60_000L)
        assertEquals("nuevo", candidate(listOf(older, newer))?.key)
    }

    @Test
    fun `un grupo no se ofrece salvo con la opcion`() {
        val group = message(group = true)
        assertNull(candidate(listOf(group)))
        assertEquals("a", candidate(listOf(group), groups = true)?.key)
    }

    @Test
    fun `un mensaje de mas de dos horas no se ofrece`() {
        assertNull(candidate(listOf(message(postedAt = now - REPLY_MAX_AGE_MILLIS - 1))))
        assertEquals("a", candidate(listOf(message(postedAt = now - REPLY_MAX_AGE_MILLIS)))?.key)
    }

    @Test
    fun `si el ultimo mensaje es del dueno ya contesto`() {
        assertNull(candidate(listOf(message(lastFromOwner = true))))
    }

    @Test
    fun `un codigo de un solo uso no sale en el Inicio`() {
        assertNull(candidate(listOf(message(lastText = "Tu código es 482913"))))
        assertNull(candidate(listOf(message(lastText = "Código: 482 913"))))
        assertEquals("a", candidate(listOf(message(lastText = "Llego a las 9")))?.key)
    }

    @Test
    fun `parece un codigo solo con cuatro a ocho cifras seguidas`() {
        assertTrue(looksLikeCode("1234"))
        assertTrue(looksLikeCode("G-12345678 es tu código"))
        assertFalse(looksLikeCode("a las 21:30"))
        assertFalse(looksLikeCode("123456789"))
        assertFalse(looksLikeCode("sin cifras"))
    }

    @Test
    fun `una app oculta con el candado no se lee aunque este desbloqueado`() {
        val target = LockTarget(chat, 0L)
        val locked = setOf(target)
        // Desbloqueado, el candado ya no calla su nombre en En curso…
        assertFalse(conceals(target, enabled = true, locked = locked, unlocked = true))
        // …pero sus mensajes siguen sin leerse, abierto o cerrado.
        assertFalse(mayReadMessages(target, emptySet(), lockEnabled = true, locked = locked, lockKnown = true))
        assertNull(candidate(listOf(message()), lockEnabled = true, locked = locked))
    }

    @Test
    fun `con el candado encendido y las apps sin cargar no se lee nada`() {
        val target = LockTarget(chat, 0L)
        // Arranque en frío: la lista de ocultas aún sale vacía aunque la app esté oculta.
        assertFalse(mayReadMessages(target, emptySet(), lockEnabled = true, locked = emptySet(), lockKnown = false))
        assertNull(candidate(listOf(message()), lockEnabled = true, lockKnown = false))
        // Sin candado, no saber qué apps están ocultas no cambia nada.
        assertTrue(mayReadMessages(target, emptySet(), lockEnabled = false, locked = emptySet(), lockKnown = false))
    }

    @Test
    fun `con el candado apagado una app oculta se puede leer`() {
        val locked = setOf(LockTarget(chat, 0L))
        assertEquals("a", candidate(listOf(message()), lockEnabled = false, locked = locked)?.key)
    }

    @Test
    fun `el candado distingue el perfil`() {
        val locked = setOf(LockTarget(chat, 10L))
        assertEquals("a", candidate(listOf(message()), lockEnabled = true, locked = locked)?.key)
    }

    @Test
    fun `una app excluida no se lee y deja pasar a otra`() {
        val excluded = message(key = "chat", packageName = chat, postedAt = now - 60_000L)
        val other = message(key = "sms", packageName = sms, postedAt = now - 5 * 60_000L)
        assertFalse(
            mayReadMessages(
                LockTarget(chat, 0L),
                setOf(chat),
                lockEnabled = false,
                locked = emptySet(),
                lockKnown = true
            )
        )
        assertEquals("sms", candidate(listOf(excluded, other), excluded = setOf(chat))?.key)
    }

    @Test
    fun `ocultada vuelve con un mensaje nuevo`() {
        val shown = message(postedAt = now - 60_000L)
        assertNull(candidate(listOf(shown), dismissed = mapOf("a" to shown.postedAt)))
        val newer = shown.copy(postedAt = now - 10_000L)
        assertEquals("a", candidate(listOf(newer), dismissed = mapOf("a" to shown.postedAt))?.key)
    }

    @Test
    fun `sin accion de responder secreta o permanente no se ofrece`() {
        assertNull(candidate(listOf(message().copy(canReply = false))))
        assertNull(candidate(listOf(message().copy(secret = true))))
        assertNull(candidate(listOf(message().copy(ongoing = true))))
        assertNull(candidate(listOf(message().copy(groupSummary = true))))
        assertNull(candidate(listOf(message().copy(isMessage = false))))
    }

    @Test
    fun `las respuestas de la app van antes que las de Android y sin repetir`() {
        val replies = quickReplies(listOf("Vale", " ok "), listOf("OK", "Te llamo luego", "Gracias"), "Hola")
        assertEquals(listOf("Vale", "ok", "Te llamo luego"), replies)
    }

    @Test
    fun `una respuesta larga vacia o igual al mensaje se descarta`() {
        val long = "x".repeat(QUICK_REPLY_MAX_CHARS + 1)
        assertEquals(listOf("Sí"), quickReplies(listOf(long, " ", "Hola"), listOf("Sí"), "hola"))
    }

    @Test
    fun `sin MessagingStyle no se sabe si es un grupo y cuenta como tal`() {
        assertTrue(isGroupConversation(null))
        assertTrue(isGroupConversation(true))
        assertFalse(isGroupConversation(false))
        val unknown = message(group = isGroupConversation(null))
        assertNull(candidate(listOf(unknown)))
        assertEquals("a", candidate(listOf(unknown), groups = true)?.key)
    }

    @Test
    fun `sin respuestas la conversacion sale con la lista vacia`() {
        assertEquals(emptyList<String>(), candidate(listOf(message(choices = emptyList())))?.replies)
    }
}
