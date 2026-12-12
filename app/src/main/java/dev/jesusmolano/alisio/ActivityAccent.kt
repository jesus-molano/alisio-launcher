package dev.jesusmolano.alisio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.core.theme.AccentSource
import dev.jesusmolano.alisio.core.theme.CUSTOM_ACCENT
import dev.jesusmolano.alisio.core.theme.accentSource
import dev.jesusmolano.alisio.core.theme.calmAccent
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.ui.components.rememberAccentColor
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.dayAccentColor
import dev.jesusmolano.alisio.ui.theme.nightAccentColor

/**
 * El acento para [dev.jesusmolano.alisio.ui.theme.AlisioTheme] y si debe seguir al dedo sin fundido
 * (`instantAccent`): mientras se arrastra un color, cualquier retraso se notaría.
 */
data class ActivityAccent(val color: Color, val instant: Boolean)

/**
 * El acento de una actividad de Alisio, con la prioridad de [accentSource]: el Inicio y la hoja de fijar
 * accesos pintan el mismo color. El color del día cambia cada minuto ([rememberNow]) con el sol del
 * sitio del tiempo o, sin él, de la última ubicación del Inicio. [calm] es la calma de la escena Noche
 * con «Acento de noche suave» encendido, que solo conoce el Inicio (`HomeViewModel.scene`). El acento del fondo de pantalla cambia al cambiar
 * el fondo ([rememberAccentColor]); como cualquier otro cambio, `AlisioTheme` lo funde.
 */
@Composable
fun rememberActivityAccent(container: AppContainer, prefs: Prefs, calm: Boolean): ActivityAccent {
    val accentDraft by container.settings.accentDraft.collectAsStateWithLifecycle()
    val nightDraft by container.settings.nightDraft.collectAsStateWithLifecycle()
    val glanceData by container.glance.data.collectAsStateWithLifecycle()
    val minute = rememberNow()
    // Con el acento del fondo, también el tono de día del color del día sigue al fondo.
    val chosen = rememberAccentColor(prefs.accent, prefs.customAccent)
    // El Monocromo con el acento usa este tono y no el del día: si no, habría que volver a dibujar
    // todos los iconos cada minuto del atardecer.
    LaunchedEffect(chosen) { container.iconAccent.value = chosen.toArgb() }
    val night = nightAccentColor(prefs.nightAccent, prefs.customNightAccent)
    val source = accentSource(accentDraft != null, nightDraft != null, calm, prefs.dayAccent)
    val color =
        when (source) {
            AccentSource.ACCENT_DRAFT -> Color(accentDraft ?: chosen.toArgb())

            AccentSource.NIGHT_DRAFT -> nightAccentColor(CUSTOM_ACCENT, nightDraft)

            // El tono de noche elegido (también el propio), apagado hacia el fondo.
            AccentSource.CALM -> Color(calmAccent(night.toArgb(), AlisioTokens.OnAccent.toArgb()))

            AccentSource.DAY -> {
                val place = prefs.weatherPlace
                dayAccentColor(
                    day = chosen,
                    night = night,
                    now = minute,
                    latitude = place?.latitude ?: glanceData.location?.latitude,
                    longitude = place?.longitude ?: glanceData.location?.longitude
                )
            }

            AccentSource.CHOSEN -> chosen
        }
    val instant = source == AccentSource.ACCENT_DRAFT || source == AccentSource.NIGHT_DRAFT
    return ActivityAccent(color, instant)
}
