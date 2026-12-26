package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.home.ResolvedStack
import dev.jesusmolano.alisio.data.home.StackIcon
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

        fun toResolved(): ResolvedStack = ResolvedStack(name, apps, icon, glyph, image, shortcuts)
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

/** Las apps del dock, las de las pilas incluidas, en su orden y sin repetir paquete. */
fun List<DockSlot>.dockApps(): List<AppEntry> = flatMap { slot ->
    when (slot) {
        DockSlot.Empty -> emptyList()
        is DockSlot.App -> listOf(slot.app)
        is DockSlot.Stack -> slot.apps
    }
}.distinctBy { it.component.packageName }
