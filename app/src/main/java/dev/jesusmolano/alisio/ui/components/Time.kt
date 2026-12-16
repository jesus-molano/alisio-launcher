package dev.jesusmolano.alisio.ui.components

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.jesusmolano.alisio.core.theme.MotionStyle
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.core.time.changedDigits
import dev.jesusmolano.alisio.core.time.clockHourPattern
import dev.jesusmolano.alisio.core.time.clockPattern
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Hora actual, que avanza cada minuto en punto. Solo corre con la pantalla a la vista: Alisio no
 * trabaja en segundo plano (docs/PLAN.md §5).
 */
@Composable
fun rememberNow(): ZonedDateTime {
    val lifecycleOwner = LocalLifecycleOwner.current
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = ZonedDateTime.now()
                delay(60_000L - (now.second * 1000L + now.nano / 1_000_000L))
            }
        }
    }
    return now
}

// Hasta dónde se encoge la hora si no cabe, y en qué pasos, como fracción de su tamaño.
private const val CLOCK_MIN_SCALE = 0.5f
private const val CLOCK_STEP_SCALE = 0.05f

/**
 * Cómo se encoge la hora grande cuando no cabe: con formato de 12 h o letra grande del sistema se
 * reduce antes que cortarse. La usan el Inicio y la bienvenida.
 */
fun clockAutoSize(clock: TextStyle): TextAutoSize = TextAutoSize.StepBased(
    minFontSize = clock.fontSize * CLOCK_MIN_SCALE,
    maxFontSize = clock.fontSize,
    stepSize = clock.fontSize * CLOCK_STEP_SCALE
)

// Tamaño al que se mide la tinta: el aire de una cifra crece en proporción a la letra.
private const val INK_REFERENCE_PX = 1000f

/**
 * La hora grande con la tinta de su primera cifra en el filo, no su caja (docs/IDEAS.md §3.4): a
 * 112 sp la cifra lleva delante unos dp de aire que la apartan del filo que siguen la fecha y el dock.
 *
 * La corrección es fija por familia y tamaño y se mide con un «0» de referencia: medir la cifra de
 * cada minuto movería la hora a los lados al pasar de 9:59 a 10:00. Se aplica al colocar el texto,
 * con el tamaño que haya elegido [autoSize], sin recomponer.
 *
 * @param inkToEdge con la hora centrada no hay filo que alcanzar: va sin corrección, como cualquier texto.
 * @param animate si las cifras que cambian se funden (`Prefs.clockAnimate`, docs/IDEAS.md §3.3): la
 *   nueva aparece mientras la vieja se va, sin desplazarse. Solo anima al cambiar [text] y nunca con
 *   las animaciones del sistema quitadas, y no cuando la hora cambia de largo (9:59 → 10:00).
 */
@Composable
fun ClockText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    autoSize: TextAutoSize? = null,
    inkToEdge: Boolean = true,
    animate: Boolean = false
) {
    val resolver = LocalFontFamilyResolver.current
    // Compose no da la tinta de un glifo (getBoundingBox es la caja de avance): se mide con Paint.
    val inkStart =
        remember(style.fontFamily, style.fontWeight, resolver) {
            val typeface = resolver.resolve(style.fontFamily, style.fontWeight ?: FontWeight.Normal).value
            inkStartRatio(typeface as? Typeface)
        }
    val density = LocalDensity.current
    // El tamaño que eligió la capa base (con [autoSize]); las capas que se funden lo copian.
    var baseFontSize by remember { mutableStateOf(TextUnit.Unspecified) }
    val fontSizePx = if (baseFontSize.isSpecified) with(density) { baseFontSize.toPx() } else 0f
    val fade = animate && LocalAnimationsOn.current
    // La hora que ya se ve entera. Mientras difiere de [text], la vieja se funde hacia la nueva.
    var settled by remember { mutableStateOf(text) }
    // Con otro largo (9:59 → 10:00) cambia de golpe: [autoSize] podría elegir otro tamaño para la
    // hora nueva, y el fundido haría crecer la caja y bajar la fecha mientras dura.
    val previous = settled.takeIf { fade && it != text && it.length == text.length }
    // Nuevo a cada cambio y ya en 0: el primer fotograma con la hora nueva no la enseña de golpe.
    val progress = remember(text) { Animatable(if (previous != null) 0f else 1f) }
    LaunchedEffect(text) {
        // La curva Serena en los dos estilos: es solo alfa, y un muelle no añade nada a un fundido.
        if (previous != null) progress.animateTo(1f, AlisioMotion.standard(MotionStyle.SERENE))
        settled = text
    }
    Box(
        modifier = modifier.offset { IntOffset(if (inkToEdge) -(inkStart * fontSizePx).roundToInt() else 0, 0) },
        contentAlignment = if (inkToEdge) Alignment.CenterStart else Alignment.Center
    ) {
        // Las cifras iguales se pintan una vez, quietas; solo las que cambian van en las capas que se funden.
        val changed = previous?.let { changedDigits(it, text) }
        Text(
            text = if (changed == null) AnnotatedString(text) else onlyChars(text, keep = { it !in changed }),
            style = style,
            maxLines = 1,
            autoSize = autoSize,
            onTextLayout = { layout -> baseFontSize = layout.layoutInput.style.fontSize }
        )
        if (previous != null && changed != null) {
            // Al tamaño de la base y sin autoSize propio: una capa con otra letra movería la cifra y la caja.
            val layerStyle = if (baseFontSize.isSpecified) style.copy(fontSize = baseFontSize) else style
            val layerAutoSize = if (baseFontSize.isSpecified) null else autoSize
            // Las capas leen el progreso al dibujar: el fundido no recompone en cada fotograma.
            Text(
                text = onlyChars(previous, keep = { it in changed }),
                style = layerStyle,
                maxLines = 1,
                autoSize = layerAutoSize,
                modifier = Modifier.clearAndSetSemantics {}.graphicsLayer { alpha = 1f - progress.value }
            )
            Text(
                text = onlyChars(text, keep = { it in changed }),
                style = layerStyle,
                maxLines = 1,
                autoSize = layerAutoSize,
                modifier = Modifier.clearAndSetSemantics {}.graphicsLayer { alpha = progress.value }
            )
        }
    }
}

/**
 * [text] con transparentes los caracteres cuya posición no pasa [keep]: ocupan su sitio sin verse.
 * Sin sombra: la de la hora sobre el fondo tiene su propio alfa y se pintaría bajo la cifra invisible.
 */
private fun onlyChars(text: String, keep: (Int) -> Boolean): AnnotatedString = buildAnnotatedString {
    append(text)
    text.indices.filterNot(keep).forEach {
        // Sombra transparente y no Shadow.None: esa es negra de radio 0, y en Android pintaba de negro
        // las cifras quietas durante el fundido (visto en el S26).
        addStyle(SpanStyle(color = Color.Transparent, shadow = Shadow(Color.Transparent)), it, it + 1)
    }
}

/** El aire delante de la tinta del «0», como fracción del tamaño de la letra; negativo si sobresale. */
private fun inkStartRatio(typeface: Typeface?): Float {
    val paint =
        Paint().apply {
            this.typeface = typeface
            textSize = INK_REFERENCE_PX
            fontFeatureSettings = "tnum"
        }
    val bounds = Rect()
    paint.getTextBounds("0", 0, 1, bounds)
    return bounds.left / INK_REFERENCE_PX
}

/** La hora grande en el formato elegido (12 o 24 h, o el del sistema), sin «a. m.»/«p. m.». */
@Composable
fun formatClock(now: ZonedDateTime, format: ClockFormat = ClockFormat.SYSTEM): String {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(now, locale, format) {
        now.format(DateTimeFormatter.ofPattern(clockPattern(format, DateFormat.is24HourFormat(context)), locale))
    }
}

/** Horas y minutos por separado para el reloj apilado. */
@Composable
fun formatClockParts(now: ZonedDateTime, format: ClockFormat = ClockFormat.SYSTEM): Pair<String, String> {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(now, locale, format) {
        val hourPattern = clockHourPattern(format, DateFormat.is24HourFormat(context))
        val hour = now.format(DateTimeFormatter.ofPattern(hourPattern, locale))
        val minute = now.format(DateTimeFormatter.ofPattern("mm", locale))
        hour to minute
    }
}

/**
 * Una hora pequeña (la de una alarma, un evento o la puesta del sol) en el mismo formato que la
 * hora grande. En 12 h lleva «a. m.»/«p. m.»: suelta, sin la hora grande al lado, «7:30» no dice si
 * es por la mañana o por la tarde.
 */
@Composable
fun formatShortTime(at: Long, format: ClockFormat): String {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(at, locale, format) {
        val pattern =
            if (clockPattern(format, DateFormat.is24HourFormat(context)) == "H:mm") "H:mm" else "h:mm a"
        Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern, locale))
    }
}

/**
 * Una hora en punto para marcar una escala de 24 h, sin minutos: «18» en 24 h y «6 p. m.» en 12 h.
 * [hour] admite 24, el final del día, que en 24 h se escribe «24» y no «0».
 */
@Composable
fun formatHourMark(hour: Int, format: ClockFormat): String {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(hour, locale, format) {
        if (clockPattern(format, DateFormat.is24HourFormat(context)) == "H:mm") {
            hour.toString()
        } else {
            LocalTime.of(hour % HOURS_PER_DAY, 0).format(DateTimeFormatter.ofPattern("h a", locale))
        }
    }
}

private const val HOURS_PER_DAY = 24
