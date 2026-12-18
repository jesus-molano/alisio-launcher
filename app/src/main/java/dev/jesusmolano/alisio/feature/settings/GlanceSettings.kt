package dev.jesusmolano.alisio.feature.settings

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.dock.MAX_DOCK_SLOTS
import dev.jesusmolano.alisio.core.dock.dockIconSize
import dev.jesusmolano.alisio.core.dock.dockLabelsShown
import dev.jesusmolano.alisio.core.glance.BatteryShow
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.glance.LOW_BATTERY_PERCENT
import dev.jesusmolano.alisio.core.glance.Place
import dev.jesusmolano.alisio.core.glance.showBattery
import dev.jesusmolano.alisio.core.media.musicAppsFirst
import dev.jesusmolano.alisio.core.settings.PreviewAnchor
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.core.time.ClockLayout
import dev.jesusmolano.alisio.core.time.ClockSize
import dev.jesusmolano.alisio.core.time.ClockWeight
import dev.jesusmolano.alisio.core.time.DateStyle
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.glance.GlanceData
import dev.jesusmolano.alisio.feature.home.DockSlot
import dev.jesusmolano.alisio.feature.home.DockSlotIcon
import dev.jesusmolano.alisio.feature.home.GlancePiece
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.MusicGlance
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.feature.home.STACKED_CLOCK_SCALE
import dev.jesusmolano.alisio.feature.home.STACKED_LINE_HEIGHT_RATIO
import dev.jesusmolano.alisio.feature.home.formatHomeDate
import dev.jesusmolano.alisio.feature.home.glancePieces
import dev.jesusmolano.alisio.feature.home.scaled
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ClockText
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.clockAutoSize
import dev.jesusmolano.alisio.ui.components.formatClock
import dev.jesusmolano.alisio.ui.components.formatClockParts
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

// Las teselas de formato enseñan una hora de tarde: a las 9:41 «12 h» y «24 h» se verían iguales.
private const val FORMAT_SAMPLE_HOUR = 17
private const val FORMAT_SAMPLE_MINUTE = 30

// La tesela de cada tamaño enseña la hora a esta fracción de la del Inicio: cabe entera sin cortarse.
private const val SIZE_TILE_RATIO = 0.34f

// Las teselas de posición y de fecha llevan la hora más pequeña: junto a ella va la fecha.
private const val ALIGN_TILE_RATIO = 0.25f

// Las teselas de fecha llevan la fecha en un renglón: la larga se encoge hasta aquí antes que partirse.
private val DateTileMinSize = 8.sp

// Las cifras de cada tesela de grosor: proporcionadas para que se distinga el peso sin saturar la tesela.
private const val WEIGHT_SAMPLE = "41"
private val WeightSampleSize = 44.sp

// La fecha bajo la hora de cada tesela de tamaño: fija, para leer la proporción de la hora.
private val SizeTileDate = 12.sp

// Lo que se aprieta la hora en la tesela Grande para que «17:30» quepa sin cortarse.
private val LargeTileTighten = 2.dp

// El Inicio pequeño de cada tesela de posición: con la hora a este tamaño, centrarla la mueve unos 35 dp.
private val AlignTileClock = 20.sp
private const val ALIGN_TILE_PIECES = 3
private val AlignTileDot = 6.dp
private val AlignTileDotGap = 3.dp
private val AlignTileDockGap = 8.dp
private val AlignTileDock = 8.dp
private const val ALIGN_GUIDE_ALPHA = 0.3f
private const val ALIGN_DOCK_ALPHA = 0.5f

// La muestra quieta de «Se funde»: la cifra vieja más tenue que la nueva, las dos a la vista.
private const val OLD_DIGIT_ALPHA = 0.35f
private const val NEW_DIGIT_ALPHA = 0.65f

// «41 → 42» se encoge hasta aquí antes que cortarse.
private val MinuteSampleMinSize = 12.sp

// Al reproducir el cambio de minuto: cuánto se ve la hora vieja antes de cambiar y cuánto la nueva
// después, antes de volver a la muestra quieta. El fundido de ClockText cabe de sobra.
private const val MINUTE_PLAY_LEAD_MILLIS = 400L
private const val MINUTE_PLAY_HOLD_MILLIS = 1_600L

// La parte de la fila que tiene que quedar a la vista para que cuente como vista.
private const val SEEN_FRACTION = 0.9f

// Lo que se espera tras la última tecla antes de buscar la ciudad: no se pide un resultado por letra.
private const val SEARCH_DEBOUNCE_MILLIS = 400L

// Los iconos de la tesela de cada número de huecos: tantos como caben en una tesela de 104 dp.
private val SlotTileGap = 2.dp
private val SlotTileSpan = 80.dp
private val SlotTileMaxIcon = 18.dp

// Desde estos huecos la tesela dibuja los iconos a su proporción real en la pantalla, con su nombre
// si el dock lo lleva: es donde más cambia el dock de un número al siguiente.
private const val SLOT_TILE_REAL_FROM = 6

// «Sin dock»: la barra de búsqueda que queda, a escala, y el trazo donde iba el dock.
private val NoDockPillWidth = 56.dp
private val NoDockPillHeight = 10.dp
private val NoDockLineGap = 10.dp
private val NoDockDash = 4.dp

// Las tres muestras de batería de cada tesela de «cuándo sale».
private val BatterySampleIcon = 12.dp
private val BatterySampleHeight = 20.dp
private val BatterySampleGap = 3.dp
private const val BATTERY_HIDDEN_ALPHA = 0.25f

/** El orden en que se ofrecen las piezas apagadas: el de siempre, no el alfabético. */
private val GlanceOrder = GlanceItem.entries

/**
 * La hora del Inicio: su grosor, su tamaño y su formato, cada uno con tres teselas que la dibujan así;
 * después, su posición y qué app abre. Todas las teselas llevan el grosor elegido. La miniatura de
 * arriba la enseña en su sitio. La fecha va aparte ([DateChoices]).
 */
@Composable
internal fun ClockChoices(context: SettingsContext) {
    val prefs = context.prefs
    val now = rememberNow()
    val clock = clockStyle(prefs.clockWeight)
    // Aspecto › Letra lleva aquí.
    SettingAnchor("home.clock_weight") { ClockWeightChoices(context, clock) }
    SettingAnchor("home.clock_size") { ClockSizeChoices(context, now, clock) }
    SettingAnchor("home.clock_format") { ClockFormatChoices(context, clock) }
    SettingAnchor("home.clock_align") { ClockAlignChoices(context, now) }
    SettingAnchor("home.clock_layout") { ClockLayoutChoices(context, now, clock) }
    SettingAnchor("home.clock_animate") { ClockAnimateChoices(context, now, clock) }
    SettingAnchor("home.clock_app") {
        ChosenAppRow(
            context = context,
            title = stringResource(R.string.settings_clock_app),
            chosenPackage = prefs.clockApp,
            fallbackIcon = R.drawable.ic_alarm,
            fallbackLabel = stringResource(R.string.settings_app_system),
            pickerTitle = stringResource(R.string.settings_clock_app_title),
            onSet = context.settings::setClockApp
        )
    }
}

/** La letra de la hora del Inicio con el peso y el interletrado de [weight]. */
@Composable
private fun clockStyle(weight: ClockWeight): TextStyle = AlisioTokens.Clock.copy(
    fontWeight = AlisioTokens.clockWeight(weight),
    letterSpacing = AlisioTokens.clockLetterSpacing(weight)
)

/**
 * Cada tesela de grosor enseña solo dos cifras a [WeightSampleSize], sin encoger y recortadas por
 * la tesela: a ese tamaño el trazo de cada peso se distingue claramente.
 */
@Composable
private fun ClockWeightChoices(context: SettingsContext, clock: TextStyle) {
    val prefs = context.prefs
    SubLabel(stringResource(R.string.settings_clock_weight), first = true)
    ChoiceRow(ClockWeight.entries.size) { tile ->
        ClockWeight.entries.forEach { weight ->
            PreviewChoice(
                label = stringResource(weight.label()),
                selected = prefs.clockWeight == weight,
                onClick = { context.settings.setClockWeight(weight) },
                modifier = tile
            ) {
                Box(Modifier.matchParentSize().clipToBounds()) {
                    Text(
                        text = WEIGHT_SAMPLE,
                        style =
                            clockStyle(weight).copy(
                                fontFamily = clock.fontFamily,
                                fontSize = WeightSampleSize,
                                lineHeight = WeightSampleSize
                            ),
                        color = AlisioTokens.Text,
                        maxLines = 1,
                        softWrap = false,
                        // Sin límite de ancho: lo que no cabe lo corta la tesela, no se encoge.
                        modifier =
                            Modifier
                                .align(Alignment.CenterStart)
                                .wrapContentWidth(Alignment.Start, unbounded = true)
                    )
                }
            }
        }
    }
}

/** Las fases de la muestra de «Al cambiar el minuto» mientras enseña el cambio. */
private enum class MinuteStage { REST, BEFORE, AFTER }

/**
 * Cómo cambia la hora al pasar el minuto: salta o se funde. En reposo cada tesela dibuja el cambio
 * entero (las dos cifras encimadas, o «41 → 42»); al entrar la fila en pantalla y con cada toque lo
 * reproduce una vez en las dos. Con las animaciones del sistema quitadas no se reproduce: el Inicio
 * tampoco funde.
 */
@Composable
private fun ClockAnimateChoices(context: SettingsContext, now: ZonedDateTime, clock: TextStyle) {
    val prefs = context.prefs
    val animations = LocalAnimationsOn.current
    val before = formatClock(now, prefs.clockFormat)
    val after = formatClock(now.plusMinutes(1), prefs.clockFormat)
    var stage by remember { mutableStateOf(MinuteStage.REST) }
    // Cada aumento reproduce el cambio una vez; 0 es que aún no se ha visto la fila.
    var plays by remember { mutableIntStateOf(0) }
    LaunchedEffect(plays) {
        if (plays == 0 || !animations) return@LaunchedEffect
        stage = MinuteStage.BEFORE
        delay(MINUTE_PLAY_LEAD_MILLIS)
        stage = MinuteStage.AFTER
        delay(MINUTE_PLAY_HOLD_MILLIS)
        stage = MinuteStage.REST
    }
    SubLabel(stringResource(R.string.settings_clock_animate))
    Box(
        Modifier.onGloballyPositioned { coordinates ->
            // Los límites en la ventana salen recortados por el desplazamiento de la página: la fila
            // cuenta como vista cuando casi entera queda dentro.
            val shown = coordinates.boundsInWindow().height
            if (plays == 0 && coordinates.size.height > 0 && shown >= coordinates.size.height * SEEN_FRACTION) {
                plays = 1
            }
        }
    ) {
        ChoiceRow(2) { tile ->
            listOf(false, true).forEach { on ->
                PreviewChoice(
                    label =
                        stringResource(
                            if (on) R.string.settings_clock_animate_on else R.string.settings_clock_animate_off
                        ),
                    selected = prefs.clockAnimate == on,
                    onClick = {
                        context.hint(PreviewHint.SampleTime(now.plusMinutes(1).toLocalTime()))
                        context.settings.setClockAnimate(on)
                        plays++
                    },
                    modifier = tile
                ) {
                    val style = clock.scaled(SIZE_TILE_RATIO).copy(color = AlisioTokens.Text)
                    val modifier = Modifier.align(Alignment.CenterStart)
                    if (stage == MinuteStage.REST) {
                        MinuteChangeSample(before, after, fades = on, style = style, modifier = modifier)
                    } else {
                        ClockText(
                            text = if (stage == MinuteStage.AFTER) after else before,
                            style = style,
                            autoSize = clockAutoSize(style),
                            animate = on,
                            modifier = modifier
                        )
                    }
                }
            }
        }
    }
}

/**
 * El cambio de minuto dibujado quieto. Fundido: la hora nueva con la cifra que cambia dos veces
 * encimada, la vieja más tenue. Salto: los minutos de antes y de después con una flecha.
 */
@Composable
private fun MinuteChangeSample(
    before: String,
    after: String,
    fades: Boolean,
    style: TextStyle,
    modifier: Modifier = Modifier
) {
    if (!fades) {
        Text(
            text = stringResource(R.string.settings_clock_animate_jump_sample, before.takeLast(2), after.takeLast(2)),
            style = style,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = MinuteSampleMinSize, maxFontSize = style.fontSize),
            modifier = modifier
        )
        return
    }
    // Con otro largo (9:59 → 10:00) cambian todas: no hay posiciones que casen.
    val changed =
        if (before.length ==
            after.length
        ) {
            after.indices.filter { before[it] != after[it] }.toSet()
        } else {
            after.indices.toSet()
        }
    // Las tres capas llevan todos los caracteres (los que no tocan, transparentes): así autoSize elige
    // el mismo tamaño en las tres y las cifras caen una encima de otra.
    Box(modifier) {
        Text(
            text = keepChars(after) { it !in changed },
            style = style,
            maxLines = 1,
            autoSize = clockAutoSize(style)
        )
        Text(
            text = keepChars(before.padEnd(after.length)) { it in changed },
            style = style,
            maxLines = 1,
            autoSize = clockAutoSize(style),
            modifier = Modifier.alpha(OLD_DIGIT_ALPHA)
        )
        Text(
            text = keepChars(after) { it in changed },
            style = style,
            maxLines = 1,
            autoSize = clockAutoSize(style),
            modifier = Modifier.alpha(NEW_DIGIT_ALPHA)
        )
    }
}

/** [text] con transparentes los caracteres cuya posición no pasa [keep]: ocupan su sitio sin verse. */
private fun keepChars(text: String, keep: (Int) -> Boolean): AnnotatedString = buildAnnotatedString {
    append(text)
    text.indices.filterNot(keep).forEach { addStyle(SpanStyle(color = Color.Transparent), it, it + 1) }
}

/**
 * Cada tesela de tamaño lleva la fecha corta a 12 sp fijos bajo la hora: con una medida que no cambia
 * al lado se lee la proporción. En Grande la hora se aprieta un poco para no cortarse.
 */
@Composable
private fun ClockSizeChoices(context: SettingsContext, now: ZonedDateTime, clock: TextStyle) {
    val prefs = context.prefs
    val date = formatHomeDate(now, DateStyle.SHORT).orEmpty()
    val density = LocalDensity.current
    SubLabel(stringResource(R.string.settings_clock_size))
    ChoiceRow(ClockSize.entries.size) { tile ->
        ClockSize.entries.forEach { size ->
            PreviewChoice(
                label = stringResource(size.label()),
                selected = prefs.clockSize == size,
                onClick = { context.settings.setClockSize(size) },
                modifier = tile
            ) {
                val scaled = clock.scaled(SIZE_TILE_RATIO * AlisioTokens.clockScale(size))
                val style =
                    if (size == ClockSize.LARGE) {
                        // LargeTileTighten en em a este tamaño de letra: el interletrado va en em.
                        val tighten = with(density) { LargeTileTighten.toSp().value } / scaled.fontSize.value
                        scaled.copy(letterSpacing = (scaled.letterSpacing.value - tighten).em)
                    } else {
                        scaled
                    }
                Column(Modifier.align(Alignment.CenterStart)) {
                    Text(
                        text = formatClock(now, prefs.clockFormat),
                        style = style,
                        color = AlisioTokens.Text,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = date,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = SizeTileDate),
                        color = AlisioTokens.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * El formato de la hora con las 17:30 de muestra. La tesela del sistema dice a cuál de los otros dos
 * equivale ahora, y tocar cualquiera pone esa hora también en la miniatura.
 */
@Composable
private fun ClockFormatChoices(context: SettingsContext, clock: TextStyle) {
    val prefs = context.prefs
    SubLabel(stringResource(R.string.settings_clock_format))
    val afternoon = remember { ZonedDateTime.now().withHour(FORMAT_SAMPLE_HOUR).withMinute(FORMAT_SAMPLE_MINUTE) }
    val system24 = DateFormat.is24HourFormat(LocalContext.current)
    val systemCaption =
        stringResource(
            R.string.settings_clock_system_is,
            stringResource(if (system24) R.string.settings_clock_24 else R.string.settings_clock_12)
        )
    ChoiceRow(ClockFormat.entries.size) { tile ->
        ClockFormat.entries.forEach { format ->
            PreviewChoice(
                label = stringResource(format.label()),
                selected = prefs.clockFormat == format,
                onClick = {
                    context.hint(PreviewHint.SampleTime(LocalTime.of(FORMAT_SAMPLE_HOUR, FORMAT_SAMPLE_MINUTE)))
                    context.settings.setClockFormat(format)
                },
                modifier = tile,
                caption = systemCaption.takeIf { format == ClockFormat.SYSTEM },
                reserveCaption = true
            ) {
                Text(
                    text = formatClock(afternoon, format),
                    style =
                        MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = clock.fontFamily,
                            fontWeight = clock.fontWeight
                        ),
                    color = AlisioTokens.Text,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

/**
 * La fecha bajo la hora: cómo se escribe y qué app abre al tocarla. Grupo propio, aparte de la hora,
 * para que la hora no pase de unas seis filas (DISENO §4.2).
 */
@Composable
internal fun DateChoices(context: SettingsContext) {
    SettingAnchor("home.date_style") { DateStyleChoices(context, rememberNow()) }
    SettingAnchor("home.calendar_app") {
        ChosenAppRow(
            context = context,
            title = stringResource(R.string.settings_calendar_app),
            chosenPackage = context.prefs.calendarApp,
            fallbackIcon = R.drawable.ic_event,
            fallbackLabel = stringResource(R.string.settings_app_system),
            pickerTitle = stringResource(R.string.settings_calendar_app_title),
            onSet = context.settings::setCalendarApp
        )
    }
}

/**
 * Dónde va la seña del Inicio: cada tesela dibuja un Inicio pequeño (la hora, la fecha, la fila de
 * piezas y el dock) con la seña en el filo o en el centro. La hora va pequeña para que al centrarla
 * se mueva de verdad, y una guía vertical marca el centro. La miniatura de arriba la sigue.
 */
@Composable
private fun ClockAlignChoices(context: SettingsContext, now: ZonedDateTime) {
    val prefs = context.prefs
    val clock = clockStyle(prefs.clockWeight).copy(fontSize = AlignTileClock, lineHeight = AlignTileClock)
    // La fecha corta: la larga no cabe en una tesela y lo que se elige aquí es la posición.
    val date = formatHomeDate(now, DateStyle.SHORT).orEmpty()
    val guide = AlisioTokens.TextSecondary.copy(alpha = ALIGN_GUIDE_ALPHA)
    val mark = AlisioTokens.TextSecondary
    SubLabel(stringResource(R.string.settings_clock_align))
    ChoiceRow(ClockAlign.entries.size) { tile ->
        ClockAlign.entries.forEach { align ->
            PreviewChoice(
                label = stringResource(align.label()),
                selected = prefs.clockAlign == align,
                onClick = { context.settings.setClockAlign(align) },
                modifier = tile
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val x = size.width / 2
                            drawLine(guide, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                        },
                    horizontalAlignment =
                        if (align == ClockAlign.CENTER) Alignment.CenterHorizontally else Alignment.Start
                ) {
                    Text(
                        text = formatClock(now, prefs.clockFormat),
                        style = clock,
                        color = AlisioTokens.Text,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = date,
                        style = MaterialTheme.typography.labelSmall,
                        color = AlisioTokens.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        Modifier.padding(top = AlisioTokens.TightGap),
                        horizontalArrangement = Arrangement.spacedBy(AlignTileDotGap)
                    ) {
                        repeat(ALIGN_TILE_PIECES) { Box(Modifier.size(AlignTileDot).background(mark, CircleShape)) }
                    }
                    Spacer(Modifier.height(AlignTileDockGap))
                    // El dock va siempre de lado a lado: es la referencia fija contra la que se mueve la seña.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(AlignTileDock)
                            .background(mark.copy(alpha = ALIGN_DOCK_ALPHA), AlisioTokens.PillShape)
                    )
                }
            }
        }
    }
}

/**
 * Cómo se escribe la fecha bajo la hora: cada tesela la escribe así, con la de hoy; oculta, solo la
 * hora. Sin subetiqueta: abre el grupo Fecha, que ya la nombra.
 */
@Composable
private fun DateStyleChoices(context: SettingsContext, now: ZonedDateTime) {
    val prefs = context.prefs
    val clock = clockStyle(prefs.clockWeight)
    val dateStyle = MaterialTheme.typography.labelMedium
    ChoiceRow(DateStyle.entries.size) { tile ->
        DateStyle.entries.forEach { style ->
            PreviewChoice(
                label = stringResource(style.label()),
                selected = prefs.dateStyle == style,
                onClick = { context.settings.setDateStyle(style) },
                modifier = tile
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = formatClock(now, prefs.clockFormat),
                        style = clock.scaled(ALIGN_TILE_RATIO),
                        color = AlisioTokens.Text,
                        maxLines = 1
                    )
                    formatHomeDate(now, style)?.let {
                        // En un renglón, encogida si hace falta: en dos, la larga no se distinguía de la corta.
                        Text(
                            text = it,
                            style = dateStyle,
                            color = AlisioTokens.Text,
                            maxLines = 1,
                            autoSize =
                                TextAutoSize.StepBased(minFontSize = DateTileMinSize, maxFontSize = dateStyle.fontSize)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Qué app abre algo del Inicio (la hora, la fecha, el tiempo) y su selector. Sin app elegida vale la
 * opción de serie ([fallbackLabel]), que guarda `null`. Las ocultas no se listan ni cuentan como
 * elegidas: el Inicio no las abre (`HomeAppOpener`) y el selector no las delata.
 */
@Composable
private fun ChosenAppRow(
    context: SettingsContext,
    title: String,
    chosenPackage: String?,
    @DrawableRes fallbackIcon: Int,
    fallbackLabel: String,
    pickerTitle: String,
    onSet: (String?) -> Unit
) {
    var picking by remember { mutableStateOf(false) }
    val apps = remember(context.apps) { context.apps.filter { !it.hidden } }
    val chosen = remember(chosenPackage, apps) { apps.firstOrNull { it.component.packageName == chosenPackage } }
    ItemRow(
        title = AnnotatedString(title),
        icon = chosen?.icon,
        leadingIcon = fallbackIcon.takeIf { chosen == null },
        subtitle = chosen?.label ?: fallbackLabel,
        trailing = stringResource(R.string.settings_change),
        onClick = { picking = true }
    )
    if (!picking) return
    AppPickerSheet(
        title = pickerTitle,
        items = apps,
        key = { it.key.toString() },
        label = AppEntry::label,
        icon = { it.icon },
        chosen = { it.component.packageName == chosenPackage },
        onPick = {
            onSet(it.component.packageName)
            picking = false
        },
        onDismiss = { picking = false }
    ) {
        ItemRow(
            title = AnnotatedString(fallbackLabel),
            leadingIcon = fallbackIcon,
            selected = chosen == null,
            onClick = {
                onSet(null)
                picking = false
            }
        )
    }
}

@Composable
private fun ClockLayoutChoices(context: SettingsContext, now: ZonedDateTime, clock: TextStyle) {
    val prefs = context.prefs
    val (hour, minute) = formatClockParts(now, prefs.clockFormat)
    val tileClock = clock.scaled(ALIGN_TILE_RATIO)
    SubLabel(stringResource(R.string.settings_clock_layout))
    ChoiceRow(ClockLayout.entries.size) { tile ->
        ClockLayout.entries.forEach { layout ->
            PreviewChoice(
                label = stringResource(layout.label()),
                selected = prefs.clockLayout == layout,
                onClick = { context.settings.setClockLayout(layout) },
                modifier = tile
            ) {
                if (layout == ClockLayout.STACKED) {
                    val (hourWeight, minuteWeight) = AlisioTokens.stackedWeights(prefs.clockWeight)
                    val stackedSize = tileClock.fontSize * STACKED_CLOCK_SCALE
                    val stacked =
                        tileClock.copy(
                            fontSize = stackedSize,
                            lineHeight = stackedSize * STACKED_LINE_HEIGHT_RATIO
                        )
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = hour,
                            style = stacked.copy(fontWeight = hourWeight),
                            color = AlisioTokens.Text,
                            maxLines = 1
                        )
                        Text(
                            text = minute,
                            style = stacked.copy(fontWeight = minuteWeight),
                            color = AlisioTokens.Text,
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = formatClock(now, prefs.clockFormat),
                        style = tileClock,
                        color = AlisioTokens.Text,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@StringRes
private fun ClockLayout.label(): Int = when (this) {
    ClockLayout.HORIZONTAL -> R.string.settings_clock_layout_horizontal
    ClockLayout.STACKED -> R.string.settings_clock_layout_stacked
}

@StringRes
private fun ClockAlign.label(): Int = when (this) {
    ClockAlign.START -> R.string.settings_clock_align_start
    ClockAlign.CENTER -> R.string.settings_clock_align_center
}

@StringRes
private fun DateStyle.label(): Int = when (this) {
    DateStyle.LONG -> R.string.settings_date_long
    DateStyle.SHORT -> R.string.settings_date_short
    DateStyle.HIDDEN -> R.string.settings_date_hidden
}

@StringRes
internal fun ClockWeight.label(): Int = when (this) {
    ClockWeight.LIGHT -> R.string.settings_clock_light
    ClockWeight.REGULAR -> R.string.settings_clock_regular
    ClockWeight.BOLD -> R.string.settings_clock_bold
}

@StringRes
internal fun ClockSize.label(): Int = when (this) {
    ClockSize.SMALL -> R.string.settings_clock_small
    ClockSize.MEDIUM -> R.string.settings_clock_medium
    ClockSize.LARGE -> R.string.settings_clock_large
}

@StringRes
internal fun ClockFormat.label(): Int = when (this) {
    ClockFormat.SYSTEM -> R.string.settings_clock_system
    ClockFormat.H12 -> R.string.settings_clock_12
    ClockFormat.H24 -> R.string.settings_clock_24
}

/**
 * Cuántos huecos tiene el dock, de 0 a 8: cada tesela dibuja ese dock con lo que tendrá, también
 * los huecos que ahora están ocultos y volverían. La nota lo dice: reducir no borra nada.
 *
 * @param all los ocho huecos con su contenido guardado.
 */
@Composable
internal fun DockSlotChoices(context: SettingsContext, all: List<DockSlot>) {
    // Se abre con la elegida y la anterior a la vista: se ve que se puede ir a menos y a más.
    ChoiceRow(MAX_DOCK_SLOTS + 1, shown = (context.prefs.dockSlots - 1).coerceAtLeast(0)) { tile ->
        (0..MAX_DOCK_SLOTS).forEach { count ->
            PreviewChoice(
                label =
                    if (count == 0) {
                        stringResource(R.string.settings_dock_none)
                    } else {
                        pluralStringResource(R.plurals.settings_dock_slots, count, count)
                    },
                selected = context.prefs.dockSlots == count,
                onClick = { context.settings.setDockSlots(count) },
                modifier = tile
            ) {
                when {
                    count == 0 -> NoDockSample(Modifier.align(Alignment.BottomCenter))

                    count >= SLOT_TILE_REAL_FROM ->
                        RealDockSample(all, count, dockLabelsShown(context.prefs.dockLabelsChoice, count))

                    else -> {
                        val icon = minOf(SlotTileMaxIcon, (SlotTileSpan - SlotTileGap * (count - 1)) / count)
                        Row(
                            Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(SlotTileGap)
                        ) {
                            repeat(count) { position ->
                                DockSlotIcon(all.getOrElse(position) { DockSlot.Empty }, icon)
                            }
                        }
                    }
                }
            }
        }
    }
    Note(stringResource(R.string.settings_dock_slots_note))
}

/** «Sin dock»: la barra de búsqueda, pequeña, y encima un trazo discontinuo donde estaba el dock. */
@Composable
private fun NoDockSample(modifier: Modifier = Modifier) {
    val line = AlisioTokens.TextSecondary
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .drawBehind {
                    val dash = NoDockDash.toPx()
                    drawLine(
                        color = line,
                        start = Offset(0f, size.height / 2),
                        end = Offset(size.width, size.height / 2),
                        strokeWidth = size.height,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))
                    )
                }
        )
        Spacer(Modifier.height(NoDockLineGap))
        Box(
            Modifier
                .size(NoDockPillWidth, NoDockPillHeight)
                .background(AlisioTokens.TextSecondary.copy(alpha = ALIGN_DOCK_ALPHA), AlisioTokens.PillShape)
        )
    }
}

/**
 * El dock de [count] huecos a su proporción real: cada icono mide en la tesela lo que mide en la
 * pantalla ([dockIconSize]) por el ancho de la tesela, y lleva su nombre si el dock lo enseña.
 */
@Composable
private fun BoxScope.RealDockSample(all: List<DockSlot>, count: Int, labels: Boolean) {
    // Las métricas de la pantalla y no LocalConfiguration: es el ancho con el que el Inicio reparte el dock.
    val metrics = LocalResources.current.displayMetrics
    val screen = metrics.widthPixels / metrics.density
    BoxWithConstraints(Modifier.align(Alignment.Center).fillMaxWidth()) {
        val icon = maxWidth * (dockIconSize(count, screen) / screen)
        val cell = maxWidth / count
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(count) { position ->
                val slot = all.getOrElse(position) { DockSlot.Empty }
                Column(Modifier.width(cell), horizontalAlignment = Alignment.CenterHorizontally) {
                    DockSlotIcon(slot, icon)
                    if (labels) {
                        Text(
                            text =
                                when (slot) {
                                    DockSlot.Empty -> ""
                                    is DockSlot.App -> slot.app.label
                                    is DockSlot.Stack -> slot.name
                                },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = SlotTileLabel),
                            color = AlisioTokens.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

// El nombre bajo cada icono a proporción real: tan pequeño como el icono.
private val SlotTileLabel = 5.sp

/** Cómo se presenta cada pieza en los ajustes: su nombre y su dibujo. */
private class GlanceInfo(@param:StringRes val title: Int, @param:DrawableRes val icon: Int)

private fun GlanceItem.info(): GlanceInfo = when (this) {
    GlanceItem.ALARM -> GlanceInfo(R.string.settings_glance_alarm, R.drawable.ic_alarm)
    GlanceItem.EVENT -> GlanceInfo(R.string.settings_glance_event, R.drawable.ic_event)
    GlanceItem.WEATHER -> GlanceInfo(R.string.settings_glance_weather, R.drawable.ic_weather_partly)
    GlanceItem.BATTERY -> GlanceInfo(R.string.settings_glance_battery, R.drawable.ic_battery)
    GlanceItem.SUN -> GlanceInfo(R.string.settings_glance_sun, R.drawable.ic_twilight)
    GlanceItem.SCREEN_TIME -> GlanceInfo(R.string.settings_glance_screen, R.drawable.ic_smartphone)
    GlanceItem.MUSIC -> GlanceInfo(R.string.settings_glance_music, R.drawable.ic_music_note)
}

/**
 * Lo que va junto a la hora: las piezas encendidas primero, en su orden, con un botón para subir
 * cada una; las apagadas después. Cada fila dice lo que su pieza enseña ahora mismo, y la miniatura
 * de arriba la pone en su sitio al encenderla. Si a una pieza encendida le falta un permiso, la
 * primera fila del grupo lo pide.
 *
 * @param askNotifications pinta la fila que pide el acceso a notificaciones si la pieza de música lo
 *   necesita. Inicio pinta esa fila una sola vez, en el primer grupo que la necesita ([HomePage]).
 */
@Composable
internal fun GlanceChoices(context: SettingsContext, home: HomeViewModel, askNotifications: Boolean) {
    val prefs = context.prefs
    val access = context.access
    val data by home.glance.collectAsStateWithLifecycle()
    val now = rememberNow().toInstant().toEpochMilli()
    val musicApp by home.musicApp.collectAsStateWithLifecycle()
    // Lo que diría cada pieza hoy, sin muestras: es el secundario de su fila. La de música dice su
    // app aunque ahora suene algo: es lo que saldrá cuando pare.
    val live = glancePieces(
        prefs,
        data,
        now,
        music = musicApp?.let {
            MusicGlance(it.label) {}
        }
    ).associateBy { it.item }

    if (GlanceItem.EVENT in prefs.glance && !access.calendar) {
        PermissionRow(R.string.settings_needs_calendar, access.onCalendar)
    }
    if (prefs.usesDeviceLocation() && !access.location) {
        PermissionRow(R.string.settings_needs_location, access.onLocation)
    }
    if (GlanceItem.SCREEN_TIME in prefs.glance && !access.usage) {
        RequirementRow(R.string.settings_needs_usage, access.onUsage)
    }
    // Sin el acceso, Alisio no sabe si algo suena y la pieza sale también con la música puesta.
    if (askNotifications && GlanceItem.MUSIC in prefs.glance && !access.notifications) {
        RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
    }

    val ordered = prefs.glance + GlanceOrder.filter { it !in prefs.glance }
    SettingAnchor("home.glance_items") { GlanceRows(context, ordered, live, data) }

    // Las opciones de cada pieza, como sub-etiquetas del mismo grupo: solo con la pieza encendida.
    if (GlanceItem.BATTERY in prefs.glance) {
        SettingAnchor("home.battery") {
            SubLabel(stringResource(R.string.settings_glance_battery))
            BatteryChoices(context)
        }
    }
    if (GlanceItem.WEATHER in prefs.glance || GlanceItem.SUN in prefs.glance) {
        SettingAnchor("home.weather_place") {
            SubLabel(stringResource(R.string.settings_glance_weather))
            WeatherOptions(context, home, live[GlanceItem.WEATHER]?.fullText)
        }
    }
}

/** Una fila por pieza, las encendidas primero y en su orden, con «subir» desde la segunda. */
@Composable
private fun GlanceRows(
    context: SettingsContext,
    ordered: List<GlanceItem>,
    live: Map<GlanceItem?, GlancePiece>,
    data: GlanceData
) {
    val prefs = context.prefs
    val access = context.access
    ordered.forEach { item ->
        val info = item.info()
        val on = item in prefs.glance
        val title = stringResource(info.title)
        val position = prefs.glance.indexOf(item)
        ItemRow(
            title = AnnotatedString(title),
            // El dibujo que la pieza lleva ahora (la batería con alerta, el tiempo de hoy), no uno genérico.
            leadingIcon = live[item]?.icon ?: info.icon,
            subtitle = glanceStatus(item, on, live[item]?.fullText, access.calendar, data.battery?.percent),
            subtitleLines = Int.MAX_VALUE,
            checked = on,
            onClick = {
                // Al encenderla, la miniatura la pone primera y con halo: se ve dónde sale.
                if (!on) showGlance(context, item)
                context.settings.toggleGlance(item)
            },
            actions =
                if (position > 0) {
                    {
                        RoundIconButton(
                            R.drawable.ic_arrow_upward,
                            stringResource(R.string.settings_glance_raise, title),
                            AlisioTokens.TextSecondary,
                            onClick = {
                                showGlance(context, item)
                                context.settings.raiseGlance(item)
                            }
                        )
                    }
                } else {
                    null
                }
        )
    }
}

/** Pide a la miniatura que enseñe [item] delante y resaltado, y la despliega un momento para verlo. */
private fun showGlance(context: SettingsContext, item: GlanceItem) {
    context.hint(PreviewHint.Glance(item))
    context.revealPreview()
}

/**
 * La app de música por defecto, con el selector de apps de siempre. La primera opción es no elegir
 * ninguna: entonces vale la última que sonó, y la fila dice cuál es. Va junto al reproductor, siempre
 * a la vista: también decide qué reanuda Ahora, qué dice la pieza de música bajo la hora y qué abre
 * «música» en la barra.
 *
 * @param current la que se usa ahora (elegida, la última que sonó o una conocida instalada).
 * @param musicPackages las apps que cuentan como de música; se leen al abrir el selector.
 */
@Composable
internal fun MusicAppOption(context: SettingsContext, current: AppEntry?, musicPackages: () -> Set<String>) {
    val prefs = context.prefs
    var choosing by remember { mutableStateOf(false) }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_music_app)),
        icon = current?.icon,
        leadingIcon = R.drawable.ic_music_note.takeIf { current == null },
        // `current` puede no ser la elegida ni la última que sonó: musicAppFor cae en una conocida
        // instalada. El secundario dice de cuál de los tres casos viene.
        subtitle =
            when {
                current == null -> stringResource(R.string.settings_music_none)

                current.component.packageName == prefs.musicApp -> current.label

                prefs.musicApp != null -> stringResource(R.string.settings_music_missing, current.label)

                current.component.packageName == prefs.lastMusicApp ->
                    stringResource(R.string.settings_music_last, current.label)

                else -> stringResource(R.string.settings_music_installed, current.label)
            },
        trailing = stringResource(R.string.settings_change),
        onClick = { choosing = true }
    )
    if (choosing) {
        // Una sola consulta al sistema por apertura del selector, no en cada recomposición.
        val music = remember { musicPackages() }
        val apps = remember(context.apps, music) {
            musicAppsFirst(context.apps, music) { it.component.packageName }
        }
        AppPickerSheet(
            title = stringResource(R.string.settings_music_app),
            items = apps,
            key = { it.key.toString() },
            label = AppEntry::label,
            icon = { it.icon },
            chosen = { it.component.packageName == prefs.musicApp },
            onPick = {
                context.settings.setMusicApp(it.component.packageName)
                choosing = false
                // El reproductor de la miniatura lleva el icono y el nombre de la app: abajo del todo.
                context.revealPreview(PreviewAnchor.BOTTOM)
            },
            onDismiss = { choosing = false }
        ) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_music_auto)),
                leadingIcon = R.drawable.ic_music_note,
                selected = prefs.musicApp == null,
                onClick = {
                    context.settings.setMusicApp(null)
                    choosing = false
                    context.revealPreview(PreviewAnchor.BOTTOM)
                }
            )
        }
    }
}

/**
 * Lo que dice la fila de cada pieza: lo que enseña ahora y, si no enseña nada, por qué. Del tiempo,
 * apagado, que usa la red: es lo único de la línea que sale del teléfono.
 */
@Composable
private fun glanceStatus(
    item: GlanceItem,
    on: Boolean,
    shown: String?,
    calendarGranted: Boolean,
    batteryPercent: Int?
): String? {
    if (!on) return if (item == GlanceItem.WEATHER) stringResource(R.string.settings_glance_weather_hint) else null
    if (shown != null) return shown
    return when (item) {
        GlanceItem.ALARM -> stringResource(R.string.settings_glance_alarm_none)

        // Sin el permiso, lo que falta ya lo dice la primera fila del grupo.
        GlanceItem.EVENT -> stringResource(R.string.settings_glance_event_none).takeIf { calendarGranted }

        // Oculta por el umbral: se dice la cifra de ahora y cuándo saldrá. Sin lectura aún, nada.
        GlanceItem.BATTERY ->
            batteryPercent?.let {
                stringResource(R.string.settings_glance_battery_hidden, stringResource(R.string.glance_battery, it))
            }

        GlanceItem.MUSIC -> stringResource(R.string.settings_music_none)

        else -> stringResource(R.string.settings_glance_waiting)
    }
}

/** Un permiso que se concede con un diálogo sobre Alisio: sin la marca de salir a otra pantalla. */
@Composable
internal fun PermissionRow(@StringRes title: Int, onGrant: () -> Unit) {
    ItemRow(
        title = AnnotatedString(stringResource(title)),
        leadingIcon = R.drawable.ic_info,
        trailing = stringResource(R.string.settings_allow),
        onClick = onGrant
    )
}

/** Un estado de la batería de muestra: su cifra, si carga y su dibujo. */
private class BatterySample(val percent: Int, val charging: Boolean, @param:DrawableRes val icon: Int)

// Los mismos tres estados en todas las teselas: alta, baja y cargando.
private val BatterySamples =
    listOf(
        BatterySample(78, charging = false, R.drawable.ic_battery),
        BatterySample(22, charging = false, R.drawable.ic_battery_alert),
        BatterySample(64, charging = true, R.drawable.ic_battery_charging)
    )

/**
 * Cuándo sale la batería: cada tesela dibuja los mismos tres estados (alta, baja, cargando). Los que
 * salen con su regla ([showBattery]) van como en la línea; los que no, como un hueco punteado y
 * tenue. Así se compara de un vistazo qué deja ver cada regla.
 */
@Composable
private fun BatteryChoices(context: SettingsContext) {
    ChoiceRow(BatteryShow.entries.size) { tile ->
        BatteryShow.entries.forEach { show ->
            val label =
                when (show) {
                    BatteryShow.ALWAYS -> R.string.settings_battery_always
                    BatteryShow.LOW -> R.string.settings_battery_low
                    BatteryShow.CHARGING -> R.string.settings_battery_charging
                }
            PreviewChoice(
                // Solo «Bajo» lleva cifra: el umbral sale de la regla, no se repite en el texto.
                label = stringResource(label, LOW_BATTERY_PERCENT),
                selected = context.prefs.batteryShow == show,
                onClick = { context.settings.setBatteryShow(show) },
                modifier = tile
            ) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(BatterySampleGap)) {
                    BatterySamples.forEach { sample ->
                        BatterySampleRow(sample, shown = showBattery(sample.percent, sample.charging, show))
                    }
                }
            }
        }
    }
}

/** Un estado de la tira de batería: la pieza, o su hueco punteado si con la regla no sale. */
@Composable
private fun BatterySampleRow(sample: BatterySample, shown: Boolean) {
    val outline = AlisioTokens.TextSecondary
    Row(
        Modifier
            .fillMaxWidth()
            .height(BatterySampleHeight)
            .alpha(if (shown) 1f else BATTERY_HIDDEN_ALPHA)
            .then(
                if (shown) {
                    Modifier.background(AlisioTokens.Plate, AlisioTokens.PillShape)
                } else {
                    Modifier.drawBehind {
                        val dash = NoDockDash.toPx()
                        drawRoundRect(
                            color = outline,
                            cornerRadius = CornerRadius(size.height / 2),
                            style =
                                Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
                        )
                    }
                }
            )
            .padding(horizontal = AlisioTokens.TightGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(sample.icon),
            contentDescription = null,
            tint = AlisioTokens.Text,
            modifier = Modifier.size(BatterySampleIcon)
        )
        Spacer(Modifier.width(AlisioTokens.TightGap))
        Text(
            text = stringResource(R.string.glance_battery, sample.percent),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = AlisioTokens.Text,
            maxLines = 1
        )
    }
}

/**
 * De dónde sale el tiempo (y el sol) y qué abre tocarlo.
 *
 * @param reading lo que dice ahora la pieza del tiempo con la lectura guardada, si la hay: va junto al
 *   lugar, para ver qué tiempo trae elegirlo.
 */
@Composable
private fun WeatherOptions(context: SettingsContext, home: HomeViewModel, reading: String?) {
    val prefs = context.prefs
    var choosingPlace by remember { mutableStateOf(false) }
    val place = prefs.weatherPlace
    val placeName = place?.name ?: stringResource(R.string.settings_weather_location)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_weather_place)),
        leadingIcon = R.drawable.ic_place,
        subtitle = reading?.let { stringResource(R.string.settings_weather_place_reading, placeName, it) } ?: placeName,
        subtitleLines = 2,
        trailing = stringResource(R.string.settings_change),
        onClick = { choosingPlace = true }
    )
    ChosenAppRow(
        context = context,
        title = stringResource(R.string.settings_weather_open),
        chosenPackage = prefs.weatherApp,
        fallbackIcon = R.drawable.ic_search,
        fallbackLabel = stringResource(R.string.settings_weather_web),
        pickerTitle = stringResource(R.string.settings_weather_app_title),
        onSet = context.settings::setWeatherApp
    )
    if (choosingPlace) {
        PlaceSheet(
            current = place,
            search = home::searchPlaces,
            onPick = {
                context.settings.setWeatherPlace(it)
                choosingPlace = false
            },
            onDismiss = { choosingPlace = false }
        )
    }
}

/** Lo que dice la búsqueda de una ciudad mientras se escribe. */
private sealed interface PlaceSearch {
    data object Idle : PlaceSearch

    data object Offline : PlaceSearch

    class Found(val places: List<Place>) : PlaceSearch
}

/**
 * Dónde se mira el tiempo: la ubicación aproximada o una ciudad buscada por su nombre. Como el
 * selector de apps, la lista crece desde el buscador, que va abajo junto al teclado. Buscar usa la
 * red: sin ella lo dice, y lo elegido antes se queda.
 */
@Composable
private fun PlaceSheet(
    current: Place?,
    search: suspend (String, String) -> List<Place>?,
    onPick: (Place?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<PlaceSearch>(PlaceSearch.Idle) }
    val language = LocalConfiguration.current.locales[0].language
    LaunchedEffect(query, language) {
        if (query.isBlank()) {
            result = PlaceSearch.Idle
            return@LaunchedEffect
        }
        // Cada tecla cancela la búsqueda anterior: solo se pide lo escrito al parar.
        delay(SEARCH_DEBOUNCE_MILLIS)
        result = search(query, language)?.let(PlaceSearch::Found) ?: PlaceSearch.Offline
    }
    AlisioSheet(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.settings_weather_place_title))
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = true,
            contentPadding = PaddingValues(horizontal = AlisioTokens.Outset, vertical = 8.dp)
        ) {
            when (val found = result) {
                PlaceSearch.Idle -> Unit

                PlaceSearch.Offline -> item { Note(stringResource(R.string.settings_weather_offline)) }

                is PlaceSearch.Found -> {
                    if (found.places.isEmpty()) item { Note(stringResource(R.string.settings_weather_no_results)) }
                    items(found.places, key = { "${it.latitude},${it.longitude}" }) { place ->
                        ItemRow(
                            title = AnnotatedString(place.name),
                            leadingIcon = R.drawable.ic_place,
                            subtitle = place.region,
                            selected = current == place,
                            onClick = { onPick(place) }
                        )
                    }
                }
            }
            // Arriba de lo buscado, la opción de siempre: volver a la ubicación aproximada.
            if (query.isBlank()) {
                item {
                    ItemRow(
                        title = AnnotatedString(stringResource(R.string.settings_weather_location)),
                        leadingIcon = R.drawable.ic_place,
                        selected = current == null,
                        onClick = { onPick(null) }
                    )
                }
                current?.let { chosen ->
                    item {
                        ItemRow(
                            title = AnnotatedString(chosen.name),
                            leadingIcon = R.drawable.ic_place,
                            subtitle = chosen.region,
                            selected = true,
                            onClick = { onPick(chosen) }
                        )
                    }
                }
            }
        }
        PillTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.settings_weather_search),
            leadingIcon = R.drawable.ic_search,
            modifier =
                Modifier
                    .imePadding()
                    .padding(start = AlisioTokens.Outset, end = AlisioTokens.Outset, bottom = 12.dp)
        )
    }
}
