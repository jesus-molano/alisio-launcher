package dev.jesusmolano.alisio.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.pause.PAUSE_SECONDS
import dev.jesusmolano.alisio.core.pause.pausedFirst
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.usage.AppToday
import dev.jesusmolano.alisio.feature.pause.pauseRing
import dev.jesusmolano.alisio.feature.pause.pauseRingOutset
import dev.jesusmolano.alisio.feature.pause.pauseTodayText
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlin.math.ceil
import kotlinx.coroutines.delay

private val RemoveBadgeSize = 20.dp

// Dos renglones de título y uno del dato de hoy.
private val PauseSampleHeight = 96.dp
private val RemoveBadgeOffset = 5.dp

/**
 * Pausa: qué apps se abren tras unos segundos de espera y cuánto dura. Las apps elegidas están a la
 * vista; tocar una le quita la pausa (se puede deshacer) y la última tesela añade otras.
 *
 * @param onPreviewPause enseña la pausa de esa app tal como saldrá, sin abrirla.
 */
@Composable
internal fun PausePage(context: SettingsContext, onPreviewPause: (AppEntry) -> Unit) {
    val prefs = context.prefs
    val settings = context.settings
    val resources = LocalResources.current
    val undo = LocalUndo.current
    var picking by remember { mutableStateOf(false) }
    // Una app por paquete: la pausa va por paquete, y la copia del perfil de trabajo repetiría tesela.
    val pausable = remember(context.apps) { context.apps.distinctBy { it.component.packageName } }
    val paused = pausable.filter { it.component.packageName in prefs.pausedApps }
    // El orden de la lista se fija al abrir su hoja: si cambiara con cada toque, la fila tocada
    // saltaría de sitio bajo el dedo.
    val candidates =
        remember(pausable, picking) { pausedFirst(pausable, prefs.pausedApps) { it.component.packageName } }

    SettingsGroup(stringResource(R.string.settings_pause_apps), first = true, id = "pause.apps") {
        // Sitio de llegada de las opciones de abajo cuando aún no hay apps: la nota del grupo lo dice.
        SettingAnchor("pause.paused_apps") {
            PausedApps(paused, onPick = { picking = true }) { app ->
                val packageName = app.component.packageName
                settings.togglePauseFor(packageName)
                undo.show(resources.getString(R.string.undo_pause_removed, app.label)) {
                    settings.addPauseFor(packageName)
                }
            }
        }
    }

    if (paused.isNotEmpty()) {
        SettingsGroup(stringResource(R.string.settings_pause_duration), id = "pause.duration") {
            // Cada tesela dibuja la cuenta atrás como sale en la pausa: la cifra con la letra de la
            // hora (PauseScreen), una barra que mide la duración frente a las otras y la app, con el
            // anillo si está elegido. Tocar una la reproduce una vez a su ritmo real (DISENO §2.7: nada
            // en bucle).
            val sample = paused.first()
            val plays = remember { mutableStateMapOf<Int, Int>() }
            ChoiceRow(count = PAUSE_SECONDS.size) { tile ->
                PAUSE_SECONDS.forEach { seconds ->
                    val selected = prefs.pauseSeconds == seconds
                    val left = rememberCountdown(seconds, plays = plays[seconds] ?: 0, still = 1f)
                    PreviewChoice(
                        label = stringResource(R.string.pause_seconds_short, seconds),
                        selected = selected,
                        onClick = {
                            plays[seconds] = (plays[seconds] ?: 0) + 1
                            settings.setPauseSeconds(seconds)
                        },
                        modifier = tile
                    ) { CountSample(seconds, sample, ring = prefs.pauseRing, left = left, bar = true) }
                }
            }
            // Solo la cifra o con el anillo que se vacía con ella: quietas, a medias. Tocar una vacía la
            // cuenta una vez en las dos; nada en bucle (DISENO §2.7).
            SettingAnchor("pause.ring") {
                Column {
                    SubLabel(stringResource(R.string.settings_pause_ring))
                    var ringPlays by remember { mutableIntStateOf(0) }
                    val left = rememberCountdown(prefs.pauseSeconds, plays = ringPlays, still = RING_SAMPLE_FRACTION)
                    ChoiceRow(count = 2) { tile ->
                        listOf(false, true).forEach { ring ->
                            PreviewChoice(
                                label = stringResource(
                                    if (ring) R.string.settings_pause_ring_on else R.string.settings_pause_ring_off
                                ),
                                selected = prefs.pauseRing == ring,
                                onClick = {
                                    ringPlays++
                                    settings.setPauseRing(ring)
                                },
                                modifier = tile
                            ) {
                                // Las dos con la misma cuenta: solo cambia el anillo.
                                CountSample(prefs.pauseSeconds, sample, ring = ring, left = left)
                            }
                        }
                    }
                }
            }
            // Con la duración elegida encima: se toca y se ve lo que durará.
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_pause_preview)),
                leadingIcon = R.drawable.ic_play,
                onClick = { onPreviewPause(sample) },
                modifier = Modifier.settingAnchor("pause.preview")
            )
        }

        // Con o sin el dato de hoy bajo el título (docs/IDEAS.md §2.4): se elige viéndolo, y «Ver la
        // pausa» lo enseña con el uso real de la app. Sin acceso a uso no hay dato que poner.
        SettingsGroup(stringResource(R.string.settings_pause_stats), id = "pause.stats") {
            if (!context.access.usage) RequirementRow(R.string.settings_needs_usage, context.access.onUsage)
            val sample = paused.first().label
            ChoiceRow(count = 2) { tile ->
                listOf(false, true).forEach { stats ->
                    PreviewChoice(
                        label = stringResource(
                            if (stats) R.string.settings_pause_stats_on else R.string.settings_pause_stats_off
                        ),
                        selected = prefs.pauseStats == stats,
                        onClick = { settings.setPauseStats(stats) },
                        enabled = !stats || context.access.usage,
                        previewHeight = PauseSampleHeight,
                        modifier = tile
                    ) { PauseSample(sample, stats) }
                }
            }
        }
    }

    if (picking) {
        // Se pueden marcar varias: la hoja no se cierra al tocar una.
        AppPickerSheet(
            title = stringResource(R.string.settings_pause_apps),
            items = candidates,
            key = { it.component.packageName },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.component.packageName in prefs.pausedApps },
            onPick = { settings.togglePauseFor(it.component.packageName) },
            onDismiss = { picking = false },
            multiple = true
        )
    }
}

/**
 * Las apps con pausa, cada una con su insignia de quitar, y la tesela que añade otras.
 *
 * @param onRemove le quita la pausa a esa app (quien llama ofrece deshacerlo).
 */
@Composable
private fun PausedApps(paused: List<AppEntry>, onPick: () -> Unit, onRemove: (AppEntry) -> Unit) {
    Note(stringResource(R.string.settings_pause_hint))
    AppGrid(Modifier.padding(top = 8.dp)) {
        paused.forEach { app ->
            AppTile(
                label = app.label,
                description = stringResource(R.string.settings_pause_remove, app.label),
                interaction = Modifier.clickable(role = Role.Button) { onRemove(app) }
            ) {
                Box(Modifier.size(AlisioTokens.DockIconSize)) {
                    AppIcon(app.icon, AlisioTokens.DockIconSize)
                    RemoveBadge(Modifier.align(Alignment.TopEnd))
                }
            }
        }
        val add = stringResource(R.string.settings_pause_add)
        AppTile(
            label = add,
            description = stringResource(R.string.settings_pause_apps),
            interaction = Modifier.clickable(role = Role.Button, onClick = onPick)
        ) { VectorTileIcon(R.drawable.ic_add) }
    }
}

/**
 * La pausa en pequeño: el título y, con [stats], el dato de hoy con unas cifras de muestra. Las
 * mismas letras que la pantalla de verdad, a escala; la de verdad se ve con «Ver la pausa».
 */
@Composable
private fun BoxScope.PauseSample(label: String, stats: Boolean) {
    Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
        Text(
            text = stringResource(R.string.pause_title, label),
            style = MaterialTheme.typography.labelLarge,
            color = AlisioTokens.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (stats) {
            Text(
                text = pauseTodayText(AppToday(entries = SAMPLE_ENTRIES, millis = SAMPLE_MILLIS)),
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Lo que queda de una cuenta atrás de [seconds], de 1 a 0, para dibujarla. Cada vez que [plays] sube,
 * con las animaciones del sistema encendidas, se vacía una vez a su ritmo real y vuelve a [still]. Con
 * 0 (al abrir la página) se queda en [still]. Una sola pasada: DISENO §2.7 no deja nada en bucle.
 */
@Composable
private fun rememberCountdown(seconds: Int, plays: Int, still: Float): () -> Float {
    val animate = AlisioMotion.animationsOn()
    val left = remember { Animatable(still) }
    // Sin `seconds` en las claves: cambiar la duración no la repite sola; cada pasada usa la del toque.
    LaunchedEffect(plays, animate) {
        if (plays > 0 && animate) {
            left.snapTo(1f)
            left.animateTo(0f, tween(seconds * 1_000, easing = LinearEasing))
            // Deja ver el cero un momento antes de volver a la muestra quieta.
            delay(COUNTDOWN_REST_MILLIS)
        }
        left.snapTo(still)
    }
    return { left.value }
}

/**
 * La cuenta atrás en pequeño: la cifra que queda y, debajo, el icono de la app; con [ring], el
 * anillo de la pausa (`pauseRing`) lleno hasta [left]. Con [bar], una barra bajo la cifra cuyo largo
 * es la duración frente a la más larga de [PAUSE_SECONDS]: 3, 5 y 10 s se comparan de un vistazo.
 */
@Composable
private fun BoxScope.CountSample(seconds: Int, app: AppEntry, ring: Boolean, left: () -> Float, bar: Boolean = false) {
    val track = AlisioTokens.Handle
    val accent = AlisioTokens.Accent
    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = ceil(seconds * left()).toInt().toString(),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = AlisioTokens.Clock.fontFamily,
                fontWeight = AlisioTokens.Clock.fontWeight
            ),
            color = AlisioTokens.Text,
            maxLines = 1
        )
        if (bar) {
            val longest = PAUSE_SECONDS.max()
            Box(
                Modifier
                    .padding(vertical = 4.dp)
                    .width(CountBarMax * seconds / longest)
                    .height(CountBarHeight)
                    .background(track, AlisioTokens.PillShape)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(left())
                        .height(CountBarHeight)
                        .background(accent, AlisioTokens.PillShape)
                )
            }
        }
        AppIcon(
            app.icon,
            CountSampleIcon,
            if (ring) {
                // Como en la pausa: el anillo sobresale del icono y se le deja su aire alrededor.
                Modifier
                    .padding(pauseRingOutset(CountSampleIcon))
                    .pauseRing(left, track, accent, minStroke = CountRingStroke)
            } else {
                Modifier
            }
        )
    }
}

// Con 40 dp el anillo de la pausa (1,5 veces el icono) sale de 30 dp de radio.
private val CountSampleIcon = 40.dp
private val CountRingStroke = 3.dp
private val CountBarMax = 64.dp
private val CountBarHeight = 4.dp

// Lo que la muestra se queda en cero antes de volver a empezar: así se ve que la cuenta acaba.
private const val COUNTDOWN_REST_MILLIS = 800L

// La muestra del anillo, a medio vaciar: lleno del todo no se distinguiría de un simple aro.
private const val RING_SAMPLE_FRACTION = 0.65f

// «3.ª vez hoy · 38 min»: el ejemplo de docs/IDEAS.md §2.4.
private const val SAMPLE_ENTRIES = 2
private const val SAMPLE_MILLIS = 38 * 60_000L

/**
 * La marca de «quitar» en la esquina de una app con pausa: sin ella, un icono con su nombre parece
 * que abre la app. Decorativa; lo que hace el toque lo dice la descripción de la tesela.
 */
@Composable
internal fun RemoveBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .offset(x = RemoveBadgeOffset, y = -RemoveBadgeOffset)
            .size(RemoveBadgeSize)
            .background(AlisioTokens.Surface, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = null,
            tint = AlisioTokens.Text,
            modifier = Modifier.size(12.dp)
        )
    }
}
