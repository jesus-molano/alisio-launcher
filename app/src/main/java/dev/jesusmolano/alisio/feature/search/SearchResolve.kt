package dev.jesusmolano.alisio.feature.search

import dev.jesusmolano.alisio.core.agenda.parseAgenda
import dev.jesusmolano.alisio.core.ai.Named
import dev.jesusmolano.alisio.core.ai.NanoIntent
import dev.jesusmolano.alisio.core.ai.resolveName
import dev.jesusmolano.alisio.core.apps.Removal
import dev.jesusmolano.alisio.core.calc.CurrencyQuery
import dev.jesusmolano.alisio.core.calc.DatedRates
import dev.jesusmolano.alisio.core.calc.NumberSymbols
import dev.jesusmolano.alisio.core.calc.calculate
import dev.jesusmolano.alisio.core.calc.convertCurrency
import dev.jesusmolano.alisio.core.calc.convertUnits
import dev.jesusmolano.alisio.core.calc.parseCurrencyQuery
import dev.jesusmolano.alisio.core.calc.percentAnswer
import dev.jesusmolano.alisio.core.command.hasMusicPrefix
import dev.jesusmolano.alisio.core.command.isMusicCommand
import dev.jesusmolano.alisio.core.command.musicSearchWins
import dev.jesusmolano.alisio.core.command.parseMusicSearch
import dev.jesusmolano.alisio.core.command.parsePhoneCommand
import dev.jesusmolano.alisio.core.command.settingId
import dev.jesusmolano.alisio.core.extras.parseClockCommand
import dev.jesusmolano.alisio.core.media.musicOffer
import dev.jesusmolano.alisio.core.notes.parseNoteCommand
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.people.parseChannelPrefix
import dev.jesusmolano.alisio.core.search.AppVerb
import dev.jesusmolano.alisio.core.search.dialable
import dev.jesusmolano.alisio.core.search.namesApp
import dev.jesusmolano.alisio.core.search.ownersOf
import dev.jesusmolano.alisio.core.search.parseAppCommand
import dev.jesusmolano.alisio.core.search.search
import dev.jesusmolano.alisio.core.search.toSections
import dev.jesusmolano.alisio.core.search.withoutRepeated
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.core.time.daysUntil
import dev.jesusmolano.alisio.core.time.timeIn
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.contacts.Person
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

// Lo que lo escrito o lo entendido por Nano pide hacer: la orden, la respuesta o el resultado de la
// barra. `SearchViewModel.search` y `SearchViewModel.geminiIntent` delegan aquí.

/**
 * El cuerpo de `SearchViewModel.search`. [musicApp] es la app de música por defecto
 * (`MusicStarter.app`); solo se lee si ninguna orden anterior ha leído lo escrito.
 */
internal fun searchNow(
    query: String,
    source: SearchSource,
    options: QuickOptions,
    rates: DatedRates?,
    hasChannel: (Person, Channel) -> Boolean,
    musicApp: () -> AppEntry?,
    clock: Clock
): SearchState {
    // «+ texto» es una nota antes que cualquier otra cosa: el «+» del principio no busca nada.
    if (options.notes) {
        parseNoteCommand(query)?.let { note ->
            return SearchState(query, quick = Quick.Note(note), recents = source.recents)
        }
    }
    // «wa laura»: solo las personas que tienen ese canal, buscadas por lo que va detrás del verbo.
    // Si nadie lo tiene, lo escrito se busca tal cual (puede ser una app que empieza así).
    parseChannelPrefix(query)?.let { prefix ->
        val people =
            search(source.index, prefix.name, source.usage)
                .filter { hit ->
                    val person = (hit.item.payload as? Target.Contact)?.person
                    person != null && hasChannel(person, prefix.channel)
                }
                .take(Section.PEOPLE.limit)
                .map { Result(it.item.payload, it.positions) }
        if (people.isNotEmpty()) {
            return SearchState(
                query,
                listOf(Section.PEOPLE to people),
                recents = source.recents,
                channel = prefix.channel
            )
        }
    }
    val calculated = calculate(query, NumberSymbols.of(options.numberLocale))
    // Un teléfono tecleado tal cual («+34600123456») no es una cuenta aunque se pueda leer como tal.
    val dial = if (options.dial) dialable(query, calculated != null) else null
    val calculation = calculated.takeIf { dial == null }
    // Una conversión de divisas escrita con el interruptor encendido: la pantalla pide los tipos
    // con [SearchViewModel.requestRates]. Buscar solo lee: [SearchViewModel.search] corre en el
    // hilo principal o fuera de él.
    val currency =
        if (calculation == null && options.answers && options.currency) parseCurrencyQuery(query) else null
    // Una operación gana a todo: lo que se lee como cuenta no se interpreta además como orden.
    // La agenda va la última: «alarma 7:30» sin etiqueta sigue siendo del reloj, y las órdenes
    // del teléfono son frases cerradas que nunca llevan fecha. Las respuestas van justo antes
    // que ella: «días hasta 25 dic» no es un evento llamado «días hasta» (docs/PLAN.md, fase 7).
    // Quién tiene el teléfono escrito: sale en Personas, aunque su nombre no se parezca a lo escrito.
    val owners =
        if (dial == null) {
            emptyList()
        } else {
            ownersOf(dial.number, source.index.mapNotNull { (it.payload as? Target.Contact)?.person }) { it.phones }
        }
    // El teléfono va primero: solo lleva cifras y separadores, así que ninguna otra orden lo lee.
    val quick =
        if (calculation == null) {
            dial?.let { Quick.Dial(it, owners) }
                ?: parseClockCommand(query)?.let(Quick::Clock)
                ?: parsePhoneCommand(query)?.takeIf { options.phone }?.let(Quick::Phone)
                ?: quickAppAction(query, options, source)
                ?: musicApp()?.takeIf { isMusicCommand(query) }?.let(Quick::Music)
                ?: quickAnswer(query, options, currency, rates, clock)?.let { Quick.Answer(it, query) }
                ?: if (options.agenda) quickAgenda(query, clock) else null
        } else {
            null
        }
    // La orden ya abre su ajuste: «wifi» no enseña además la fila del ajuste Wi‑Fi. Se quita antes
    // de repartir en secciones para que no ocupe el sitio de otro ajuste.
    val repeated = (quick as? Quick.Phone)?.command?.settingId
    val found =
        search(source.index, query, source.usage)
            .withoutRepeated(repeated) { (it.item.payload as? Target.Setting)?.setting?.commandId }
            .toSections(sectionOf = { sectionOf(it.item.payload) }, limitOf = Section::limit)
            .map { (section, hits) -> section to hits.map { Result(it.item.payload, it.positions, it.matched) } }
    // Los dueños del número ocupan Personas, sin letras en acento: no coincide el nombre, sino el número.
    val sections =
        if (owners.isEmpty()) {
            found
        } else {
            val people = owners.take(Section.PEOPLE.limit).map { Result(Target.Contact(it), IntArray(0)) }
            listOf(Section.PEOPLE to people) + found.filterNot { it.first == Section.PEOPLE }
        }
    // La búsqueda de música va la última de la cadena: «pon wifi» o «pon alarma 7» ya son otra
    // orden, y «pon mañana 9 dentista» lo suele tomar antes la agenda como evento «pon dentista».
    // Necesita las secciones para saber si deja Enter al mejor resultado.
    val musicSearch =
        if (calculation == null && quick == null) quickMusicSearch(query, options, source, sections, clock) else null
    // Sin prefijo y sin nada más que enseñar, se ofrece igual, pero sin Enter (lo escrito puede ser
    // una pregunta para el respaldo). Con prefijo, si `parseMusicSearch` la ha rechazado, es otra
    // orden escrita a medias («pon alarma 7»), no música. Tampoco mientras se esperan los tipos de
    // cambio: la fila sería la conversión en cuanto lleguen.
    val offer =
        if (calculation == null && quick == null && musicSearch == null && currency == null) {
            musicOffer(
                query,
                options.musicSearch,
                nothingElse = sections.isEmpty() && !hasMusicPrefix(query),
                hasDestination = source.music.isNotEmpty()
            )
                ?.let { Quick.MusicSearch(it, source.music, wins = false) }
        } else {
            null
        }
    return SearchState(
        query,
        sections,
        calculation,
        quick ?: musicSearch,
        source.recents,
        source.recentPeople,
        needsRates = currency != null,
        musicOffer = offer
    )
}

/**
 * Lee «desinstalar spotify» o «info spotify» si la opción está encendida. Solo con una app que lo
 * escrito nombre entera o por su principio ([namesApp]): la fila se queda Enter, y unas letras
 * sueltas podrían señalar otra. Sin nada que quitar ([Removal.NONE]) no hay fila de desinstalar.
 */
private fun quickAppAction(query: String, options: QuickOptions, source: SearchSource): Quick.AppAction? {
    if (!options.appActions) return null
    val command = parseAppCommand(query) ?: return null
    val app =
        search(source.index, command.name, source.usage)
            .firstNotNullOfOrNull { (it.item.payload as? Target.App)?.app }
            ?.takeIf { namesApp(command.name, listOf(it.label, it.originalLabel)) }
            ?: return null
    if (command.verb == AppVerb.UNINSTALL && app.removal == Removal.NONE) return null
    return Quick.AppAction(command.verb, app)
}

/** Lee «pon godsmack» si la opción está encendida y hay dónde ponerlo. */
private fun quickMusicSearch(
    query: String,
    options: QuickOptions,
    source: SearchSource,
    sections: List<Pair<Section, List<Result>>>,
    clock: Clock
): Quick.MusicSearch? {
    if (!options.musicSearch || source.music.isEmpty()) return null
    val text = parseMusicSearch(query) { rest -> options.agenda && quickAgenda(rest, clock) != null } ?: return null
    val bestTitle = sections.firstOrNull()?.second?.firstOrNull()?.target?.title
    return Quick.MusicSearch(text, source.music, wins = musicSearchWins(query, bestTitle))
}

/**
 * Lee lo escrito como respuesta al momento. Las unidades van antes que las divisas: «libra» es
 * las dos cosas y la otra mitad decide («10 libras a kg» frente a «10 libras a euros»).
 */
private fun quickAnswer(
    query: String,
    options: QuickOptions,
    currency: CurrencyQuery?,
    rates: DatedRates?,
    clock: Clock
): InlineAnswer? {
    if (!options.answers) return null
    convertUnits(query)?.let { return InlineAnswer.Units(it) }
    percentAnswer(query)?.let { return InlineAnswer.Percent(it) }
    // Sin tipos todavía no hay fila; lo demás se sigue leyendo, aunque una divisa nunca es una hora.
    if (currency != null && rates != null) {
        convertCurrency(currency, rates.rates)?.let { return InlineAnswer.Money(it, rates.date) }
    }
    val now = Instant.ofEpochMilli(clock.now())
    timeIn(query, now)?.let { return InlineAnswer.Time(it) }
    return daysUntil(query, now.atZone(ZoneId.systemDefault()).toLocalDate())?.let(InlineAnswer::Days)
}

/** Lee lo escrito como evento o alarma con nombre, con la hora y la zona de ahora. */
private fun quickAgenda(query: String, clock: Clock): Quick.Agenda? {
    val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(clock.now()), ZoneId.systemDefault())
    return parseAgenda(query, now)?.let { Quick.Agenda(it, now) }
}

/**
 * Busca en el teléfono los nombres que ha copiado Nano. Las personas, solo entre las que se pueden
 * llamar o escribir. Las apps, solo entre las visibles: una oculta, en pausa o que el sistema pide
 * no sugerir no se resuelve nunca, ni con el candado apagado (la búsqueda normal solo la da con su
 * nombre entero, y una orden no debe saltarse esa regla).
 */
internal fun intentAction(
    intent: NanoIntent,
    now: ZonedDateTime,
    people: List<Person>,
    apps: List<AppEntry>?
): IntentAction = when (intent) {
    is NanoIntent.Agenda -> IntentAction.Agenda(Quick.Agenda(intent.command, now))

    is NanoIntent.Call ->
        IntentAction.Call(
            intent.contact,
            resolveName(intent.contact, people.map { Named(listOf(it.name), it, it.canCall) }),
            intent.channel
        )

    is NanoIntent.Message ->
        IntentAction.Message(
            intent.contact,
            resolveName(intent.contact, people.map { Named(listOf(it.name), it, it.canMessage) }),
            intent.channel,
            intent.text
        )

    is NanoIntent.OpenApp ->
        IntentAction.OpenApp(
            intent.name,
            resolveName(
                intent.name,
                apps.orEmpty().map { app ->
                    Named(
                        listOf(app.label, app.originalLabel).distinct(),
                        app,
                        visible = !app.hidden && !app.suspended && !app.hideFromSuggestions
                    )
                }
            )
        )
}

// Quién puede salir en una orden de llamar o de escribir: sin teléfono ni fila de WhatsApp, la fila
// no tendría por dónde contactar.
private val Person.canCall: Boolean get() = phone != null || Channel.WHATSAPP_CALL in whatsappRows
private val Person.canMessage: Boolean get() = phone != null || Channel.WHATSAPP_CHAT in whatsappRows
