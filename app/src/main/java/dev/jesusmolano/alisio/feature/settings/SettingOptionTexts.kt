package dev.jesusmolano.alisio.feature.settings

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import java.util.Locale

/**
 * El título de cada opción del registro (`core/settings/SettingOption.kt`): el mismo texto que su
 * fila, para que el buscador y la página digan lo mismo. Su test comprueba que no falta ninguno.
 */
internal val SETTING_OPTION_TITLES: Map<String, Int> =
    mapOf(
        "cover.backup_save" to R.string.backup_save,
        "cover.backup_load" to R.string.backup_load,
        "cover.welcome" to R.string.settings_replay_welcome,
        "look.my_styles" to R.string.settings_my_styles,
        "look.save_style" to R.string.settings_save_style,
        "look.accent_color" to R.string.settings_accent,
        "look.custom_accent" to R.string.accent_custom,
        "look.day_accent" to R.string.settings_day_accent,
        "look.night_tone" to R.string.settings_day_accent_night,
        "look.line_tint" to R.string.settings_line_tint,
        "look.line_width" to R.string.settings_line_width,
        "look.wallpaper_picker" to R.string.settings_wallpaper,
        "look.wallpaper_dim" to R.string.settings_wallpaper_dim,
        "look.wallpaper_folder" to R.string.settings_wallpaper_folder,
        "look.wallpaper_rotation" to R.string.settings_wallpaper_rotate,
        "look.surface_tone" to R.string.settings_surfaces,
        "look.surface_tint" to R.string.settings_surface_tint,
        "look.plate_opacity" to R.string.settings_plate_opacity,
        "look.plate_density" to R.string.settings_plate_density,
        "look.font_family" to R.string.settings_font,
        "look.motion_style" to R.string.settings_motion,
        "look.hide_status_bar" to R.string.settings_hide_status_bar,
        "icons.icon_style" to R.string.settings_icon_style,
        "icons.mono_tint" to R.string.icons_mono_tint,
        "icons.pack_fallback" to R.string.icons_pack_fallback,
        "icons.get_packs" to R.string.icons_get_packs,
        "icons.icon_shape" to R.string.settings_icon_shape,
        "icons.icon_size" to R.string.settings_icon_size,
        "icons.live_icons" to R.string.settings_live_icons,
        "icons.app_icon" to R.string.settings_app_icon_pick,
        "home.clock_weight" to R.string.settings_clock_weight,
        "home.clock_size" to R.string.settings_clock_size,
        "home.clock_format" to R.string.settings_clock_format,
        "home.clock_align" to R.string.settings_clock_align,
        "home.clock_layout" to R.string.settings_clock_layout,
        "home.clock_animate" to R.string.settings_clock_animate,
        "home.clock_app" to R.string.settings_clock_app,
        "home.date_style" to R.string.settings_date_style,
        "home.calendar_app" to R.string.settings_calendar_app,
        "home.glance_items" to R.string.settings_glance,
        "home.battery" to R.string.settings_glance_battery,
        "home.weather_place" to R.string.settings_weather_place_title,
        "home.weather_app" to R.string.settings_weather_app_title,
        "home.home_notes" to R.string.settings_notes,
        "home.note_actions" to R.string.settings_note_actions,
        "home.note_strike" to R.string.settings_note_strike_on_convert,
        "home.player" to R.string.settings_player,
        "home.music_app" to R.string.settings_music_app,
        "dock.slot_count" to R.string.settings_dock_group_slots,
        "dock.home_pill" to R.string.settings_home_search_pill,
        "dock.plate" to R.string.settings_dock_plate,
        "dock.label_choice" to R.string.settings_dock_group_names,
        "dock.unread_dots" to R.string.settings_unread,
        "dock.unread_style" to R.string.settings_unread_style_title,
        "dock.unread_muted" to R.string.settings_unread_muted_title,
        "dock.gestures" to R.string.settings_dock_gestures,
        "dock.swipe_targets" to R.string.settings_swipe_targets_title,
        "now.enabled" to R.string.settings_now,
        "now.live" to R.string.settings_live_now,
        "now.live_muted" to R.string.settings_live_muted,
        "now.your_day" to R.string.settings_day_brief,
        "now.day_phases" to R.string.settings_now_day_phases,
        "now.quick_replies" to R.string.settings_quick_replies,
        "now.quick_replies_groups" to R.string.settings_quick_replies_groups,
        "now.messages_excluded" to R.string.settings_ai_excluded,
        "now.route" to R.string.settings_now_route,
        "now.clip" to R.string.settings_now_clip,
        "now.place" to R.string.settings_now_place,
        "now.habit" to R.string.settings_now_habit,
        "now.nearby" to R.string.settings_now_nearby,
        "now.call_back" to R.string.settings_now_call_back,
        "now.silenced_apps" to R.string.settings_section_silenced,
        "today.close_circle" to R.string.today_close_circle,
        "today.music" to R.string.today_context_music,
        "today.agenda" to R.string.today_agenda,
        "today.notes" to R.string.settings_today_notes,
        "today.favorites" to R.string.settings_favorites_pick,
        "today.food_app" to R.string.settings_food_delivery_app,
        "search.veil" to R.string.settings_search_backdrop,
        "search.recents" to R.string.settings_search_recents,
        "search.recents_skip_dock" to R.string.settings_recents_skip_dock,
        "search.keyboard_open" to R.string.settings_search_keyboard,
        "search.keyboard_scroll" to R.string.settings_search_keyboard_scroll,
        "search.assistant" to R.string.settings_assistant,
        "search.web" to R.string.settings_web_search,
        "search.outputs" to R.string.settings_search_outputs_label,
        "search.contact_photos" to R.string.settings_contact_photos,
        "search.app_options" to R.string.settings_search_app_options,
        "search.app_shortcuts" to R.string.settings_search_app_shortcuts,
        "search.dial" to R.string.settings_search_dial,
        "search.phone_commands" to R.string.settings_phone_commands,
        "search.natural_agenda" to R.string.settings_natural_agenda,
        "search.music" to R.string.settings_music_search,
        "search.inline_answers" to R.string.settings_inline_answers,
        "search.currency" to R.string.settings_currency_rates,
        "search.clipboard" to R.string.settings_clipboard,
        "gestures.double_tap" to R.string.settings_gesture_double_tap,
        "gestures.swipe_down" to R.string.settings_gesture_swipe_down,
        "gestures.long_press" to R.string.settings_gesture_long_press,
        "gestures.pinch" to R.string.settings_gesture_pinch,
        "gestures.trace_rail" to R.string.settings_trace_rail,
        "gestures.trace_hold" to R.string.settings_trace_hold,
        "gestures.haptics" to R.string.settings_haptics,
        "gemini.nano" to R.string.settings_gemini,
        "gemini.model" to R.string.settings_gemini_status,
        "gemini.commands" to R.string.settings_gemini_commands,
        "gemini.day_brief" to R.string.settings_day_brief_gemini,
        "gemini.today_playlists" to R.string.settings_today_music_gemini,
        "gemini.note_actions" to R.string.settings_note_actions_gemini,
        "gemini.zones_sort" to R.string.settings_zones_gemini,
        "gemini.zones_manual" to R.string.settings_zones_gemini_scope,
        "gemini.zones_new" to R.string.settings_zones_gemini_new,
        "scenes.car_on" to R.string.settings_scene_car_on,
        "scenes.car_device" to R.string.settings_car_device,
        "scenes.car_apps" to R.string.settings_car_apps,
        "scenes.night_on" to R.string.settings_scene_night_on,
        "scenes.night_hours" to R.string.settings_night_hours,
        "scenes.night_icons" to R.string.settings_night_icons,
        "scenes.night_soft_accent" to R.string.settings_night_soft_accent,
        "scenes.night_dim" to R.string.settings_night_dim,
        "scenes.night_hide_dots" to R.string.settings_night_hide_dots,
        "scenes.night_hidden" to R.string.settings_night_hidden,
        "scenes.night_dock" to R.string.settings_night_dock,
        "scenes.night_apps" to R.string.settings_night_apps,
        "scenes.night_alarm" to R.string.settings_night_alarm,
        "scenes.night_charge" to R.string.settings_night_charge,
        "scenes.night_favorite_messages" to R.string.settings_night_favorite_messages,
        "scenes.night_dnd_settings" to R.string.settings_night_dnd_settings,
        "scenes.night_dnd" to R.string.settings_night_dnd,
        "scenes.headphones_on" to R.string.settings_scene_headphones_on,
        "zones.open" to R.string.settings_zones_open,
        "zones.new_island" to R.string.zone_new,
        "zones.sort_now" to R.string.settings_zones_sort_now,
        "zones.undo_sort" to R.string.undo_zones_sort_last,
        "zones.labels" to R.string.settings_zones_labels,
        "zones.plate" to R.string.settings_zones_plate,
        "zones.icon_size" to R.string.settings_zones_icon_size,
        "zones.island_order" to R.string.settings_zones_order,
        "zones.empty_dev" to R.string.settings_zones_empty_dev,
        "zones.hide_apps" to R.string.settings_hidden_pick,
        "zones.hidden_lock" to R.string.settings_hidden_lock,
        "zones.locked_apps" to R.string.zones_locked_apps,
        "zones.paused_apps" to R.string.zones_paused_apps
    )

/** El título de cada grupo con etiqueta; los grupos sin título (el de arriba de una página) no están. */
internal val SETTING_GROUP_TITLES: Map<String, Int> =
    mapOf(
        "cover.alisio" to R.string.app_name,
        "look.styles" to R.string.settings_my_styles,
        "look.accent" to R.string.settings_accent,
        "look.night_accent" to R.string.settings_night_accent_group,
        "look.line" to R.string.settings_line,
        "look.wallpaper" to R.string.settings_section_wallpaper,
        "look.rotation" to R.string.settings_wallpaper_rotation,
        "look.surfaces" to R.string.settings_surfaces,
        "look.plate" to R.string.settings_plate_opacity,
        "look.font" to R.string.settings_font,
        "look.motion" to R.string.settings_motion,
        "look.screen" to R.string.settings_section_display,
        "icons.style" to R.string.settings_icon_style,
        "icons.shape" to R.string.settings_icon_shape,
        "icons.size" to R.string.settings_icon_size,
        "icons.live" to R.string.settings_live_icons,
        "icons.app" to R.string.settings_app_icons,
        "home.clock" to R.string.settings_clock,
        "home.clock_behavior" to R.string.settings_clock_behavior,
        "home.date" to R.string.settings_date_style,
        "home.glance" to R.string.settings_glance,
        "home.notes" to R.string.settings_section_notes,
        "home.music" to R.string.settings_music,
        "dock.slots" to R.string.settings_dock_group_slots,
        "dock.labels" to R.string.settings_dock_group_names,
        "dock.dots" to R.string.settings_dock_group_dots,
        "dock.swipe" to R.string.settings_dock_group_swipe,
        "now.day_brief" to R.string.settings_day_brief,
        "now.messages" to R.string.settings_section_messages_ai,
        "now.more" to R.string.settings_section_now_more,
        "now.inputs" to R.string.settings_section_now_inputs,
        "now.silenced" to R.string.settings_section_silenced,
        "search.bar" to R.string.settings_section_bar,
        "search.keyboard" to R.string.settings_section_keyboard,
        "search.out" to R.string.settings_section_search_out,
        "search.people" to R.string.settings_section_people,
        "search.apps" to R.string.settings_group_apps,
        "search.commands" to R.string.settings_section_commands,
        "search.answers" to R.string.settings_section_answers,
        "gestures.home" to R.string.settings_section_on_home,
        "gestures.trace" to R.string.settings_trace,
        "gestures.touch" to R.string.settings_haptics,
        "gemini.bar" to R.string.settings_gemini_section_bar,
        "gemini.now" to R.string.settings_gemini_section_now,
        "gemini.notes" to R.string.settings_gemini_section_notes,
        "gemini.zones" to R.string.settings_gemini_section_zones,
        "scenes.car" to R.string.settings_scene_car,
        "scenes.night" to R.string.settings_scene_night,
        "scenes.night_look" to R.string.settings_night_group_look,
        "scenes.night_dock_islands" to R.string.settings_night_group_dock,
        "scenes.night_alerts" to R.string.settings_night_group_alerts,
        "scenes.headphones" to R.string.settings_scene_headphones,
        "zones.islands" to R.string.settings_islands,
        "zones.look" to R.string.settings_zones_group_look,
        "zones.order" to R.string.settings_zones_group_order,
        "zones.hidden" to R.string.settings_hidden_apps,
        "zones.protection" to R.string.settings_zones_group_protection,
        "today.sections" to R.string.settings_today_group_sections,
        "today.people" to R.string.settings_today_group_people,
        "today.food" to R.string.settings_today_group_food
    )

/**
 * Las palabras de más de cada opción (`settings_syn_<id>`, con `_` en vez de `.`). Solo las que
 * necesitan algo que su título no dice; su test comprueba que el nombre del recurso sigue al id.
 */
internal val SETTING_OPTION_SYNONYMS: Map<String, Int> =
    mapOf(
        "look.my_styles" to R.array.settings_syn_look_my_styles,
        "look.accent_color" to R.array.settings_syn_look_accent_color,
        "look.custom_accent" to R.array.settings_syn_look_custom_accent,
        "look.line_tint" to R.array.settings_syn_look_line_tint,
        "look.wallpaper_dim" to R.array.settings_syn_look_wallpaper_dim,
        "look.surface_tone" to R.array.settings_syn_look_surface_tone,
        "look.plate_opacity" to R.array.settings_syn_look_plate_opacity,
        "look.plate_density" to R.array.settings_syn_look_plate_density,
        "look.font_family" to R.array.settings_syn_look_font_family,
        "icons.icon_style" to R.array.settings_syn_icons_icon_style,
        "icons.icon_shape" to R.array.settings_syn_icons_icon_shape,
        "icons.icon_size" to R.array.settings_syn_icons_icon_size,
        "icons.app_icon" to R.array.settings_syn_icons_app_icon,
        "home.clock_weight" to R.array.settings_syn_home_clock_weight,
        "home.clock_size" to R.array.settings_syn_home_clock_size,
        "home.clock_format" to R.array.settings_syn_home_clock_format,
        "home.clock_align" to R.array.settings_syn_home_clock_align,
        "home.glance_items" to R.array.settings_syn_home_glance_items,
        "home.weather_place" to R.array.settings_syn_home_weather_place,
        "dock.slot_count" to R.array.settings_syn_dock_slot_count,
        "dock.label_choice" to R.array.settings_syn_dock_label_choice,
        "dock.unread_dots" to R.array.settings_syn_dock_unread_dots,
        "dock.unread_style" to R.array.settings_syn_dock_unread_style,
        "dock.swipe_targets" to R.array.settings_syn_dock_swipe_targets,
        "now.enabled" to R.array.settings_syn_now_enabled,
        "now.live" to R.array.settings_syn_now_live,
        "now.your_day" to R.array.settings_syn_now_your_day,
        "now.quick_replies" to R.array.settings_syn_now_quick_replies,
        "now.call_back" to R.array.settings_syn_now_call_back,
        "search.veil" to R.array.settings_syn_search_veil,
        "search.recents" to R.array.settings_syn_search_recents,
        "search.keyboard_open" to R.array.settings_syn_search_keyboard_open,
        "search.keyboard_scroll" to R.array.settings_syn_search_keyboard_scroll,
        "search.web" to R.array.settings_syn_search_web,
        "search.outputs" to R.array.settings_syn_search_outputs,
        "search.contact_photos" to R.array.settings_syn_search_contact_photos,
        "today.favorites" to R.array.settings_syn_today_favorites,
        "search.app_shortcuts" to R.array.settings_syn_search_app_shortcuts,
        "search.dial" to R.array.settings_syn_search_dial,
        "search.phone_commands" to R.array.settings_syn_search_phone_commands,
        "search.natural_agenda" to R.array.settings_syn_search_natural_agenda,
        "search.music" to R.array.settings_syn_search_music,
        "search.inline_answers" to R.array.settings_syn_search_inline_answers,
        "search.currency" to R.array.settings_syn_search_currency,
        "search.clipboard" to R.array.settings_syn_search_clipboard,
        "gestures.double_tap" to R.array.settings_syn_gestures_double_tap,
        "gestures.swipe_down" to R.array.settings_syn_gestures_swipe_down,
        "gestures.long_press" to R.array.settings_syn_gestures_long_press,
        "gestures.trace_rail" to R.array.settings_syn_gestures_trace_rail,
        "gestures.trace_hold" to R.array.settings_syn_gestures_trace_hold,
        "gestures.haptics" to R.array.settings_syn_gestures_haptics,
        "look.motion_style" to R.array.settings_syn_look_motion_style,
        "home.clock_animate" to R.array.settings_syn_home_clock_animate,
        "gemini.nano" to R.array.settings_syn_gemini_nano,
        "gemini.commands" to R.array.settings_syn_gemini_commands,
        "gemini.day_brief" to R.array.settings_syn_gemini_day_brief,
        "gemini.zones_sort" to R.array.settings_syn_gemini_zones_sort,
        "scenes.car_on" to R.array.settings_syn_scenes_car_on,
        "scenes.night_on" to R.array.settings_syn_scenes_night_on,
        "scenes.night_icons" to R.array.settings_syn_scenes_night_icons,
        "scenes.night_soft_accent" to R.array.settings_syn_scenes_night_soft_accent,
        "scenes.night_dim" to R.array.settings_syn_scenes_night_dim,
        "scenes.night_hide_dots" to R.array.settings_syn_scenes_night_hide_dots,
        "scenes.night_dock" to R.array.settings_syn_scenes_night_dock,
        "scenes.night_alarm" to R.array.settings_syn_scenes_night_alarm,
        "scenes.night_charge" to R.array.settings_syn_scenes_night_charge,
        "scenes.night_favorite_messages" to R.array.settings_syn_scenes_night_favorite_messages,
        "scenes.night_dnd_settings" to R.array.settings_syn_scenes_night_dnd_settings,
        "scenes.night_dnd" to R.array.settings_syn_scenes_night_dnd,
        "scenes.headphones_on" to R.array.settings_syn_scenes_headphones_on,
        "zones.new_island" to R.array.settings_syn_zones_new_island,
        "zones.sort_now" to R.array.settings_syn_zones_sort_now,
        "zones.hide_apps" to R.array.settings_syn_zones_hide_apps,
        "zones.hidden_lock" to R.array.settings_syn_zones_hidden_lock,
        "zones.empty_dev" to R.array.settings_syn_zones_empty_dev,
        "zones.island_order" to R.array.settings_syn_zones_island_order
    )

/**
 * Grupos que no salen en la búsqueda de la barra: su título es lo que se escribe para buscar otra
 * cosa («Música» es una canción o una app). Sus opciones sí salen, con su propio nombre.
 */
internal val SETTING_GROUPS_NOT_SEARCHED: Set<String> = setOf("home.music")

/** Las palabras de más de cada página (`settings_syn_page_<id>`), para lo que no es de una opción. */
internal val SETTING_PAGE_SYNONYMS: Map<SettingsDestination, Int> =
    mapOf(
        SettingsDestination.COVER to R.array.settings_syn_page_cover,
        SettingsDestination.LOOK to R.array.settings_syn_page_look,
        SettingsDestination.HOME to R.array.settings_syn_page_home,
        SettingsDestination.SEARCH to R.array.settings_syn_page_search,
        SettingsDestination.GEMINI to R.array.settings_syn_page_gemini,
        SettingsDestination.ZONES to R.array.settings_syn_page_zones,
        SettingsDestination.PERMISSIONS to R.array.settings_syn_page_permissions,
        SettingsDestination.SCENES to R.array.settings_syn_page_scenes,
        SettingsDestination.TODAY to R.array.settings_syn_page_today
    )

/**
 * Lee un texto en todos los idiomas de Alisio a la vez, sea cual sea el del sistema: quien tiene el
 * teléfono en español y escribe «keyboard» también llega al teclado.
 */
class SettingTexts(context: Context) {
    // Los idiomas de `res/values*`: el inglés de serie y el español.
    private val localized =
        listOf(Locale.ENGLISH, Locale.forLanguageTag("es")).map { locale ->
            val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
            context.createConfigurationContext(configuration).resources
        }

    fun strings(@StringRes id: Int): List<String> = localized.map { it.getString(id) }.distinct()

    fun arrays(@ArrayRes id: Int): List<String> = localized.flatMap { it.getStringArray(id).asList() }.distinct()
}

/** El título de una opción o de un grupo; `null` si no tiene (un grupo sin etiqueta). */
@StringRes
internal fun settingTitle(id: String): Int? = SETTING_OPTION_TITLES[id] ?: SETTING_GROUP_TITLES[id]

/** Las palabras de más de una opción, si tiene. */
@ArrayRes
internal fun settingSynonyms(id: String): Int? = SETTING_OPTION_SYNONYMS[id]
