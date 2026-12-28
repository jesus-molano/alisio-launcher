package dev.jesusmolano.alisio

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.SystemCancel
import dev.jesusmolano.alisio.feature.search.SearchViewModel
import dev.jesusmolano.alisio.feature.settings.BackupResult
import dev.jesusmolano.alisio.feature.wallpaper.WallpaperFrameViewModel
import dev.jesusmolano.alisio.feature.zones.ZonesViewModel
import dev.jesusmolano.alisio.ui.components.ImageTarget
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import kotlinx.coroutines.launch

private const val STATE_SETTINGS_OPEN = "settings_open"
private const val STATE_SETTINGS_PAGE = "settings_page"
private const val STATE_IMAGE_TARGET = "image_target"

class MainActivity : ComponentActivity() {
    internal val homeViewModel: HomeViewModel by viewModels {
        HomeViewModel.factory((application as AlisioApp).container)
    }
    internal val searchViewModel: SearchViewModel by viewModels {
        SearchViewModel.factory((application as AlisioApp).container, applicationContext)
    }
    internal val zonesViewModel: ZonesViewModel by viewModels {
        ZonesViewModel.factory((application as AlisioApp).container)
    }

    internal val wallpaperViewModel: WallpaperFrameViewModel by viewModels {
        WallpaperFrameViewModel.factory((application as AlisioApp).container)
    }

    internal var isDefaultHome by mutableStateOf(false)

    // El sistema le ha quitado a Alisio el papel de inicio mientras estaba fuera: se avisa una vez.
    internal var homeRoleLost by mutableStateOf(false)

    // Se sale a una pantalla del sistema a conceder algo: al volver, los ajustes (o Zonas, si se salió
    // desde el Interior de una app) deben seguir abiertos para ver el resultado donde se tocó.
    internal var leavingForSystemSettings = false

    /**
     * Lo que la actividad enseña en su barra de deshacer cuando la acción no la hizo una pantalla
     * (al volver de un selector del sistema): la barra vive en la composición, no aquí.
     */
    internal var pendingUndo by mutableStateOf<Pair<String, () -> Unit>?>(null)

    // Lo mismo sin nada que deshacer: un aviso de la actividad que sale en la misma píldora.
    internal var pendingNotice by mutableStateOf<String?>(null)

    // Las apps que faltan tras cargar una copia, con cómo deshacerla.
    internal var backupMissing by mutableStateOf<BackupResult?>(null)

    // Los dos permisos de las órdenes de la barra se dan en pantallas del sistema: se miran al volver.
    internal var writeSettingsGranted by mutableStateOf(false)
    internal var wallpaperImageGranted by mutableStateOf(false)
    internal var dndGranted by mutableStateOf(false)

    internal val layers = MainLayers()

    // Los dos registran sus selectores al construirse, en este orden (permisos y luego selectores):
    // el orden de registro fija la clave con que se entrega un resultado tras rehacer la actividad.
    internal val permissions = PermissionRequests(this)
    internal val pickers = SystemPickers(this)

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
            layers.settingsOpen = saved.getBoolean(STATE_SETTINGS_OPEN)
            layers.settingsPage =
                SettingsDestination.entries.firstOrNull { it.id == saved.getString(STATE_SETTINGS_PAGE) }
                    ?: SettingsDestination.COVER
            pickers.imageTarget = ImageTarget.decode(saved.getString(STATE_IMAGE_TARGET))
        }
        isDefaultHome = holdsHomeRole()
        StartupTrace.mark("actividad creada")
        // El candado pide la huella con el diálogo del sistema, que necesita una actividad a la vista.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                (application as AlisioApp).container.appLock.request.collect {
                    it?.let(this@MainActivity::authenticate)
                }
            }
        }

        setContent { MainContent() }
    }

    override fun onResume() {
        super.onResume()
        refreshOnResume()
    }

    override fun onPause() {
        (application as AlisioApp).container.appLock.setHomeResumed(false)
        super.onPause()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) TouchTrace.touched()
        // Compose entrega el cancelar como un soltar: el Inicio necesita saber que fue el sistema.
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) SystemCancel.mark(event.eventTime)
        return super.dispatchTouchEvent(event)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_SETTINGS_OPEN, layers.settingsOpen)
        outState.putString(STATE_SETTINGS_PAGE, layers.settingsPage.id)
        outState.putString(STATE_IMAGE_TARGET, pickers.imageTarget?.encode())
    }

    override fun onStart() {
        super.onStart()
        startHomeWatch()
    }

    override fun onStop() {
        super.onStop()
        leaveHome()
    }

    /** Pulsar «inicio» estando ya en Alisio llega aquí: se cierran la barra y las hojas. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        onHomeIntent(intent)
    }

    /**
     * El servicio puede constar como activado sin que el sistema lo tenga enlazado (justo al recrear
     * el proceso, por ejemplo): `GlobalActions` devuelve entonces `false`, y un gesto que no hace nada
     * sin decir por qué parecería roto.
     */
    internal fun onGestureIgnored() {
        AlisioHaptics.limit(window.decorView)
        pendingNotice = getString(R.string.gesture_service_silent)
    }

    internal fun applyStatusBar(hidden: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (hidden) hide(WindowInsetsCompat.Type.statusBars()) else show(WindowInsetsCompat.Type.statusBars())
        }
    }
}
