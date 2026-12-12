package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.data.ai.ReplySuggestion
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.home.StackIcon
import dev.jesusmolano.alisio.data.media.PendingMessage
import java.time.ZonedDateTime

/** Hueco del dock listo para pintar: las claves ya son apps instaladas. */
sealed interface DockSlot {
    data object Empty : DockSlot

    class App(val app: AppEntry) : DockSlot

    /**
     * @param image la imagen elegida para la pila, ya leída; `null` si no tiene o ya no está.
     * @param shortcuts los accesos directos fijados en ella desde otra app («Añadir a inicio»).
     */
    class Stack(
        val name: String,
        val apps: List<AppEntry>,
        val icon: StackIcon,
        val glyph: String,
        val image: Bitmap? = null,
        val shortcuts: List<ShortcutEntry> = emptyList()
    ) : DockSlot {
        /** Sin nada que abrir: tocarla abre su hoja de edición. */
        val isEmpty: Boolean get() = apps.isEmpty() && shortcuts.isEmpty()
    }
}

/**
 * En qué está «Entender con Gemini» para una nota del Inicio ([note]). La hoja de la nota lo pinta
 * mientras no se cierre.
 */
sealed interface NoteGemini {
    val note: HomeNote

    data class Loading(override val note: HomeNote) : NoteGemini

    /** Lo entendido, ya comprobado contra la nota en [now]; `null` si Gemini no ve ninguna fecha. */
    data class Done(override val note: HomeNote, val command: AgendaCommand?, val now: ZonedDateTime) : NoteGemini

    data class Failed(override val note: HomeNote, val reason: NanoFailure) : NoteGemini
}

/**
 * La placa del mensaje sin contestar (respuestas rápidas, G4j y G4k).
 *
 * @param replies las respuestas que se ofrecen: las de la app o de Android y, sin ellas, las de Gemini.
 * @param suggestion sin respuestas de la app ni de Android, en qué está la petición a Gemini; `null`
 *   si aún no se ha pedido («Sugerir respuestas») o si no hace falta.
 */
class MessagePlate(val message: PendingMessage, val replies: List<String>, val suggestion: ReplySuggestion?) {
    /** [replies] son las de Gemini: la placa las marca con ✦ y TalkBack lo dice. */
    val fromGemini: Boolean get() = replies.isNotEmpty() && suggestion is ReplySuggestion.Done
}

/** La frase de Gemini en la hoja del porqué de Ahora ([HomeViewModel.explain]). */
sealed interface WhyLine {
    /** Pedida a Nano; aún no ha contestado. */
    data object Asking : WhyLine

    /** La frase validada (`validWhy`). */
    data class Said(val text: String) : WhyLine

    /** No ha salido nada que valga: basta el motivo de la regla. */
    data object Unsaid : WhyLine
}

/** Las apps del dock, las de las pilas incluidas, en su orden y sin repetir paquete. */
fun List<DockSlot>.dockApps(): List<AppEntry> = flatMap { slot ->
    when (slot) {
        DockSlot.Empty -> emptyList()
        is DockSlot.App -> listOf(slot.app)
        is DockSlot.Stack -> slot.apps
    }
}.distinctBy { it.component.packageName }
