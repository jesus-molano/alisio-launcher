package dev.jesusmolano.alisio.feature.search

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.looksLikeCommand
import dev.jesusmolano.alisio.core.ai.offersGemini
import dev.jesusmolano.alisio.core.calc.Calculation
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.people.personKey
import dev.jesusmolano.alisio.core.search.SearchRecents
import dev.jesusmolano.alisio.core.search.highlightRuns
import dev.jesusmolano.alisio.core.search.namesApp
import dev.jesusmolano.alisio.core.search.offersFindApps
import dev.jesusmolano.alisio.data.ai.GeminiReply
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.contacts.ContactPhotos
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.feature.people.ChannelButton
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.feature.settings.icon
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

private const val ROW_CHANNELS = 3

// Los accesos propios que caben bajo la mejor app sin apartar la fila de Enter de la barra.
private const val BEST_APP_SHORTCUTS = 3

/**
 * Lo que la barra enseña con el campo vacío; [mode] dice si salen las apps, las personas o nada.
 * Mantener una persona abre [onPersonMenu], donde se la quita de Recientes.
 */
internal fun LazyListScope.recents(
    state: SearchState,
    mode: SearchRecents,
    photos: ContactPhotos?,
    onOpen: (Target) -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onPersonMenu: (Person) -> Unit,
    appOptions: Boolean,
    personActions: @Composable RowScope.(Person) -> Unit
) {
    val apps = if (mode.showsApps) state.recents else emptyList()
    val people = if (mode.showsPeople) state.recentPeople else emptyList()
    items(apps.size, key = { apps[it].key.toString() }) { index ->
        val app = apps[index]
        ItemRow(
            title = AnnotatedString(app.label),
            icon = app.icon,
            onLongClick = { onAppMenu(app) },
            onLongClickLabel = stringResource(R.string.dock_app_menu),
            actions = if (appOptions) ({ AppOptionsButton(app.label) { onAppMenu(app) } }) else null,
            onClick = { onOpen(Target.App(app)) }
        )
    }
    if (apps.isNotEmpty()) item { SectionLabel(stringResource(R.string.search_section_recents)) }
    items(people.size, key = { personKey(people[it].lookupKey) }) { index ->
        val person = people[index]
        ItemRow(
            title = AnnotatedString(person.name),
            icon = rememberContactPhoto(person, photos),
            avatarName = person.name,
            actions = { personActions(person) },
            onLongClick = { onPersonMenu(person) },
            onLongClickLabel = stringResource(R.string.search_person_menu),
            onClick = { onOpen(Target.Contact(person)) }
        )
    }
    if (people.isNotEmpty()) item { SectionLabel(stringResource(R.string.search_section_people)) }
}

internal fun LazyListScope.results(
    state: SearchState,
    photos: ContactPhotos?,
    assistant: String?,
    assistantIcon: Bitmap?,
    onOpen: (Target) -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onCopy: (Calculation) -> Unit,
    onQuick: (Quick) -> Unit,
    onMusicIn: (Quick.MusicSearch, MusicDestination) -> Unit,
    onFallback: (String) -> Unit,
    hiddenLock: Boolean,
    gemini: GeminiSlot?,
    appOptions: Boolean,
    appShortcuts: Boolean,
    shortcutsOf: (AppEntry) -> List<ShortcutEntry>,
    dial: DialHandlers,
    personActions: @Composable RowScope.(Person) -> Unit
) {
    val quick = state.quick
    // Los accesos propios bajo la mejor app solo si lo escrito la nombra ([namesApp]) y sin repetir
    // los que ya salen en su sección.
    val bestApp = (state.best?.target as? Target.App)?.app
    val namesBest = bestApp != null && namesApp(state.query, listOf(bestApp.label, bestApp.originalLabel))
    val bestShortcuts =
        if (appShortcuts && bestApp != null && namesBest) {
            val shown =
                state.sections
                    .flatMap { (_, results) -> results.map { it.target } }
                    .mapNotNull { (it as? Target.Shortcut)?.shortcut?.key }
                    .toSet()
            shortcutsOf(bestApp).filterNot { it.key in shown }.take(BEST_APP_SHORTCUTS)
        } else {
            emptyList()
        }
    if (quick != null && state.quickFirst) quickRow(quick, onQuick, onMusicIn, dial = dial)
    state.calculation?.let { result ->
        item(key = "calc") {
            ItemRow(
                title = AnnotatedString(result.shown),
                leadingIcon = R.drawable.ic_calculate,
                // La cuenta escrita, para comprobar de un vistazo que el resultado es de lo que se quería.
                subtitle = state.query.trim(),
                enterTarget = true,
                stateDescription = enterState(),
                numeral = true,
                onClickLabel = stringResource(R.string.search_do_copy),
                onClick = { onCopy(result) }
            )
        }
    }
    if (state.fallback) {
        item(key = "fallback") {
            val query = state.query.trim()
            val title =
                if (assistant != null) {
                    stringResource(R.string.search_ask_assistant, assistant, query)
                } else {
                    stringResource(R.string.search_ask_web, query)
                }
            ItemRow(
                title = AnnotatedString(title),
                // El icono dice a dónde va la pregunta: a la app del asistente o a un buscador.
                icon = assistantIcon.takeIf { assistant != null },
                leadingIcon = if (assistant != null) R.drawable.ic_auto_awesome else R.drawable.ic_search,
                // El título lleva lo escrito: en una línea, con la letra grande, se cortaba la pregunta.
                titleLines = 2,
                enterTarget = true,
                stateDescription = enterState(),
                onClick = { onFallback(state.query) }
            )
        }
    }
    // Encima del respaldo y sin Enter: la respuesta, si ya se ha pedido, o la oferta de pedirla. Con
    // resultados la oferta va arriba del todo (al final de la lista): no aparta la fila de Enter de la barra.
    if (gemini != null) {
        // La orden entendida va más cerca de la barra que la respuesta: si lo escrito parece una
        // orden, es lo que más probablemente se quiere. Sin Enter, como todo lo de Gemini.
        val intent = gemini.intent
        if (intent != null) {
            item(key = "gemini-intent") {
                GeminiIntentRow(
                    reply = intent,
                    handlers = gemini.intentHandlers,
                    onRetry = gemini.onUnderstand,
                    onAnswer = gemini.onAsk.takeIf { gemini.reply == null && gemini.offered }
                )
            }
        }
        // Las apps que sirven van antes que la respuesta: si lo escrito describe una app, abrirla es
        // lo que se quiere. Ni la oferta ni sus filas toman Enter, y solo se piden con un toque.
        val apps = gemini.apps
        if (apps != null) {
            item(key = "gemini-apps") {
                GeminiAppsResult(
                    reply = apps,
                    onOpen = gemini.onOpenApp,
                    onAppMenu = onAppMenu,
                    onRetry = gemini.onRetryApps
                )
            }
        }
        val reply = gemini.reply
        if (reply != null) {
            item(key = "gemini-answer") {
                GeminiAnswerCard(
                    reply = reply,
                    title = gemini.question,
                    continueLabel = gemini.continueLabel,
                    onRetry = gemini.onAsk,
                    onCopy = gemini.onCopy,
                    onContinue = gemini.onContinue
                )
            }
        }
        // Lo que aún se puede pedir, en una sola pieza (criterio 1 del dueño): tres filas de Gemini
        // seguidas tapaban el respaldo. Detrás de lo ya pedido, como las filas a las que sustituye.
        if (state.fallback && gemini.hasOffers) item(key = "gemini-offers") { GeminiOffersFor(gemini) }
    }
    // Encima del respaldo y sin Enter: lo escrito puede ser una pregunta, no una canción.
    state.musicOffer?.let { offer ->
        item(key = "music-offer") {
            MusicSearchRow(offer, enter = false, onPlay = { onQuick(offer) }, onSearchIn = { onMusicIn(offer, it) })
        }
    }
    state.sections.forEachIndexed { sectionIndex, (section, results) ->
        items(results.size, key = { "${section.name}:$it" }) { index ->
            val result = results[index]
            val best = result === state.best
            val target = result.target
            val shortcuts = if (best) bestShortcuts else emptyList()
            // La app de la fila, también la dueña de un acceso directo: mantenerlo pulsado lleva a su
            // Interior, donde se puede quitar de fijados.
            val ownerApp =
                when (target) {
                    is Target.App -> target.app
                    is Target.Shortcut -> target.shortcut.app
                    else -> null
                }
            val rowActions: (@Composable RowScope.() -> Unit)? =
                when {
                    target is Target.Contact -> ({ personActions(target.person) })

                    target is Target.App && appOptions -> {
                        val app = target.app
                        ({ AppOptionsButton(app.label) { onAppMenu(app) } })
                    }

                    else -> null
                }
            Column {
                ItemRow(
                    title = highlight(target.title, result.positions, AlisioTokens.Accent),
                    icon = if (target is Target.Contact) rememberContactPhoto(target.person, photos) else target.icon,
                    avatarName = (target as? Target.Contact)?.person?.name,
                    leadingIcon =
                        when (target) {
                            is Target.Zones -> R.drawable.ic_zones

                            is Target.Setting -> R.drawable.ic_settings

                            // Cada sección con su dibujo, para no confundirla con un ajuste del sistema.
                            is Target.AlisioSettings -> target.page.icon()

                            else -> null
                        },
                    // Con el candado, lo de una app oculta lleva el candado: abrirlo pedirá la huella.
                    titleMark = R.drawable.ic_lock.takeIf { hiddenLock && ownerApp?.hidden == true },
                    subtitle =
                        when (target) {
                            // Oculta: se dice, porque no sale en ningún otro sitio. Renombrada y encontrada
                            // por su nombre de siempre: se dice ese nombre, que es lo que se ha escrito.
                            is Target.App ->
                                when {
                                    target.app.hidden && hiddenLock -> stringResource(R.string.search_app_locked)

                                    target.app.hidden -> stringResource(R.string.search_app_hidden)

                                    target.app.renamed && result.positions.isEmpty() ->
                                        stringResource(R.string.name_original, target.app.originalLabel)

                                    else -> null
                                }

                            is Target.Shortcut -> target.shortcut.app.label

                            // Su grupo ya se llama «Ajustes».
                            is Target.Setting -> null

                            // Una sección dice de qué ajustes es y una opción, su página y su grupo; la
                            // portada ya lo lleva en el nombre. Si lo que coincidió fue otra palabra, se
                            // dice, porque el título puede no parecerse a lo escrito («velo»).
                            is Target.AlisioSettings ->
                                target.section?.let { section ->
                                    result.matched?.let {
                                        stringResource(R.string.settings_search_path_term, section, it)
                                    } ?: section
                                }

                            is Target.Zones -> null

                            is Target.Contact -> null
                        },
                    enterTarget = best,
                    stateDescription = enterState(best),
                    onClickLabel = stringResource(R.string.search_do_open),
                    onLongClick = ownerApp?.let { app -> { onAppMenu(app) } },
                    onLongClickLabel = stringResource(R.string.dock_app_menu).takeIf { ownerApp != null },
                    actions = rowActions,
                    onClick = { onOpen(target) }
                )
                AppShortcutChips(
                    labels = shortcuts.map { it.label },
                    onOpen = { onOpen(Target.Shortcut(shortcuts[it])) },
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
                )
            }
        }
        item {
            SectionLabel(
                stringResource(
                    when (section) {
                        Section.PEOPLE -> R.string.search_section_people
                        Section.APPS -> R.string.search_section_apps
                        Section.SHORTCUTS -> R.string.search_section_shortcuts
                        Section.SETTINGS -> R.string.search_section_settings
                    }
                )
            )
        }
        // Un evento débil cede Enter a la mejor sección, pero sigue a un toque justo detrás de ella.
        if (sectionIndex == 0 && quick != null && !state.quickFirst) {
            quickRow(quick, onQuick, onMusicIn, enter = false, dial = dial)
        }
    }
    // Con resultados, arriba del todo (al final de la lista): no aparta la fila de Enter de la barra.
    if (gemini != null && gemini.hasOffers && !state.fallback) {
        item(key = "gemini-offers") { GeminiOffersFor(gemini) }
    }
}

@Composable
private fun GeminiOffersFor(gemini: GeminiSlot) {
    GeminiOffers(gemini.icon, gemini.understandOffer, gemini.appsOffer, gemini.askOffer, gemini.web)
}

/**
 * Lo que la lista de resultados necesita de Gemini para lo escrito.
 *
 * @param reply la respuesta, solo si es de [question]; `null` si no se ha pedido.
 * @param offered si se ofrece preguntarle ([offersGemini]).
 * @param intent lo entendido como orden, solo si es de [question]; `null` si no se ha pedido.
 * @param intentOffered si se ofrece «Entender con Gemini» ([looksLikeCommand]).
 * @param apps las apps que sirven, solo si son de [question]; `null` si no se han pedido.
 * @param appsOffered si se ofrece «Buscar apps que sirvan» ([offersFindApps]).
 * @param onRetryApps vuelve a preguntar sin mirar la memoria de respuestas.
 * @param web «Buscar antes en internet» encendido: la oferta de responder dice que sale a la red.
 */
internal class GeminiSlot(
    val reply: GeminiReply?,
    val offered: Boolean,
    val web: Boolean,
    val question: String,
    val icon: Bitmap?,
    val continueLabel: String?,
    val onAsk: () -> Unit,
    val onCopy: (GeminiAnswer) -> Unit,
    val onContinue: () -> Unit,
    val intent: IntentReply?,
    val intentOffered: Boolean,
    val onUnderstand: () -> Unit,
    val apps: AppsReply?,
    val appsOffered: Boolean,
    val onFindApps: () -> Unit,
    val onRetryApps: () -> Unit,
    val onOpenApp: (AppEntry) -> Unit,
    val intentHandlers: IntentHandlers
) {
    // Lo que aún se puede pedir: lo ya pedido sale con su resultado y deja de ofrecerse.
    val understandOffer: (() -> Unit)? get() = onUnderstand.takeIf { intent == null && intentOffered }
    val appsOffer: (() -> Unit)? get() = onFindApps.takeIf { apps == null && appsOffered }
    val askOffer: (() -> Unit)? get() = onAsk.takeIf { reply == null && offered }
    val hasOffers: Boolean get() = understandOffer != null || appsOffer != null || askOffer != null
}

internal val Target.title: String
    get() =
        when (this) {
            is Target.App -> app.label
            is Target.Shortcut -> shortcut.label
            is Target.Setting -> label
            is Target.AlisioSettings -> label
            is Target.Zones -> label
            is Target.Contact -> person.name
        }

private val Target.icon
    get() =
        when (this) {
            is Target.App -> app.icon
            is Target.Shortcut -> shortcut.app.icon
            is Target.Setting -> null
            is Target.AlisioSettings -> null
            is Target.Zones -> null
            is Target.Contact -> null
        }

/** Pinta en acento los tramos del título que coinciden con lo escrito ([highlightRuns]). */
private fun highlight(title: String, positions: IntArray, accent: Color): AnnotatedString = buildAnnotatedString {
    append(title)
    highlightRuns(positions, title).forEach { run ->
        addStyle(SpanStyle(color = accent), run.first, run.last + 1)
    }
}

/**
 * El botón ⋮ de una fila de app: abre su Interior, lo mismo que mantenerla pulsada, pero a la vista.
 * Sin él, desinstalar o ver la ficha desde la barra dependía de conocer el gesto.
 */
@Composable
internal fun AppOptionsButton(label: String, onClick: () -> Unit) {
    RoundIconButton(
        icon = R.drawable.ic_more_vert,
        description = stringResource(R.string.search_app_options, label),
        tint = AlisioTokens.TextSecondary,
        onClick = onClick
    )
}

/**
 * Los accesos propios de la mejor app, en chips bajo su fila y dentro de la misma pieza, como las
 * herramientas de lo copiado ([ClipToolRow]). Solo texto: el icono de la app ya va en la fila.
 */
@Composable
internal fun AppShortcutChips(labels: List<String>, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (labels.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label -> Chip(label = label, onClick = { onOpen(index) }) }
    }
}

/**
 * Los primeros canales de una persona como botones dentro de su fila: se contacta con un toque, sin
 * abrir la tarjeta. El primero es el principal; el resto de canales está en la tarjeta.
 */
@Composable
internal fun PersonActions(
    person: Person,
    channelsOf: (Person) -> List<Channel>,
    whatsappIcon: Bitmap?,
    onContact: (Person, Channel, Boolean) -> Unit
) {
    channelsOf(person).take(ROW_CHANNELS).forEachIndexed { index, channel ->
        ChannelButton(
            channel = channel,
            personName = person.name,
            onClick = { onContact(person, channel, true) },
            whatsappIcon = whatsappIcon,
            main = index == 0
        )
    }
}
