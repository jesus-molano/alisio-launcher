package dev.jesusmolano.alisio

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.SystemClock
import android.provider.Settings
import android.view.Choreographer
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.backup.BackupProblem
import dev.jesusmolano.alisio.core.backup.backupFileName
import dev.jesusmolano.alisio.core.icons.CustomIcon
import dev.jesusmolano.alisio.core.lock.LockAction
import dev.jesusmolano.alisio.core.notify.unreadShown
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.settings.settingDestination
import dev.jesusmolano.alisio.core.theme.MotionStyle
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.data.backup.BackupFailed
import dev.jesusmolano.alisio.data.backup.BackupLoaded
import dev.jesusmolano.alisio.data.lock.AppLock
import dev.jesusmolano.alisio.data.lock.UnlockRequest
import dev.jesusmolano.alisio.data.pause.PendingLaunch
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.data.usage.AppToday
import dev.jesusmolano.alisio.feature.home.AppMenuRequest
import dev.jesusmolano.alisio.feature.home.HomeScreen
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.SystemCancel
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.feature.onboarding.WelcomeScreen
import dev.jesusmolano.alisio.feature.pause.PauseScreen
import dev.jesusmolano.alisio.feature.search.LocalNanoQuotaUntil
import dev.jesusmolano.alisio.feature.search.LocalOpenGeminiSettings
import dev.jesusmolano.alisio.feature.search.SearchScreen
import dev.jesusmolano.alisio.feature.search.SearchViewModel
import dev.jesusmolano.alisio.feature.settings.AccessibilityNotice
import dev.jesusmolano.alisio.feature.settings.BackupActions
import dev.jesusmolano.alisio.feature.settings.BackupMissingSheet
import dev.jesusmolano.alisio.feature.settings.BackupResult
import dev.jesusmolano.alisio.feature.settings.SettingsAccess
import dev.jesusmolano.alisio.feature.settings.SettingsScreen
import dev.jesusmolano.alisio.feature.settings.WallpaperActions
import dev.jesusmolano.alisio.feature.settings.ZoneSettings
import dev.jesusmolano.alisio.feature.zones.ZonesScreen
import dev.jesusmolano.alisio.feature.zones.ZonesViewModel
import dev.jesusmolano.alisio.ui.components.BackFollowLayer
import dev.jesusmolano.alisio.ui.components.FollowingBackHandler
import dev.jesusmolano.alisio.ui.components.ImageTarget
import dev.jesusmolano.alisio.ui.components.LocalPickImage
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.UndoBar
import dev.jesusmolano.alisio.ui.components.canReadWallpaperImage
import dev.jesusmolano.alisio.ui.components.rememberBackFollow
import dev.jesusmolano.alisio.ui.components.rememberUndoState
import dev.jesusmolano.alisio.ui.components.wallpaperImageAccessIntent
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTheme
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.LocalCalm
import dev.jesusmolano.alisio.ui.theme.LocalHomeNightDim
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import java.time.LocalDate
import kotlinx.coroutines.launch

// Menos que lo que tarda nadie en responder a un diálogo de permisos.
private const val NO_DIALOG_MILLIS = 350L

private const val BACKUP_MIME = "application/json"
private const val STATE_SETTINGS_OPEN = "settings_open"
private const val STATE_SETTINGS_PAGE = "settings_page"
private const val STATE_IMAGE_TARGET = "image_target"

/** Las capas que tapan el Inicio y se cierran con atrás; una subpágina de los ajustes es la suya. */
private enum class Layer { PAUSE, NOTICE, SETTINGS, SEARCH, ZONES }

class MainActivity : ComponentActivity() {
    private val homeViewModel: HomeViewModel by viewModels {
        HomeViewModel.factory((application as AlisioApp).container)
    }
    private val searchViewModel: SearchViewModel by viewModels {
        SearchViewModel.factory((application as AlisioApp).container, applicationContext)
    }
    private val zonesViewModel: ZonesViewModel by viewModels {
        ZonesViewModel.factory((application as AlisioApp).container)
    }

    private var isDefaultHome by mutableStateOf(false)

    // El sistema le ha quitado a Alisio el papel de inicio mientras estaba fuera: se avisa una vez.
    private var homeRoleLost by mutableStateOf(false)
    private var searchOpen by mutableStateOf(false)
    private var homePresses by mutableIntStateOf(0)

    // Sube en cada apertura de la barra: así empieza siempre de cero, aunque se reabra antes de que
    // termine su animación de salida y su contenido siga montado.
    private var searchSession by mutableIntStateOf(0)

    // La placa de lo copiado de Ahora abre la barra con lo copiado y, si se tocó un chip, su tarea.
    // Se fijan en cada apertura: abrir la barra de otra forma las vuelve a poner a cero.
    private var searchFromClip by mutableStateOf(false)
    private var searchClipTask by mutableStateOf<GeminiTask?>(null)
    private var contactsAskedAt = 0L
    private var contactsRequestPending = false
    private var bluetoothAskedAt = 0L
    private var bluetoothRequestPending = false
    private var settingsOpen by mutableStateOf(false)

    // La página de los ajustes que se enseña. Vive aquí para que el gesto atrás vuelva de una
    // subpágina a la portada y para que la barra abra una sección concreta.
    private var settingsPage by mutableStateOf(SettingsDestination.COVER)

    // La opción o el grupo del registro (core/settings/SettingOption.kt) que la página lleva a la vista
    // y resalta al entrar: desde un resultado de la barra, un enlace al panel de Gemini o un requisito.
    // El camino de vuelta guarda las páginas de las que se salió por un enlace o por un requisito:
    // Atrás vuelve a la última, no a la portada. `settingsReturning` dice si la página actual se
    // alcanzó volviendo, para que SettingsScreen la deje donde estaba.
    private var settingsFocus by mutableStateOf<String?>(null)
    private var settingsTrail by mutableStateOf(emptyList<SettingsDestination>())
    private var settingsReturning by mutableStateOf(false)
    private var zonesOpen by mutableStateOf(false)
    private var accessibilityNoticeOpen by mutableStateOf(false)

    // Se sale a una pantalla del sistema a conceder algo: al volver, los ajustes (o Zonas, si se salió
    // desde el Interior de una app) deben seguir abiertos para ver el resultado donde se tocó.
    private var leavingForSystemSettings = false

    // Se pidió ser el inicio y el diálogo del sistema se cerró sin darlo: se avisa con «Reintentar».
    private var homeRoleDeclined by mutableStateOf(false)

    // Concedido, onResume lo recoge (onHomeRoleGranted). Rechazado, onResume no avisa, porque solo
    // avisa cuando antes se era el inicio: el aviso sale de aquí.
    private val requestHomeRole =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (!holdsHomeRole()) homeRoleDeclined = true
        }

    private val requestContacts =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            contactsRequestPending = false
            val contacts = (application as AlisioApp).container.contacts
            contacts.onPermissionChanged()
            // Denegado para siempre, el sistema responde al instante y sin diálogo: el único camino
            // que queda es la ficha de la app, y se abre para que el botón no parezca roto.
            val answeredWithoutDialog = SystemClock.uptimeMillis() - contactsAskedAt < NO_DIALOG_MILLIS
            if (!contacts.granted.value && answeredWithoutDialog) openAppDetails()
        }

    private val requestBluetooth =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            bluetoothRequestPending = false
            val bluetooth = (application as AlisioApp).container.bluetoothAudio
            bluetooth.onPermissionChanged()
            // Como en los contactos: denegado para siempre no hay diálogo, y se abre la ficha de la app.
            val answeredWithoutDialog = SystemClock.uptimeMillis() - bluetoothAskedAt < NO_DIALOG_MILLIS
            if (!bluetooth.granted.value && answeredWithoutDialog) openAppDetails()
        }

    // Calendario y ubicación aproximada, para la línea bajo la hora. Como en los contactos: denegado
    // para siempre no hay diálogo, y se abre la ficha de la app para que el botón no parezca roto.
    private var glanceAskedAt = 0L
    private var glanceRequestPending = false
    private val requestGlancePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            glanceRequestPending = false
            (application as AlisioApp).container.glance.refresh()
            val answeredWithoutDialog = SystemClock.uptimeMillis() - glanceAskedAt < NO_DIALOG_MILLIS
            if (!granted && answeredWithoutDialog) openAppDetails()
        }

    // Los permisos de las reglas de Ahora que se piden al encender su interruptor (ubicación, registro
    // de llamadas). Basta con que se conceda uno de los pedidos: la ubicación se pide precisa y
    // aproximada a la vez, y el sistema deja elegir. Lo de después se pierde si la actividad se rehace
    // con el diálogo abierto: el interruptor queda apagado y otro toque lo vuelve a pedir.
    private var nowAskedAt = 0L
    private var nowRequestPending = false
    private var onNowGranted: (() -> Unit)? = null
    private val requestNowPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            nowRequestPending = false
            val container = (application as AlisioApp).container
            container.places.onPermissionChanged()
            container.callLog.onPermissionChanged()
            container.glance.refresh()
            val then = onNowGranted
            onNowGranted = null
            // Lo que ya estaba concedido cuenta: negar el paso a precisa no apaga lo que va con la aproximada.
            if (result.keys.any { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
                then?.invoke()
            } else if (SystemClock.uptimeMillis() - nowAskedAt < NO_DIALOG_MILLIS) {
                // Denegado para siempre: sin diálogo, solo queda la ficha de la app.
                openAppDetails()
            }
        }

    // A quién va la imagen pedida al selector de fotos. Se guarda con el estado de la actividad: si se
    // rehace con el selector abierto, el resultado llega a la instancia nueva y esta sabe qué hacer.
    private var imageTarget: ImageTarget? = null

    // Lo que quien la pidió hace después (cerrar su hoja); solo existe en la instancia que la pidió.
    private var onImagePicked: (() -> Unit)? = null
    private val pickImageRequest =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            // Si el selector salió a media pantalla no hubo onStop que gastara la marca: se gasta aquí.
            leavingForSystemSettings = false
            val target = imageTarget
            val then = onImagePicked
            imageTarget = null
            onImagePicked = null
            if (uri != null && target != null) lifecycleScope.launch { onImageChosen(target, uri, then) }
        }

    /**
     * Lo que la actividad enseña en su barra de deshacer cuando la acción no la hizo una pantalla
     * (al volver de un selector del sistema): la barra vive en la composición, no aquí.
     */
    private var pendingUndo by mutableStateOf<Pair<String, () -> Unit>?>(null)

    // Lo mismo sin nada que deshacer: un aviso de la actividad que sale en la misma píldora.
    private var pendingNotice by mutableStateOf<String?>(null)

    // Las apps que faltan tras cargar una copia, con cómo deshacerla.
    private var backupMissing by mutableStateOf<BackupResult?>(null)

    // Los dos permisos de las órdenes de la barra se dan en pantallas del sistema: se miran al volver.
    private var writeSettingsGranted by mutableStateOf(false)
    private var wallpaperImageGranted by mutableStateOf(false)
    private var dndGranted by mutableStateOf(false)

    /**
     * La carpeta de los fondos que rotan, con el selector de carpetas del sistema. Se guarda su
     * permiso para siempre y se pone la primera imagen en el acto, para ver el resultado al volver.
     */
    private val pickWallpaperFolder =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            leavingForSystemSettings = false
            val container = (application as AlisioApp).container
            if (uri == null || !container.wallpaperRotation.keepAccess(uri)) return@registerForActivityResult
            container.settings.setWallpaperFolder(uri.toString())
            val chosen = container.settings.prefs.value?.copy(
                wallpaperFolder = uri.toString(),
                wallpaperRotation = true
            )
            // Fuera del ámbito de la actividad: poner el fondo la rehace, y eso no debe cortarlo.
            if (chosen !=
                null
            ) {
                container.launchDetached { container.wallpaperRotation.rotateIfDue(chosen, force = true) }
            }
        }

    private val wallpaperActions by lazy {
        WallpaperActions(
            rotation = (application as AlisioApp).container.wallpaperRotation,
            pickFolder = {
                leavingForSystemSettings = true
                try {
                    pickWallpaperFolder.launch(null)
                } catch (_: ActivityNotFoundException) {
                    leavingForSystemSettings = false
                    Toast.makeText(this, R.string.backup_no_picker, Toast.LENGTH_SHORT).show()
                }
            },
            next = {
                val container = (application as AlisioApp).container
                container.settings.prefs.value?.let { prefs ->
                    container.launchDetached { container.wallpaperRotation.rotateIfDue(prefs, force = true) }
                }
            }
        )
    }

    // Cada selector de la copia atiende su resultado aquí mismo, sin depender de quien lo abrió: si
    // la actividad se rehace con el selector abierto, el archivo elegido llega a la instancia nueva.
    private val createBackupFile =
        registerForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME)) { uri ->
            // Como con el selector de fotos: si no hubo onStop que gastara la marca, se gasta aquí.
            leavingForSystemSettings = false
            if (uri != null) lifecycleScope.launch { saveBackup(uri) }
        }
    private val openBackupFile =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            leavingForSystemSettings = false
            if (uri != null) loadBackup(uri)
        }

    /**
     * Guardar y cargar la configuración con el selector de documentos del sistema: sin permisos, el
     * sistema da acceso al archivo elegido y a nada más. Los ajustes siguen abiertos al volver.
     *
     * Con el candado de ocultas (E11), las dos piden la huella antes de elegir el archivo: guardar
     * escribe la lista de ocultas en un archivo (como verla) y cargar una copia donde una app no
     * estaba oculta la vuelve a mostrar (como mostrarla).
     */
    private val backupActions =
        BackupActions(
            save = {
                (application as AlisioApp).container.appLock.guard(LockAction.SEE_HIDDEN_LIST, null, null) {
                    pickBackupFile { createBackupFile.launch(backupFileName(LocalDate.now())) }
                    true
                }
            },
            load = {
                (application as AlisioApp).container.appLock.guard(LockAction.UNHIDE_APP, null, null) {
                    pickBackupFile {
                        openBackupFile.launch(arrayOf(BACKUP_MIME, "text/plain", "application/octet-stream"))
                    }
                    true
                }
            }
        )

    /** Lanza el selector de documentos con [launch]. */
    private fun pickBackupFile(launch: () -> Unit) {
        leavingForSystemSettings = true
        try {
            launch()
        } catch (_: ActivityNotFoundException) {
            leavingForSystemSettings = false
            Toast.makeText(this, R.string.backup_no_picker, Toast.LENGTH_SHORT).show()
        }
    }

    private suspend fun saveBackup(uri: Uri) {
        val saved = (application as AlisioApp).container.backup.export(uri)
        val message = if (saved) R.string.backup_saved else R.string.backup_save_failed
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    /**
     * Carga la copia en el ámbito de la aplicación: rehacer la actividad a mitad dejaría la
     * configuración a medias. Si faltan apps, su hoja sale antes que la barra de deshacer, que solo
     * aparece al cerrarla: abierta, la hoja la taparía y sus segundos correrían sin verse.
     */
    private fun loadBackup(uri: Uri) {
        val container = (application as AlisioApp).container
        container.launchDetached {
            val loaded =
                when (val outcome = container.backup.import(uri)) {
                    is BackupLoaded -> outcome

                    is BackupFailed -> {
                        val message =
                            when (outcome.problem) {
                                BackupProblem.UNREADABLE -> R.string.backup_load_unreadable
                                BackupProblem.NOT_BACKUP -> R.string.backup_load_failed
                                BackupProblem.NEWER_VERSION -> R.string.backup_load_newer
                                BackupProblem.NOT_APPLIED -> R.string.backup_load_not_applied
                            }
                        Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
                        return@launchDetached
                    }
                }
            val result = BackupResult(loaded.missing) { container.launchDetached { loaded.undo() } }
            if (result.missing.isEmpty()) {
                pendingUndo = getString(R.string.backup_loaded) to result.undo
            } else {
                backupMissing = result
            }
        }
    }

    /**
     * Guarda la imagen elegida en el selector de fotos y la pone en [target], con su «Deshacer».
     * [then] es lo que hace después quien la pidió, si sigue ahí.
     */
    private suspend fun onImageChosen(target: ImageTarget, uri: Uri, then: (() -> Unit)?) {
        val container = (application as AlisioApp).container
        val image = container.customImages.import(uri)
        if (image == null) {
            Toast.makeText(this, R.string.icon_image_failed, Toast.LENGTH_SHORT).show()
            return
        }
        pendingUndo =
            when (target) {
                is ImageTarget.App -> {
                    val label =
                        container.appsRepository.apps.value
                            ?.firstOrNull { it.key.toString() == target.key }
                            ?.label
                            .orEmpty()
                    getString(R.string.undo_icon_changed, label) to
                        container.appCustom.setIcon(target.key, CustomIcon.Image(image))
                }

                is ImageTarget.Stack ->
                    getString(R.string.undo_stack_image) to container.homeConfig.setStackImage(target.position, image)
            }
        then?.invoke()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val transparent = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = transparent, navigationBarStyle = transparent)
        super.onCreate(savedInstanceState)
        // Con las preferencias ya leídas, se oculta antes del primer fotograma: sin esto la barra se
        // ve un instante en cada arranque y cada vez que Android rehace la actividad.
        if ((application as AlisioApp).container.settings.prefs.value?.hideStatusBar == true) applyStatusBar(true)
        // Poner un fondo nuevo cambia los colores del sistema y Android rehace la actividad: los
        // ajustes abiertos (desde «Pasar al siguiente» o al elegir la carpeta) siguen donde estaban.
        savedInstanceState?.let { saved ->
            settingsOpen = saved.getBoolean(STATE_SETTINGS_OPEN)
            settingsPage =
                SettingsDestination.entries.firstOrNull { it.id == saved.getString(STATE_SETTINGS_PAGE) }
                    ?: SettingsDestination.COVER
            imageTarget = ImageTarget.decode(saved.getString(STATE_IMAGE_TARGET))
        }
        isDefaultHome = holdsHomeRole()
        StartupTrace.mark("actividad creada")
        // El candado pide la huella con el diálogo del sistema, que necesita una actividad a la vista.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                (application as AlisioApp).container.appLock.request.collect { it?.let(::authenticate) }
            }
        }

        setContent {
            val settings = (application as AlisioApp).container.settings
            val loadedPrefs by settings.prefs.collectAsStateWithLifecycle()
            // Hasta leer las preferencias no se pinta nada: si no, saldrían un instante el acento y el
            // velo por defecto antes que los elegidos.
            val prefs = loadedPrefs ?: return@setContent
            // Primer fotograma con contenido: los anteriores van vacíos a la espera de las preferencias.
            LaunchedEffect(Unit) {
                withFrameNanos {}
                StartupTrace.mark("primer fotograma")
                reportFullyDrawn()
            }
            // La calma de la escena Noche (el aspecto de Escenas › Noche) vale fuera de los ajustes:
            // allí los colores se eligen mirándolos, y lo de debajo ya está oculto.
            val scene by homeViewModel.scene.collectAsStateWithLifecycle()
            val calm = scene?.kind == SceneKind.NIGHT && !settingsOpen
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
                haptics = prefs.haptics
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
                    LocalPickImage provides ::pickImage,
                    LocalHomePlate provides AlisioTokens.homePlate(prefs.plateOpacity, prefs.plateDensity),
                    LocalCalm provides nightLook,
                    LocalHomeNightDim provides readHomeNightDim,
                    LocalNanoQuotaUntil provides nanoQuotaUntil,
                    LocalOpenGeminiSettings provides openGeminiSettings
                ) {
                    // Atrás cierra lo que haya encima del Inicio; en el Inicio no hace nada.
                    val container = (application as AlisioApp).container
                    val pendingPause by container.launchPause.pending.collectAsStateWithLifecycle()
                    val accessibilityEnabled by container.globalActions.enabled.collectAsStateWithLifecycle()
                    // El gesto mueve con el dedo la capa que va a cerrar (docs/IDEAS.md §2.2).
                    val back = rememberBackFollow()
                    // «Ver la bienvenida otra vez» se pulsa con los ajustes abiertos: se cierran para que
                    // al acabarla se vuelva al Inicio y Atrás no cierre capas que no se ven.
                    LaunchedEffect(prefs.welcomeDone) {
                        if (!prefs.welcomeDone) {
                            settingsOpen = false
                            navigateSettings(SettingsDestination.COVER)
                            searchOpen = false
                            zonesOpen = false
                        }
                    }
                    FollowingBackHandler(
                        back,
                        // De arriba abajo: la pausa, el aviso de accesibilidad, los ajustes, la barra y,
                        // debajo de todos, Zonas. De una subpágina de los ajustes se vuelve a su
                        // portada: la capa es la propia subpágina.
                        layer = {
                            when {
                                // La bienvenida lleva su propio Atrás, de paso en paso.
                                !prefs.welcomeDone -> null

                                pendingPause != null -> Layer.PAUSE

                                accessibilityNoticeOpen -> Layer.NOTICE

                                settingsOpen && settingsPage != SettingsDestination.COVER -> settingsPage

                                settingsOpen -> Layer.SETTINGS

                                searchOpen -> Layer.SEARCH

                                zonesOpen -> Layer.ZONES

                                else -> null
                            }
                        },
                        onBack = { layer ->
                            when (layer) {
                                Layer.PAUSE -> container.launchPause.cancel()
                                Layer.NOTICE -> accessibilityNoticeOpen = false
                                is SettingsDestination -> backSettings()
                                Layer.SETTINGS -> settingsOpen = false
                                Layer.SEARCH -> searchOpen = false
                                Layer.ZONES -> zonesOpen = false
                            }
                        }
                    )
                    // App cuyo Interior piden la barra o Zonas; lo abre el Inicio, que es quien tiene esa hoja.
                    var menuRequest by remember { mutableStateOf<AppMenuRequest?>(null) }
                    // La bienvenida sale una vez, también a quien ya tenía Alisio de inicio, y vuelve desde
                    // los ajustes. Acabarla cuenta como el «Ahora no» de antes.
                    if (prefs.welcomeDone) {
                        Box(Modifier.fillMaxSize()) {
                            HomeScreen(
                                menuRequest = menuRequest,
                                onMenuRequestTaken = { menuRequest = null },
                                viewModel = homeViewModel,
                                zones = zonesViewModel,
                                onOpenZones = { zonesOpen = true },
                                homePresses = homePresses,
                                // Con algo encima, Trazo se retira.
                                searchOpen = searchOpen || settingsOpen || zonesOpen || pendingPause != null,
                                prefs = prefs,
                                onOpenSettings = { openSettings() },
                                onGrantUsage = ::openUsageAccess,
                                onGrantHomeRole = if (isDefaultHome) null else ({ requestHomeRole() }),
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
                                    searchFromClip = false
                                    searchClipTask = null
                                    searchSession++
                                    searchOpen = true
                                },
                                onOpenClip = { task ->
                                    searchFromClip = true
                                    searchClipTask = task
                                    searchSession++
                                    searchOpen = true
                                },
                                onOpenSceneSettings = { openSettings(SettingsDestination.SCENES) }
                            )
                            // Zonas va debajo de la barra y de los ajustes, que pueden abrirse el uno al otro.
                            // Con los ajustes encima se retira (sin cerrarse: atrás vuelve a ella), porque
                            // la miniatura de los ajustes es transparente y dejaba ver las islas a través.
                            AnimatedVisibility(
                                visible = zonesOpen && !settingsOpen,
                                enter = AlisioMotion.screenEnter(),
                                exit = AlisioMotion.screenExit()
                            ) {
                                BackFollowLayer(back, Layer.ZONES) {
                                    // Los mismos avisos que el dock (HomeScreen): Zonas marca las mismas apps,
                                    // y de noche los quita igual si así se eligió.
                                    val unread by homeViewModel.unread.collectAsStateWithLifecycle()
                                    val dotsOn = prefs.unreadDots && nightLook?.hideDots != true
                                    val zonesUnread =
                                        remember(unread, dotsOn, prefs.unreadMuted) {
                                            if (dotsOn) unreadShown(unread, prefs.unreadMuted) else emptyMap()
                                        }
                                    ZonesScreen(
                                        viewModel = zonesViewModel,
                                        prefs = prefs,
                                        onClose = { zonesOpen = false },
                                        // Zonas sigue debajo: atrás desde los ajustes vuelve a ella.
                                        onOpenSettings = { openSettings() },
                                        onAppMenu = { menuRequest = AppMenuRequest(it.key.toString()) },
                                        onMoveApp = { menuRequest = AppMenuRequest(it.key.toString(), toZone = true) },
                                        hiddenIslands = if (calm) nightHidden(prefs) else emptySet(),
                                        unread = zonesUnread
                                    )
                                }
                            }
                            // One UI no anima el gesto atrás en apps de terceros (§9): la barra trae su animación.
                            AnimatedVisibility(
                                visible = searchOpen,
                                enter = AlisioMotion.screenEnter(),
                                exit = AlisioMotion.screenExit()
                            ) {
                                key(searchSession) {
                                    BackFollowLayer(back, Layer.SEARCH) {
                                        SearchScreen(
                                            viewModel = searchViewModel,
                                            onAskContacts = ::askContacts,
                                            onClose = { searchOpen = false },
                                            onAppMenu = { menuRequest = AppMenuRequest(it.key.toString()) },
                                            onRecentAppMenu = {
                                                menuRequest = AppMenuRequest(it.key.toString(), fromRecents = true)
                                            },
                                            prefs = prefs,
                                            fromClip = searchFromClip,
                                            clipTask = searchClipTask,
                                            onOpenSettings = { page, focus ->
                                                searchOpen = false
                                                openSettings(page, focus)
                                            },
                                            onOpenZones = {
                                                searchOpen = false
                                                zonesOpen = true
                                            }
                                        )
                                    }
                                }
                            }
                            AnimatedVisibility(
                                visible = settingsOpen,
                                enter = AlisioMotion.screenEnter(),
                                exit = AlisioMotion.screenExit()
                            ) {
                                val contacts = (application as AlisioApp).container.contacts
                                val access = settingsAccess(accessibilityEnabled) { accessibilityNoticeOpen = true }
                                val zonesState by zonesViewModel.state.collectAsStateWithLifecycle()
                                BackFollowLayer(back, Layer.SETTINGS) {
                                    SettingsScreen(
                                        page = settingsPage,
                                        back = back,
                                        onNavigate = ::navigateSettings,
                                        onOpenGemini = { section ->
                                            followSettings(SettingsDestination.GEMINI)
                                            // Arriba del panel no hay nada que resaltar: se abre sin más.
                                            if (section != GeminiSection.TOP) settingsFocus = section.group
                                        },
                                        onOpenFocus = ::followSettingFocus,
                                        onBack = ::backSettings,
                                        focus = settingsFocus,
                                        trail = settingsTrail,
                                        returning = settingsReturning,
                                        onClose = { settingsOpen = false },
                                        home = homeViewModel,
                                        zones =
                                            ZoneSettings(
                                                islands = zonesState?.zones.orEmpty().filter { it.id is ZoneId.Custom },
                                                onOpen = {
                                                    settingsOpen = false
                                                    zonesOpen = true
                                                },
                                                editor = zonesViewModel
                                            ),
                                        prefs = prefs,
                                        settings = settings,
                                        access = access,
                                        wallpaper = wallpaperActions,
                                        contacts = contacts,
                                        gemini = container.gemini,
                                        onWallpaper = ::openWallpaperPicker,
                                        onPreviewPause = { container.launchPause.preview(it, prefs.pauseSeconds) },
                                        backup = backupActions
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = accessibilityNoticeOpen,
                                enter = AlisioMotion.screenEnter(),
                                exit = AlisioMotion.screenExit()
                            ) {
                                BackFollowLayer(back, Layer.NOTICE) {
                                    AccessibilityNotice(
                                        onContinue = ::openAccessibilitySettings,
                                        onDismiss = { accessibilityNoticeOpen = false }
                                    )
                                }
                            }
                            // La pausa va encima de todo: una app se abre desde el Inicio, la barra o Zonas.
                            // Se guarda la última para que su salida animada siga teniendo qué pintar.
                            var shownPause by remember { mutableStateOf<PendingLaunch?>(null) }
                            LaunchedEffect(pendingPause) { pendingPause?.let { shownPause = it } }
                            AnimatedVisibility(
                                visible = pendingPause != null,
                                // Entra como las demás pantallas que tapan el Inicio: subiendo
                                // AlisioMotion.enterRise (12 dp en Sereno, 24 en Expresivo).
                                enter = AlisioMotion.screenEnter(),
                                exit = AlisioMotion.screenExit()
                            ) {
                                (pendingPause ?: shownPause)?.let { pause ->
                                    // Lo de hoy según el sistema; sin acceso a uso, o apagado, no hay línea.
                                    val today by produceState<AppToday?>(null, pause, prefs.pauseStats) {
                                        value =
                                            if (prefs.pauseStats) {
                                                container.usageAccess.todayVisits(
                                                    pause.packageName
                                                )
                                            } else {
                                                null
                                            }
                                    }
                                    // Sin acceso a uso no llega nada: guardarle el sitio dejaría un hueco fijo.
                                    val usageGranted by homeViewModel.usageGranted.collectAsStateWithLifecycle()
                                    BackFollowLayer(back, Layer.PAUSE) {
                                        PauseScreen(
                                            launch = pause,
                                            today = today,
                                            statsExpected = prefs.pauseStats && usageGranted,
                                            ring = prefs.pauseRing,
                                            onOpen = {
                                                if (!container.launchPause.confirm()) {
                                                    undo.inform(getString(R.string.app_launch_failed, pause.label))
                                                }
                                            },
                                            onCancel = container.launchPause::cancel
                                        )
                                    }
                                }
                            }
                            val roleLostMessage = stringResource(R.string.home_role_lost)
                            val roleBack = stringResource(R.string.home_role_back)
                            LaunchedEffect(homeRoleLost) {
                                if (homeRoleLost) {
                                    homeRoleLost = false
                                    undo.show(roleLostMessage, roleBack) { requestHomeRole() }
                                }
                            }
                            val roleDeclinedMessage = stringResource(R.string.home_role_declined)
                            val roleRetry = stringResource(R.string.home_role_retry)
                            LaunchedEffect(homeRoleDeclined) {
                                if (homeRoleDeclined) {
                                    homeRoleDeclined = false
                                    undo.show(roleDeclinedMessage, roleRetry) { requestHomeRole() }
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
                            backupMissing?.let { result ->
                                val loadedMessage = stringResource(R.string.backup_loaded)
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
                                    }
                                )
                            }
                            // Encima de todo y en el sitio de la píldora: junto al pulgar, sin tapar el dock.
                            UndoBar(
                                undo,
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .imePadding()
                                    .padding(bottom = 16.dp)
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
                            onWallpaper = ::openWallpaperPicker,
                            // Se guarda: si no, la bienvenida volvería cada vez que el sistema recrea la
                            // actividad.
                            onFinish = { askHomeRole ->
                                settings.finishWelcome()
                                if (askHomeRole) requestHomeRole()
                            }
                        )
                    }
                }
            }
        }
    }

    /**
     * Los permisos y accesos de Alisio, con qué pedir cada uno: lo usan los ajustes y la bienvenida.
     *
     * @param onAccessibilityNotice abre el aviso que se lee antes de activar el servicio de accesibilidad.
     */
    @Composable
    private fun settingsAccess(accessibilityEnabled: Boolean, onAccessibilityNotice: () -> Unit): SettingsAccess {
        val container = (application as AlisioApp).container
        val contactsGranted by container.contacts.granted.collectAsStateWithLifecycle()
        val bluetoothGranted by container.bluetoothAudio.granted.collectAsStateWithLifecycle()
        val bluetoothConnected by container.bluetoothAudio.connected.collectAsStateWithLifecycle()
        val notificationsGranted by container.notificationAccess.granted.collectAsStateWithLifecycle()
        val usageGranted by homeViewModel.usageGranted.collectAsStateWithLifecycle()
        val calendarGranted by container.glance.calendarGranted.collectAsStateWithLifecycle()
        val locationGranted by container.glance.locationGranted.collectAsStateWithLifecycle()
        val placeGranted by container.places.granted.collectAsStateWithLifecycle()
        val preciseGranted by container.places.precise.collectAsStateWithLifecycle()
        val callLogGranted by container.callLog.granted.collectAsStateWithLifecycle()
        return SettingsAccess(
            homeRole = isDefaultHome,
            onHomeRole = { if (isDefaultHome) openHomeSettings() else requestHomeRole() },
            contacts = contactsGranted,
            onContacts = { if (contactsGranted) openAppDetails() else askContacts() },
            calendar = calendarGranted,
            onCalendar = {
                if (calendarGranted) openAppDetails() else askGlancePermission(Manifest.permission.READ_CALENDAR)
            },
            location = locationGranted,
            onLocation = {
                if (locationGranted) {
                    openAppDetails()
                } else {
                    askGlancePermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            bluetooth = bluetoothGranted,
            bluetoothDevice = bluetoothConnected?.name,
            onBluetooth = { if (bluetoothGranted) openAppDetails() else askBluetooth() },
            notifications = notificationsGranted,
            onNotifications = ::openNotificationAccess,
            usage = usageGranted,
            onUsage = ::openUsageAccess,
            accessibility = accessibilityEnabled,
            // Activado, el aviso ya se leyó: se va directo a donde se desactiva.
            onAccessibility = {
                val stalled = container.globalActions.stalled()
                if (accessibilityEnabled || stalled) openAccessibilitySettings() else onAccessibilityNotice()
            },
            writeSettings = writeSettingsGranted,
            onWriteSettings = { openSystemScreen(container.phoneControls.writeSettingsIntent()) },
            doNotDisturb = dndGranted,
            onDoNotDisturb = { openSystemScreen(container.phoneControls.dndAccessIntent()) },
            wallpaperImage = wallpaperImageGranted,
            onWallpaperImage = { openSystemScreen(wallpaperImageAccessIntent(this)) },
            placeLocation = placeGranted,
            preciseLocation = preciseGranted,
            onPlaceLocation = { onGranted ->
                askNowPermissions(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    onGranted
                )
            },
            callLog = callLogGranted,
            onCallLog = { onGranted -> askNowPermissions(arrayOf(Manifest.permission.READ_CALL_LOG), onGranted) },
            onAppDetails = ::openAppDetails
        )
    }

    override fun onResume() {
        super.onResume()
        TouchTrace.returned("onResume")
        val workStart = SystemClock.uptimeMillis()
        homeViewModel.refreshNow()
        // El permiso de contactos también se puede cambiar desde los ajustes del sistema.
        (application as AlisioApp).container.contacts.onPermissionChanged()
        (application as AlisioApp).container.bluetoothAudio.onPermissionChanged()
        // El acceso a notificaciones se concede en los ajustes del sistema: al volver ya puede estar.
        (application as AlisioApp).container.notificationAccess.refresh()
        (application as AlisioApp).container.mediaSessions.refresh()
        // Lo que está en curso, por si «En curso» se encendió o algo empezó mientras Alisio no se veía.
        (application as AlisioApp).container.notificationAccess.refreshLive()
        // El último mensaje sin contestar, solo con «Respuestas rápidas» encendido (las respuestas de la
        // app o de Android; las de Gemini van aparte, abajo). Mientras se ve Alisio, un mensaje nuevo también.
        (application as AlisioApp).container.notificationAccess.messagesWatched = true
        (application as AlisioApp).container.notificationAccess.refreshMessages()
        // Lo mismo con el acceso a uso.
        (application as AlisioApp).container.usageAccess.refresh()
        // Y con el servicio de accesibilidad, que se activa y se desactiva en los ajustes del sistema.
        (application as AlisioApp).container.globalActions.refresh()
        // La línea bajo la hora: calendario, uso de hoy, alarma y, si ha caducado, el tiempo.
        (application as AlisioApp).container.glance.refresh()
        val container = (application as AlisioApp).container
        // Una mirada barata a AICore (no baja nada) solo si el Inicio va a pedir algo a Nano.
        if (container.settings.prefs.value?.usesNanoOnHome() == true) container.gemini.refresh()
        // Respuestas de Gemini sin toque, solo con «Al volver al Inicio» encendido (decisión D1): en
        // primer plano, una vez por mensaje (ReplySuggester guarda lo validado) y cediendo ante la barra.
        if (container.settings.prefs.value?.quickRepliesNanoAuto() == true) {
            val access = container.notificationAccess
            container.replySuggester.autoSuggest(access.message.value) { access.messagesWatched }
        }
        writeSettingsGranted = container.phoneControls.canWriteSettings()
        dndGranted = container.phoneControls.dndGranted()
        wallpaperImageGranted = canReadWallpaperImage()
        val holdsRole = holdsHomeRole()
        if (holdsRole && !isDefaultHome) homeViewModel.onHomeRoleGranted()
        // One UI puede dar el papel de inicio a otra app (al instalar un launcher, tras una
        // actualización): se ofrece recuperarlo en el sitio, sin ir a buscarlo a los ajustes.
        if (!holdsRole && isDefaultHome) homeRoleLost = true
        isDefaultHome = holdsRole
        TouchTrace.mark("trabajo de onResume", took = SystemClock.uptimeMillis() - workStart)
        // El primer fotograma tras volver: hasta él, un toque no tiene qué tocar.
        Choreographer.getInstance().postFrameCallback { TouchTrace.mark("primer fotograma tras volver") }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) TouchTrace.touched()
        // Compose entrega el cancelar como un soltar: el Inicio necesita saber que fue el sistema.
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) SystemCancel.mark(event.eventTime)
        return super.dispatchTouchEvent(event)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_SETTINGS_OPEN, settingsOpen)
        outState.putString(STATE_SETTINGS_PAGE, settingsPage.id)
        outState.putString(STATE_IMAGE_TARGET, imageTarget?.encode())
    }

    override fun onStart() {
        super.onStart()
        // La batería, la alarma y el calendario solo se escuchan con el Inicio a la vista (§5).
        (application as AlisioApp).container.glance.start()
        homeViewModel.onHomeStarted()
    }

    override fun onStop() {
        super.onStop()
        (application as AlisioApp).container.glance.stop()
        // Fuera de Alisio no se lee ningún mensaje al llegar: solo al volver (onResume).
        (application as AlisioApp).container.notificationAccess.messagesWatched = false
        // Una sugerencia de respuestas a medias se cancela: AICore no atiende en segundo plano.
        (application as AlisioApp).container.replySuggester.cancel()
        // Al volver, la placa de Ahora espera invisible al cálculo nuevo de onResume (refreshNow).
        homeViewModel.onHomeStopped()
        // El orden de Zonas por lotes, igual: para con lo ya leído.
        zonesViewModel.onStopped()
        // El diálogo de la huella (o la pantalla del PIN) también para el Inicio: esa parada no cierra
        // la barra ni los ajustes, no cancela la pausa y no vuelve a bloquear. Si lo hiciera, lo que
        // pidió la huella se perdería justo al autenticarse (B2).
        if ((application as AlisioApp).container.appLock.ignoresStop) return
        // Fuera de eso, dejar de verse el Inicio vuelve a bloquear las apps ocultas.
        (application as AlisioApp).container.appLock.onHomeStopped()
        // Al volver de otra app el Inicio aparece limpio, sin la barra, Zonas ni los ajustes a medias.
        searchOpen = false
        accessibilityNoticeOpen = false
        // Una pausa a medias no espera a la vuelta: abrir la app más tarde sería una sorpresa.
        (application as AlisioApp).container.launchPause.cancel()
        if (!leavingForSystemSettings) {
            settingsOpen = false
            zonesOpen = false
        }
        // Vale para una sola salida: si después se va a otra app, el Inicio vuelve limpio.
        leavingForSystemSettings = false
        // Los fondos que rotan cambian una vez al día al salir del Inicio, sin trabajo de fondo. Al
        // volver no: poner un fondo cambia los colores del sistema y Android rehace la actividad, y
        // eso cerraría la barra o un Trazo recién empezados. En el ámbito de la aplicación, para que
        // la parada no corte el fondo a medio poner.
        val container = (application as AlisioApp).container
        container.settings.prefs.value?.let { prefs ->
            if (prefs.wallpaperRotation) container.launchDetached { container.wallpaperRotation.rotateIfDue(prefs) }
        }
    }

    /** Pulsar «inicio» estando ya en Alisio llega aquí: se cierran la barra y las hojas. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            // Desde otra app llega también onResume, que es quien marca la vuelta.
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) TouchTrace.returned("inicio")
            searchOpen = false
            settingsOpen = false
            zonesOpen = false
            accessibilityNoticeOpen = false
            (application as AlisioApp).container.launchPause.cancel()
            homePresses++
            // Pulsar «inicio» es volver al Inicio: la escena se decide ahora, nunca con él a la vista.
            homeViewModel.refreshScene()
        }
    }

    /**
     * El diálogo del sistema para el candado de las apps ocultas: huella fuerte o PIN, sin botón de
     * cancelar propio (el PIN ya es la alternativa). Cancelarlo no abre nada; acertar hace lo que
     * esperaba ([UnlockRequest.onUnlocked]), que pasa después por la pausa si la app la lleva.
     */
    private fun authenticate(request: UnlockRequest) {
        val lock = (application as AlisioApp).container.appLock
        lock.startAuthentication(request)
        val prompt =
            BiometricPrompt.Builder(this)
                .setTitle(getString(R.string.hidden_lock_title))
                .setSubtitle(getString(R.string.hidden_lock_subtitle))
                .setAllowedAuthenticators(AppLock.AUTHENTICATORS)
                .build()
        val callback =
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    lock.authenticated(request)
                    // El fallo va a la píldora de Alisio, como cualquier app que no se abre (DISENO §4.8).
                    // La petición solo lleva el nombre, no la app: por eso sin «Ficha».
                    if (!request.onUnlocked()) {
                        request.label?.let { pendingNotice = getString(R.string.app_launch_failed, it) }
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    lock.authenticationFailed()
                    // Si el diálogo se cerró porque se salió del Inicio (botón de inicio, apagar la
                    // pantalla), la parada se ignoró mientras estaba abierto: se bloquea ahora.
                    if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) lock.onHomeStopped()
                    val message =
                        when (errorCode) {
                            BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,
                            BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> null

                            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
                            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT -> R.string.hidden_lock_lockout

                            else -> R.string.settings_hidden_lock_unavailable
                        }
                    message?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show() }
                }
            }
        prompt.authenticate(CancellationSignal(), mainExecutor, callback)
    }

    /** Las islas que la escena Noche oculta en Zonas; lo que no se puede ocultar lo descarta Zonas. */
    private fun nightHidden(prefs: Prefs): Set<ZoneId> = prefs.nightHiddenZones.mapNotNullTo(HashSet(), ZoneId::parse)

    /**
     * «Ajustes de Gemini» desde un fallo de Nano (barra, nota del Inicio o Zonas): cierra la barra, que
     * tapa los ajustes, y abre la página de Gemini. Zonas sigue debajo: al cerrar los ajustes se ve.
     */
    private val openGeminiSettings: () -> Unit = {
        searchOpen = false
        openSettings(SettingsDestination.GEMINI)
    }

    /**
     * Abre los ajustes de Alisio en su portada o, desde un resultado de la barra, en una sección y,
     * si el resultado es una opción o un grupo ([focus]), con él a la vista y resaltado.
     */
    private fun openSettings(page: SettingsDestination = SettingsDestination.COVER, focus: String? = null) {
        navigateSettings(page)
        settingsFocus = focus
        settingsOpen = true
    }

    /** Cambia de página de los ajustes sin enlace de por medio: Atrás vuelve a la portada. */
    private fun navigateSettings(page: SettingsDestination) {
        settingsPage = page
        settingsFocus = null
        settingsTrail = emptyList()
        settingsReturning = false
    }

    /**
     * Sigue un enlace o un requisito: la página actual entra en el camino de vuelta. Si [page] ya
     * estaba en él, se corta ahí para no dar vueltas en círculo.
     */
    private fun followSettings(page: SettingsDestination) {
        val trail = settingsTrail + settingsPage
        settingsTrail = trail.indexOf(page).let { if (it >= 0) trail.take(it) else trail }
        settingsPage = page
        settingsFocus = null
        settingsReturning = false
    }

    /**
     * Sigue un enlace a una opción o a un grupo del registro: abre su página como [followSettings] y
     * la deja a la vista y resaltada. Un id que no está en el registro no hace nada.
     */
    private fun followSettingFocus(focus: String) {
        val page = settingDestination(focus) ?: return
        followSettings(page)
        settingsFocus = focus
    }

    /** Atrás desde una subpágina: a la última página del camino de vuelta o, sin camino, a la portada. */
    private fun backSettings() {
        val to = settingsTrail.lastOrNull() ?: SettingsDestination.COVER
        settingsFocus = null
        settingsTrail = settingsTrail.dropLast(1)
        settingsPage = to
        settingsReturning = true
    }

    /**
     * El selector de fondo de pantalla del sistema. No pide permisos: el fondo lo pone la app que el
     * usuario elija ahí. Al volver, los ajustes siguen abiertos y la miniatura ya enseña el fondo nuevo.
     */
    private fun openWallpaperPicker() {
        leavingForSystemSettings = true
        // El selector existe siempre: si ninguna app pone fondos, es él quien lo dice.
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null))
    }

    /**
     * El selector de fotos del sistema, solo imágenes. No pide permisos: el sistema da acceso a la
     * elegida y nada más. Al volver siguen abiertos los ajustes o Zonas, como al volver de los ajustes
     * del sistema.
     */
    private fun pickImage(target: ImageTarget, onPicked: () -> Unit) {
        imageTarget = target
        onImagePicked = onPicked
        leavingForSystemSettings = true
        try {
            pickImageRequest.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            leavingForSystemSettings = false
            imageTarget = null
            onImagePicked = null
            Toast.makeText(this, R.string.icon_image_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /** Leer la agenda y, si se concede, llamar sin pasar por el marcador. Se piden juntos. */
    private fun askContacts() {
        // Un segundo toque con la petición en curso la cancelaría con un resultado vacío al instante,
        // que se confundiría con un permiso denegado para siempre.
        if (contactsRequestPending) return
        contactsRequestPending = true
        contactsAskedAt = SystemClock.uptimeMillis()
        requestContacts.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE))
    }

    /** Dispositivos cercanos: solo para saber qué audio Bluetooth está conectado (regla de Ahora). */
    private fun askBluetooth() {
        // Igual que en [askContacts]: un segundo toque no debe parecer un «denegado para siempre».
        if (bluetoothRequestPending) return
        bluetoothRequestPending = true
        bluetoothAskedAt = SystemClock.uptimeMillis()
        requestBluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }

    /** Calendario o ubicación aproximada, uno cada vez: cada uno lo pide su pieza de la línea. */
    private fun askGlancePermission(permission: String) {
        // Igual que en [askContacts]: un segundo toque no debe parecer un «denegado para siempre».
        if (glanceRequestPending) return
        glanceRequestPending = true
        glanceAskedAt = SystemClock.uptimeMillis()
        requestGlancePermission.launch(permission)
    }

    /**
     * Pide [permissions] para una regla de Ahora y, si después hay alguno concedido, hace [onGranted]
     * (encender su interruptor). Solo se salta el diálogo si ya están todos: con la aproximada
     * concedida para el tiempo, pedir también la precisa deja al sistema ofrecer «cambiar a precisa»;
     * sin ella, «Sitios cercanos» nunca daría nombres ni distancia.
     */
    private fun askNowPermissions(permissions: Array<String>, onGranted: () -> Unit) {
        if (permissions.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            onGranted()
            return
        }
        // Igual que en [askContacts]: un segundo toque no debe parecer un «denegado para siempre».
        if (nowRequestPending) return
        nowRequestPending = true
        nowAskedAt = SystemClock.uptimeMillis()
        onNowGranted = onGranted
        requestNowPermissions.launch(permissions)
    }

    /** Una pantalla del sistema donde se concede algo; si este sistema no la tiene, la ficha de Alisio. */
    private fun openSystemScreen(intent: Intent) {
        leavingForSystemSettings = true
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            openAppDetails()
        }
    }

    /** La ficha de Alisio en los ajustes del sistema: ahí se retiran los permisos. */
    private fun openAppDetails() {
        leavingForSystemSettings = true
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
    }

    /**
     * El acceso a notificaciones no se pide con un diálogo: se da en una pantalla del sistema. Se abre
     * directamente la de Alisio y, si este sistema no la tiene, la lista de todas las apps.
     */
    private fun openNotificationAccess() {
        leavingForSystemSettings = true
        val component = (application as AlisioApp).container.notificationAccess.component
        val detail =
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
        try {
            startActivity(detail)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                openAppDetails()
            }
        }
    }

    /**
     * El acceso a uso tampoco se pide con un diálogo. Se intenta abrir la pantalla de Alisio dentro
     * de «Acceso a datos de uso»; el sistema que no admite ir a una app concreta abre la lista.
     */
    private fun openUsageAccess() {
        leavingForSystemSettings = true
        try {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, "package:$packageName".toUri()))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                openAppDetails()
            }
        }
    }

    /**
     * El servicio de accesibilidad solo se activa en los ajustes del sistema, y siempre después del
     * aviso propio ([AccessibilityNotice]). No hay pantalla de una app concreta: se abre la lista.
     */
    private fun openAccessibilitySettings() {
        leavingForSystemSettings = true
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            openAppDetails()
        }
    }

    /**
     * El servicio puede constar como activado sin que el sistema lo tenga enlazado (justo al recrear
     * el proceso, por ejemplo): `GlobalActions` devuelve entonces `false`, y un gesto que no hace nada
     * sin decir por qué parecería roto.
     */
    private fun onGestureIgnored() {
        AlisioHaptics.limit(window.decorView)
        Toast.makeText(this, R.string.gesture_service_silent, Toast.LENGTH_SHORT).show()
    }

    private fun applyStatusBar(hidden: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (hidden) hide(WindowInsetsCompat.Type.statusBars()) else show(WindowInsetsCompat.Type.statusBars())
        }
    }

    private fun holdsHomeRole(): Boolean = getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    /** Donde se cambia de app de inicio una vez que Alisio ya lo es. */
    private fun openHomeSettings() {
        leavingForSystemSettings = true
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            openAppDetails()
        }
    }

    private fun requestHomeRole() {
        val roleManager = getSystemService(RoleManager::class.java)
        try {
            if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
            } else {
                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            }
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
