package dev.jesusmolano.alisio.feature.onboarding

import android.os.Process
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.gesture.settledPage
import dev.jesusmolano.alisio.core.gesture.turnsPage
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.settings.Access
import dev.jesusmolano.alisio.core.theme.CUSTOM_ACCENT
import dev.jesusmolano.alisio.core.theme.SurfaceTone
import dev.jesusmolano.alisio.core.theme.WALLPAPER_ACCENT
import dev.jesusmolano.alisio.core.today.KNOWN_FOOD_DELIVERY_APPS
import dev.jesusmolano.alisio.core.today.foodDeliveryAppFor
import dev.jesusmolano.alisio.core.welcome.Voyage
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.settings.AccessItem
import dev.jesusmolano.alisio.feature.settings.CustomAccentEditor
import dev.jesusmolano.alisio.feature.settings.KNOWN_ASSISTANTS
import dev.jesusmolano.alisio.feature.settings.PermissionRow
import dev.jesusmolano.alisio.feature.settings.SettingReveal
import dev.jesusmolano.alisio.feature.settings.SettingsAccess
import dev.jesusmolano.alisio.feature.settings.accentColorOf
import dev.jesusmolano.alisio.feature.settings.accentName
import dev.jesusmolano.alisio.feature.settings.row
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.ClockFigure
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.ThreadClock
import dev.jesusmolano.alisio.ui.components.TonalButton
import dev.jesusmolano.alisio.ui.components.WordChoices
import dev.jesusmolano.alisio.ui.components.clockLook
import dev.jesusmolano.alisio.ui.components.fadingFoot
import dev.jesusmolano.alisio.ui.components.fadingTop
import dev.jesusmolano.alisio.ui.components.formatClockParts
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.rememberWallpaperAccent
import dev.jesusmolano.alisio.ui.components.selectedTile
import dev.jesusmolano.alisio.ui.components.stableSystemBars
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.nightAccentColor
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Los 4 pasos esenciales de la bienvenida: estilo en vivo, apps clave, permisos y fijar Inicio. */
private enum class WelcomeStep { STYLE, APPS, ACCESS, HOME }

private const val LIVE_CLOCK_SCALE = 0.50f

// De la barra de estado al suelo del dibujo: la cabecera y lo más alto que se dibuja en un paso.
private val HeaderHeight = 56.dp
private val SceneHeight = 172.dp
private val SceneToText = 28.dp
private val PageFade = 20.dp

/** Por segundo: desde aquí, soltar el dedo en marcha pasa de página. */
private val FlingVelocity = 400.dp

// El camino entre dos pasos se toma su tiempo: es la escena que los une. Tocar la adelanta.
private const val TRAVEL_MS = 6_000
private const val TRAVEL_BACK_MS = 1_600
private const val TRAVEL_FAR_MS = 2_800
private const val HURRY_MS = 520
private const val RETURN_MIN_MS = 220
private const val NAME_MS = 2_400
private const val NAME_REST_MS = 500L
private const val ARRIVE_MS = 4_200
private val Travel = CubicBezierEasing(0.32f, 0f, 0.36f, 1f)

// Al soltar el dedo a medio camino la línea ya va en marcha: no arranca otra vez de cero.
private val Release = CubicBezierEasing(0.1f, 0.4f, 0.3f, 1f)

/**
 * La bienvenida: cuatro pasos unidos por una sola línea, la del Inicio. Escribe el nombre, da la hora y va
 * de un paso al siguiente cruzando una escena ([WelcomeVoyage]). El contenido no se desliza: se retira para
 * dejar ver el camino y vuelve al llegar. Con el dedo se recorre hacia delante y hacia atrás.
 */
@Composable
fun WelcomeScreen(
    prefs: Prefs,
    settings: AlisioSettings,
    access: SettingsAccess,
    apps: List<AppEntry>,
    musicPackages: Set<String>,
    onWallpaper: () -> Unit,
    onFinish: (askHomeRole: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = WelcomeStep.entries
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val step = steps[pager.currentPage]
    val visibleApps =
        remember(apps) {
            apps.filter { !it.hidden && it.user == Process.myUserHandle() }
                .distinctBy { it.component.packageName }
        }

    // La entrada se ve una vez: al girar o volver de elegir el fondo, la bienvenida sigue donde estaba.
    var arrived by rememberSaveable { mutableStateOf(false) }
    val named = remember { Animatable(if (arrived) 1f else 0f) }
    val entry = remember { Animatable(if (arrived) 0f else -1f) }
    val animations = LocalAnimationsOn.current
    val opening =
        remember {
            scope.launch(start = CoroutineStart.LAZY) {
                named.animateTo(1f, tween(NAME_MS, easing = Travel))
                delay(NAME_REST_MS)
                entry.animateTo(0f, tween(ARRIVE_MS, easing = LinearEasing))
                arrived = true
            }
        }
    LaunchedEffect(Unit) {
        when {
            arrived -> Unit

            animations -> opening.start()

            else -> {
                named.snapTo(1f)
                entry.snapTo(0f)
                arrived = true
            }
        }
    }
    val place = { if (entry.value < 0f) entry.value else pager.currentPage + pager.currentPageOffsetFraction }

    // A dónde va por su cuenta, no con el dedo; `null`, parada.
    var heading by remember { mutableStateOf<Int?>(null) }
    fun travel(to: Int) {
        val far = abs(to - pager.currentPage)
        val back = to < pager.currentPage
        // El reparto del tiempo ya lo lleva el viaje; saltar o volver es ir de un tirón.
        val spec: AnimationSpec<Float> =
            when {
                back -> tween(TRAVEL_BACK_MS, easing = Travel)
                far > 1 -> tween(TRAVEL_FAR_MS, easing = Travel)
                else -> tween(TRAVEL_MS, easing = LinearEasing)
            }
        scope.launch {
            heading = to
            try {
                pager.animateScrollToPage(to, animationSpec = spec)
            } finally {
                heading = null
            }
        }
    }
    fun hurry() {
        val to = heading
        scope.launch {
            if (!arrived) {
                opening.cancel()
                launch { named.animateTo(1f, tween(HURRY_MS)) }
                entry.animateTo(0f, tween(HURRY_MS, easing = Travel))
                arrived = true
            } else if (to != null) {
                pager.animateScrollToPage(to, animationSpec = tween(HURRY_MS, easing = Travel))
            }
        }
    }
    fun settle(from: Int, velocity: Float, fling: Float) {
        val now = place()
        val to = settledPage(from, now, velocity, fling, steps.lastIndex)
        val turns = to != from
        val time = if (turns) TRAVEL_BACK_MS else (abs(now - to) * TRAVEL_BACK_MS).toInt().coerceAtLeast(RETURN_MIN_MS)
        scope.launch {
            // Volver al mismo paso no cuenta como viaje: sus opciones se pueden tocar desde ya.
            heading = to.takeIf { turns }
            try {
                pager.animateScrollToPage(to, animationSpec = tween(time, easing = Release))
            } finally {
                heading = null
            }
        }
    }
    BackHandler(enabled = pager.currentPage > 0) { travel(pager.currentPage - 1) }

    val bars = stableSystemBars().asPaddingValues()
    val content = Modifier.graphicsLayer { alpha = welcomeContentAt(place()) }
    val figure = remember { ClockFigure() }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(AlisioTokens.Background)
            .pageSwipe(
                enabled = arrived,
                onStart = {
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { pager.stopScroll(MutatePriority.UserInput) }
                    place().roundToInt()
                },
                onDrag = { pager.dispatchRawDelta(-it) },
                onEnd = ::settle
            )
    ) {
        val width = constraints.maxWidth
        WelcomeVoyage(
            place = place,
            named = { named.value },
            figure = figure,
            clockLeft = AlisioTokens.Edge,
            ground = { with(density) { (bars.calculateTopPadding() + HeaderHeight + SceneHeight).toPx() } },
            lineWidth = AlisioTokens.Line.width,
            ink = AlisioTokens.Line.color,
            accent = AlisioTokens.Accent
        )
        WelcomeClock(prefs, figure)
        Column(Modifier.fillMaxSize().padding(bars)) {
            Row(
                content
                    .fillMaxWidth()
                    .height(HeaderHeight)
                    .padding(start = AlisioTokens.Edge, end = AlisioTokens.Outset),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.welcome_step, pager.currentPage + 1, steps.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = AlisioTokens.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                CornerAction(
                    text =
                        when {
                            step != WelcomeStep.HOME -> stringResource(R.string.welcome_skip)
                            access.homeRole -> null
                            else -> stringResource(R.string.welcome_later)
                        },
                    onClick = {
                        if (step == WelcomeStep.HOME) onFinish(false) else travel(WelcomeStep.HOME.ordinal)
                    }
                )
            }
            Spacer(Modifier.height(SceneHeight + SceneToText - PageFade))
            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                // El dedo lo lleva [pageSwipe]: el del carrusel toma por suyo un desplazamiento torcido y,
                // mientras vuelve a su sitio, se queda con los toques.
                userScrollEnabled = false
            ) { page ->
                Box(
                    Modifier.graphicsLayer {
                        val away = place() - page
                        val shown = 1f - Voyage.ease(abs(away) / WELCOME_CONTENT_SPAN)
                        // No se desliza con el dedo: se retira en su sitio. Cuando ya no se ve vuelve a su
                        // lugar en el carrusel: si no, taparía sin verse los toques del paso que sí está.
                        translationX = if (shown > 0f) away * width else 0f
                        alpha = shown
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                ) {
                    StepPage(
                        step = steps[page],
                        prefs = prefs,
                        settings = settings,
                        access = access,
                        apps = visibleApps,
                        musicPackages = musicPackages,
                        onWallpaper = onWallpaper,
                        onGoTo = { travel(it.ordinal) }
                    )
                }
            }
            Column(content.padding(horizontal = AlisioTokens.Edge)) {
                Spacer(Modifier.height(8.dp))
                PrimaryButton(
                    text =
                        when {
                            step != WelcomeStep.HOME -> stringResource(R.string.welcome_next)
                            access.homeRole -> stringResource(R.string.welcome_home_ready)
                            else -> stringResource(R.string.welcome_make_home)
                        },
                    onClick = {
                        if (step == WelcomeStep.HOME) onFinish(!access.homeRole) else travel(pager.currentPage + 1)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(20.dp))
            }
        }
        if (heading != null || !arrived) {
            val hurryLabel = stringResource(R.string.welcome_hurry)
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = hurryLabel,
                    onClick = ::hurry
                )
            )
        }
    }
}

/**
 * Pasar de página con el dedo en cualquier sitio, solo si va claramente de lado ([turnsPage]). Mira los
 * gestos después que las piezas de dentro, así que lo que una ya se ha quedado (desplazar la lista) es suyo.
 *
 * @param onStart el dedo toma el carrusel; da la página de la que sale.
 * @param onDrag lo que se ha movido, en px.
 * @param onEnd al soltar o al perder el gesto: página de salida, velocidad hacia delante y la mínima que cuenta.
 */
private fun Modifier.pageSwipe(
    enabled: Boolean,
    onStart: () -> Int,
    onDrag: (Float) -> Unit,
    onEnd: (from: Int, velocity: Float, fling: Float) -> Unit
): Modifier = if (!enabled) {
    this
} else {
    pointerInput(Unit) {
        val fling = FlingVelocity.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val speed = VelocityTracker()
            speed.addPointerInputChange(down)
            var from: Int? = null
            var lifted = false
            try {
                while (!lifted) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (from == null && change.isConsumed) break
                    speed.addPointerInputChange(change)
                    lifted = !change.pressed
                    if (from == null) {
                        val moved = change.position - down.position
                        when (turnsPage(moved.x, moved.y, viewConfiguration.touchSlop)) {
                            true -> from = onStart()
                            false -> break
                            null -> Unit
                        }
                    } else {
                        onDrag(change.positionChange().x)
                    }
                    if (from != null) change.consume()
                }
            } finally {
                from?.let { onEnd(it, if (lifted) -speed.calculateVelocity().x else 0f, fling) }
            }
        }
    }
}

/** La hora de verdad, solo medida: la pinta [WelcomeVoyage] con la línea que sale de ella. */
@Composable
private fun WelcomeClock(prefs: Prefs, figure: ClockFigure) {
    val now = rememberNow()
    val (hour, minute) = formatClockParts(now, prefs.clockFormat)
    Box(Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Edge).clearAndSetSemantics {}) {
        ThreadClock(
            hour = hour,
            minute = minute,
            spoken = "",
            look = prefs.clockLook(),
            scale = LIVE_CLOCK_SCALE,
            animate = prefs.clockAnimate,
            figure = figure
        )
    }
}

/** La salida de cada paso, arriba a la derecha. Sin [text] no hay ninguna. */
@Composable
private fun CornerAction(text: String?, onClick: () -> Unit) {
    Crossfade(
        targetState = text,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.standard() else snap(),
        label = "welcome-corner"
    ) { shown ->
        // El que se está yendo ya no responde.
        if (shown != null) TextAction(shown, onClick = onClick, plain = true, enabled = shown == text)
    }
}

@Composable
private fun StepPage(
    step: WelcomeStep,
    prefs: Prefs,
    settings: AlisioSettings,
    access: SettingsAccess,
    apps: List<AppEntry>,
    musicPackages: Set<String>,
    onWallpaper: () -> Unit,
    onGoTo: (WelcomeStep) -> Unit
) {
    val musicApps = remember(apps, musicPackages) { apps.filter { it.component.packageName in musicPackages } }
    val foodApps = remember(apps) { apps.filter { it.component.packageName in KNOWN_FOOD_DELIVERY_APPS } }
    Column(
        Modifier.fillMaxSize().fadingTop(PageFade).fadingFoot(PageFade, 0.dp).verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(PageFade))
        val (title, body) = step.texts(access.homeRole)
        Column(Modifier.padding(horizontal = AlisioTokens.Edge)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.headlineLarge,
                color = AlisioTokens.Text,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(body),
                style = MaterialTheme.typography.bodyLarge,
                color = AlisioTokens.TextSecondary
            )
        }
        Spacer(Modifier.height(AlisioTokens.TitleGap))
        when (step) {
            WelcomeStep.STYLE -> {
                Column(Modifier.padding(horizontal = AlisioTokens.Edge)) {
                    AccentChoices(prefs, settings)
                }
                Spacer(Modifier.height(16.dp))
                // Con el margen de las filas, como en Ajustes: el hilo llega así de borde a borde.
                Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
                    WordChoices(SurfaceTone.entries, prefs.surfaceTone, settings::setSurfaceTone) { tone ->
                        stringResource(
                            when (tone) {
                                SurfaceTone.GRAPHITE -> R.string.welcome_surface_graphite
                                SurfaceTone.BLACK -> R.string.welcome_surface_black
                            }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                TonalButton(
                    stringResource(R.string.welcome_change_wallpaper),
                    onWallpaper,
                    icon = R.drawable.ic_wallpaper,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Edge)
                )
            }

            WelcomeStep.APPS -> {
                val assistants = apps.filter { it.component.packageName in KNOWN_ASSISTANTS }.take(MAX_CHOICES)
                Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
                    SectionLabel(stringResource(R.string.welcome_recap_assistant), first = true)
                    if (assistants.isEmpty()) {
                        Note(stringResource(R.string.welcome_assistant_none))
                    } else {
                        assistants.forEach { app ->
                            ItemRow(
                                title = AnnotatedString(app.label),
                                icon = app.icon,
                                selected = app.component.packageName == prefs.assistantPackage,
                                onClick = { settings.setAssistant(app.component.packageName) }
                            )
                        }
                    }

                    SectionLabel(stringResource(R.string.welcome_recap_music))
                    if (musicApps.isEmpty()) {
                        Note(stringResource(R.string.welcome_music_none))
                    } else {
                        musicApps.forEach { app ->
                            ItemRow(
                                title = AnnotatedString(app.label),
                                icon = app.icon,
                                selected = app.component.packageName == prefs.musicApp,
                                onClick = { settings.setMusicApp(app.component.packageName) }
                            )
                        }
                    }

                    if (foodApps.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.welcome_today_food_title))
                        ItemRow(
                            title = AnnotatedString(stringResource(R.string.settings_food_delivery_auto)),
                            leadingIcon = R.drawable.ic_place,
                            selected = prefs.foodDeliveryApp == null,
                            onClick = { settings.setFoodDeliveryApp(null) }
                        )
                        foodApps.forEach { app ->
                            ItemRow(
                                title = AnnotatedString(app.label),
                                icon = app.icon,
                                selected = app.component.packageName == prefs.foodDeliveryApp,
                                onClick = { settings.setFoodDeliveryApp(app.component.packageName) }
                            )
                        }
                    }
                }
            }

            WelcomeStep.ACCESS ->
                Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
                    AccessRows(prefs, settings, access)
                }

            WelcomeStep.HOME ->
                Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
                    Recap(prefs, apps, onGoTo)
                }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Recap(prefs: Prefs, apps: List<AppEntry>, onGoTo: (WelcomeStep) -> Unit) {
    val none = stringResource(R.string.welcome_recap_none)
    val installed = remember(apps) { apps.mapTo(HashSet()) { it.component.packageName } }
    fun appOf(packageName: String?) = apps.firstOrNull { it.component.packageName == packageName }
    val assistant = appOf(prefs.assistantPackage)
    val music = appOf(prefs.musicApp)
    val foodInstalled = remember(installed) { KNOWN_FOOD_DELIVERY_APPS.any { it in installed } }
    val foodPkg = remember(prefs.foodDeliveryApp, installed) { foodDeliveryAppFor(prefs.foodDeliveryApp, installed) }
    val foodApp = appOf(foodPkg)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.welcome_recap_accent)),
        leadingIcon = R.drawable.ic_palette,
        subtitle = stringResource(
            if (prefs.dayAccent) R.string.settings_day_accent_summary else accentName(prefs.accent)
        ),
        onClick = { onGoTo(WelcomeStep.STYLE) }
    )
    ItemRow(
        title = AnnotatedString(stringResource(R.string.welcome_recap_assistant)),
        icon = assistant?.icon,
        leadingIcon = R.drawable.ic_search.takeIf { assistant == null },
        subtitle = assistant?.label ?: none,
        onClick = { onGoTo(WelcomeStep.APPS) }
    )
    ItemRow(
        title = AnnotatedString(stringResource(R.string.welcome_recap_music)),
        icon = music?.icon,
        leadingIcon = R.drawable.ic_music_note.takeIf { music == null },
        subtitle = music?.label ?: none,
        onClick = { onGoTo(WelcomeStep.APPS) }
    )
    if (foodInstalled) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.welcome_recap_food)),
            icon = foodApp?.icon,
            leadingIcon = R.drawable.ic_place.takeIf { foodApp == null },
            subtitle = foodApp?.label ?: stringResource(R.string.settings_food_delivery_auto),
            onClick = { onGoTo(WelcomeStep.APPS) }
        )
    }
}

private fun WelcomeStep.texts(isHome: Boolean): Pair<Int, Int> = when (this) {
    WelcomeStep.STYLE -> R.string.welcome_style_title to R.string.welcome_style_body

    WelcomeStep.APPS -> R.string.welcome_apps_title to R.string.welcome_apps_body

    WelcomeStep.ACCESS -> R.string.welcome_access_title to R.string.welcome_access_body

    WelcomeStep.HOME ->
        if (isHome) {
            R.string.welcome_home_ready_title to R.string.welcome_home_ready_body
        } else {
            R.string.welcome_home_title to R.string.welcome_home_body
        }
}

/** Los colores en dos filas, con el propio al final, y debajo el nombre del elegido. */
@Composable
private fun AccentChoices(prefs: Prefs, settings: AlisioSettings) {
    val wallpaper = rememberWallpaperAccent()
    val day = accentColorOf(prefs)
    val night = nightAccentColor(prefs.nightAccent, prefs.customNightAccent)
    var mixing by remember { mutableStateOf(false) }
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = ACCENTS_PER_ROW
    ) {
        WelcomeAccent(
            name = stringResource(R.string.accent_wallpaper),
            chosen = !prefs.dayAccent && prefs.accent == WALLPAPER_ACCENT,
            fill = SolidColor(wallpaper?.let(::Color) ?: AlisioTokens.Accents.first()),
            onClick = { settings.chooseFixedAccent(WALLPAPER_ACCENT) }
        )
        WelcomeAccent(
            name = stringResource(R.string.settings_day_accent_summary),
            chosen = prefs.dayAccent,
            fill = Brush.linearGradient(listOf(day, night)),
            onClick = { settings.setDayAccent(true) }
        )
        AlisioTokens.AccentOrder.forEach { index ->
            WelcomeAccent(
                name = stringResource(accentName(index)),
                chosen = !prefs.dayAccent && prefs.accent == index,
                fill = SolidColor(AlisioTokens.Accents[index]),
                onClick = { settings.chooseFixedAccent(index) }
            )
        }
        val custom = prefs.customAccent
        WelcomeAccent(
            name = stringResource(R.string.accent_custom),
            chosen = !prefs.dayAccent && prefs.accent == CUSTOM_ACCENT,
            fill = SolidColor(custom?.let(::Color) ?: AlisioTokens.Fill),
            icon = R.drawable.ic_palette.takeIf { custom == null },
            onClick = {
                if (custom != null) settings.chooseCustomAccent(custom)
                mixing = true
            }
        )
    }
    RetainedSheet(value = true.takeIf { mixing }) { _, visible, onHidden ->
        AlisioSheet(onDismiss = { mixing = false }, visible = visible, onHidden = onHidden) {
            SheetTitle(stringResource(R.string.accent_custom))
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = AlisioTokens.Outset, end = AlisioTokens.Outset, bottom = AlisioTokens.Outset)
            ) {
                CustomAccentEditor(
                    start = prefs.customAccent ?: day.toArgb(),
                    onPreview = { settings.accentDraft.value = it },
                    onCommit = settings::chooseCustomAccent,
                    onClose = { settings.accentDraft.value = null },
                    recents = prefs.recentAccents,
                    onRemember = settings::rememberAccent
                )
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    val chosen =
        stringResource(if (prefs.dayAccent) R.string.settings_day_accent_summary else accentName(prefs.accent))
    Crossfade(
        targetState = chosen,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        modifier = Modifier.clearAndSetSemantics {},
        label = "welcome-accent-name"
    ) { name ->
        Text(name, style = MaterialTheme.typography.bodyMedium, color = AlisioTokens.TextSecondary)
    }
}

@Composable
private fun WelcomeAccent(
    name: String,
    chosen: Boolean,
    fill: Brush,
    onClick: () -> Unit,
    @DrawableRes icon: Int? = null
) {
    Box(
        Modifier
            .size(AlisioTokens.MinTouch)
            .clip(CircleShape)
            .selectedTile(chosen, CircleShape)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .padding(6.dp)
            .clip(CircleShape)
            .background(fill),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(20.dp), AlisioTokens.Text)
    }
}

private const val ACCENTS_PER_ROW = 6

private class GlanceAccess(
    val access: Access,
    @StringRes val why: Int,
    val items: List<GlanceItem>,
    val needsPermission: Boolean,
    val granted: Boolean,
    val onAsk: () -> Unit,
    @StringRes val permissionRow: Int
)

@Composable
private fun AccessRows(prefs: Prefs, settings: AlisioSettings, access: SettingsAccess) {
    val glanceRows =
        listOf(
            GlanceAccess(
                Access.CALENDAR,
                R.string.welcome_access_calendar_why,
                listOf(GlanceItem.EVENT),
                needsPermission = true,
                granted = access.calendar,
                onAsk = access.onCalendar,
                permissionRow = R.string.settings_needs_calendar
            ),
            GlanceAccess(
                Access.LOCATION,
                R.string.welcome_access_location_why,
                listOf(GlanceItem.WEATHER, GlanceItem.SUN),
                needsPermission = prefs.weatherPlace == null,
                granted = access.location,
                onAsk = access.onLocation,
                permissionRow = R.string.settings_needs_location
            )
        )
    AccessItem(access, Access.NOTIFICATIONS, why = stringResource(R.string.welcome_access_notifications_why))
    AccessItem(access, Access.CONTACTS, why = stringResource(R.string.welcome_access_contacts_why))
    glanceRows.forEach { row ->
        val on = row.items.any { it in prefs.glance }
        val missing = row.needsPermission && !row.granted
        val looks = row.access.row()
        ItemRow(
            title = AnnotatedString(stringResource(looks.title)),
            leadingIcon = looks.icon,
            subtitle = stringResource(row.why),
            subtitleLines = 2,
            checked = on,
            onClick = {
                settings.setGlance(row.items, !on)
                if (!on && missing) row.onAsk()
            }
        )
        SettingReveal(visible = on && missing) {
            PermissionRow(row.permissionRow, row.onAsk)
        }
    }
    AccessItem(access, Access.BLUETOOTH, why = stringResource(R.string.welcome_access_bluetooth_why))
}

private const val MAX_CHOICES = 4
