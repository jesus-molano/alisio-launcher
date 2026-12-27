package dev.jesusmolano.alisio.feature.home

import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.core.time.ClockLayout
import dev.jesusmolano.alisio.core.time.DateStyle
import dev.jesusmolano.alisio.core.time.dateSkeleton
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.glance.GlanceData
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.search.openCalendar
import dev.jesusmolano.alisio.ui.components.ClockText
import dev.jesusmolano.alisio.ui.components.clockAutoSize
import dev.jesusmolano.alisio.ui.components.formatClock
import dev.jesusmolano.alisio.ui.components.formatClockParts
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private const val TAG = "HomeScreen"
internal const val STACKED_CLOCK_SCALE = 0.78f
internal const val STACKED_LINE_HEIGHT_RATIO = 0.88f

/**
 * Arriba del Inicio: la hora con el formato y el tamaño elegidos, la fecha y, debajo, la línea con
 * lo que tenga algo que decir ([glancePieces]). Las tres partes abren algo al tocarlas.
 *
 * @param scene la escena que manda, o `null`: su icono ([SceneBadge]) va arriba a la derecha y
 *   [onScene] abre su hoja.
 */
@Composable
internal fun ClockAndDate(
    prefs: Prefs,
    glance: GlanceData,
    opener: HomeAppOpener,
    scene: SceneKind?,
    onScene: () -> Unit,
    music: MusicGlance?,
    notes: List<HomeNote>,
    onStrikeNote: (HomeNote) -> Unit,
    onOpenLink: (String) -> Unit,
    onNoteAgenda: ((HomeNote, AgendaCommand) -> Unit)?,
    onNoteGemini: ((HomeNote) -> Unit)?,
    onOpenFailed: (String) -> Unit,
    modifier: Modifier = Modifier,
    onEditNote: ((HomeNote) -> Unit)? = null,
    onAddNote: (() -> Unit)? = null
) {
    val now = rememberNow()
    val time = formatClock(now, prefs.clockFormat)
    val (hour, minute) = formatClockParts(now, prefs.clockFormat)
    val date = formatHomeDate(now, prefs.dateStyle)
    val noRipple = remember { MutableInteractionSource() }
    val clock =
        AlisioTokens.Clock
            .copy(
                fontWeight = AlisioTokens.clockWeight(prefs.clockWeight),
                letterSpacing = AlisioTokens.clockLetterSpacing(prefs.clockWeight)
            )
            .scaled(AlisioTokens.clockScale(prefs.clockSize))
            .onWallpaper()
    val pieces = glancePieces(prefs, glance, now.toInstant().toEpochMilli(), music = music, opener = opener)
    // El motivo de la escena va como icono arriba a la derecha, a la altura de la hora: no gasta un
    // renglón de la línea de piezas, que tiene un máximo y dejaría fuera las últimas (la música).
    // El icono se pinta después: encima de la columna, que ocupa todo el ancho, recibe su toque.
    // A todo el ancho: el icono queda en el borde derecho del bloque, que ya deja libre el índice de Trazo.
    Box(modifier.fillMaxWidth()) {
        ClockDateColumn(
            prefs,
            opener,
            clock,
            time,
            hour,
            minute,
            date,
            pieces,
            notes,
            onStrikeNote,
            onOpenLink,
            onNoteAgenda,
            onNoteGemini,
            onOpenFailed,
            noRipple,
            onEditNote,
            onAddNote
        )
        var heldScene by remember { mutableStateOf(scene) }
        if (scene != null) heldScene = scene
        AnimatedVisibility(
            visible = scene != null,
            enter = fadeIn(AlisioMotion.standard()),
            exit = fadeOut(AlisioMotion.exit()),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            heldScene?.let { shownScene -> SceneBadge(shownScene, onScene) }
        }
    }
}

/** La hora, la fecha, la línea de piezas y las notas, una bajo otra ([ClockAndDate]). */
@Composable
private fun ClockDateColumn(
    prefs: Prefs,
    opener: HomeAppOpener,
    clock: TextStyle,
    time: String,
    hour: String,
    minute: String,
    date: String?,
    pieces: List<GlancePiece>,
    notes: List<HomeNote>,
    onStrikeNote: (HomeNote) -> Unit,
    onOpenLink: (String) -> Unit,
    onNoteAgenda: ((HomeNote, AgendaCommand) -> Unit)?,
    onNoteGemini: ((HomeNote) -> Unit)?,
    onOpenFailed: (String) -> Unit,
    noRipple: MutableInteractionSource,
    onEditNote: ((HomeNote) -> Unit)? = null,
    onAddNote: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val centered = prefs.clockAlign == ClockAlign.CENTER
    val clockClick =
        Modifier.clickable(
            interactionSource = noRipple,
            indication = null,
            onClickLabel = stringResource(R.string.home_open_clock),
            role = Role.Button
        ) {
            if (!context.openClockApp(opener, prefs.clockApp)) {
                onOpenFailed(resources.getString(R.string.search_clock_app))
            }
        }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    ) {
        if (prefs.clockLayout == ClockLayout.STACKED) {
            val (hourWeight, minuteWeight) = AlisioTokens.stackedWeights(prefs.clockWeight)
            val stackedBase =
                clock.scaled(STACKED_CLOCK_SCALE).let {
                    it.copy(lineHeight = it.fontSize * STACKED_LINE_HEIGHT_RATIO)
                }
            BoxWithConstraints {
                // Mide "88" en un paso compartido para que horas y minutos no encogan por separado.
                val stacked = rememberUniformStackedStyle(stackedBase, constraints.maxWidth)
                Column(
                    modifier = clockClick,
                    horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
                ) {
                    ClockText(
                        text = hour,
                        style = stacked.copy(fontWeight = hourWeight),
                        inkToEdge = !centered,
                        animate = prefs.clockAnimate
                    )
                    ClockText(
                        text = minute,
                        style = stacked.copy(fontWeight = minuteWeight),
                        inkToEdge = !centered,
                        animate = prefs.clockAnimate
                    )
                }
            }
        } else {
            ClockText(
                text = time,
                style = clock,
                autoSize = clockAutoSize(clock),
                inkToEdge = !centered,
                animate = prefs.clockAnimate,
                modifier = clockClick
            )
        }
        val below = pieces.isNotEmpty()
        if (date != null) {
            Text(
                text = date,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium).onWallpaper(),
                modifier =
                    Modifier
                        .clickable(
                            interactionSource = noRipple,
                            indication = null,
                            onClickLabel = stringResource(R.string.home_open_calendar),
                            role = Role.Button
                        ) {
                            if (!context.openCalendarApp(opener, prefs.calendarApp)) {
                                onOpenFailed(resources.getString(R.string.search_calendar_app))
                            }
                        }
                        // Renglón junto, por debajo del toque mínimo a elección del dueño (AlisioTokens.InfoRow).
                        .heightIn(min = AlisioTokens.InfoRow)
                        .wrapContentHeight()
                        // Sin aire delante: su tinta cae en el filo, como la de la hora. Centrada, el
                        // mismo aire a los dos lados para que no se desplace.
                        .padding(
                            top = 4.dp,
                            bottom = if (below) 0.dp else 8.dp,
                            start = if (centered) 12.dp else 0.dp,
                            end = 12.dp
                        )
            )
        }
        // Las piezas van en su renglón bajo la fecha, más pequeñas: datos de un vistazo, no una lista.
        // Sin fecha, suben bajo la hora con el aire que la fecha dejaba encima.
        if (below) {
            GlanceLine(
                pieces,
                Modifier.padding(top = if (date == null) 4.dp else 0.dp, bottom = 4.dp),
                centered = centered,
                animate = LocalAnimationsOn.current
            )
        }
        // Las notas siguen a la línea, con su misma letra: son lo que el dueño se ha dejado dicho.
        if (notes.isNotEmpty()) {
            NotesLine(
                notes,
                onStrikeNote,
                onOpenLink,
                agenda = onNoteAgenda != null,
                onAgenda = { note, command -> onNoteAgenda?.invoke(note, command) },
                gemini = onNoteGemini != null,
                onGemini = { onNoteGemini?.invoke(it) },
                onEditNote = onEditNote,
                onAddNote = onAddNote,
                centered = centered
            )
        }
    }
}

/** Reduce [base] si hace falta para que dos cifras tabulares quepan en [maxWidthPx] sin encoger cada línea aparte. */
@Composable
private fun rememberUniformStackedStyle(base: TextStyle, maxWidthPx: Int): TextStyle {
    if (maxWidthPx <= 0) return base
    val measurer = rememberTextMeasurer()
    val resolver = LocalFontFamilyResolver.current
    return remember(base, maxWidthPx, resolver) {
        val minSize = base.fontSize * STACKED_MIN_SCALE
        val step = base.fontSize * STACKED_STEP_SCALE
        var candidate = base
        while (candidate.fontSize > minSize) {
            val fits =
                measurer.measure("88", style = candidate, maxLines = 1, softWrap = false).size.width <= maxWidthPx
            if (fits) break
            val next = (candidate.fontSize.value - step.value).sp
            if (next < minSize) break
            candidate = candidate.copy(fontSize = next, lineHeight = next * STACKED_LINE_HEIGHT_RATIO)
        }
        candidate
    }
}

private const val STACKED_MIN_SCALE = 0.5f
private const val STACKED_STEP_SCALE = 0.05f

/**
 * La fecha del Inicio con el estilo elegido («Lunes, 16 de noviembre» o «Lun, 16 nov»), igual en su
 * miniatura y en las teselas de los ajustes; `null` si va oculta.
 */
@Composable
internal fun formatHomeDate(now: ZonedDateTime, style: DateStyle = DateStyle.LONG): String? {
    val locale = LocalConfiguration.current.locales[0]
    return remember(now.toLocalDate(), locale, style) {
        dateSkeleton(style)?.let { skeleton ->
            val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
            now.format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.titlecase(locale) }
        }
    }
}

/** La hora a una fracción de su tamaño: el interlineado va con ella para no dejar aire de más. */
internal fun TextStyle.scaled(scale: Float): TextStyle =
    if (scale == 1f) this else copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)

/**
 * Abre la app elegida en los ajustes para la hora, la fecha o el tiempo (`Prefs.clockApp`,
 * `calendarApp`, `weatherApp`) por la lista de apps, con [launch] (`HomeViewModel.launch`): así pasa
 * por el candado de las ocultas y por la pausa, como un icono. Una app oculta o que ya no está cuenta
 * como no elegida, y quien llama cae en la del sistema. [None] no abre nada: para las miniaturas.
 */
internal class HomeAppOpener(private val apps: List<AppEntry>, private val launch: (AppEntry) -> Boolean) {
    /** `true` si se ha abierto, o si espera a su pausa o a la huella; `false` para caer en la de serie. */
    fun openChosen(packageName: String?): Boolean {
        if (packageName == null) return false
        // Con perfil de trabajo, el mismo paquete sale dos veces: vale la del perfil principal, la que
        // abría antes su icono de inicio.
        val app =
            apps
                .filter { !it.hidden && it.component.packageName == packageName }
                .minByOrNull { if (it.user == Process.myUserHandle()) 0 else 1 }
                ?: return false
        return launch(app)
    }

    companion object {
        val None = HomeAppOpener(emptyList()) { false }
    }
}

/**
 * Abre la app de Reloj: la elegida en los ajustes ([chosen], `Prefs.clockApp`, por [opener]) o, sin
 * ella, oculta o si ya no está, la del sistema. `ACTION_SHOW_ALARMS` exige el permiso `SET_ALARM` (en
 * One UI falla sin él), así que solo se usa para saber qué app es el reloj y se abre por su icono de
 * inicio. Devuelve `false` si no hay nada que abrir, para que quien llama lo diga.
 */
internal fun Context.openClockApp(opener: HomeAppOpener, chosen: String?): Boolean {
    if (opener.openChosen(chosen)) return true
    // Con varias apps de reloj y ninguna predeterminada, `resolveActivity` devuelve el selector del
    // sistema (paquete «android»), que no tiene icono de inicio: se toma la primera app real.
    val clockPackage =
        packageManager.queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0)
            .map { it.activityInfo.packageName }
            .firstOrNull { it != "android" }
    if (clockPackage == null) Log.w(TAG, "No hay app de reloj que abrir")
    return clockPackage != null && openPackage(clockPackage)
}

/**
 * Abre el calendario: el elegido en los ajustes ([chosen], `Prefs.calendarApp`, por [opener]) o, sin
 * él, oculto o si ya no está, el del sistema (`openCalendar`). Devuelve `false` si no hay nada que abrir.
 */
internal fun Context.openCalendarApp(opener: HomeAppOpener, chosen: String?): Boolean =
    opener.openChosen(chosen) || openCalendar()

/** Abre la app del sistema por su icono de inicio; `false` si ya no está instalada o no se deja abrir. */
private fun Context.openPackage(packageName: String): Boolean {
    val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
    return try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se ha podido abrir $packageName", e)
        false
    }
}
