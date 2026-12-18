package dev.jesusmolano.alisio.feature.search

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.people.personKey
import dev.jesusmolano.alisio.core.people.withoutContacts
import dev.jesusmolano.alisio.core.search.IndexItem
import dev.jesusmolano.alisio.core.settings.SETTING_GROUPS
import dev.jesusmolano.alisio.core.settings.SETTING_OPTIONS
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.settings.SYSTEM_SETTINGS
import dev.jesusmolano.alisio.feature.settings.SETTING_GROUPS_NOT_SEARCHED
import dev.jesusmolano.alisio.feature.settings.SETTING_GROUP_TITLES
import dev.jesusmolano.alisio.feature.settings.SETTING_OPTION_TITLES
import dev.jesusmolano.alisio.feature.settings.SETTING_PAGE_SYNONYMS
import dev.jesusmolano.alisio.feature.settings.SettingTexts
import dev.jesusmolano.alisio.feature.settings.settingSynonyms
import dev.jesusmolano.alisio.feature.settings.settingTitle
import dev.jesusmolano.alisio.feature.settings.title

// El índice de la barra: apps, accesos directos, personas y ajustes como `IndexItem`. Lo compone
// `SearchViewModel` con sus flujos; aquí solo se construyen los elementos.

private const val ALISIO_SETTINGS_KEY = "setting:alisio"
internal const val ZONES_KEY = "alisio:zones"
internal const val TODAY_KEY = "alisio:today"

// Por debajo de 1 para que, a igual coincidencia, ganen la app y la persona de la agenda.
private const val CONVERSATION_WEIGHT = 0.95
private const val SHORTCUT_WEIGHT = 0.85
private const val SETTING_WEIGHT = 0.8

// Una opción de Alisio va tras su página: si lo escrito nombra la página, sale ella antes.
private const val OPTION_WEIGHT = 0.75

/**
 * La portada conserva la clave de siempre, para no perder su historial; cada sección añade la
 * suya, y cada opción o grupo ([focus]) la suya tras la de su página.
 */
internal fun alisioSettingsKey(page: SettingsDestination, focus: String? = null): String {
    val pageKey =
        if (page == SettingsDestination.COVER) ALISIO_SETTINGS_KEY else ALISIO_SETTINGS_KEY + ":" + page.id
    return if (focus == null) pageKey else "$ALISIO_SETTINGS_KEY:${page.id}:$focus"
}

internal fun settingIndexItems(text: (Int) -> String, settingTexts: SettingTexts): List<IndexItem<Target>> {
    val zonesLabel = text(R.string.zones_title)
    val todayLabel = text(R.string.today_title)
    return SYSTEM_SETTINGS.map { setting ->
        val label = text(setting.label)
        IndexItem<Target>(setting.key, label, Target.Setting(setting, label), setting.synonyms, SETTING_WEIGHT)
    } +
        alisioSettingIndexItems(text, settingTexts) +
        // Zonas hace de cajón de apps: se encuentra también por los nombres de siempre.
        IndexItem<Target>(
            key = ZONES_KEY,
            label = zonesLabel,
            payload = Target.Zones(zonesLabel),
            synonyms =
                listOf("zonas", "zones", "islas", "islands", "todas las apps", "all apps", "cajón", "drawer"),
            weight = SETTING_WEIGHT
        ) +
        IndexItem<Target>(
            key = TODAY_KEY,
            label = todayLabel,
            payload = Target.Today(todayLabel),
            synonyms = listOf("hoy", "today", "panel hoy", "today panel", "cierre", "círculo cercano"),
            weight = SETTING_WEIGHT
        )
}

/**
 * Los ajustes de Alisio en la barra: cada página, cada opción del registro y cada grupo con
 * título. Todo sale de `core/settings/SettingOption.kt` y de los títulos de sus filas, en los dos
 * idiomas ([settingTexts]): una opción nueva se encuentra sin tocar este archivo.
 */
internal fun alisioSettingIndexItems(text: (Int) -> String, settingTexts: SettingTexts): List<IndexItem<Target>> {
    val alisioSettingsLabel = text(R.string.settings_title)
    val pathFormat = text(R.string.settings_search_path)

    // Lo escrito en el otro idioma también encuentra: el título traducido cuenta como sinónimo.
    fun synonyms(label: String, @StringRes title: Int?, @ArrayRes array: Int?): List<String> =
        (title?.let(settingTexts::strings).orEmpty() + array?.let(settingTexts::arrays).orEmpty())
            .filter { it != label }
            .distinct()

    // Una opción que se llama como su página («Ahora» enciende Ahora) no sale aparte: serían dos
    // resultados iguales. Sus sinónimos pasan a la página, que ya la tiene arriba.
    val (namedLikePage, ownOptions) =
        SETTING_OPTIONS.partition { text(SETTING_OPTION_TITLES.getValue(it.id)) == text(it.destination.title()) }

    val pages =
        SettingsDestination.entries.map { page ->
            val label = text(page.title())
            val cover = page == SettingsDestination.COVER
            val folded =
                namedLikePage
                    .filter { it.destination == page }
                    .flatMap { option -> settingSynonyms(option.id)?.let(settingTexts::arrays).orEmpty() }
            IndexItem<Target>(
                key = alisioSettingsKey(page),
                label = label,
                payload = Target.AlisioSettings(label, page, alisioSettingsLabel.takeIf { !cover }),
                synonyms = (synonyms(label, page.title(), SETTING_PAGE_SYNONYMS[page]) + folded).distinct(),
                weight = SETTING_WEIGHT
            )
        }

    fun item(id: String, page: SettingsDestination, label: String, path: String, @ArrayRes array: Int?) =
        IndexItem<Target>(
            key = alisioSettingsKey(page, id),
            label = label,
            payload = Target.AlisioSettings(label, page, path, id),
            synonyms = synonyms(label, settingTitle(id), array),
            weight = OPTION_WEIGHT
        )

    val options =
        ownOptions.map { option ->
            val label = text(SETTING_OPTION_TITLES.getValue(option.id))
            val pageLabel = text(option.destination.title())
            // Un grupo que se llama como su opción no se repite: «Iconos › Forma › Forma» no dice más.
            val group = SETTING_GROUP_TITLES[option.group]?.let(text)?.takeIf { it != label }
            val path = group?.let { pathFormat.format(pageLabel, it) } ?: pageLabel
            item(option.id, option.destination, label, path, settingSynonyms(option.id))
        }
    // Las opciones de cada grupo por su nombre ya normalizado, para no repetir un grupo que se llama
    // como una de sus filas.
    val optionLabels =
        ownOptions.zip(options).groupBy({ it.first.group }, { it.second.normalized })
    // Los grupos con título son un resultado más («Teclado» lleva a sus dos filas), salvo los que
    // ya salen como una opción del mismo nombre, los de la portada, que ya es una página, y los que
    // se llaman como una búsqueda de otra cosa: Intro abriría Ajustes en vez de la web o el asistente.
    val groups =
        SETTING_GROUPS
            .filter { it.destination != SettingsDestination.COVER && it.id !in SETTING_GROUPS_NOT_SEARCHED }
            .mapNotNull { group ->
                val label = SETTING_GROUP_TITLES[group.id]?.let(text) ?: return@mapNotNull null
                item(group.id, group.destination, label, text(group.destination.title()), null)
                    .takeIf { it.normalized !in optionLabels[group.id].orEmpty() }
            }
    return pages + options + groups
}

internal fun indexItems(
    apps: List<AppEntry>?,
    shortcuts: List<ShortcutEntry>,
    people: List<Person>,
    settingItems: List<IndexItem<Target>>,
    lockOn: Boolean
): List<IndexItem<Target>> {
    // Una conversación con alguien de la agenda es esa persona: solo sale su tarjeta. Las demás
    // conversaciones (un grupo, alguien sin guardar) van con las personas, no con las acciones.
    val (conversations, actions) = shortcuts.partition { it.isConversation }
    // Con el candado, los accesos directos de una app oculta se tratan como ella: solo salen
    // con su nombre entero. Si no, una búsqueda a medias delataría la app escondida.
    fun exact(shortcut: ShortcutEntry) = lockOn && shortcut.app.hidden
    return people.map { IndexItem<Target>(personKey(it.lookupKey), it.name, Target.Contact(it)) } +
        conversations
            .withoutContacts(people.map { it.name }) { it.label }
            .map {
                IndexItem<Target>(
                    it.key,
                    it.label,
                    Target.Shortcut(it),
                    weight = CONVERSATION_WEIGHT,
                    exactOnly = exact(it)
                )
            } +
        apps.orEmpty().map { app ->
            // El nombre de la app sigue encontrándola aunque se vea con otro. Una oculta solo sale con
            // uno de los dos nombres entero.
            IndexItem<Target>(
                key = app.key.toString(),
                label = app.label,
                payload = Target.App(app),
                synonyms = if (app.renamed) listOf(app.originalLabel) else emptyList(),
                exactOnly = app.hidden,
                synonymsAreNames = true
            )
        } +
        actions.map {
            IndexItem<Target>(
                it.key,
                it.label,
                Target.Shortcut(it),
                weight = SHORTCUT_WEIGHT,
                exactOnly = exact(it)
            )
        } +
        settingItems
}
