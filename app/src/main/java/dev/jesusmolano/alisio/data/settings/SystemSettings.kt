package dev.jesusmolano.alisio.data.settings

import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.command.PhoneSettingId

/**
 * Pantalla de Ajustes del sistema que la barra puede abrir. Los sinónimos solo sirven para encontrarla.
 *
 * @param commandId el [PhoneSettingId] de la orden del teléfono que ya abre este ajuste: con esa
 *   orden escrita, la barra no lo enseña otra vez.
 * @param fallback acción que se prueba si el teléfono no atiende [action]: varias acciones no son
 *   públicas o no existen en todas las versiones, y así se llega al menos a la pantalla que la contiene.
 */
class SystemSetting(
    val action: String,
    @param:StringRes val label: Int,
    synonyms: String,
    val commandId: String? = null,
    val fallback: String? = null
) {
    val key: String get() = "setting:$action"
    val synonyms: List<String> = synonyms.split(',').map(String::trim).filter(String::isNotEmpty)
}

// Acciones que la app de Ajustes de AOSP exporta pero `Settings` no declara públicas.
private const val NOTIFICATION_SETTINGS = "android.settings.NOTIFICATION_SETTINGS"
private const val TETHER_SETTINGS = "android.settings.TETHER_SETTINGS"

// Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS, escrita a mano porque no existe en Android 12 (minSdk).
private const val ALL_APPS_NOTIFICATION_SETTINGS = "android.settings.ALL_APPS_NOTIFICATION_SETTINGS"

/**
 * Lista fija de §5.3: intents de `Settings`. El nombre sale en el idioma del sistema; los sinónimos
 * van en español y en inglés, separados por comas, para encontrarlos escribiendo en cualquiera de los dos.
 */
val SYSTEM_SETTINGS: List<SystemSetting> =
    listOf(
        SystemSetting(Settings.ACTION_SETTINGS, R.string.setting_all, "ajustes, configuración, settings"),
        SystemSetting(
            Settings.ACTION_WIFI_SETTINGS,
            R.string.setting_wifi,
            "wifi, red, internet, network",
            PhoneSettingId.WIFI
        ),
        SystemSetting(
            Settings.ACTION_BLUETOOTH_SETTINGS,
            R.string.setting_bluetooth,
            "auriculares, headphones",
            PhoneSettingId.BLUETOOTH
        ),
        SystemSetting(
            Settings.ACTION_DISPLAY_SETTINGS,
            R.string.setting_display,
            "pantalla, brillo, modo oscuro, display, brightness, dark mode",
            PhoneSettingId.DISPLAY
        ),
        SystemSetting(
            Settings.ACTION_NIGHT_DISPLAY_SETTINGS,
            R.string.setting_night_light,
            "luz nocturna, filtro de luz azul, protector de vista, night light, blue light, eye comfort",
            // One UI puede no atender la acción de AOSP: su protector de vista está en Pantalla.
            fallback = Settings.ACTION_DISPLAY_SETTINGS
        ),
        SystemSetting(
            Intent.ACTION_SET_WALLPAPER,
            R.string.setting_wallpaper,
            "fondo de pantalla, fondo, wallpaper, background"
        ),
        SystemSetting(
            NOTIFICATION_SETTINGS,
            R.string.setting_notifications,
            "notificaciones, avisos, no molestar, notifications, do not disturb",
            // La lista de apps con notificaciones es pública desde Android 12L.
            fallback = ALL_APPS_NOTIFICATION_SETTINGS
        ),
        SystemSetting(
            Settings.ACTION_SOUND_SETTINGS,
            R.string.setting_sound,
            "sonido, volumen, vibración, tono, sound, volume, ringtone"
        ),
        SystemSetting(
            Settings.ACTION_BATTERY_SAVER_SETTINGS,
            R.string.setting_battery,
            "batería, ahorro de energía, carga, battery, power saving, charging"
        ),
        SystemSetting(
            Intent.ACTION_POWER_USAGE_SUMMARY,
            R.string.setting_battery_usage,
            "uso de la batería, consumo de batería, qué gasta batería, battery usage, power usage",
            fallback = Settings.ACTION_BATTERY_SAVER_SETTINGS
        ),
        SystemSetting(
            Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            R.string.setting_storage,
            "almacenamiento, memoria, espacio, storage, memory, space"
        ),
        SystemSetting(
            Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
            R.string.setting_apps,
            "aplicaciones, desinstalar, applications, uninstall"
        ),
        SystemSetting(
            Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,
            R.string.setting_default_apps,
            "predeterminadas, aplicación de inicio, launcher, default apps, home app"
        ),
        SystemSetting(
            Settings.ACTION_LOCATION_SOURCE_SETTINGS,
            R.string.setting_location,
            "ubicación, gps, localización, location",
            PhoneSettingId.LOCATION
        ),
        SystemSetting(
            Settings.ACTION_SECURITY_SETTINGS,
            R.string.setting_security,
            "seguridad, bloqueo, huella, security, lock, fingerprint"
        ),
        SystemSetting(
            Settings.ACTION_PRIVACY_SETTINGS,
            R.string.setting_privacy,
            "privacidad, permisos, privacy, permissions"
        ),
        SystemSetting(
            Settings.ACTION_DATE_SETTINGS,
            R.string.setting_date,
            "fecha, hora, zona horaria, date, time, time zone"
        ),
        SystemSetting(
            Settings.ACTION_LOCALE_SETTINGS,
            R.string.setting_language,
            "idioma, lengua, región, language, region"
        ),
        SystemSetting(
            Settings.ACTION_INPUT_METHOD_SETTINGS,
            R.string.setting_keyboard,
            "teclado, escritura, keyboard, typing"
        ),
        SystemSetting(
            Settings.ACTION_ACCESSIBILITY_SETTINGS,
            R.string.setting_accessibility,
            "accesibilidad, tamaño de letra, accessibility, font size"
        ),
        SystemSetting(
            Settings.ACTION_DATA_ROAMING_SETTINGS,
            R.string.setting_mobile_data,
            // Sin commandId: la orden «datos móviles» abre el panel de internet, no esta pantalla de SIM
            // e itinerancia, así que la fila no la repite y debe seguir saliendo.
            "datos móviles, roaming, sim, mobile data"
        ),
        SystemSetting(
            Settings.ACTION_DATA_USAGE_SETTINGS,
            R.string.setting_data_usage,
            "uso de datos, consumo de datos, data usage"
        ),
        SystemSetting(
            Settings.ACTION_AIRPLANE_MODE_SETTINGS,
            R.string.setting_airplane,
            "modo avión, modo vuelo, airplane mode, flight mode",
            PhoneSettingId.AIRPLANE
        ),
        SystemSetting(
            TETHER_SETTINGS,
            R.string.setting_hotspot,
            "zona wifi, punto de acceso, compartir conexión, módem, anclaje, hotspot, tethering",
            // Si la pantalla de compartir conexión no está expuesta, la de redes la contiene.
            fallback = Settings.ACTION_WIRELESS_SETTINGS
        ),
        SystemSetting(
            Settings.ACTION_CAST_SETTINGS,
            R.string.setting_cast,
            "enviar pantalla, transmitir, smart view, chromecast, cast, screen mirroring"
        ),
        SystemSetting(
            Settings.ACTION_SYNC_SETTINGS,
            R.string.setting_accounts,
            "cuentas, sincronización, cuenta de google, accounts, sync, google account"
        ),
        SystemSetting(Settings.ACTION_NFC_SETTINGS, R.string.setting_nfc, "nfc, pago sin contacto, contactless"),
        SystemSetting(Settings.ACTION_VPN_SETTINGS, R.string.setting_vpn, "vpn"),
        SystemSetting(
            Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
            R.string.setting_developer,
            "desarrollador, depuración usb, adb, developer, usb debugging"
        ),
        SystemSetting(
            Settings.ACTION_DEVICE_INFO_SETTINGS,
            R.string.setting_about,
            "acerca del teléfono, versión, one ui, about phone, version"
        )
    )
