package dev.jesusmolano.alisio.feature.pause

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.pause.pauseFractionLeft
import dev.jesusmolano.alisio.core.pause.pauseSecondsLeft
import dev.jesusmolano.alisio.data.pause.PendingLaunch
import dev.jesusmolano.alisio.data.usage.AppToday
import dev.jesusmolano.alisio.feature.appmenu.usageText
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.stableSystemBars
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlinx.coroutines.delay

private val PauseIconSize = 56.dp

// Cada cuánto se vuelve a mirar el reloj: bastante menos de un segundo para que el número no se salte.
private const val TICK_MILLIS = 100L

/**
 * «3.ª vez hoy · 38 min». Cuenta las veces que el sistema la ha visto en primer plano hoy, también
 * fuera de Alisio, más esta; sin uso que contar, solo la vez.
 */
@Composable
internal fun pauseTodayText(today: AppToday): String {
    val time = stringResource(R.string.pause_today_time, today.entries + 1)
    return if (today.millis <= 0L) {
        time
    } else {
        listOf(time, usageText(today.millis)).joinToString(stringResource(R.string.list_separator))
    }
}

// El anillo, medido con el icono: su radio deja fuera la esquina de cualquier forma de icono (la
// diagonal de un cuadrado es 1,41 veces el lado) y su trazo va en proporción.
private const val RING_RADIUS = 1.5f
private const val RING_STROKE = 0.05f

/** Lo que el anillo sobresale del icono por cada lado, para dejarle sitio. */
internal fun pauseRingOutset(iconSize: Dp): Dp = iconSize * ((RING_RADIUS - 1f) / 2f + RING_STROKE / 2f)

/**
 * El anillo de la cuenta atrás alrededor de un icono, sin ocupar sitio: quien lo usa deja
 * [pauseRingOutset] de aire. [fraction] (de 1 a 0) se lee al dibujar, así el anillo se vacía sin
 * recomponer la pausa. Va en el acento porque el dueño lo elige (docs/DISENO.md §2.5).
 *
 * @param minStroke el trazo más fino que se acepta: en un icono pequeño (la muestra de los ajustes)
 *   la proporción daría un aro que apenas se ve.
 */
internal fun Modifier.pauseRing(fraction: () -> Float, track: Color, color: Color, minStroke: Dp = 0.dp): Modifier =
    drawBehind {
        val stroke = maxOf(size.minDimension * RING_STROKE, minStroke.toPx())
        val radius = size.minDimension / 2f * RING_RADIUS
        drawCircle(track, radius, style = Stroke(stroke))
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * fraction(),
            useCenter = false,
            topLeft = center - Offset(radius, radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
    }

/**
 * La pausa antes de abrir una app elegida en los ajustes: su icono, una cuenta atrás y dos salidas.
 * «No abrir» vale desde el principio; «Abrir igualmente» solo cuando la cuenta llega a cero, que es
 * lo que hace de la pausa una pausa. Nada se abre solo. Al llegar a cero vibra una vez.
 *
 * @param statsExpected si va a llegar [today]: su línea guarda el sitio desde el principio para que
 *   el título y la cuenta no suban cuando llega el dato.
 * @param ring si la cuenta lleva el anillo alrededor del icono (`Prefs.pauseRing`).
 */
@Composable
fun PauseScreen(
    launch: PendingLaunch,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    today: AppToday? = null,
    statsExpected: Boolean = false,
    ring: Boolean = false
) {
    val view = LocalView.current
    var left by remember(launch) { mutableIntStateOf(launch.seconds) }
    var elapsed by remember(launch) { mutableLongStateOf(0L) }
    val ringNow by rememberUpdatedState(ring)
    LaunchedEffect(launch) {
        // Con el reloj y no contando esperas: una espera que se alarga no alarga la pausa.
        val start = SystemClock.elapsedRealtime()
        while (left > 0) {
            // Con anillo, a cada fotograma: con el tic de la cifra se vaciaría a saltos.
            if (ringNow) withFrameMillis {} else delay(TICK_MILLIS)
            elapsed = SystemClock.elapsedRealtime() - start
            left = pauseSecondsLeft(launch.seconds, elapsed)
        }
        // Se nota sin mirar que ya se puede abrir; una pausa sin espera no avisa de nada.
        if (launch.seconds > 0) AlisioHaptics.done(view)
    }
    val counting = left > 0
    // Al acabar, el número se apaga en su sitio: quitarlo movería el título justo cuando se va a tocar.
    val numberAlpha by animateFloatAsState(
        targetValue = if (counting) 1f else 0f,
        animationSpec = if (counting) AlisioMotion.fast() else AlisioMotion.exit(),
        label = "pause-number"
    )
    val secondsLeft = pluralStringResource(R.plurals.pause_seconds_left, left, left)
    val ready = stringResource(R.string.pause_ready, launch.label)

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(AlisioTokens.Background)
                // La pausa se queda los toques: no llegan a lo que haya debajo.
                .pointerInput(Unit) {}
                .windowInsetsPadding(stableSystemBars())
                .padding(AlisioTokens.Edge),
        verticalArrangement = Arrangement.Bottom
    ) {
        // La cuenta va lo primero: cuando se apaga queda aire arriba, no un hueco entre el icono y el título.
        Text(
            text = left.coerceAtLeast(1).toString(),
            style = AlisioTokens.Clock,
            color = AlisioTokens.Text,
            modifier =
                Modifier
                    .alpha(numberAlpha)
                    // Apagado sigue ocupando su sitio. Para el lector deja de ser una cuenta y pasa a
                    // decir, una sola vez, que ya se puede abrir: la región en vivo solo existe al
                    // acabar, así no anuncia cada segundo.
                    .clearAndSetSemantics {
                        if (counting) {
                            contentDescription = secondsLeft
                        } else {
                            contentDescription = ready
                            liveRegion = LiveRegionMode.Polite
                        }
                    }
        )
        Spacer(Modifier.height(16.dp))
        launch.icon?.let {
            val track = AlisioTokens.Fill
            val accent = AlisioTokens.Accent
            AppIcon(
                it,
                PauseIconSize,
                if (ring) {
                    // El aire del anillo va arriba y abajo; a la izquierda sobresale sobre el margen.
                    Modifier
                        .padding(vertical = pauseRingOutset(PauseIconSize))
                        .pauseRing({ pauseFractionLeft(launch.seconds, elapsed) }, track, accent)
                } else {
                    Modifier
                }
            )
            Spacer(Modifier.height(24.dp))
        }
        Text(
            text = stringResource(R.string.pause_title, launch.label),
            style = MaterialTheme.typography.headlineLarge,
            color = AlisioTokens.Text,
            modifier = Modifier.semantics { heading() }
        )
        // Un dato de hoy que haga pensar, sin gráficos ni rachas (docs/IDEAS.md §2.4). Si se espera,
        // su renglón está desde el primer fotograma y el dato entra fundiéndose: el título no se mueve.
        if (today != null || statsExpected) {
            val todayAlpha by animateFloatAsState(
                targetValue = if (today != null) 1f else 0f,
                animationSpec = AlisioMotion.fast(),
                label = "pause-today"
            )
            Spacer(Modifier.height(8.dp))
            Text(
                // Un espacio mientras llega: ocupa el renglón con la misma letra.
                text = today?.let { pauseTodayText(it) } ?: " ",
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary,
                modifier = Modifier.alpha(todayAlpha)
            )
        }
        Spacer(Modifier.height(40.dp))
        // «No abrir» es el botón grande y el más cercano al pulgar: la salida fácil es no entrar.
        TextAction(
            stringResource(R.string.pause_open),
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
            enabled = !counting
        )
        Spacer(Modifier.height(8.dp))
        PrimaryButton(stringResource(R.string.pause_cancel), onClick = onCancel, modifier = Modifier.fillMaxWidth())
    }
}
