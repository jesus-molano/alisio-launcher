package dev.jesusmolano.alisio.core.settings

import dev.jesusmolano.alisio.core.lock.LOCKED_APPS_KEY
import dev.jesusmolano.alisio.core.pause.PAUSED_APPS_KEY

/**
 * Una opción de los ajustes de Alisio, en su único sitio (docs/AJUSTES.md §1.4 y §5). El buscador la
 * encuentra, la página la desplaza a la vista y la resalta, y «De serie» restaura sus claves.
 *
 * @param id estable (también va en el historial de la barra): «página.opción».
 * @param group el grupo donde vive ([SettingGroup.id]).
 * @param prefsKeys los nombres de las claves de DataStore que guarda; vacío en acciones y enlaces.
 * @param dependsOn la opción que tiene que estar elegida para que esta salga: sin ella compuesta, se
 *   resalta la madre y se dice de qué depende.
 */
data class SettingOption(
    val id: String,
    val destination: SettingsDestination,
    val group: String,
    val prefsKeys: Set<String> = emptySet(),
    val dependsOn: String? = null
)

/**
 * Un grupo de una página de los ajustes. Es el destino de los enlaces que llevan a un grupo entero
 * (las secciones del panel de Gemini, los requisitos) y el sitio de reserva cuando una fila no sale.
 */
data class SettingGroup(val id: String, val destination: SettingsDestination)

/**
 * Las claves de DataStore que no son una opción: estado del teléfono o listas que se rellenan solas
 * (los colores recientes, la última app de música, los nombres de las islas fijas). No las tiene
 * ningún [SettingOption] y «De serie» no las toca.
 */
val INTERNAL_PREFS_KEYS: Set<String> =
    setOf(
        "welcome_done",
        "onboarding_skipped",
        "last_backup",
        "last_music_app",
        "recent_accents",
        "night_dnd_ours",
        "zone_name_daily",
        "zone_name_dev",
        "zone_name_system",
        "zone_name_rest",
        LOCKED_APPS_KEY,
        PAUSED_APPS_KEY
    )

private fun groups(page: SettingsDestination, vararg ids: String) = ids.map { SettingGroup(it, page) }

/** Los grupos de cada página, en el orden de la página (docs/AJUSTES.md §3). */
val SETTING_GROUPS: List<SettingGroup> =
    groups(SettingsDestination.COVER, "cover.alisio") +
        groups(
            SettingsDestination.LOOK,
            "look.styles",
            "look.accent",
            "look.night_accent",
            "look.line",
            "look.wallpaper",
            "look.rotation",
            "look.surfaces",
            "look.plate",
            "look.font",
            "look.motion",
            "look.screen"
        ) +
        groups(SettingsDestination.ICONS, "icons.style", "icons.shape", "icons.size", "icons.live", "icons.app") +
        groups(
            SettingsDestination.HOME,
            "home.clock",
            "home.clock_behavior",
            "home.date",
            "home.glance",
            "home.notes",
            "home.music"
        ) +
        groups(SettingsDestination.DOCK, "dock.slots", "dock.labels", "dock.dots", "dock.swipe") +
        groups(
            SettingsDestination.NOW,
            "now.top",
            "now.day_brief",
            "now.messages",
            "now.more",
            "now.inputs",
            "now.silenced"
        ) +
        groups(
            SettingsDestination.SEARCH,
            "search.bar",
            "search.keyboard",
            "search.out",
            "search.people",
            "search.apps",
            "search.commands",
            "search.answers"
        ) +
        groups(SettingsDestination.GESTURES, "gestures.home", "gestures.trace", "gestures.touch") +
        groups(
            SettingsDestination.GEMINI,
            "gemini.top",
            "gemini.bar",
            "gemini.now",
            "gemini.notes",
            "gemini.zones"
        ) +
        groups(
            SettingsDestination.SCENES,
            "scenes.top",
            "scenes.car",
            "scenes.night",
            "scenes.night_look",
            "scenes.night_dock_islands",
            "scenes.night_alerts",
            "scenes.headphones"
        ) +
        groups(
            SettingsDestination.ZONES,
            "zones.top",
            "zones.islands",
            "zones.look",
            "zones.order",
            "zones.hidden",
            "zones.protection"
        ) +
        groups(SettingsDestination.TODAY, "today.sections", "today.people", "today.food")

/** Arma las opciones de una página: el grupo se escribe sin la página delante. */
private class Page(val destination: SettingsDestination) {
    val options = ArrayList<SettingOption>()

    fun option(id: String, group: String, vararg keys: String, dependsOn: String? = null) {
        val page = destination.id
        options +=
            SettingOption("$page.$id", destination, "$page.$group", keys.toSet(), dependsOn?.let { "$page.$it" })
    }
}

private fun page(destination: SettingsDestination, build: Page.() -> Unit): List<SettingOption> =
    Page(destination).apply(build).options

/**
 * Todas las opciones de los ajustes, página a página y en su orden. Las claves son los nombres de
 * DataStore (`AlisioSettings`), los mismos que viajan en la copia.
 */
val SETTING_OPTIONS: List<SettingOption> =
    page(SettingsDestination.COVER) {
        option("backup_save", "alisio")
        option("backup_load", "alisio")
        option("welcome", "alisio")
    } +
        page(SettingsDestination.LOOK) {
            // Los estilos guardados son una lista personal: «De serie» no los borra (PERSONAL_PREFS_KEYS).
            option("my_styles", "styles", "saved_styles")
            option("save_style", "styles")
            option("accent_color", "accent", "accent")
            option("custom_accent", "accent", "custom_accent", dependsOn = "accent_color")
            option("day_accent", "night_accent", "day_accent")
            option("night_tone", "night_accent", "night_accent", "custom_night_accent")
            option("line_tint", "line", "line_tint", "line_custom")
            option("line_width", "line", "line_width")
            option("wallpaper_picker", "wallpaper")
            option("wallpaper_apps", "wallpaper")
            option("wallpaper_dim", "wallpaper", "wallpaper_dim")
            option("wallpaper_folder", "rotation", "wallpaper_folder")
            option("wallpaper_rotation", "rotation", "wallpaper_rotation", dependsOn = "wallpaper_folder")
            option("surface_tone", "surfaces", "surface_tone")
            option("surface_tint", "surfaces", "surface_tint")
            option("plate_opacity", "plate", "plate_opacity")
            option("plate_density", "plate", "plate_density")
            option("font_family", "font", "font")
            option("motion_style", "motion", "motion")
            option("hide_status_bar", "screen", "hide_status_bar")
        } +
        page(SettingsDestination.ICONS) {
            option("icon_style", "style", "icon_style")
            option("mono_tint", "style", "mono_tint", dependsOn = "icon_style")
            option("pack_fallback", "style", "pack_fallback", dependsOn = "icon_style")
            option("get_packs", "style")
            option("icon_shape", "shape", "icon_shape")
            option("icon_size", "size", "icon_scale")
            option("live_icons", "live", "live_icons")
            option("app_icon", "app")
        } +
        page(SettingsDestination.HOME) {
            option("clock_weight", "clock", "clock_weight")
            option("clock_size", "clock", "clock_size")
            option("clock_format", "clock", "clock_format")
            option("clock_align", "clock", "clock_align")
            option("clock_layout", "clock", "clock_layout")
            option("clock_animate", "clock_behavior", "clock_animate")
            option("clock_app", "clock_behavior", "clock_app")
            option("date_style", "date", "date_style")
            option("calendar_app", "date", "calendar_app")
            option("glance_items", "glance", "glance")
            option("battery", "glance", "battery_show", dependsOn = "glance_items")
            option(
                "weather_place",
                "glance",
                "weather_city",
                "weather_region",
                "weather_latitude",
                "weather_longitude",
                dependsOn = "glance_items"
            )
            option("weather_app", "glance", "weather_app", dependsOn = "glance_items")
            option("home_notes", "notes", "home_notes")
            option("note_actions", "notes", "note_actions")
            option("note_strike", "notes", "note_strike_on_convert")
            option("player", "music", "player_enabled")
            option("music_app", "music", "music_app")
        } +
        page(SettingsDestination.DOCK) {
            // Con 0 huecos solo sale Huecos: todo lo demás depende de tener dock.
            option("slot_count", "slots", "dock_slots")
            option("home_pill", "slots", "show_search_pill")
            option("plate", "slots", "dock_plate", dependsOn = "slot_count")
            option("label_choice", "labels", "dock_labels", dependsOn = "slot_count")
            option("unread_dots", "dots", "unread_dots", dependsOn = "slot_count")
            option("unread_style", "dots", "unread_style", dependsOn = "unread_dots")
            option("unread_muted", "dots", "unread_muted", dependsOn = "unread_dots")
            option("gestures", "swipe", "dock_gestures", dependsOn = "slot_count")
            option("swipe_targets", "swipe", dependsOn = "gestures")
        } +
        page(SettingsDestination.TODAY) {
            option("close_circle", "sections", "today_close_circle")
            option("music", "sections", "today_music")
            option("agenda", "sections", "today_agenda")
            option("notes", "sections", "today_notes")
            option("favorites", "people", "favorite_people")
            option("food_app", "food", "food_delivery_app")
        } +
        page(SettingsDestination.NOW) {
            option("enabled", "top", "now_enabled")
            option("live", "top", "live_now")
            option("live_muted", "top", "live_muted", dependsOn = "live")
            option("your_day", "day_brief", "day_brief")
            option("day_phases", "day_brief", "now_day_phases")
            option("quick_replies", "messages", "quick_replies")
            option("quick_replies_groups", "messages", "quick_replies_groups")
            option("messages_excluded", "messages", "notification_ai_excluded", dependsOn = "quick_replies")
            option("route", "more", "now_route")
            option("clip", "more", "now_clip")
            option("place", "inputs", "now_place")
            option("habit", "inputs", "now_habit")
            option("nearby", "inputs", "now_nearby")
            option("call_back", "inputs", "now_call_back")
            option("silenced_apps", "silenced")
        } +
        page(SettingsDestination.SEARCH) {
            option("veil", "bar", "search_veil")
            option("recents", "bar", "search_recents")
            option("recents_skip_dock", "bar", "recents_skip_dock")
            option("keyboard_open", "keyboard", "search_keyboard_on_open")
            option("keyboard_scroll", "keyboard", "search_hide_keyboard_on_scroll")
            option("assistant", "out", "assistant")
            option("web", "out", "web_search")
            option("outputs", "out", "search_outputs")
            option("contact_photos", "people", "contact_photos")
            option("app_options", "apps", "search_app_options")
            option("app_shortcuts", "apps", "search_app_shortcuts")
            option("dial", "commands", "search_dial")
            option("phone_commands", "commands", "phone_commands")
            option("natural_agenda", "commands", "natural_agenda")
            option("music", "commands", "music_search")
            option("inline_answers", "answers", "inline_answers")
            option("currency", "answers", "currency_rates")
            option("clipboard", "answers", "clipboard_actions")
        } +
        page(SettingsDestination.GESTURES) {
            // Cada gesto se lleva el interruptor antiguo que sustituye y que se sigue leyendo.
            option("double_tap", "home", "gesture_double_tap", "lock_double_tap")
            option("swipe_down", "home", "gesture_swipe_down", "notifications_swipe")
            option("long_press", "home", "gesture_long_press")
            option("pinch", "home", "gesture_pinch", "zones_pinch")
            option("trace_rail", "trace", "trace_rail")
            option("trace_hold", "trace", "trace_hold_menu")
            option("haptics", "touch", "haptics")
        } +
        page(SettingsDestination.GEMINI) {
            option("nano", "top", "gemini_answers")
            option("model", "top")
            option("commands", "bar", "gemini_commands", dependsOn = "nano")
            option("day_brief", "now", "day_brief_gemini", dependsOn = "nano")
            option("today_playlists", "now", "today_music_gemini", dependsOn = "nano")
            option("note_actions", "notes", "note_actions_gemini", dependsOn = "nano")
            option("zones_sort", "zones", "zones_gemini", dependsOn = "nano")
            option("zones_manual", "zones", "zones_gemini_manual", dependsOn = "zones_sort")
            option("zones_new", "zones", "zones_gemini_new", dependsOn = "zones_sort")
        } +
        page(SettingsDestination.SCENES) {
            option("car_on", "car", "scene_car")
            option("car_device", "car", "car_device", "car_device_name", dependsOn = "car_on")
            option("car_apps", "car", "car_apps", dependsOn = "car_on")
            option("night_on", "night", "scene_night")
            option("night_hours", "night", "night_from", "night_until", dependsOn = "night_on")
            option("night_icons", "night_look", "night_icons", dependsOn = "night_on")
            option("night_soft_accent", "night_look", "night_soft_accent", dependsOn = "night_on")
            option("night_dim", "night_look", "night_dim", dependsOn = "night_on")
            option("night_hide_dots", "night_look", "night_hide_dots", dependsOn = "night_on")
            option("night_hidden", "night_dock_islands", "night_hidden_zones", dependsOn = "night_on")
            // Lo útil de la noche: su dock, su placa de Ahora y «No molestar».
            option("night_dock", "night_dock_islands", "night_dock", dependsOn = "night_on")
            option("night_apps", "night_dock_islands", "night_apps", dependsOn = "night_dock")
            option("night_alarm", "night_alerts", "night_alarm", dependsOn = "night_on")
            option("night_charge", "night_alerts", "night_charge", dependsOn = "night_on")
            option("night_favorite_messages", "night_alerts", "night_favorite_messages", dependsOn = "night_on")
            option("night_dnd_settings", "night_alerts", dependsOn = "night_on")
            option("night_dnd", "night_alerts", "night_dnd", dependsOn = "night_on")
            option("headphones_on", "headphones", "scene_headphones")
        } +
        page(SettingsDestination.ZONES) {
            option("open", "top")
            option("new_island", "islands")
            option("sort_now", "islands")
            option("undo_sort", "islands")
            option("labels", "look", "zones_labels")
            option("plate", "look", "zones_plate")
            option("icon_size", "look", "zones_icon_scale")
            option("island_order", "order", "zones_order")
            option("empty_dev", "order", "zones_empty_dev")
            option("hide_apps", "hidden")
            option("hidden_lock", "hidden", "hidden_lock")
            option("locked_apps", "protection")
            option("paused_apps", "protection")
        }

private val OPTIONS_BY_ID: Map<String, SettingOption> = SETTING_OPTIONS.associateBy { it.id }
private val GROUPS_BY_ID: Map<String, SettingGroup> = SETTING_GROUPS.associateBy { it.id }

/** La opción con ese id; `null` si no existe (un id viejo del historial, por ejemplo). */
fun settingOption(id: String): SettingOption? = OPTIONS_BY_ID[id]

/** El grupo con ese id; `null` si no existe. */
fun settingGroup(id: String): SettingGroup? = GROUPS_BY_ID[id]

/** La página de una opción o de un grupo; `null` si el id no es de ninguno. */
fun settingDestination(id: String): SettingsDestination? =
    settingOption(id)?.destination ?: settingGroup(id)?.destination

/**
 * Dónde puede caer la llegada a [id], de lo más preciso a lo más amplio: la fila, las opciones de
 * las que depende (la madre, la abuela…) y, al final, su grupo. La página resalta la primera que
 * esté compuesta. Un id de grupo solo se lleva a sí mismo.
 */
fun settingLandings(id: String): List<String> {
    val option = settingOption(id) ?: return if (settingGroup(id) != null) listOf(id) else emptyList()
    val chain = ArrayList<String>()
    var current: SettingOption? = option
    // El registro no tiene ciclos (lo comprueba su test), pero un tope evita un bucle si los hubiera.
    while (current != null && current.id !in chain && chain.size <= SETTING_OPTIONS.size) {
        chain += current.id
        current = current.dependsOn?.let(::settingOption)
    }
    val groups = chain.mapNotNull { settingOption(it)?.group }.distinct()
    return chain + groups
}

/** El grupo donde vive [id]: el suyo si es una opción, él mismo si es un grupo. */
fun settingGroupOf(id: String): String? = settingOption(id)?.group ?: settingGroup(id)?.id
