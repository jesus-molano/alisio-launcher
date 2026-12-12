package dev.jesusmolano.alisio.core.settings

import dev.jesusmolano.alisio.core.backup.PrefValue

/**
 * Las claves que «De serie» nunca toca aunque sean de una opción de la página (docs/AJUSTES.md
 * §3.13): las listas que el dueño ha ido llenando (apps con pausa, personas favoritas, los docks del
 * coche y de la noche, las silenciadas, las apps sin punto o fuera de Gemini, las islas ocultas de noche), lo que
 * eligió del teléfono (el coche, la carpeta de fondos) y sus estilos guardados. El candado de las
 * ocultas tampoco: apagarlo de paso dejaría ver las ocultas sin la huella.
 */
val PERSONAL_PREFS_KEYS: Set<String> =
    setOf(
        "paused_apps",
        "favorite_people",
        "car_apps",
        "night_apps",
        "car_device",
        "car_device_name",
        "unread_muted",
        "live_muted",
        "notification_ai_excluded",
        "night_hidden_zones",
        "wallpaper_folder",
        "saved_styles",
        "hidden_lock"
    )

/** Las claves que «De serie» puede borrar en [page]: las de sus opciones menos las personales. */
fun defaultsKeys(page: SettingsDestination): Set<String> = SETTING_OPTIONS.filter { it.destination == page }
    .flatMapTo(LinkedHashSet()) { it.prefsKeys }
    .minus(PERSONAL_PREFS_KEYS)
    .minus(INTERNAL_PREFS_KEYS)

/**
 * Las opciones de [page] que cambiarían al volver a lo de serie, en el orden de la página. Una opción
 * cuenta si quitar sus claves cambia lo que se lee ([read], las `Prefs`): un valor escrito igual al
 * de serie no cuenta.
 */
fun <T> changedOptions(
    page: SettingsDestination,
    values: Map<String, PrefValue>,
    read: (Map<String, PrefValue>) -> T
): List<SettingOption> {
    val now = read(values)
    return SETTING_OPTIONS.filter { option ->
        if (option.destination != page) return@filter false
        val keys = option.prefsKeys - PERSONAL_PREFS_KEYS - INTERNAL_PREFS_KEYS
        keys.any { it in values } && read(withoutKeys(values, keys)) != now
    }
}
