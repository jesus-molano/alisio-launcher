package dev.jesusmolano.alisio.feature.onboarding

import android.os.Process
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.settings.Access
import dev.jesusmolano.alisio.core.theme.SurfaceTone
import dev.jesusmolano.alisio.core.theme.WALLPAPER_ACCENT
import dev.jesusmolano.alisio.core.today.KNOWN_FOOD_DELIVERY_APPS
import dev.jesusmolano.alisio.core.today.foodDeliveryAppFor
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.settings.AccessItem
import dev.jesusmolano.alisio.feature.settings.KNOWN_ASSISTANTS
import dev.jesusmolano.alisio.feature.settings.PermissionRow
import dev.jesusmolano.alisio.feature.settings.SettingsAccess
import dev.jesusmolano.alisio.feature.settings.accentColorOf
import dev.jesusmolano.alisio.feature.settings.accentName
import dev.jesusmolano.alisio.feature.settings.row
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.TonalButton
import dev.jesusmolano.alisio.ui.components.rememberWallpaperAccent
import dev.jesusmolano.alisio.ui.components.stableSystemBars
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.cristalPlate
import dev.jesusmolano.alisio.ui.theme.nightAccentColor
import kotlinx.coroutines.launch

/** Los pasos de la bienvenida actualizados a Cristal Oscuro, panel Hoy y contexto de audio/IA. */
private enum class WelcomeStep { HELLO, STYLE, TODAY, SEARCH, MUSIC, ACCESS, HOME }

/**
 * La bienvenida en Cristal Oscuro: enseña la estética real del launcher, el panel Hoy, la guía
 * actual de gestos e IA, la música contextual, los permisos clave y el repaso final.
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
        if (pager.currentPage < steps.lastIndex) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
    }
    BackHandler(enabled = pager.currentPage > 0) {
        scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    WelcomeBackground(accent, modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(stableSystemBars())
                .padding(horizontal = AlisioTokens.Edge)
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.welcome_step, pager.currentPage + 1, steps.size),
                    style = MaterialTheme.typography.labelLarge,
                    // Texto pleno y no secundario: arriba pasa la mancha del acento y el gris no se leería.
                    color = AlisioTokens.Text,
                    modifier = Modifier.weight(1f)
                )
                if (step != WelcomeStep.HOME) {
                    TextAction(
                        stringResource(R.string.welcome_skip),
                        onClick = { scope.launch { pager.animateScrollToPage(WelcomeStep.HOME.ordinal) } },
                        plain = true
                    )
                }
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                StepPage(
                    step = steps[page],
                    prefs = prefs,
                    settings = settings,
                    access = access,
                    apps = visibleApps,
                    musicPackages = musicPackages,
                    accent = accent,
                    onWallpaper = onWallpaper,
                    onGoTo = { target -> scope.launch { pager.animateScrollToPage(target.ordinal) } }
                )
            }
            Dots(steps.size, pager.currentPage, accent)
            Spacer(Modifier.height(16.dp))
            when (step) {
                WelcomeStep.HOME -> {
                    PrimaryButton(
                        text =
                            stringResource(
                                if (access.homeRole) R.string.welcome_home_ready else R.string.welcome_make_home
                            ),
                        onClick = { onFinish(!access.homeRole) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!access.homeRole) {
                        TextAction(
                            stringResource(R.string.welcome_later),
                            onClick = { onFinish(false) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                else ->
                    PrimaryButton(
                        text =
                            stringResource(
                                if (step == WelcomeStep.HELLO) R.string.welcome_start else R.string.welcome_next
                            ),
                        onClick = ::next,
                        modifier = Modifier.fillMaxWidth()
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
    accent: Color,
    onWallpaper: () -> Unit,
    onGoTo: (WelcomeStep) -> Unit
) {
    val musicApps = remember(apps, musicPackages) { apps.filter { it.component.packageName in musicPackages } }
    val foodApps = remember(apps) { apps.filter { it.component.packageName in KNOWN_FOOD_DELIVERY_APPS } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        when (step) {
            WelcomeStep.HELLO -> {
                BigWord(stringResource(R.string.welcome_hello_big), accent)
                Spacer(Modifier.height(16.dp))
                WelcomeHeroPreview(accent)
            }

            WelcomeStep.TODAY -> WelcomeTodayPreview(accent)

            WelcomeStep.SEARCH -> WelcomeGesturesCard()

            WelcomeStep.MUSIC -> WelcomeMusicContextCard()

            WelcomeStep.HOME ->
                BigWord(
                    stringResource(
                        if (access.homeRole) R.string.welcome_home_big_ready else R.string.welcome_home_big
                    ),
                    accent
                )

            WelcomeStep.STYLE, WelcomeStep.ACCESS -> Unit
        }
        Spacer(Modifier.height(20.dp))
        val (title, body) = step.texts(access.homeRole)
        Text(
            stringResource(title),
            style = MaterialTheme.typography.headlineLarge,
            color = AlisioTokens.Text,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(10.dp))
        Text(stringResource(body), style = MaterialTheme.typography.bodyLarge, color = AlisioTokens.Text)
        Spacer(Modifier.height(16.dp))
        when (step) {
            WelcomeStep.STYLE -> {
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
                    icon = R.drawable.ic_wallpaper
                )
            }

            WelcomeStep.TODAY ->
                if (foodApps.isNotEmpty()) {
                    Text(
                        stringResource(R.string.welcome_today_food_title),
                        style = AlisioTokens.SectionLabel.copy(color = accent.copy(alpha = 0.92f)),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                    WelcomeCard {
                        ItemRow(
                            title = AnnotatedString(stringResource(R.string.settings_food_delivery_auto)),
                            leadingIcon = R.drawable.ic_place,
                            selected = prefs.foodDeliveryApp == null,
                            onClick = { settings.setFoodDeliveryApp(null) }
                        )
                        foodApps.forEach { app ->
                            WelcomeDivider()
                            ItemRow(
                                title = AnnotatedString(app.label),
                                icon = app.icon,
                                selected = app.component.packageName == prefs.foodDeliveryApp,
                                onClick = { settings.setFoodDeliveryApp(app.component.packageName) }
                            )
                        }
                    }
                }

            WelcomeStep.SEARCH -> {
                val assistants = apps.filter { it.component.packageName in KNOWN_ASSISTANTS }.take(MAX_CHOICES)
                if (assistants.isEmpty()) {
                    Text(
                        stringResource(R.string.welcome_assistant_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlisioTokens.TextSecondary
                    )
                } else {
                    WelcomeCard {
                        assistants.forEachIndexed { index, app ->
                            if (index > 0) WelcomeDivider()
                            ItemRow(
                                title = AnnotatedString(app.label),
                                icon = app.icon,
                                selected = app.component.packageName == prefs.assistantPackage,
                                onClick = { settings.setAssistant(app.component.packageName) }
                            )
                        }
                    }
                }
            }

            WelcomeStep.MUSIC ->
                if (musicApps.isEmpty()) {
                    Text(
                        stringResource(R.string.welcome_music_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlisioTokens.TextSecondary
                    )
                } else {
                    WelcomeCard {
                        musicApps.forEachIndexed { index, app ->
                            if (index > 0) WelcomeDivider()
                            ItemRow(
                                title = AnnotatedString(app.label),
                                icon = app.icon,
                                selected = app.component.packageName == prefs.musicApp,
                                onClick = { settings.setMusicApp(app.component.packageName) }
                            )
                        }
                    }
                }

            WelcomeStep.ACCESS -> AccessRows(prefs, settings, access)

            WelcomeStep.HOME -> Recap(prefs, apps, onGoTo)

            else -> Unit
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Tarjeta Cristal Oscuro para encuadrar guías o selectores en la bienvenida. */
@Composable
private fun WelcomeCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .cristalPlate(AlisioTokens.CardShape, AlisioTokens.Surface.copy(alpha = 0.72f)),
        content = content
    )
}

@Composable
private fun WelcomeDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.06f))
    )
}

/** Muestra visual en Cristal Oscuro del Inicio con reloj apilado, barra de música y buscador. */
@Composable
private fun WelcomeHeroPreview(accent: Color) {
    val description = stringResource(R.string.welcome_hero_preview_desc)
    val label = stringResource(R.string.welcome_hero_search_sample)
    WelcomeCard(Modifier.clearAndSetSemantics { contentDescription = description }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "22",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 36.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Light
                        ),
                        color = AlisioTokens.Text
                    )
                    Text(
                        "14",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 36.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Light
                        ),
                        color = AlisioTokens.Text.copy(alpha = 0.78f)
                    )
                }
                Row(
                    Modifier
                        .clip(AlisioTokens.CardShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        stringResource(R.string.welcome_hero_music_sample),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlisioTokens.Text
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(AlisioTokens.PillShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlisioTokens.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painterResource(R.drawable.ic_mic),
                    contentDescription = null,
                    tint = AlisioTokens.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Tarjeta de muestra del panel «Hoy»: Círculo cercano, playlists 2×2 y comida/agenda. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeTodayPreview(accent: Color) {
    val description = stringResource(R.string.welcome_today_preview_desc)
    WelcomeCard(Modifier.clearAndSetSemantics { contentDescription = description }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.welcome_today_card_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) {
                        Box(
                            Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_person),
                                contentDescription = null,
                                tint = AlisioTokens.Text,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PreviewPill(R.drawable.ic_music_note, stringResource(R.string.mood_afternoon_flow), accent)
                PreviewPill(R.drawable.ic_music_note, stringResource(R.string.mood_night_chill), accent)
                PreviewPill(R.drawable.ic_event, stringResource(R.string.today_agenda), AlisioTokens.TextSecondary)
                PreviewPill(R.drawable.ic_mic, stringResource(R.string.today_note_add), AlisioTokens.TextSecondary)
            }
        }
    }
}

@Composable
private fun PreviewPill(@DrawableRes icon: Int, text: String, tint: Color) {
    Row(
        Modifier
            .clip(AlisioTokens.PillShape)
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = AlisioTokens.Text)
    }
}

/** Mapa de gestos actuales de Alisio: deslizar arriba, derecha, pellizcar y dock. */
@Composable
private fun WelcomeGesturesCard() {
    WelcomeCard {
        GestureRow(R.drawable.ic_swipe_up, R.string.welcome_gesture_up, R.string.welcome_gesture_up_desc)
        WelcomeDivider()
        GestureRow(R.drawable.ic_arrow_forward, R.string.welcome_gesture_right, R.string.welcome_gesture_right_desc)
        WelcomeDivider()
        GestureRow(R.drawable.ic_pinch, R.string.welcome_gesture_pinch, R.string.welcome_gesture_pinch_desc)
        WelcomeDivider()
        GestureRow(R.drawable.ic_stacks, R.string.welcome_gesture_dock, R.string.welcome_gesture_dock_desc)
    }
}

@Composable
private fun GestureRow(@DrawableRes icon: Int, @StringRes title: Int, @StringRes subtitle: Int) {
    ItemRow(
        title = AnnotatedString(stringResource(title)),
        leadingIcon = icon,
        subtitle = stringResource(subtitle),
        readOnly = true,
        onClick = {}
    )
}

/** Tarjeta de contextos de música: auriculares y modo coche. */
@Composable
private fun WelcomeMusicContextCard() {
    WelcomeCard {
        GestureRow(
            R.drawable.ic_headphones,
            R.string.today_context_headphones_day,
            R.string.welcome_music_headphones_desc
        )
        WelcomeDivider()
        GestureRow(
            R.drawable.ic_car,
            R.string.today_context_car,
            R.string.welcome_music_car_desc
        )
    }
}

/** Una palabra muy grande pintada con el acento y otro color: lo primero que se ve del paso. */
@Composable
private fun BigWord(text: String, accent: Color) {
    val second = remember(accent) { AlisioTokens.Accents.firstOrNull { it != accent } ?: accent }
    // Alto de línea en em: al encoger la palabra, el renglón encoge con ella y no deja hueco encima.
    val style = AlisioTokens.Clock.copy(brush = Brush.linearGradient(listOf(accent, second)), lineHeight = 1.em)
    Text(
        text,
        style = style,
        maxLines = 1,
        autoSize =
            TextAutoSize.StepBased(
                minFontSize = style.fontSize * BIG_WORD_MIN_SCALE,
                maxFontSize = style.fontSize,
                stepSize = style.fontSize * BIG_WORD_STEP_SCALE
            ),
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
    )
}

/**
 * Lo elegido en la bienvenida dentro de una tarjeta Cristal Oscuro: tocar una fila vuelve a su
 * paso para ajustarla antes de acabar.
 */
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
    WelcomeCard {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.welcome_recap_accent)),
            leadingIcon = R.drawable.ic_palette,
            subtitle = stringResource(
                if (prefs.dayAccent) R.string.settings_day_accent_summary else accentName(prefs.accent)
            ),
            onClick = { onGoTo(WelcomeStep.STYLE) }
        )
        WelcomeDivider()
        ItemRow(
            title = AnnotatedString(stringResource(R.string.welcome_recap_assistant)),
            icon = assistant?.icon,
            leadingIcon = R.drawable.ic_search.takeIf { assistant == null },
            subtitle = assistant?.label ?: none,
            onClick = { onGoTo(WelcomeStep.SEARCH) }
        )
        WelcomeDivider()
        ItemRow(
            title = AnnotatedString(stringResource(R.string.welcome_recap_music)),
            icon = music?.icon,
            leadingIcon = R.drawable.ic_music_note.takeIf { music == null },
            subtitle = music?.label ?: none,
            onClick = { onGoTo(WelcomeStep.MUSIC) }
        )
        if (foodInstalled) {
            WelcomeDivider()
            ItemRow(
                title = AnnotatedString(stringResource(R.string.welcome_recap_food)),
                icon = foodApp?.icon,
                leadingIcon = R.drawable.ic_place.takeIf { foodApp == null },
                subtitle = foodApp?.label ?: stringResource(R.string.settings_food_delivery_auto),
                onClick = { onGoTo(WelcomeStep.TODAY) }
            )
        }
    }
}

/** El título y el texto de cada paso; el último cambia si Alisio ya es la app de inicio. */
private fun WelcomeStep.texts(isHome: Boolean): Pair<Int, Int> = when (this) {
    WelcomeStep.HELLO -> R.string.welcome_hello_title to R.string.welcome_hello_body

    WelcomeStep.STYLE -> R.string.welcome_style_title to R.string.welcome_style_body

    WelcomeStep.TODAY -> R.string.welcome_today_title to R.string.welcome_today_body

    WelcomeStep.SEARCH -> R.string.welcome_search_title to R.string.welcome_search_body

    WelcomeStep.MUSIC -> R.string.welcome_music_title to R.string.welcome_music_body

    WelcomeStep.ACCESS -> R.string.welcome_access_title to R.string.welcome_access_body

    WelcomeStep.HOME ->
        if (isHome) {
            R.string.welcome_home_ready_title to R.string.welcome_home_ready_body
        } else {
            R.string.welcome_home_title to R.string.welcome_home_body
        }
}

@Composable
private fun AccentChoices(prefs: Prefs, settings: AlisioSettings) {
    val wallpaper = rememberWallpaperAccent()
    val day = accentColorOf(prefs)
    val night = nightAccentColor(prefs.nightAccent, prefs.customNightAccent)
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WelcomeAccent(
            name = stringResource(R.string.accent_wallpaper),
            chosen = !prefs.dayAccent && prefs.accent == WALLPAPER_ACCENT,
            fill = SolidColor(wallpaper?.let(::Color) ?: AlisioTokens.Accents.first()),
            onClick = { settings.chooseFixedAccent(WALLPAPER_ACCENT) }
        )
        AlisioTokens.Accents.forEachIndexed { index, color ->
            WelcomeAccent(
                name = stringResource(accentName(index)),
                chosen = !prefs.dayAccent && prefs.accent == index,
                fill = SolidColor(color),
                onClick = { settings.chooseFixedAccent(index) }
            )
        }
        WelcomeAccent(
            name = stringResource(R.string.settings_day_accent_summary),
            chosen = prefs.dayAccent,
            fill = Brush.linearGradient(listOf(day, night)),
            onClick = { settings.setDayAccent(true) }
        )
    }
}

@Composable
private fun WelcomeAccent(name: String, chosen: Boolean, fill: Brush, onClick: () -> Unit) {
    Box(
        Modifier
            .size(AlisioTokens.MinTouch)
            .clip(CircleShape)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .then(if (chosen) Modifier.border(3.dp, AlisioTokens.Text, CircleShape) else Modifier)
            .padding(6.dp)
            .clip(CircleShape)
            .background(fill)
    )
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

/**
 * Permisos útiles para la experiencia actual: notificaciones, contactos (Círculo cercano),
 * calendario (Hoy + bajo la hora), ubicación y Bluetooth (coche y auriculares).
 */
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
    WelcomeCard {
        AccessItem(access, Access.NOTIFICATIONS, why = stringResource(R.string.welcome_access_notifications_why))
        WelcomeDivider()
        AccessItem(access, Access.CONTACTS, why = stringResource(R.string.welcome_access_contacts_why))
        glanceRows.forEach { row ->
            WelcomeDivider()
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
            if (on && missing) {
                PermissionRow(row.permissionRow, row.onAsk)
            }
        }
        WelcomeDivider()
        AccessItem(access, Access.BLUETOOTH, why = stringResource(R.string.welcome_access_bluetooth_why))
    }
}

/** El punto de cada paso; el actual, más ancho y del acento. */
@Composable
private fun Dots(count: Int, current: Int, accent: Color) {
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(width = if (i == current) 20.dp else 6.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(if (i == current) accent else AlisioTokens.TextSecondary)
            )
        }
    }
}

private const val MAX_CHOICES = 4
private const val BIG_WORD_MIN_SCALE = 0.4f
private const val BIG_WORD_STEP_SCALE = 0.05f
