package dev.jesusmolano.alisio.ui.components

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.core.time.clockHourPattern
import dev.jesusmolano.alisio.core.time.clockPattern
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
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
