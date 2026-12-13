package dev.jesusmolano.alisio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.settings.settingDestination

/** Las capas que tapan el Inicio y se cierran con atrás; una subpágina de los ajustes es la suya. */
internal enum class Layer { PAUSE, NOTICE, SETTINGS, SEARCH, ZONES }

/**
 * Qué capa tapa el Inicio (barra, ajustes, Zonas, aviso de accesibilidad) y cómo se navega por los
 * ajustes: página, camino de vuelta y foco. Lo guarda [MainActivity], que lo restaura al rehacerse.
 */
internal class MainLayers {
    var searchOpen by mutableStateOf(false)
    var homePresses by mutableIntStateOf(0)

    // Sube en cada apertura de la barra: así empieza siempre de cero, aunque se reabra antes de que
    // termine su animación de salida y su contenido siga montado.
    var searchSession by mutableIntStateOf(0)

    // La placa de lo copiado de Ahora abre la barra con lo copiado y, si se tocó un chip, su tarea.
    // Se fijan en cada apertura: abrir la barra de otra forma las vuelve a poner a cero.
    var searchFromClip by mutableStateOf(false)
    var searchClipTask by mutableStateOf<GeminiTask?>(null)
    var settingsOpen by mutableStateOf(false)

    // La página de los ajustes que se enseña. Vive aquí para que el gesto atrás vuelva de una
    // subpágina a la portada y para que la barra abra una sección concreta.
    var settingsPage by mutableStateOf(SettingsDestination.COVER)

    // La opción o el grupo del registro (core/settings/SettingOption.kt) que la página lleva a la vista
    // y resalta al entrar: desde un resultado de la barra, un enlace al panel de Gemini o un requisito.
    // El camino de vuelta guarda las páginas de las que se salió por un enlace o por un requisito:
    // Atrás vuelve a la última, no a la portada. `settingsReturning` dice si la página actual se
    // alcanzó volviendo, para que SettingsScreen la deje donde estaba.
    var settingsFocus by mutableStateOf<String?>(null)
    var settingsTrail by mutableStateOf(emptyList<SettingsDestination>())
    var settingsReturning by mutableStateOf(false)
    var zonesOpen by mutableStateOf(false)
    var accessibilityNoticeOpen by mutableStateOf(false)

    /**
     * «Ajustes de Gemini» desde un fallo de Nano (barra, nota del Inicio o Zonas): cierra la barra, que
     * tapa los ajustes, y abre la página de Gemini. Zonas sigue debajo: al cerrar los ajustes se ve.
     */
    val openGeminiSettings: () -> Unit = {
        searchOpen = false
        openSettings(SettingsDestination.GEMINI)
    }

    /**
     * Abre los ajustes de Alisio en su portada o, desde un resultado de la barra, en una sección y,
     * si el resultado es una opción o un grupo ([focus]), con él a la vista y resaltado.
     */
    fun openSettings(page: SettingsDestination = SettingsDestination.COVER, focus: String? = null) {
        navigateSettings(page)
        settingsFocus = focus
        settingsOpen = true
    }

    /** Cambia de página de los ajustes sin enlace de por medio: Atrás vuelve a la portada. */
    fun navigateSettings(page: SettingsDestination) {
        settingsPage = page
        settingsFocus = null
        settingsTrail = emptyList()
        settingsReturning = false
    }

    /**
     * Sigue un enlace o un requisito: la página actual entra en el camino de vuelta. Si [page] ya
     * estaba en él, se corta ahí para no dar vueltas en círculo.
     */
    fun followSettings(page: SettingsDestination) {
        val trail = settingsTrail + settingsPage
        settingsTrail = trail.indexOf(page).let { if (it >= 0) trail.take(it) else trail }
        settingsPage = page
        settingsFocus = null
        settingsReturning = false
    }

    /**
     * Sigue un enlace a una opción o a un grupo del registro: abre su página como [followSettings] y
     * la deja a la vista y resaltada. Un id que no está en el registro no hace nada.
     */
    fun followSettingFocus(focus: String) {
        val page = settingDestination(focus) ?: return
        followSettings(page)
        settingsFocus = focus
    }

    /** Atrás desde una subpágina: a la última página del camino de vuelta o, sin camino, a la portada. */
    fun backSettings() {
        val to = settingsTrail.lastOrNull() ?: SettingsDestination.COVER
        settingsFocus = null
        settingsTrail = settingsTrail.dropLast(1)
        settingsPage = to
        settingsReturning = true
    }
}
