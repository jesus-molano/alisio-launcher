package dev.jesusmolano.alisio

import android.Manifest
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.core.notify.unreadShown
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.theme.MotionStyle
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.AppMenuRequest
import dev.jesusmolano.alisio.feature.home.HomeScreen
import dev.jesusmolano.alisio.feature.home.MindfulPauseOverlay
import dev.jesusmolano.alisio.feature.home.SEARCH_FROM
import dev.jesusmolano.alisio.feature.home.StageLayer
import dev.jesusmolano.alisio.feature.home.StageThread
import dev.jesusmolano.alisio.feature.home.ZONES_FROM
import dev.jesusmolano.alisio.feature.home.rememberThreadStage
import dev.jesusmolano.alisio.feature.onboarding.WelcomeScreen
import dev.jesusmolano.alisio.feature.search.LocalNanoQuotaUntil
import dev.jesusmolano.alisio.feature.search.LocalOpenGeminiSettings
import dev.jesusmolano.alisio.feature.search.SearchScreen
import dev.jesusmolano.alisio.feature.settings.AccessibilityNotice
import dev.jesusmolano.alisio.feature.settings.BackupMissingSheet
import dev.jesusmolano.alisio.feature.settings.SettingsScreen
import dev.jesusmolano.alisio.feature.settings.ZoneSettings
import dev.jesusmolano.alisio.feature.today.TodayScreen
import dev.jesusmolano.alisio.feature.wallpaper.WallpaperFrameScreen
import dev.jesusmolano.alisio.feature.wallpaper.WallpaperFrameStep
import dev.jesusmolano.alisio.feature.zones.ZonesScreen
import dev.jesusmolano.alisio.ui.components.BackFollowLayer
import dev.jesusmolano.alisio.ui.components.FollowingBackHandler
import dev.jesusmolano.alisio.ui.components.LocalPickImage
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.components.UndoBar
import dev.jesusmolano.alisio.ui.components.blockInput
import dev.jesusmolano.alisio.ui.components.rememberBackFollow
import dev.jesusmolano.alisio.ui.components.rememberUndoState
import dev.jesusmolano.alisio.ui.components.stableSystemBars
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTheme
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.LocalCalm
import dev.jesusmolano.alisio.ui.theme.LocalHomeNightDim
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import kotlinx.coroutines.delay

/**
 * La composición raíz de [MainActivity]: el Inicio y, apiladas encima en este orden, Zonas, la barra,
 * los ajustes, el aviso de accesibilidad, la pausa y la barra de deshacer; o la bienvenida.
 */
@Composable
internal fun MainActivity.MainContent() {
    val settings = (application as AlisioApp).container.settings
    val loadedPrefs by settings.prefs.collectAsStateWithLifecycle()
    // Hasta leer las preferencias no se pinta nada: si no, saldrían un instante el acento y el
    // velo por defecto antes que los elegidos.
    val prefs = loadedPrefs ?: return
    // Primer fotograma con contenido: los anteriores van vacíos a la espera de las preferencias.
    LaunchedEffect(Unit) {
        withFrameNanos {}
        StartupTrace.mark("primer fotograma")
        reportFullyDrawn()
    }
    // La calma de la escena Noche (el aspecto de Escenas › Noche) vale fuera de los ajustes:
    // allí los colores se eligen mirándolos, y lo de debajo ya está oculto.
    val scene by homeViewModel.scene.collectAsStateWithLifecycle()
    val calm = scene?.kind == SceneKind.NIGHT && !layers.settingsOpen
    val nightLook = if (calm) prefs.nightLook() else null
    val accent =
        rememberActivityAccent((application as AlisioApp).container, prefs, nightLook?.softAccent == true)
    // En todo Alisio, no solo en el Inicio: si volviera al abrir la barra, Zonas o los ajustes,
    // aparecería y se iría arriba en cada apertura. Las pantallas miden su margen con
    // *IgnoringVisibility, así que oculta no suben hasta la cámara. Sale un momento al
    // deslizar desde arriba.
    val hideBar = prefs.hideStatusBar
    LaunchedEffect(hideBar) { applyStatusBar(hideBar) }
    AlisioTheme(
        accent = accent.color,
        instantAccent = accent.instant,
        font = prefs.font,
        iconShape = prefs.iconShape,
        iconScale = prefs.iconScale,
        surfaceTone = prefs.surfaceTone,
        surfaceTint = prefs.surfaceTint,
        motion = prefs.motion,
        haptics = prefs.haptics,
        lineTint = prefs.lineTint,
        lineCustom = prefs.lineCustom,
        lineWidth = prefs.lineWidth
    ) {
        // Una sola barra de deshacer para toda la actividad: la usan el Inicio, Zonas y los ajustes.
        val undo = rememberUndoState()
        val nanoQuotaUntil by (application as AlisioApp).container.gemini.quotaUntil
            .collectAsStateWithLifecycle()
        // «Atenuar el Inicio» entra y sale con el fundido del acento (Screen Sereno, DISENO §2.7: un
        // muelle pasaría un instante de largo); sin animaciones del sistema, de golpe. Aquí y no en
        // el Inicio: la miniatura de los ajustes, encima del Inicio, completa lo que este lleve.
        val homeNightDim =
            animateFloatAsState(
                targetValue = nightLook?.dim ?: 0f,
                animationSpec =
                    if (LocalAnimationsOn.current) AlisioMotion.screen(MotionStyle.SERENE) else snap(),
                label = "nightDim"
            )
        val readHomeNightDim = remember(homeNightDim) { { homeNightDim.value } }
        // Las placas del Inicio y de su miniatura en los ajustes, con la opacidad y la densidad elegidas.
        CompositionLocalProvider(
            LocalUndo provides undo,
            LocalPickImage provides pickers::pickImage,
            LocalHomePlate provides AlisioTokens.homePlate(prefs.plateOpacity, prefs.plateDensity),
            LocalCalm provides nightLook,
            LocalHomeNightDim provides readHomeNightDim,
            LocalNanoQuotaUntil provides nanoQuotaUntil,
            LocalOpenGeminiSettings provides layers.openGeminiSettings
        ) {
            // Atrás cierra lo que haya encima del Inicio; en el Inicio no hace nada.
            val container = (application as AlisioApp).container
            val accessibilityEnabled by container.globalActions.enabled.collectAsStateWithLifecycle()
            val pauseRequest by container.appPause.request.collectAsStateWithLifecycle()
            // El gesto mueve con el dedo la capa que va a cerrar (docs/IDEAS.md §2.2).
            val back = rememberBackFollow()
            // «Ver la bienvenida otra vez» se pulsa con los ajustes abiertos: se cierran para que
            // al acabarla se vuelva al Inicio y Atrás no cierre capas que no se ven.
            LaunchedEffect(prefs.welcomeDone) {
                if (!prefs.welcomeDone) {
                    layers.settingsOpen = false
                    layers.navigateSettings(SettingsDestination.COVER)
                    layers.searchOpen = false
                    layers.todayOpen = false
                    layers.zonesOpen = false
                }
            }
            FollowingBackHandler(
                back,
                // De arriba abajo: el aviso de accesibilidad, los ajustes, la barra y, debajo de
                // todos, Zonas. De una subpágina de los ajustes se vuelve a su portada: la capa es
                // la propia subpágina.
                layer = {
                    when {
                        // La bienvenida lleva su propio Atrás, de paso en paso.
                        !prefs.welcomeDone -> null

                        pauseRequest != null -> Layer.PAUSE

                        layers.accessibilityNoticeOpen -> Layer.NOTICE

                        layers.settingsOpen && layers.settingsPage != SettingsDestination.COVER ->
                            layers.settingsPage

                        layers.settingsOpen -> Layer.SETTINGS

                        layers.searchOpen -> Layer.SEARCH

                        layers.zonesOpen -> Layer.ZONES

                        layers.todayOpen -> Layer.TODAY

                        else -> null
                    }
                },
                onBack = { layer ->
                    when (layer) {
                        Layer.PAUSE -> container.appPause.dismiss()

                        Layer.NOTICE -> layers.accessibilityNoticeOpen = false

                        is SettingsDestination -> layers.backSettings()

                        Layer.SETTINGS -> layers.settingsOpen = false

                        Layer.SEARCH -> layers.closeSearch()

                        Layer.TODAY -> layers.todayOpen = false

                        Layer.ZONES -> layers.zonesOpen = false

                        // Lleva su propio Atrás, porque también sale sobre la bienvenida.
                        Layer.WALLPAPER -> Unit
                    }
                }
            )
            val stateHolder = rememberSaveableStateHolder()
            LaunchedEffect(layers.todayOpen) {
                if (!layers.todayOpen) {
                    delay(AlisioMotion.standardMs().toLong() + 120L)
                    stateHolder.removeState("today")
                }
            }
            LaunchedEffect(layers.zonesOpen) {
                if (!layers.zonesOpen) {
                    delay(AlisioMotion.standardMs().toLong() + 120L)
                    stateHolder.removeState("zones")
                }
            }
            var shownSearchSession by remember { mutableIntStateOf(layers.searchSession) }
            if (layers.searchOpen) shownSearchSession = layers.searchSession

            // App cuyo Interior piden la barra o Zonas; lo abre el Inicio, que es quien tiene esa hoja.
            var menuRequest by remember { mutableStateOf<AppMenuRequest?>(null) }
            // La bienvenida sale una vez, también a quien ya tenía Alisio de inicio, y vuelve desde
            // los ajustes. Acabarla cuenta como el «Ahora no» de antes.
            val welcomeEnter = AlisioMotion.screenEnter()
            val welcomeExit = AlisioMotion.screenExit()
            val framing by wallpaperViewModel.state.collectAsStateWithLifecycle()
            AnimatedContent(
                targetState = prefs.welcomeDone,
                // Lo tapado por el encuadre tampoco existe para TalkBack, ni antes de abrirse la foto.
                modifier = if (framing != null) Modifier.blockInput() else Modifier,
                transitionSpec = { welcomeEnter togetherWith welcomeExit },
                label = "welcome-root"
            ) { welcomeDone ->
                if (welcomeDone) {
                    Box(Modifier.fillMaxSize()) {
                        val stage = rememberThreadStage()
                        // Lo que se ha tirado de la búsqueda hacia abajo para cerrarla: la línea baja con el dedo.
                        val searchPull = remember { mutableStateOf<() -> Float>({ 0f }) }
                        // Lo que se pone encima sin usar la línea del Inicio.
                        val covered =
                            layers.settingsOpen || pauseRequest != null || layers.accessibilityNoticeOpen
                        HomeScreen(
                            menuRequest = menuRequest,
                            onMenuRequestTaken = { menuRequest = null },
                            viewModel = homeViewModel,
                            zones = zonesViewModel,
                            onOpenZones = { layers.zonesOpen = true },
                            homePresses = layers.homePresses,
                            stage = stage,
                            covered = covered,
                            beside = layers.todayOpen && !layers.zonesOpen && !layers.searchOpen && !covered,
                            // Con algo encima, Trazo y el contenido de Inicio se retiran.
                            searchOpen =
                                layers.searchOpen ||
                                    layers.settingsOpen ||
                                    layers.zonesOpen ||
                                    layers.todayOpen ||
                                    pauseRequest != null ||
                                    layers.accessibilityNoticeOpen,
                            prefs = prefs,
                            onOpenSettings = { layers.openSettings() },
                            onOpenToday = { layers.todayOpen = true },
                            onGrantUsage = this@MainContent::openUsageAccess,
                            onGrantHomeRole = if (isDefaultHome) null else ({ permissions.requestHomeRole() }),
                            // Sin el servicio activado no hay orden que dar: el gesto que la tenga
                            // asignada ni se escucha (HomeScreen, con gestureOptionsFor).
                            onLockScreen =
                                if (accessibilityEnabled) {
                                    { if (!container.globalActions.lockScreen()) onGestureIgnored() }
                                } else {
                                    null
                                },
                            onShowNotifications =
                                if (accessibilityEnabled) {
                                    { if (!container.globalActions.showNotifications()) onGestureIgnored() }
                                } else {
                                    null
                                },
                            onOpenSearch = {
                                layers.searchStartVoice = false
                                layers.searchSession++
                                layers.searchOpen = true
                            },
                            onOpenVoiceSearch = {
                                layers.searchStartVoice = true
                                layers.searchSession++
                                layers.searchOpen = true
                            },
                            onOpenSceneSettings = { layers.openSettings(SettingsDestination.SCENES) },
                            recentsGuardActive = accessibilityEnabled,
                            onEnableRecentsGuard = {
                                if (accessibilityEnabled || container.globalActions.stalled()) {
                                    openAccessibilitySettings()
                                } else {
                                    layers.accessibilityNoticeOpen = true
                                }
                            }
                        )
                        // La pausa y el aviso no llevan fondo propio que tape el Inicio mientras entran.
                        AnimatedVisibility(
                            visible = !layers.settingsOpen &&
                                (pauseRequest != null || layers.accessibilityNoticeOpen),
                            enter = fadeIn(AlisioMotion.standard()),
                            exit = fadeOut(AlisioMotion.exit())
                        ) {
                            Box(Modifier.fillMaxSize().background(AlisioTokens.ZonesVeil))
                        }
                        LaunchedEffect(layers.todayOpen) { if (layers.todayOpen) back.forget(Layer.TODAY) }
                        LaunchedEffect(layers.zonesOpen) { if (layers.zonesOpen) back.forget(Layer.ZONES) }
                        LaunchedEffect(layers.searchOpen) { if (layers.searchOpen) back.forget(Layer.SEARCH) }
                        // Con la búsqueda o Zonas encima, Hoy se va a su lado y vuelve al cerrarlas.
                        StageLayer(
                            track = stage.today,
                            open = layers.todayOpen && !layers.zonesOpen && !layers.searchOpen,
                            covered = covered,
                            spec = { AlisioMotion.pan() },
                            held = { back.progressOf(Layer.TODAY) },
                            place = { translationX = (stage.today.shown - 1f) * size.width }
                        ) {
                            Box {
                                stateHolder.SaveableStateProvider("today") {
                                    CompositionLocalProvider(
                                        LocalHomePlate provides AlisioTokens.zonesPlate()
                                    ) {
                                        TodayScreen(
                                            stage = stage,
                                            viewModel = homeViewModel,
                                            prefs = prefs,
                                            onClose = { layers.todayOpen = false },
                                            onOpenSettings = { layers.openSettings(SettingsDestination.TODAY) },
                                            onAskMicrophone = permissions::askMicrophone,
                                            onAskContacts = permissions::askContacts,
                                            onAskCalendar = {
                                                permissions.askGlancePermission(Manifest.permission.READ_CALENDAR)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        StageLayer(
                            track = stage.zones,
                            open = layers.zonesOpen,
                            covered = covered,
                            spec = { AlisioMotion.line() },
                            held = { back.progressOf(Layer.ZONES) },
                            gone = ZONES_FROM
                        ) {
                            Box {
                                // Los mismos avisos que el dock (HomeScreen): Zonas marca las mismas apps,
                                // y de noche los quita igual si así se eligió.
                                val unread by homeViewModel.unread.collectAsStateWithLifecycle()
                                val dotsOn = prefs.unreadDots && nightLook?.hideDots != true
                                val zonesUnread =
                                    remember(unread, dotsOn, prefs.unreadMuted) {
                                        if (dotsOn) unreadShown(unread, prefs.unreadMuted) else emptyMap()
                                    }
                                stateHolder.SaveableStateProvider("zones") {
                                    ZonesScreen(
                                        stage = stage,
                                        viewModel = zonesViewModel,
                                        prefs = prefs,
                                        onClose = { layers.zonesOpen = false },
                                        // Zonas sigue debajo: atrás desde los ajustes vuelve a ella.
                                        onOpenSettings = { layers.openSettings() },
                                        onAppMenu = { menuRequest = AppMenuRequest(it.key.toString()) },
                                        onMoveApp = {
                                            menuRequest = AppMenuRequest(it.key.toString(), toZone = true)
                                        },
                                        hiddenIslands = if (calm) nightHidden(prefs) else emptySet(),
                                        unread = zonesUnread,
                                        onOpenSearch = {
                                            layers.zonesOpen = false
                                            layers.searchStartVoice = false
                                            layers.searchSession++
                                            layers.searchOpen = true
                                        }
                                    )
                                }
                            }
                        }
                        // One UI no anima el gesto atrás en apps de terceros (§9): la barra trae su animación.
                        StageLayer(
                            track = stage.search,
                            open = layers.searchOpen,
                            covered = covered && !layers.searchOpen,
                            spec = { AlisioMotion.screen() },
                            held = { maxOf(back.progressOf(Layer.SEARCH), searchPull.value()) },
                            gone = SEARCH_FROM
                        ) {
                            key(shownSearchSession) {
                                Box {
                                    SearchScreen(
                                        stage = stage,
                                        pulled = searchPull,
                                        viewModel = searchViewModel,
                                        onAskContacts = permissions::askContacts,
                                        onAskMicrophone = permissions::askMicrophone,
                                        onClose = { layers.closeSearch() },
                                        startVoice = layers.searchStartVoice,
                                        active = layers.searchOpen,
                                        onAppMenu = { menuRequest = AppMenuRequest(it.key.toString()) },
                                        onRecentAppMenu = {
                                            menuRequest = AppMenuRequest(it.key.toString(), fromRecents = true)
                                        },
                                        prefs = prefs,
                                        onOpenSettings = { page, focus ->
                                            layers.closeSearch()
                                            layers.openSettings(page, focus)
                                        },
                                        onOpenZones = {
                                            layers.closeSearch()
                                            layers.zonesOpen = true
                                        },
                                        onOpenToday = {
                                            layers.closeSearch()
                                            layers.todayOpen = true
                                        }
                                    )
                                }
                            }
                        }
                        StageThread(stage)
                        AnimatedVisibility(
                            visible = layers.settingsOpen,
                            enter = AlisioMotion.screenEnter(),
                            exit = AlisioMotion.screenExit()
                        ) {
                            val contacts = (application as AlisioApp).container.contacts
                            val access = settingsAccess(accessibilityEnabled) { layers.accessibilityNoticeOpen = true }
                            val zonesState by zonesViewModel.state.collectAsStateWithLifecycle()
                            BackFollowLayer(back, Layer.SETTINGS) {
                                SettingsScreen(
                                    page = layers.settingsPage,
                                    back = back,
                                    onNavigate = layers::navigateSettings,
                                    onOpenGemini = { section ->
                                        layers.followSettings(SettingsDestination.GEMINI)
                                        // Arriba del panel no hay nada que resaltar: se abre sin más.
                                        if (section != GeminiSection.TOP) layers.settingsFocus = section.group
                                    },
                                    onOpenFocus = layers::followSettingFocus,
                                    onBack = layers::backSettings,
                                    focus = layers.settingsFocus,
                                    trail = layers.settingsTrail,
                                    returning = layers.settingsReturning,
                                    onClose = { layers.settingsOpen = false },
                                    home = homeViewModel,
                                    zones =
                                        ZoneSettings(
                                            islands = zonesState?.zones.orEmpty().filter { it.id is ZoneId.Custom },
                                            onOpen = {
                                                layers.settingsOpen = false
                                                layers.zonesOpen = true
                                            },
                                            editor = zonesViewModel
                                        ),
                                    prefs = prefs,
                                    settings = settings,
                                    access = access,
                                    wallpaper = pickers.wallpaperActions,
                                    contacts = contacts,
                                    gemini = container.gemini,
                                    onWallpaper = pickers::pickWallpaper,
                                    backup = pickers.backupActions
                                )
                            }
                        }
                        var shownPauseRequest by remember { mutableStateOf(pauseRequest) }
                        if (pauseRequest != null) shownPauseRequest = pauseRequest
                        AnimatedVisibility(
                            visible = pauseRequest != null,
                            enter = AlisioMotion.screenEnter(),
                            exit = AlisioMotion.screenExit()
                        ) {
                            shownPauseRequest?.let { request ->
                                BackFollowLayer(back, Layer.PAUSE) {
                                    MindfulPauseOverlay(request, exiting = pauseRequest == null)
                                }
                            }
                        }
                        AnimatedVisibility(
                            visible = layers.accessibilityNoticeOpen,
                            enter = AlisioMotion.screenEnter(),
                            exit = AlisioMotion.screenExit()
                        ) {
                            BackFollowLayer(back, Layer.NOTICE) {
                                AccessibilityNotice(
                                    onContinue = this@MainContent::openAccessibilitySettings,
                                    onDismiss = { layers.accessibilityNoticeOpen = false }
                                )
                            }
                        }
                        val roleLostMessage = stringResource(R.string.home_role_lost)
                        val roleBack = stringResource(R.string.home_role_back)
                        LaunchedEffect(homeRoleLost) {
                            if (homeRoleLost) {
                                homeRoleLost = false
                                undo.show(roleLostMessage, roleBack) { permissions.requestHomeRole() }
                            }
                        }
                        val roleDeclinedMessage = stringResource(R.string.home_role_declined)
                        val roleRetry = stringResource(R.string.home_role_retry)
                        LaunchedEffect(permissions.homeRoleDeclined) {
                            if (permissions.homeRoleDeclined) {
                                permissions.homeRoleDeclined = false
                                undo.show(roleDeclinedMessage, roleRetry) { permissions.requestHomeRole() }
                            }
                        }
                        LaunchedEffect(pendingUndo) {
                            pendingUndo?.let { (message, action) ->
                                pendingUndo = null
                                undo.show(message, action)
                            }
                        }
                        LaunchedEffect(pendingNotice) {
                            pendingNotice?.let { message ->
                                pendingNotice = null
                                undo.inform(message)
                            }
                        }
                        val loadedMessage = stringResource(R.string.backup_loaded)
                        RetainedSheet(value = backupMissing) { result, visible, onHidden ->
                            BackupMissingSheet(
                                missing = result.missing,
                                onUndo = {
                                    backupMissing = null
                                    result.undo()
                                },
                                // Con la hoja cerrada, la barra ya se ve: sus segundos empiezan ahora.
                                onDismiss = {
                                    backupMissing = null
                                    pendingUndo = loadedMessage to result.undo
                                },
                                visible = visible,
                                onHidden = onHidden
                            )
                        }
                        // Encima de todo y sobre el propio recorrido del hilo: se integra sin duplicarlo.
                        UndoBar(
                            undo,
                            Modifier
                                .align(Alignment.BottomCenter)
                                .windowInsetsPadding(
                                    stableSystemBars().only(WindowInsetsSides.Bottom).union(WindowInsets.ime)
                                ),
                            thread = stage.undo
                        )
                    }
                } else {
                    val apps by homeViewModel.apps.collectAsStateWithLifecycle()
                    val musicPackages = remember { homeViewModel.musicPackages() }
                    // Pinta su propio fondo opaco: la ventana deja ver el fondo de pantalla.
                    WelcomeScreen(
                        prefs = prefs,
                        settings = settings,
                        access = settingsAccess(accessibilityEnabled) {},
                        apps = apps.orEmpty(),
                        musicPackages = musicPackages,
                        onWallpaper = pickers::pickWallpaper,
                        // Se guarda: si no, la bienvenida volvería cada vez que el sistema recrea la
                        // actividad.
                        onFinish = { askHomeRole ->
                            settings.finishWelcome()
                            if (askHomeRole) permissions.requestHomeRole()
                        }
                    )
                }
            }
            AnimatedVisibility(
                visible = framing != null,
                enter = AlisioMotion.screenEnter(),
                exit = AlisioMotion.screenExit()
            ) {
                // Dentro de la capa: al acabar de cerrarse se suelta la foto, que son decenas de MB.
                var shown by remember { mutableStateOf(framing) }
                framing?.let { shown = it }
                BackFollowLayer(back, Layer.WALLPAPER) {
                    shown?.let { WallpaperFrameScreen(it, prefs, wallpaperViewModel) }
                }
                // Mientras se pone ya no hay vuelta atrás: el gesto no mueve ni cierra nada.
                val busy = framing?.step == WallpaperFrameStep.SETTING
                FollowingBackHandler(
                    back,
                    enabled = framing != null,
                    layer = { Layer.WALLPAPER.takeUnless { busy } },
                    onBack = { if (it != null) wallpaperViewModel.close() }
                )
            }
        }
    }
}

/** Las islas que la escena Noche oculta en Zonas; lo que no se puede ocultar lo descarta Zonas. */
private fun nightHidden(prefs: Prefs): Set<ZoneId> = prefs.nightHiddenZones.mapNotNullTo(HashSet(), ZoneId::parse)
