package dev.jesusmolano.alisio.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.core.time.stackedClockSize
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.ui.components.ClockFigure
import dev.jesusmolano.alisio.ui.components.clockLook
import dev.jesusmolano.alisio.ui.components.clockMeasures
import dev.jesusmolano.alisio.ui.components.formatClock
import dev.jesusmolano.alisio.ui.components.formatClockParts
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.LocalWallpaperInk
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/** De la línea de la hora a lo que va debajo. */
private val ClockLineGap = 10.dp

// De la información a las notas cuando van seguidas: son del dueño, no un dato más. Con la información
// al lado de la hora no hace falta, porque ya las separa la línea.
private val NotesGap = 14.dp

// De las cifras apiladas a la información de al lado, y lo que esta se levanta de la línea. Su último
// renglón trae ya aire propio debajo (AlisioTokens.InfoRow).
private val InfoSideGap = 22.dp
private val InfoLift = 6.dp

// Al pasar de debajo a al lado, la información entra desde un poco a la derecha.
private val InfoSlide = 14.dp

// Hasta dónde se ve la información de debajo y desde dónde la de al lado, en el paso de una a otra.
private const val UNDER_FADE = 0.25f
private const val SIDE_FADE = 0.65f

// Lo mínimo que pide la información para ir al lado, en letra: «28 de septiembre» sin cortarse.
private val InfoMinWidth = 128.sp

// Los renglones de piezas que caben al lado, como mucho: por encima compiten con la hora.
private const val SIDE_GLANCE_LINES = 4

/**
 * La seña del Inicio: la hora y lo que la acompaña, igual en la miniatura de los ajustes.
 *
 * Con la hora apilada en el filo, la fecha y las piezas se apoyan en la línea a la derecha de las
 * cifras: la línea sale de la última y las subraya. Con la hora en línea, centrada o tan grande que al
 * lado no hay sitio, van debajo. Las notas, siempre debajo de la línea.
 *
 * @param figure con valor, la hora solo ocupa su sitio y la pinta el hilo ([HomeThread]).
 * @param onClock al tocar la hora; [onDate], la fecha. `null` en la miniatura, que es un dibujo.
 * @param highlight la pieza con el halo de acento ([GlanceLine]).
 * @param scene la escena que manda, o `null`: su icono ([SceneBadge]) va arriba a la derecha.
 */
@Composable
internal fun ClockBlock(
    prefs: Prefs,
    now: ZonedDateTime,
    ink: HomeInk,
    pieces: List<GlancePiece>,
    modifier: Modifier = Modifier,
    figure: ClockFigure? = null,
    onClock: (() -> Unit)? = null,
    onDate: (() -> Unit)? = null,
    highlight: GlanceItem? = null,
    animatePieces: Boolean = true,
    scene: SceneKind? = null,
    onScene: (() -> Unit)? = null,
    notes: (@Composable () -> Unit)? = null
) {
    CompositionLocalProvider(LocalWallpaperInk provides ink.text) {
        // A todo el ancho: el icono de la escena queda en el borde derecho, que ya deja libre el índice de
        // Trazo. Va después de la columna para recibir su toque, y no gasta un renglón de las piezas.
        Box(modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val room = sideRoom(prefs, maxWidth)
                val side =
                    animateFloatAsState(if (room != null) 1f else 0f, AlisioMotion.line(), label = "clock-info-side")
                // Mientras se cruzan hay que medir las dos; quieta, solo la que se ve.
                val under by remember { derivedStateOf { side.value < 1f } }
                val beside by remember { derivedStateOf { side.value > 0f } }
                var lastRoom by remember { mutableStateOf(room) }
                if (room != null) lastRoom = room
                val info: @Composable (Boolean) -> Unit = { sideways ->
                    ClockInfo(
                        prefs = prefs,
                        now = now,
                        pieces = pieces,
                        sideways = sideways,
                        onDate = onDate?.takeIf { sideways == (room != null) },
                        interactive = onClock != null && sideways == (room != null),
                        highlight = highlight,
                        animate = animatePieces
                    )
                }
                Layout(
                    contents =
                        listOf(
                            { ClockHands(prefs, now, figure, onClock) },
                            { if (under) info(false) },
                            { if (beside) info(true) },
                            { notes?.invoke() }
                        )
                ) { (clocks, unders, besides, notesOf), constraints ->
                    val loose = constraints.copy(minWidth = 0, minHeight = 0)
                    val clock = clocks.first().measure(loose)
                    val gap = ClockLineGap.roundToPx()
                    val top = clock.height + gap

                    fun below(used: Int) = if (loose.hasBoundedHeight) {
                        loose.copy(maxHeight = (loose.maxHeight - used).coerceAtLeast(0))
                    } else {
                        loose
                    }
                    val underInfo = unders.firstOrNull()?.measure(below(top))
                    val place = lastRoom
                    val sideInfo =
                        place?.let {
                            val badge = if (scene != null) AlisioTokens.MinTouch else 0.dp
                            besides.firstOrNull()?.measure(
                                Constraints(
                                    maxWidth = it.width.roundToPx().coerceAtLeast(0),
                                    maxHeight = (it.height - InfoLift - badge).roundToPx().coerceAtLeast(0)
                                )
                            )
                        }
                    val aside = side.value.coerceIn(0f, 1f)
                    val used = top + lerp((underInfo?.height ?: 0) + NotesGap.toPx(), 0f, aside).roundToInt()
                    val note = notesOf.firstOrNull()?.measure(below(used))
                    val height = constraints.constrainHeight(used + (note?.height ?: 0))
                    layout(constraints.maxWidth, height) {
                        clock.place(0, 0)
                        // Cada una se ve solo cerca de su sitio: ni dos fechas a la vez, ni la de debajo sobre
                        // las notas que suben, ni la de al lado sobre las cifras que aún llegan.
                        underInfo?.placeWithLayer(0, top) {
                            alpha = (1f - side.value / UNDER_FADE).coerceIn(0f, 1f)
                        }
                        if (place != null) {
                            sideInfo?.placeWithLayer(
                                place.start.roundToPx(),
                                clock.height - InfoLift.roundToPx() - sideInfo.height
                            ) {
                                alpha = ((side.value - SIDE_FADE) / (1f - SIDE_FADE)).coerceIn(0f, 1f)
                                translationX = InfoSlide.toPx() * (1f - side.value)
                            }
                        }
                        note?.place(0, used)
                    }
                }
            }
            var heldScene by remember { mutableStateOf(scene) }
            if (scene != null) heldScene = scene
            // En una fila la hora puede llegar hasta el borde: el icono sube al aire que hay sobre ella.
            val lift by animateDpAsState(
                if (prefs.clockLook().stacked) 0.dp else -SceneLift,
                AlisioMotion.line(),
                label = "scene-lift"
            )
            AnimatedVisibility(
                visible = scene != null,
                enter = fadeIn(AlisioMotion.standard()),
                exit = fadeOut(AlisioMotion.exit()),
                modifier = Modifier.align(Alignment.TopEnd).offset { IntOffset(0, lift.roundToPx()) }
            ) {
                heldScene?.let { SceneBadge(it, onScene) }
            }
        }
    }
}

/** El sitio de la información a la derecha de la hora apilada: dónde empieza, su ancho y su alto. */
private data class SideRoom(val start: Dp, val width: Dp, val height: Dp)

/** `null` si la información va debajo. Sale de las medidas y no de la hora ya colocada, que se anima. */
@Composable
private fun sideRoom(prefs: Prefs, maxWidth: Dp): SideRoom? {
    val look = prefs.clockLook()
    if (!look.stacked || prefs.clockAlign == ClockAlign.CENTER) return null
    return with(LocalDensity.current) {
        val (height, hourWidth, minuteWidth) = clockMeasures(look)
        val clock = stackedClockSize(height, maxWidth.toPx(), maxOf(hourWidth, minuteWidth))
        val start = clock.width.toDp() + InfoSideGap
        val width = maxWidth - start
        SideRoom(start, width, clock.baseline.toDp()).takeIf { width >= InfoMinWidth.toDp() }
    }
}

@Composable
private fun ClockHands(prefs: Prefs, now: ZonedDateTime, figure: ClockFigure?, onClock: (() -> Unit)?) {
    val (hour, minute) = formatClockParts(now, prefs.clockFormat)
    val click =
        if (onClock == null) {
            Modifier
        } else {
            Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.home_open_clock),
                role = Role.Button,
                onClick = onClock
            )
        }
    HomeClockFigure(prefs, hour, minute, formatClock(now, prefs.clockFormat), figure, click)
}

/**
 * La fecha y las piezas. Al lado de la hora ([sideways]) el día de la semana manda y va en grande, con
 * la fecha debajo y una pieza por renglón mientras quepan; debajo de ella, todo en renglones seguidos.
 */
@Composable
private fun ClockInfo(
    prefs: Prefs,
    now: ZonedDateTime,
    pieces: List<GlancePiece>,
    sideways: Boolean,
    onDate: (() -> Unit)?,
    interactive: Boolean,
    highlight: GlanceItem?,
    animate: Boolean
) {
    val date = formatHomeDate(now, prefs.dateStyle)
    val shown = pieces.isNotEmpty()
    Column(if (sideways) Modifier else Modifier.fillMaxWidth()) {
        if (date != null) {
            val click =
                if (onDate == null) {
                    Modifier
                } else {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = stringResource(R.string.home_open_calendar),
                        role = Role.Button,
                        onClick = onDate
                    )
                }
            if (sideways) {
                SideDate(prefs, now, click.clearAndSetSemantics { contentDescription = date })
            } else {
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium).onWallpaper(),
                    modifier =
                        Modifier
                            .clockSide(prefs.clockAlign)
                            .then(click)
                            // Renglón junto, por debajo del toque mínimo a elección del dueño (AlisioTokens.InfoRow).
                            .heightIn(min = AlisioTokens.InfoRow)
                            .wrapContentHeight()
                            .padding(bottom = if (shown) 0.dp else 8.dp)
                )
            }
        }
        // Las piezas van bajo la fecha, más pequeñas: datos de un vistazo, no una lista.
        if (shown) {
            GlanceLine(
                pieces,
                if (sideways) Modifier else Modifier.clockSide(prefs.clockAlign).padding(bottom = 4.dp),
                interactive = interactive,
                centered = !sideways && prefs.clockAlign == ClockAlign.CENTER,
                highlight = highlight,
                animate = animate && LocalAnimationsOn.current,
                maxLines = if (sideways) SIDE_GLANCE_LINES else GLANCE_MAX_LINES,
                oneEach = sideways
            )
        }
    }
}

/** La fecha en dos alturas: el día de la semana y, debajo y más callado, el del mes. */
@Composable
private fun SideDate(prefs: Prefs, now: ZonedDateTime, modifier: Modifier) {
    val (weekday, day) = formatDateParts(now, prefs.dateStyle) ?: return
    Column(modifier.padding(bottom = AlisioTokens.TightGap)) {
        Text(
            text = weekday,
            style = MaterialTheme.typography.titleLarge.onWallpaper(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val quiet = MaterialTheme.typography.bodyLarge.onWallpaper()
        Text(
            text = day,
            style = quiet.copy(color = quiet.color.copy(alpha = DAY_ALPHA)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val SceneLift = 38.dp
private const val DAY_ALPHA = 0.9f
