package dev.jesusmolano.alisio.feature.onboarding

import android.os.Process
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.settings.Access
import dev.jesusmolano.alisio.core.theme.SurfaceTone
import dev.jesusmolano.alisio.core.theme.WALLPAPER_ACCENT
import dev.jesusmolano.alisio.core.time.ClockLayout
import dev.jesusmolano.alisio.core.today.KNOWN_FOOD_DELIVERY_APPS
import dev.jesusmolano.alisio.core.today.foodDeliveryAppFor
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.STACKED_LINE_HEIGHT_RATIO
import dev.jesusmolano.alisio.feature.home.formatHomeDate
import dev.jesusmolano.alisio.feature.home.scaled
import dev.jesusmolano.alisio.feature.settings.AccessItem
import dev.jesusmolano.alisio.feature.settings.KNOWN_ASSISTANTS
import dev.jesusmolano.alisio.feature.settings.PermissionRow
import dev.jesusmolano.alisio.feature.settings.SettingReveal
import dev.jesusmolano.alisio.feature.settings.SettingsAccess
import dev.jesusmolano.alisio.feature.settings.accentColorOf
import dev.jesusmolano.alisio.feature.settings.accentName
import dev.jesusmolano.alisio.feature.settings.row
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ClockText
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.TonalButton
import dev.jesusmolano.alisio.ui.components.formatClock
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
import kotlinx.coroutines.launch

/** Los 4 pasos esenciales de la bienvenida: estilo en vivo, apps clave, permisos y fijar Inicio. */
private enum class WelcomeStep { STYLE, APPS, ACCESS, HOME }

private const val LIVE_CLOCK_SCALE = 0.50f
private val AccentLabelWidth = 76.dp

/**
 * Bienvenida de «Alisio Instrumento» en 4 pasos honestos sobre fondo mate, con reloj real en directo
 * y filas limpias sin cajas ni divisores.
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
    val accent = AlisioTokens.Accent
    val step = steps[pager.currentPage]
    val visibleApps =
        remember(apps) {
            apps.filter { !it.hidden && it.user == Process.myUserHandle() }
                .distinctBy { it.component.packageName }
        }
    fun next() {
        if (pager.currentPage < steps.lastIndex) {
            scope.launch { pager.animateScrollToPage(pager.currentPage + 1, animationSpec = AlisioMotion.screen()) }
        }
    }
    BackHandler(enabled = pager.currentPage > 0) {
        scope.launch { pager.animateScrollToPage(pager.currentPage - 1, animationSpec = AlisioMotion.screen()) }
    }
    WelcomeBackground(accent, modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(stableSystemBars())
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = AlisioTokens.Edge, end = AlisioTokens.Outset, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.welcome_step, pager.currentPage + 1, steps.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = AlisioTokens.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                val showSkip = step != WelcomeStep.HOME
                val skipAlpha by animateFloatAsState(
                    targetValue = if (showSkip) 1f else 0f,
                    animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
                    label = "welcome-skip"
                )
                TextAction(
                    stringResource(R.string.welcome_skip),
                    onClick = {
                        scope.launch {
                            pager.animateScrollToPage(WelcomeStep.HOME.ordinal, animationSpec = AlisioMotion.screen())
                        }
                    },
                    plain = true,
                    enabled = showSkip,
                    modifier =
                        Modifier
                            .graphicsLayer { alpha = skipAlpha }
                            .then(if (showSkip) Modifier else Modifier.clearAndSetSemantics {})
                )
            }
            HorizontalPager(
                pager,
                Modifier.weight(1f).fillMaxWidth().clipToBounds()
            ) { page ->
                StepPage(
                    step = steps[page],
                    prefs = prefs,
                    settings = settings,
                    access = access,
                    apps = visibleApps,
                    musicPackages = musicPackages,
                    onWallpaper = onWallpaper,
                    onGoTo = { target ->
                        scope.launch {
                            pager.animateScrollToPage(target.ordinal, animationSpec = AlisioMotion.screen())
                        }
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
            Dots(steps.size, pager.currentPage, pager.currentPageOffsetFraction, accent)
            Spacer(Modifier.height(16.dp))
            Column(Modifier.padding(horizontal = AlisioTokens.Edge)) {
                val primaryLabel =
                    when (step) {
                        WelcomeStep.HOME ->
                            stringResource(
                                if (access.homeRole) R.string.welcome_home_ready else R.string.welcome_make_home
                            )

                        else -> stringResource(R.string.welcome_next)
                    }
                PrimaryButton(
                    text = primaryLabel,
                    onClick = {
                        if (step == WelcomeStep.HOME) onFinish(!access.homeRole) else next()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                val showLater = step == WelcomeStep.HOME && !access.homeRole
                val laterAlpha by animateFloatAsState(
                    targetValue = if (showLater) 1f else 0f,
                    animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
                    label = "welcome-later"
                )
                TextAction(
                    stringResource(R.string.welcome_later),
                    onClick = { onFinish(false) },
                    enabled = showLater,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = laterAlpha }
                            .then(if (showLater) Modifier else Modifier.clearAndSetSemantics {})
                )
            }
            Spacer(Modifier.height(16.dp))
        }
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(16.dp))
        if (step == WelcomeStep.STYLE) {
            LiveClockPreview(prefs, Modifier.padding(horizontal = AlisioTokens.Edge))
            Spacer(Modifier.height(16.dp))
        }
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
        Spacer(Modifier.height(if (step == WelcomeStep.STYLE) 16.dp else AlisioTokens.TitleGap))
        when (step) {
            WelcomeStep.STYLE -> {
                Column(Modifier.padding(horizontal = AlisioTokens.Edge)) {
                    AccentChoices(prefs, settings)
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Chip(
                            label = stringResource(R.string.welcome_surface_graphite),
                            selected = prefs.surfaceTone == SurfaceTone.GRAPHITE,
                            fillWidth = true,
                            modifier = Modifier.weight(1f),
                            onClick = { settings.setSurfaceTone(SurfaceTone.GRAPHITE) }
                        )
                        Chip(
                            label = stringResource(R.string.welcome_surface_black),
                            selected = prefs.surfaceTone == SurfaceTone.BLACK,
                            fillWidth = true,
                            modifier = Modifier.weight(1f),
                            onClick = { settings.setSurfaceTone(SurfaceTone.BLACK) }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    TonalButton(
                        stringResource(R.string.welcome_change_wallpaper),
                        onWallpaper,
                        icon = R.drawable.ic_wallpaper,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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

/** Reloj y fecha reales en directo, respetando la disposición elegida en ajustes. */
@Composable
private fun LiveClockPreview(prefs: Prefs, modifier: Modifier = Modifier) {
    val now = rememberNow()
    val date = formatHomeDate(now, prefs.dateStyle)
    val (hourWeight, minuteWeight) = AlisioTokens.stackedWeights(prefs.clockWeight)
    val style =
        AlisioTokens.Clock
            .scaled(LIVE_CLOCK_SCALE)
            .let { it.copy(lineHeight = it.fontSize * STACKED_LINE_HEIGHT_RATIO) }
    Column(modifier.clearAndSetSemantics {}) {
        if (prefs.clockLayout == ClockLayout.HORIZONTAL) {
            ClockText(
                text = formatClock(now, prefs.clockFormat),
                style = style.copy(fontWeight = AlisioTokens.clockWeight(prefs.clockWeight), color = AlisioTokens.Text),
                inkToEdge = true,
                animate = false
            )
        } else {
            val (hour, minute) = formatClockParts(now, prefs.clockFormat)
            ClockText(
                text = hour,
                style = style.copy(fontWeight = hourWeight, color = AlisioTokens.Text),
                inkToEdge = true,
                animate = false
            )
            ClockText(
                text = minute,
                style = style.copy(fontWeight = minuteWeight, color = AlisioTokens.Text),
                inkToEdge = true,
                animate = false
            )
        }
        if (date != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = date,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = AlisioTokens.TextSecondary
            )
        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentChoices(prefs: Prefs, settings: AlisioSettings) {
    val wallpaper = rememberWallpaperAccent()
    val day = accentColorOf(prefs)
    val night = nightAccentColor(prefs.nightAccent, prefs.customNightAccent)
    val paletteShort =
        listOf(
            R.string.welcome_accent_teal_short,
            R.string.accent_blue,
            R.string.accent_amber,
            R.string.accent_lilac
        )
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WelcomeAccent(
            label = stringResource(R.string.welcome_accent_wallpaper_short),
            spokenName = stringResource(R.string.accent_wallpaper),
            chosen = !prefs.dayAccent && prefs.accent == WALLPAPER_ACCENT,
            fill = SolidColor(wallpaper?.let(::Color) ?: AlisioTokens.Accents.first()),
            onClick = { settings.chooseFixedAccent(WALLPAPER_ACCENT) }
        )
        AlisioTokens.Accents.forEachIndexed { index, color ->
            WelcomeAccent(
                label = stringResource(paletteShort.getOrElse(index) { R.string.welcome_accent_teal_short }),
                spokenName = stringResource(accentName(index)),
                chosen = !prefs.dayAccent && prefs.accent == index,
                fill = SolidColor(color),
                onClick = { settings.chooseFixedAccent(index) }
            )
        }
        WelcomeAccent(
            label = stringResource(R.string.welcome_accent_sun_short),
            spokenName = stringResource(R.string.settings_day_accent_summary),
            chosen = prefs.dayAccent,
            fill = Brush.linearGradient(listOf(day, night)),
            onClick = { settings.setDayAccent(true) }
        )
    }
}

@Composable
private fun WelcomeAccent(label: String, spokenName: String, chosen: Boolean, fill: Brush, onClick: () -> Unit) {
    Column(
        Modifier
            .width(AccentLabelWidth)
            .clip(AlisioTokens.RowShape)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = spokenName }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(AlisioTokens.MinTouch)
                .clip(CircleShape)
                .selectedTile(chosen, CircleShape)
                .padding(6.dp)
                .clip(CircleShape)
                .background(fill)
        )
        Spacer(Modifier.height(4.dp))
        val textColor by animateColorAsState(
            targetValue = if (chosen) AlisioTokens.Text else AlisioTokens.TextSecondary,
            animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast<Color>() else snap(),
            label = "welcome-accent-label"
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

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

/** El punto de cada paso; se interpola con el desplazamiento continuo del carrusel. */
@Composable
private fun Dots(count: Int, current: Int, pageOffset: Float, accent: Color) {
    val activePos = current + pageOffset
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        repeat(count) { i ->
            val closeness = (1f - abs(activePos - i)).coerceIn(0f, 1f)
            val width = 6.dp + 14.dp * closeness
            val color = androidx.compose.ui.graphics.lerp(AlisioTokens.TextSecondary, accent, closeness)
            Box(
                Modifier
                    .size(width = width, height = 6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

private const val MAX_CHOICES = 4
