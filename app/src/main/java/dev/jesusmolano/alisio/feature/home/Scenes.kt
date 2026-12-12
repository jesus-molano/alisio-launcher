package dev.jesusmolano.alisio.feature.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.scene.ActiveScene
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.formatShortTime
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import java.time.LocalDate
import java.time.ZoneId

/** Lo que dice la pieza del motivo de cada escena («En el coche»). */
@StringRes
internal fun SceneKind.reason(): Int = when (this) {
    SceneKind.CAR -> R.string.scene_reason_car
    SceneKind.NIGHT -> R.string.scene_reason_night
    SceneKind.HEADPHONES -> R.string.scene_reason_headphones
}

@DrawableRes
internal fun SceneKind.icon(): Int = when (this) {
    SceneKind.CAR -> R.drawable.ic_car
    SceneKind.NIGHT -> R.drawable.ic_weather_clear_night
    SceneKind.HEADPHONES -> R.drawable.ic_headphones
}

/** Con el coche o los auriculares, el reproductor va antes que Ahora: lo que suena es lo que importa. */
internal fun SceneKind?.playerFirst(): Boolean = this == SceneKind.CAR || this == SceneKind.HEADPHONES

/**
 * El motivo de la escena que manda, como un icono arriba a la derecha del Inicio: el cambio nunca
 * llega sin decir por qué (PLAN §3), y no gasta un renglón de la línea bajo la hora (el dueño lo
 * pidió así). El motivo en palabras lo lee TalkBack; un toque abre [SceneSheet], que lo explica.
 * La placa redonda detrás lo hace legible sobre cualquier fondo, como las demás placas del Inicio.
 *
 * @param onClick `null` en la miniatura de los ajustes, que es un dibujo y no atiende toques.
 */
@Composable
internal fun SceneBadge(kind: SceneKind, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val reason = stringResource(kind.reason())
    RoundIconButton(
        icon = kind.icon(),
        description = reason,
        tint = AlisioTokens.Text,
        onClick = onClick ?: {},
        modifier = modifier,
        iconSize = SCENE_BADGE_ICON,
        container = LocalHomePlate.current.fill,
        enabled = onClick != null
    )
}

// Más pequeño que los botones de fila: es un aviso discreto, no una acción principal del Inicio.
private val SCENE_BADGE_ICON = 20.dp

/**
 * La hoja de la escena: por qué manda y cómo salir de ella. Salir vale hasta la próxima conexión o
 * la próxima noche (`HomeViewModel.dismissScene`); para apagarla del todo están sus ajustes.
 */
@Composable
internal fun SceneSheet(
    scene: ActiveScene,
    prefs: Prefs,
    onExit: () -> Unit,
    onSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlisioSheet(onDismiss = onDismiss, expanded = false) {
        SheetTitle(stringResource(scene.kind.reason()))
        Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
            Note(sceneWhy(scene, prefs))
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = stringResource(R.string.scene_exit),
                onClick = onExit,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            )
            TextAction(
                text = stringResource(R.string.scene_settings),
                onClick = onSettings,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Por qué manda la escena, con el dispositivo que la ha activado. */
@Composable
private fun sceneWhy(scene: ActiveScene, prefs: Prefs): String = when (scene.kind) {
    SceneKind.CAR -> stringResource(R.string.scene_why_car, scene.device.orEmpty())

    SceneKind.NIGHT ->
        stringResource(
            R.string.scene_why_night,
            minuteText(prefs.nightFrom, prefs.clockFormat),
            minuteText(prefs.nightUntil, prefs.clockFormat)
        )

    SceneKind.HEADPHONES -> stringResource(R.string.scene_why_headphones, scene.device.orEmpty())
}

/** Un minuto del día («23:00», «11:00 p. m.») con el formato de hora elegido. */
@Composable
internal fun minuteText(minute: Int, format: ClockFormat): String {
    val at =
        LocalDate.now().atTime(minute / 60, minute % 60).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return formatShortTime(at, format)
}
