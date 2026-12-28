package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.theme.LineTint
import dev.jesusmolano.alisio.core.theme.LineWidth
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.WordChoices
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * El color y el grosor de la línea del Inicio. La miniatura de arriba, que es el Inicio de verdad sobre
 * el fondo del dueño, los enseña al momento; el propio, también mientras se arrastra un deslizador.
 */
@Composable
internal fun LineChoices(context: SettingsContext) {
    val prefs = context.prefs
    val settings = context.settings
    val custom = prefs.lineCustom
    var editing by remember { mutableStateOf(prefs.lineTint == LineTint.CUSTOM) }
    // «De serie» o un estilo cambian el color desde fuera: el editor del propio se cierra con él.
    LaunchedEffect(prefs.lineTint) { if (prefs.lineTint != LineTint.CUSTOM) editing = false }
    SettingAnchor("look.line_tint") {
        SubLabel(stringResource(R.string.settings_line_tint), first = true)
        WordChoices(
            options = LineTint.entries,
            selected = if (editing) LineTint.CUSTOM else prefs.lineTint,
            onSelect = { tint ->
                editing = tint == LineTint.CUSTOM
                // Sin color propio todavía no cambia nada: solo se abre el editor para elegirlo.
                if (tint != LineTint.CUSTOM || custom != null) settings.setLineTint(tint)
            }
        ) { stringResource(it.label()) }
        SettingReveal(visible = prefs.lineTint == LineTint.DARK && !editing) {
            Note(stringResource(R.string.settings_line_dark_note), Modifier.padding(top = AlisioTokens.LabelGap))
        }
        SettingReveal(visible = editing) {
            CustomAccentEditor(
                start = custom ?: AlisioTokens.Accent.toArgb(),
                onPreview = { context.hint(PreviewHint.LineDraft(it)) },
                onCommit = settings::setLineCustom,
                onClose = { context.hint(PreviewHint.LineDraft(null)) },
                recents = prefs.recentAccents,
                onRemember = settings::rememberAccent,
                underText = false
            )
        }
    }
    SettingAnchor("look.line_width") {
        SubLabel(stringResource(R.string.settings_line_width))
        WordChoices(LineWidth.entries, prefs.lineWidth, settings::setLineWidth) { stringResource(it.label()) }
    }
}

private fun LineTint.label(): Int = when (this) {
    LineTint.WHITE -> R.string.settings_line_white
    LineTint.DARK -> R.string.settings_line_dark
    LineTint.ACCENT -> R.string.settings_line_accent
    LineTint.CUSTOM -> R.string.settings_line_custom
}

private fun LineWidth.label(): Int = when (this) {
    LineWidth.FINE -> R.string.settings_line_fine
    LineWidth.MEDIUM -> R.string.settings_line_medium
    LineWidth.THICK -> R.string.settings_line_thick
}
