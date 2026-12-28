package dev.jesusmolano.alisio.feature.home

import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.util.Log
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.core.time.DateStyle
import dev.jesusmolano.alisio.core.time.datePartSkeletons
import dev.jesusmolano.alisio.core.time.dateSkeleton
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.glance.GlanceData
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.search.openCalendar
import dev.jesusmolano.alisio.ui.components.ClockFigure
import dev.jesusmolano.alisio.ui.components.ThreadClock
import dev.jesusmolano.alisio.ui.components.clockLook
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private const val TAG = "HomeScreen"

/** Lo que la hora deja libre a la derecha, además del filo: ahí van el hilo y el índice de Trazo. */
internal val RailClearance = 28.dp

/**
 * Arriba del Inicio: [ClockBlock] con los datos de verdad y las notas. La hora, la fecha, cada pieza y
 * cada nota abren algo al tocarlas.
 *
 * @param scene la escena que manda, o `null`; [onScene] abre su hoja.
 */
@Composable
internal fun ClockAndDate(
    prefs: Prefs,
    ink: HomeInk,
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
    onAddNote: (() -> Unit)? = null,
    figure: ClockFigure? = null
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val now = rememberNow()
    ClockBlock(
        prefs = prefs,
        now = now,
        ink = ink,
        pieces = glancePieces(prefs, glance, now.toInstant().toEpochMilli(), music = music, opener = opener),
        modifier = modifier,
        figure = figure,
        onClock = {
            if (!context.openClockApp(opener, prefs.clockApp)) {
                onOpenFailed(resources.getString(R.string.search_clock_app))
            }
        },
        onDate = {
            if (!context.openCalendarApp(opener, prefs.calendarApp)) {
                onOpenFailed(resources.getString(R.string.search_calendar_app))
            }
        },
        scene = scene,
        onScene = onScene
    ) {
        if (notes.isNotEmpty()) {
            NotesLine(
                notes,
                onStrikeNote,
                onOpenLink,
                modifier = Modifier.clockSide(prefs.clockAlign),
                agenda = onNoteAgenda != null,
                onAgenda = { note, command -> onNoteAgenda?.invoke(note, command) },
                gemini = onNoteGemini != null,
                onGemini = { onNoteGemini?.invoke(it) },
                onEditNote = onEditNote,
                onAddNote = onAddNote,
                centered = prefs.clockAlign == ClockAlign.CENTER
            )
        }
    }
}

/**
 * La hora del Inicio, igual en la miniatura de los ajustes: con el hilo apoyado en su última fila. El
 * centro es el de la pantalla y no el de su columna, que deja libre el borde derecho.
 */
@Composable
internal fun HomeClockFigure(
    prefs: Prefs,
    hour: String,
    minute: String,
    spoken: String,
    figure: ClockFigure?,
    modifier: Modifier = Modifier
) {
    val clearance = with(LocalDensity.current) { RailClearance.toPx() }
    ThreadClock(
        hour = hour,
        minute = minute,
        spoken = spoken,
        look = prefs.clockLook(),
        modifier = modifier,
        center = { width: Float -> (width + clearance) / 2 }.takeIf { prefs.clockAlign == ClockAlign.CENTER },
        animate = prefs.clockAnimate,
        figure = figure
    )
}

/**
 * De qué lado va el texto bajo la hora, animado: al centrarla en los ajustes la fecha acompaña a las
 * cifras en vez de saltar.
 */
@Composable
internal fun Modifier.clockSide(align: ClockAlign): Modifier {
    val center by animateFloatAsState(
        targetValue = if (align == ClockAlign.CENTER) 1f else 0f,
        animationSpec = AlisioMotion.line(),
        label = "clock-side"
    )
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0))
        val middle = (constraints.maxWidth + RailClearance.roundToPx() - placeable.width) / 2
        layout(constraints.maxWidth, placeable.height) {
            placeable.place((middle * center).roundToInt().coerceIn(0, constraints.maxWidth - placeable.width), 0)
        }
    }
}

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

/** La fecha en dos partes, el día de la semana y el del mes, para la información al lado de la hora. */
@Composable
internal fun formatDateParts(now: ZonedDateTime, style: DateStyle): Pair<String, String>? {
    val locale = LocalConfiguration.current.locales[0]
    return remember(now.toLocalDate(), locale, style) {
        fun part(skeleton: String) = now
            .format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
            .replaceFirstChar { it.titlecase(locale) }
        datePartSkeletons(style)?.let { (weekday, day) -> part(weekday) to part(day) }
    }
}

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
