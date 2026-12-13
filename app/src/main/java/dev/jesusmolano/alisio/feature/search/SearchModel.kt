package dev.jesusmolano.alisio.feature.search

import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.agenda.agendaTakesEnter
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.resolveName
import dev.jesusmolano.alisio.core.calc.Calculation
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.command.PhoneCommand
import dev.jesusmolano.alisio.core.command.musicSearchWins
import dev.jesusmolano.alisio.core.extras.ClockCommand
import dev.jesusmolano.alisio.core.media.MusicSearchTarget
import dev.jesusmolano.alisio.core.media.musicOffer
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.search.AppVerb
import dev.jesusmolano.alisio.core.search.IndexItem
import dev.jesusmolano.alisio.core.search.Usage
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.settings.SystemSetting
import java.time.ZonedDateTime
import java.util.Locale

/** Lo que un resultado abre. */
sealed interface Target {
    class App(val app: AppEntry) : Target

    class Shortcut(val shortcut: ShortcutEntry) : Target

    class Setting(val setting: SystemSetting, val label: String) : Target

    /** Una persona de la agenda: abre su tarjeta, donde se elige el canal. */
    class Contact(val person: Person) : Target

    /**
     * Los ajustes del propio Alisio: su portada, una de sus secciones o una opción o un grupo de ellas.
     *
     * @param section de dónde es: «Ajustes de Alisio» para una sección, «Página › Grupo» para una opción.
     * @param focus la opción o el grupo del registro (`core/settings/SettingOption.kt`) que la página
     *   lleva a la vista y resalta; `null` abre la página arriba.
     */
    class AlisioSettings(
        val label: String,
        val page: SettingsDestination,
        val section: String?,
        val focus: String? = null
    ) : Target

    /** Zonas, la vista de islas con todas las apps. */
    class Zones(val label: String) : Target
}

enum class Section(val limit: Int) {
    PEOPLE(4),
    APPS(6),
    SHORTCUTS(4),
    SETTINGS(3)
}

/** @param matched el sinónimo que coincidió en vez del nombre ([SearchHit.matched]), para decirlo. */
class Result(val target: Target, val positions: IntArray, val matched: String? = null)

/** Lo que lo escrito pide hacer en vez de buscar (§5.8). */
sealed interface Quick {
    /** Poner una alarma o un temporizador. */
    class Clock(val command: ClockCommand) : Quick

    /** Guardar una nota en el Inicio («+ comprar pan»). */
    class Note(val text: String) : Quick

    /** Una orden para el teléfono («linterna», «brillo 40»). */
    class Phone(val command: PhoneCommand) : Quick

    /** Poner la app de música por defecto («música», «music»). */
    class Music(val app: AppEntry) : Quick

    /**
     * Un evento o una alarma con nombre («mañana 9 dentista», «alarma 7:30 gimnasio»). [now] es el
     * momento en que se leyó: con él la fila dice «mañana» o «ya ha pasado» sin volver a leer el reloj.
     */
    class Agenda(val command: AgendaCommand, val now: ZonedDateTime) : Quick {
        /** Un evento con un número suelto por hora («mañana 9 dentista») puede ser otra cosa. */
        val strong: Boolean get() = (command as? AgendaCommand.Event)?.strong ?: true
    }

    /** Una respuesta al momento («10 km en millas», «hora en tokio»); [query] es lo escrito. */
    class Answer(val answer: InlineAnswer, val query: String) : Quick

    /**
     * Buscar [query] en la app de música y ponerlo («pon godsmack»). Se pone en el primero de
     * [destinations]; los demás se ofrecen como botones.
     *
     * @param wins si se queda Enter ([musicSearchWins]): «play store» deja Enter a la app Play Store.
     */
    class MusicSearch(val query: String, val destinations: List<MusicDestination>, val wins: Boolean) : Quick

    /** Desinstalar una app o abrir su ficha del sistema («desinstalar spotify», «info spotify»). */
    class AppAction(val verb: AppVerb, val app: AppEntry) : Quick

    /**
     * Un teléfono escrito («600 12 34 56»): Enter abre el marcador con él, nunca llama solo.
     *
     * @param owners las personas de la agenda que lo tienen; con una sola, la fila dice de quién es.
     */
    class Dial(val phone: ClipContent.Phone, val owners: List<Person>) : Quick {
        val owner: Person? get() = owners.singleOrNull()
    }
}

/**
 * En qué está «Entender con Gemini» para lo escrito en [query]. La pantalla solo lo pinta si [query]
 * sigue siendo lo escrito.
 */
sealed interface IntentReply {
    val query: String

    data class Loading(override val query: String) : IntentReply

    /** Lo entendido, ya comprobado contra lo escrito; `null` si Nano no ve ninguna acción. */
    data class Done(override val query: String, val action: IntentAction?) : IntentReply

    data class Failed(override val query: String, val reason: NanoFailure) : IntentReply
}

/**
 * Lo que la fila de «Entender con Gemini» ofrece, con los nombres ya buscados en el teléfono
 * ([resolveName]). Una lista vacía es que no hay nadie o nada con ese nombre; con varias, el dueño
 * elige. Se vuelve a buscar si cambian los contactos o las apps (al conceder Contactos, por ejemplo).
 */
sealed interface IntentAction {
    /** Una alarma, un evento o un recordatorio: la fila de la agenda de siempre. */
    data class Agenda(val quick: Quick.Agenda) : IntentAction

    /** @param channel [Channel.WHATSAPP_CALL] si lo escrito nombra WhatsApp; si no, la llamada de siempre. */
    data class Call(val name: String, val people: List<Person>, val channel: Channel?) : IntentAction

    /** @param channel el canal que nombra lo escrito; `null` para el de cada persona. */
    data class Message(val name: String, val people: List<Person>, val channel: Channel?, val text: String) :
        IntentAction

    data class OpenApp(val name: String, val apps: List<AppEntry>) : IntentAction
}

/**
 * En qué está «Buscar apps que sirvan» para lo escrito en [query]. La pantalla solo lo pinta si
 * [query] sigue siendo lo escrito.
 */
sealed interface AppsReply {
    val query: String

    data class Loading(override val query: String) : AppsReply

    /** Las apps que propone Nano, la mejor primero; vacía si ninguna sirve. */
    data class Done(override val query: String, val apps: List<AppEntry>) : AppsReply

    data class Failed(override val query: String, val reason: NanoFailure) : AppsReply
}

/**
 * Dónde se puede buscar música ([MusicSearchTarget]) y la app instalada que lo abre.
 *
 * @param playsFromSearch si la app sabe poner directamente lo pedido (`MEDIA_PLAY_FROM_SEARCH`);
 *   si no, se abre su búsqueda.
 */
class MusicDestination(val target: MusicSearchTarget, val app: AppEntry, val playsFromSearch: Boolean = false)

/**
 * Lo que pinta la barra.
 *
 * @param sections por orden de cercanía a la barra: la primera es la del mejor resultado, y dentro
 *   de cada una el primero es el mejor.
 * @param calculation resultado si lo escrito es una operación; entonces es lo que abre Enter.
 * @param quick alarma o temporizador que lo escrito pide, si no es una operación.
 * @param recents apps abiertas hace menos; solo se enseñan con la barra vacía.
 * @param recentPeople personas contactadas hace menos; también solo con la barra vacía.
 * @param channel el canal pedido delante del nombre («wa laura»): va primero en cada persona.
 * @param musicOffer poner lo escrito en la app de música cuando nada lo encuentra ([musicOffer]):
 *   sale junto al respaldo, sin quitarle Enter.
 */
class SearchState(
    val query: String = "",
    val sections: List<Pair<Section, List<Result>>> = emptyList(),
    val calculation: Calculation? = null,
    val quick: Quick? = null,
    val recents: List<AppEntry> = emptyList(),
    val recentPeople: List<Person> = emptyList(),
    val channel: Channel? = null,
    val needsRates: Boolean = false,
    val musicOffer: Quick.MusicSearch? = null
) {
    /**
     * Si [quick] es lo que abre Enter: la alarma y el temporizador empiezan por su palabra, la nota
     * por «+», las órdenes sobre una app por su verbo y las del teléfono y las respuestas al momento
     * son la frase entera; todas son inequívocas. La agenda decide con [agendaTakesEnter] y la
     * búsqueda de música con su `wins`.
     */
    val quickFirst: Boolean
        get() =
            when (quick) {
                null -> false
                is Quick.Agenda -> agendaTakesEnter(quick.strong, sections.isNotEmpty())
                is Quick.MusicSearch -> quick.wins
                else -> true
            }

    /** El resultado que abre Enter, si no hay cálculo ni manda [quick]. */
    val best: Result?
        get() = if (calculation == null && !quickFirst) sections.firstOrNull()?.second?.firstOrNull() else null

    /** Si sale la fila de respaldo («Preguntar a…»): hay algo escrito y nada lo encuentra ni se queda Enter. */
    val fallback: Boolean get() = query.isNotBlank() && calculation == null && sections.isEmpty() && !quickFirst
}

/**
 * Qué entiende la barra además de buscar, según los ajustes: notas, órdenes para el teléfono,
 * eventos o alarmas con nombre, respuestas al momento y, dentro de ellas, divisas (con red), y
 * poner música por búsqueda.
 */
class QuickOptions(
    val notes: Boolean,
    val phone: Boolean,
    val agenda: Boolean,
    val answers: Boolean,
    val currency: Boolean,
    val musicSearch: Boolean,
    // Las órdenes sobre una app («desinstalar X», «info X»), con «Acciones de app en la barra».
    val appActions: Boolean = false,
    // Un teléfono escrito como fila del marcador (`Prefs.searchDial`): quita Enter al respaldo.
    val dial: Boolean = true,
    // El idioma de las cifras del cálculo: el de la configuración, el mismo que usan las respuestas
    // (`answerText`). Con la app y el sistema en idiomas distintos, `Locale.getDefault()` podría no serlo.
    val numberLocale: Locale = Locale.getDefault()
)

/** @param music dónde buscar música, con la app de música por defecto delante ([musicDestinations]). */
class SearchSource(
    val index: List<IndexItem<Target>>,
    val usage: Usage,
    val recents: List<AppEntry>,
    val recentPeople: List<Person>,
    val music: List<MusicDestination>
)

internal fun sectionOf(target: Target) = when (target) {
    is Target.App -> Section.APPS

    is Target.Shortcut -> if (target.shortcut.isConversation) Section.PEOPLE else Section.SHORTCUTS

    is Target.Setting -> Section.SETTINGS

    is Target.AlisioSettings -> Section.SETTINGS

    // Es donde están las apps, no un ajuste: sale con ellas.
    is Target.Zones -> Section.APPS

    is Target.Contact -> Section.PEOPLE
}
