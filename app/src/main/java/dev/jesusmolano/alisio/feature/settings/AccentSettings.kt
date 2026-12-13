package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.theme.AccentOrigin
import dev.jesusmolano.alisio.core.theme.Hsv
import dev.jesusmolano.alisio.core.theme.WALLPAPER_ACCENT
import dev.jesusmolano.alisio.core.theme.accentOrigin
import dev.jesusmolano.alisio.core.theme.accentProposals
import dev.jesusmolano.alisio.core.theme.contrastRatio
import dev.jesusmolano.alisio.core.theme.hexOf
import dev.jesusmolano.alisio.core.theme.hsvOf
import dev.jesusmolano.alisio.core.theme.isLegibleAccent
import dev.jesusmolano.alisio.core.theme.legibleAccent
import dev.jesusmolano.alisio.core.theme.parseHexColor
import dev.jesusmolano.alisio.core.theme.toArgb
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ColorSlider
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.TonalButton
import dev.jesusmolano.alisio.ui.components.canReadWallpaperImage
import dev.jesusmolano.alisio.ui.components.rememberWallpaperAccent
import dev.jesusmolano.alisio.ui.components.rememberWallpaperColors
import dev.jesusmolano.alisio.ui.components.wallpaperImageAccessIntent
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlin.math.roundToInt

internal val AccentSwatchSize = 36.dp
private val CheckSize = 20.dp

// Muestras del tono: cada 60° hay un primario o un secundario, y la pista los enseña todos.
private const val HUE_STOPS = 7
private const val FULL_TURN = 360f

// El deslizador de tono vibra cada 30°: los doce tonos del círculo cromático.
private const val HUE_TICKS = 12

// Saturación y brillo vibran cada 10 %.
private const val PERCENT_TICKS = 10
private const val PERCENT = 100

// Cifras de un código «#RRGGBB» sin la almohadilla.
private const val HEX_LENGTH = 6

/**
 * El acento por su fuente: tres teselas, «Del fondo» (el de serie), «Paleta» y «Propio», cada una
 * con el color que daría elegirla. Con la paleta salen debajo sus cuatro círculos; con el propio, el
 * editor ([CustomAccentEditor]), y mientras se mueve un deslizador toda la página y el Inicio en
 * miniatura de arriba se pintan con el color del dedo.
 */
@Composable
internal fun AccentChoices(context: SettingsContext) {
    val prefs = context.prefs
    val settings = context.settings
    val custom = prefs.customAccent
    val origin = accentOrigin(prefs.accent, custom)
    // El editor se abre con el color propio elegido, o al tocar su tesela para crearlo.
    var editing by remember { mutableStateOf(origin == AccentOrigin.CUSTOM) }
    val wallpaper = rememberWallpaperAccent()
    val wallpaperColors = rememberWallpaperColors()
    val palette = AlisioTokens.Accents
    // El acento se ve sobre todo en el punto de no leído del dock: la miniatura lo enseña aunque
    // falte el acceso a las notificaciones.
    LaunchedEffect(Unit) { context.hint(PreviewHint.UnreadSample) }
    ChoiceRow(AccentOrigin.entries.size) { tile ->
        PreviewChoice(
            label = stringResource(R.string.accent_source_wallpaper),
            selected = origin == AccentOrigin.WALLPAPER,
            onClick = {
                editing = false
                settings.setAccent(WALLPAPER_ACCENT)
                context.hint(PreviewHint.UnreadSample)
            },
            modifier = tile,
            // Sin color en el fondo esta fuente pinta el primero de la paleta: el nombre lo dice.
            caption =
                if (wallpaper == null) {
                    stringResource(R.string.accent_source_no_color, stringResource(accentName(0)))
                } else {
                    null
                }
        ) { WallpaperSwatch(wallpaperColors, wallpaper?.let(::Color)) }
        PreviewChoice(
            label = stringResource(R.string.accent_source_palette),
            selected = origin == AccentOrigin.PALETTE,
            onClick = {
                editing = false
                if (origin != AccentOrigin.PALETTE) settings.setAccent(0)
                context.hint(PreviewHint.UnreadSample)
            },
            modifier = tile
        ) { PaletteSwatch(palette) }
        PreviewChoice(
            label = stringResource(R.string.accent_source_custom),
            selected = origin == AccentOrigin.CUSTOM,
            onClick = {
                editing = true
                if (custom != null) settings.setCustomAccent(custom)
                context.hint(PreviewHint.UnreadSample)
            },
            modifier = tile
        ) { CustomSwatch(custom) }
    }
    if (origin == AccentOrigin.WALLPAPER && !editing) {
        // Sin colores del sistema y sin permiso para leer la imagen, el fondo no es gris: está oculto.
        val hidden = wallpaperColors.isEmpty() && !canReadWallpaperImage()
        Note(
            when {
                wallpaper != null -> stringResource(R.string.accent_wallpaper_note, hexOf(wallpaper))
                hidden -> stringResource(R.string.accent_wallpaper_hidden, stringResource(accentName(0)))
                else -> stringResource(R.string.accent_wallpaper_gray, stringResource(accentName(0)))
            },
            Modifier.padding(top = AlisioTokens.LabelGap)
        )
        if (hidden) {
            val androidContext = LocalContext.current
            ItemRow(
                title = AnnotatedString(stringResource(R.string.accent_wallpaper_read)),
                leadingIcon = R.drawable.ic_wallpaper,
                subtitle = stringResource(R.string.accent_wallpaper_read_sub),
                trailing = stringResource(R.string.settings_allow),
                onClick = {
                    // Al volver, rememberWallpaperColors mira otra vez la imagen (ON_START).
                    runCatching { androidContext.startActivity(wallpaperImageAccessIntent(androidContext)) }
                }
            )
        }
    }
    if (origin == AccentOrigin.PALETTE && !editing) {
        Spacer(Modifier.height(AlisioTokens.LabelGap))
        // El círculo va centrado en su toque de 48 dp: el margen deja el primero en el filo.
        Row(Modifier.padding(horizontal = AlisioTokens.Outset - (AlisioTokens.MinTouch - AccentSwatchSize) / 2)) {
            palette.forEachIndexed { index, color ->
                AccentSwatch(
                    name = stringResource(accentName(index)),
                    chosen = index == prefs.accent,
                    onClick = {
                        settings.setAccent(index)
                        context.hint(PreviewHint.UnreadSample)
                    }
                ) { Box(Modifier.size(AccentSwatchSize).background(color, CircleShape)) }
            }
        }
    }
    // Siempre a la vista y con el acento en vigor (el del dedo mientras se edita, que el tema ya
    // pinta): tocar otro color cambia la muestra sin abrir el editor.
    Spacer(Modifier.height(AlisioTokens.LabelGap))
    val current = AlisioTokens.Accent.toArgb()
    AccentSample(current, contrastRatio(current, AlisioTokens.OnAccent.toArgb()))
    if (editing) {
        val start = custom ?: AlisioTokens.Accent.toArgb()
        SettingAnchor("look.custom_accent") {
            CustomAccentEditor(
                start = start,
                onPreview = { settings.accentDraft.value = it },
                onCommit = settings::setCustomAccent,
                onClose = { settings.accentDraft.value = null },
                recents = prefs.recentAccents,
                onRemember = settings::rememberAccent,
                showSample = false
            )
        }
    }
}

/**
 * La muestra de «Del fondo»: franjas con los colores del fondo de pantalla y, encima, el círculo con
 * el color que saca de ellos. Sin colores en el fondo, el círculo de la paleta atenuado: esa fuente
 * cae entonces en el primero de la paleta.
 */
@Composable
private fun WallpaperSwatch(colors: List<Int>, extracted: Color?) {
    val stripes = remember(colors) { colors.map(::Color) }
    Box(
        Modifier
            .alpha(if (extracted == null) AlisioTokens.DISABLED_ALPHA else 1f)
            .size(width = AccentSwatchSize * 2, height = AccentSwatchSize)
            .clip(AlisioTokens.PillShape)
            .then(if (stripes.isEmpty()) Modifier.background(AlisioTokens.Fill) else Modifier.sampleStripes(stripes)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(AccentSwatchSize - SwatchRing * 2)
                .background(AlisioTokens.Background, CircleShape)
                .padding(SwatchRing)
                .background(extracted ?: AlisioTokens.Accents.first(), CircleShape)
        )
    }
}

// El aro oscuro que separa el círculo del color sacado de las franjas de debajo.
private val SwatchRing = 2.dp

/** La muestra de «Paleta»: sus cuatro acentos, cada uno en un cuarto de un mismo círculo. */
@Composable
private fun PaletteSwatch(palette: List<Color>) {
    Canvas(Modifier.size(AccentSwatchSize)) {
        val sweep = FULL_CIRCLE / palette.size
        palette.forEachIndexed { index, color ->
            // Empieza arriba a la izquierda y sigue en el sentido del reloj, como se leen los chips.
            drawArc(color, startAngle = PALETTE_START + index * sweep, sweepAngle = sweep, useCenter = true)
        }
    }
}

private const val FULL_CIRCLE = 360f
private const val PALETTE_START = -180f

/** El dibujo del círculo del color propio: el color que se aplica o, sin él todavía, la paleta. */
@Composable
internal fun CustomSwatch(custom: Int?) {
    // Sin color propio todavía, el círculo es la paleta: dice qué pasa al tocarlo.
    if (custom == null) {
        Box(Modifier.size(AccentSwatchSize).background(AlisioTokens.Fill, CircleShape), Alignment.Center) {
            Icon(
                painter = painterResource(R.drawable.ic_palette),
                contentDescription = null,
                tint = AlisioTokens.Text,
                modifier = Modifier.size(CheckSize)
            )
        }
    } else {
        Box(Modifier.size(AccentSwatchSize).background(Color(custom), CircleShape))
    }
}

/**
 * Un círculo de acento en su toque de 48 dp, con la marca encima si es el elegido.
 *
 * @param enabled sin él, el círculo se atenúa, no responde y TalkBack lo anuncia desactivado.
 */
@Composable
internal fun AccentSwatch(
    name: String,
    chosen: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    swatch: @Composable () -> Unit
) {
    val view = LocalView.current
    Box(
        Modifier
            .padding(end = 4.dp)
            .size(AlisioTokens.MinTouch)
            .alpha(if (enabled) 1f else AlisioTokens.DISABLED_ALPHA)
            .clip(CircleShape)
            .selectable(selected = chosen, enabled = enabled, role = Role.RadioButton) {
                if (!chosen) AlisioHaptics.select(view)
                onClick()
            }
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        swatch()
        if (chosen) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = AlisioTokens.OnAccent,
                modifier = Modifier.size(CheckSize)
            )
        }
    }
}

/**
 * El color propio: una muestra grande con el texto encima tal como irá en el botón principal, un
 * campo para escribir el código hex, los tres deslizadores, los colores recientes y los del fondo de
 * pantalla como propuestas. Al mover un deslizador el color se ve en toda la app ([onPreview]); al
 * soltarlo se guarda ([onCommit]). Si el texto oscuro no se lee sobre él, lo dice y ofrece el más
 * cercano que sí se lee.
 *
 * @param onClose al salir de la página: lo que se pinta vuelve a ser lo guardado.
 * @param recents los últimos colores propios, del más nuevo al más viejo.
 * @param onRemember apunta un color en [recents]. Un toque o un código lo apuntan en el acto; los
 *   deslizadores, solo al cerrar el editor, para no llenar la lista con cada paso del dedo.
 * @param autoLegible si quien lo usa ya hace legible el color al aplicarlo (el tono de noche, con
 *   [legibleAccent] dentro de nightAccent): la muestra enseña el color corregido y no hay aviso.
 */
@Composable
internal fun CustomAccentEditor(
    start: Int,
    onPreview: (Int) -> Unit,
    onCommit: (Int) -> Unit,
    onClose: () -> Unit,
    recents: List<Int> = emptyList(),
    onRemember: (Int) -> Unit = {},
    autoLegible: Boolean = false,
    showSample: Boolean = true
) {
    // Se lleva en tono, saturación y brillo, no en ARGB: un gris no tiene tono y, si se derivara del
    // color, el deslizador del tono saltaría a 0 al bajar la saturación.
    var hsv by remember { mutableStateOf(hsvOf(start)) }
    var hexText by remember { mutableStateOf("") }
    // El último color soltado con un deslizador y aún no apuntado en los recientes.
    var unremembered by remember { mutableStateOf<Int?>(null) }
    val argb = hsv.toArgb()
    val onAccent = AlisioTokens.OnAccent.toArgb()
    val legible = autoLegible || isLegibleAccent(argb, onAccent)
    val shown = if (autoLegible) legibleAccent(argb, onAccent) else argb
    DisposableEffect(Unit) {
        onDispose {
            unremembered?.let(onRemember)
            onClose()
        }
    }

    fun move(next: Hsv) {
        hsv = next
        // El código escrito ya no es el color que se ve: el campo vuelve a enseñar el actual.
        hexText = ""
        onPreview(next.toArgb())
    }

    // Un color que no viene del campo deja viejo el código escrito: el campo vuelve a enseñar el actual.
    // Lo que escribe el dueño sí se conserva, para no borrarle el texto bajo el dedo.
    fun choose(color: Int, fromField: Boolean = false) {
        if (!fromField) hexText = ""
        hsv = hsvOf(color)
        onPreview(color)
        onCommit(color)
        unremembered = null
        onRemember(color)
    }

    if (showSample) {
        Spacer(Modifier.height(AlisioTokens.LabelGap))
        AccentSample(shown, contrastRatio(shown, onAccent))
    }
    Spacer(Modifier.height(AlisioTokens.LabelGap))
    // El color se aplica solo cuando el código está completo: a medio escribir no salta a un tono raro.
    PillTextField(
        value = hexText,
        onValueChange = { text ->
            hexText = text
            parseHexColor(text)?.let { if (it != argb) choose(it, fromField = true) }
        },
        placeholder = stringResource(R.string.accent_hex_hint, hexOf(argb)),
        modifier = Modifier.padding(horizontal = AlisioTokens.Outset),
        leadingIcon = R.drawable.ic_palette,
        capitalization = KeyboardCapitalization.Characters
    )
    Spacer(Modifier.height(AlisioTokens.LabelGap))
    val commit = {
        onCommit(hsv.toArgb())
        unremembered = hsv.toArgb()
    }
    ColorSlider(
        label = stringResource(R.string.accent_hue),
        value = hsv.hue,
        onValueChange = { move(hsv.copy(hue = it)) },
        onValueChangeFinished = commit,
        track = gradient(*Array(HUE_STOPS) { Hsv(FULL_TURN * it / (HUE_STOPS - 1), hsv.saturation, hsv.value) }),
        thumb = Color(argb),
        valueText = stringResource(R.string.accent_degrees, hsv.hue.roundToInt()),
        valueRange = 0f..FULL_TURN,
        steps = HUE_TICKS
    )
    ColorSlider(
        label = stringResource(R.string.accent_saturation),
        value = hsv.saturation,
        onValueChange = { move(hsv.copy(saturation = it)) },
        onValueChangeFinished = commit,
        track = gradient(hsv.copy(saturation = 0f), hsv.copy(saturation = 1f)),
        thumb = Color(argb),
        valueText = stringResource(R.string.accent_percent, (hsv.saturation * PERCENT).roundToInt()),
        steps = PERCENT_TICKS
    )
    ColorSlider(
        label = stringResource(R.string.accent_brightness),
        value = hsv.value,
        onValueChange = { move(hsv.copy(value = it)) },
        onValueChangeFinished = commit,
        track = gradient(hsv.copy(value = 0f), hsv.copy(value = 1f)),
        thumb = Color(argb),
        valueText = stringResource(R.string.accent_percent, (hsv.value * PERCENT).roundToInt()),
        steps = PERCENT_TICKS
    )
    // Aviso suave, debajo de los deslizadores para que aparecer no los mueva bajo el dedo. No impide
    // usar el color: dice qué pasa y ofrece el arreglo en un toque. La acción no va en el acento,
    // porque en el elegido tampoco se leería.
    // La acción es un botón tonal (relleno gris, texto claro): se lee con cualquier acento y tiene forma
    // de control, no de etiqueta.
    // Un código a medio escribir no avisa; uno de seis cifras que no es hex, sí.
    if (hexText.trim().removePrefix("#").length >= HEX_LENGTH && parseHexColor(hexText) == null) {
        Note(stringResource(R.string.accent_hex_invalid))
    }
    if (!legible) {
        Note(stringResource(R.string.accent_illegible))
        TonalButton(
            text = stringResource(R.string.accent_make_legible),
            onClick = { choose(legibleAccent(argb, onAccent)) },
            modifier = Modifier.padding(horizontal = AlisioTokens.Outset, vertical = 4.dp)
        )
    }
    RecentAccents(recents = recents, current = argb, onChoose = { choose(it) })
    WallpaperProposals(current = argb, onAccent = onAccent, onChoose = { choose(it) })
}

/** Los últimos colores propios elegidos: un toque vuelve a uno sin buscarlo con los deslizadores. */
@Composable
private fun RecentAccents(recents: List<Int>, current: Int, onChoose: (Int) -> Unit) {
    if (recents.isEmpty()) return
    Note(stringResource(R.string.accent_recents), Modifier.padding(top = AlisioTokens.LabelGap))
    Row(Modifier.padding(horizontal = AlisioTokens.Outset - (AlisioTokens.MinTouch - AccentSwatchSize) / 2)) {
        recents.forEach { recent ->
            AccentSwatch(
                name = stringResource(R.string.accent_recent, hexOf(recent)),
                chosen = recent == current,
                onClick = { onChoose(recent) }
            ) { Box(Modifier.size(AccentSwatchSize).background(Color(recent), CircleShape)) }
        }
    }
}

/** La pista de un deslizador: el color pasando por [stops], de izquierda a derecha. */
private fun gradient(vararg stops: Hsv): Brush = Brush.horizontalGradient(stops.map { Color(it.toArgb()) })

/**
 * La muestra: las piezas reales que llevan el acento (el botón principal, un interruptor encendido y
 * una opción elegida), a su tamaño, y debajo el código y el contraste. Un color se lee mejor en grande
 * que en un botón de 14 sp: por eso se enseña donde de verdad va. El tema ya pinta el color del dedo
 * mientras se elige. Va en la tesela de ejemplo ([SettingsExample]): el interruptor encendido y la
 * opción elegida son lo que lleva el acento, no un estado que se pueda cambiar.
 */
@Composable
private fun AccentSample(argb: Int, contrast: Double) {
    val description = stringResource(R.string.accent_code, hexOf(argb), contrast)
    SettingsExample(description = description) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.accent_sample_switch)),
            checked = true,
            onClick = {}
        )
        Row(
            Modifier.padding(horizontal = ExampleInset),
            horizontalArrangement = Arrangement.spacedBy(AlisioTokens.IconGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PrimaryButton(text = stringResource(R.string.accent_sample), onClick = {})
            Chip(label = stringResource(R.string.accent_sample_chip), selected = true, onClick = {})
        }
    }
    Note(description)
}

/**
 * Los colores principales del fondo de pantalla como propuestas, ya legibles: un toque elige uno y
 * los deslizadores se colocan en él. Sin fondo con colores (uno animado, uno gris) no sale nada.
 */
@Composable
private fun WallpaperProposals(current: Int, onAccent: Int, onChoose: (Int) -> Unit) {
    val wallpaper = rememberWallpaperColors()
    val proposals = remember(wallpaper, onAccent) { accentProposals(wallpaper, onAccent) }
    if (proposals.isEmpty()) return
    Note(stringResource(R.string.accent_from_wallpaper), Modifier.padding(top = AlisioTokens.LabelGap))
    Row(Modifier.padding(horizontal = AlisioTokens.Outset - (AlisioTokens.MinTouch - AccentSwatchSize) / 2)) {
        proposals.forEach { proposal ->
            AccentSwatch(
                name = stringResource(R.string.accent_proposal, hexOf(proposal)),
                chosen = proposal == current,
                onClick = { onChoose(proposal) }
            ) { Box(Modifier.size(AccentSwatchSize).background(Color(proposal), CircleShape)) }
        }
    }
}
