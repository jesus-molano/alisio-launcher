package dev.jesusmolano.alisio

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.room.Room
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.accessibility.GlobalActions
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppCustomRepository
import dev.jesusmolano.alisio.data.apps.AppsRepository
import dev.jesusmolano.alisio.data.apps.CustomImages
import dev.jesusmolano.alisio.data.apps.IconPackCatalog
import dev.jesusmolano.alisio.data.apps.SystemApps
import dev.jesusmolano.alisio.data.backup.BackupRepository
import dev.jesusmolano.alisio.data.bluetooth.BluetoothAudio
import dev.jesusmolano.alisio.data.calls.CallLogSource
import dev.jesusmolano.alisio.data.contacts.ContactsRepository
import dev.jesusmolano.alisio.data.currency.CurrencyRatesSource
import dev.jesusmolano.alisio.data.day.DayBriefRepository
import dev.jesusmolano.alisio.data.db.AlisioDatabase
import dev.jesusmolano.alisio.data.db.MIGRATION_10_11
import dev.jesusmolano.alisio.data.db.MIGRATION_2_3
import dev.jesusmolano.alisio.data.db.MIGRATION_3_4
import dev.jesusmolano.alisio.data.db.MIGRATION_4_5
import dev.jesusmolano.alisio.data.db.MIGRATION_5_6
import dev.jesusmolano.alisio.data.db.MIGRATION_6_7
import dev.jesusmolano.alisio.data.db.MIGRATION_7_8
import dev.jesusmolano.alisio.data.db.MIGRATION_8_9
import dev.jesusmolano.alisio.data.db.MIGRATION_9_10
import dev.jesusmolano.alisio.data.glance.GlanceRepository
import dev.jesusmolano.alisio.data.history.LaunchHistory
import dev.jesusmolano.alisio.data.home.HomeConfigRepository
import dev.jesusmolano.alisio.data.home.IconGestureRepository
import dev.jesusmolano.alisio.data.location.PlaceSource
import dev.jesusmolano.alisio.data.lock.AppLock
import dev.jesusmolano.alisio.data.media.MediaSessions
import dev.jesusmolano.alisio.data.media.MusicStarter
import dev.jesusmolano.alisio.data.media.NotificationAccess
import dev.jesusmolano.alisio.data.notes.NotesRepository
import dev.jesusmolano.alisio.data.now.ForgottenRepository
import dev.jesusmolano.alisio.data.now.NearbySource
import dev.jesusmolano.alisio.data.now.NowFeedbackRepository
import dev.jesusmolano.alisio.data.pause.AppPause
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.system.PhoneControls
import dev.jesusmolano.alisio.data.today.MusicTasteRepository
import dev.jesusmolano.alisio.data.usage.UsageAccess
import dev.jesusmolano.alisio.data.wallpaper.WallpaperRotation
import dev.jesusmolano.alisio.data.zones.ZonesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

class AlisioApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        StartupTrace.mark("proceso listo")
        container = AppContainer(this)
        StartupTrace.mark("contenedor creado")
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        container.onConfigurationChanged(newConfig)
    }
}

/** Inyección de dependencias manual: todo lo que vive lo que vive el proceso. */
class AppContainer(context: Context) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val database =
        Room.databaseBuilder(context, AlisioDatabase::class.java, "alisio.db")
            .addMigrations(
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11
            )
            // Si falta una migración se empieza de cero: es de uso personal y aún en desarrollo.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    private val _locales = MutableStateFlow(context.resources.configuration.locales.toLanguageTags())

    /**
     * Idiomas del sistema, por orden de preferencia. El proceso sobrevive a un cambio de idioma, así
     * que quien guarde textos ya resueltos (los nombres de los ajustes en el índice de la barra) los
     * vuelve a pedir cuando esto cambia.
     */
    val locales: StateFlow<String> = _locales.asStateFlow()

    val clock = Clock.System
    val settings = AlisioSettings(context, appScope)
    val customImages = CustomImages(context, settings.iconShape)
    val iconPacks = IconPackCatalog(context)
    val appCustom = AppCustomRepository(database.appCustom(), customImages, appScope)

    /**
     * El acento elegido (el tono de día, sin fundido ni calma) en ARGB, para el Monocromo con el
     * acento. Lo publica cada actividad (`rememberActivityAccent`), porque el del fondo de pantalla
     * solo se resuelve con la actividad delante; `null` hasta entonces.
     */
    val iconAccent = MutableStateFlow<Int?>(null)
    val appsRepository =
        AppsRepository(
            context,
            appScope,
            settings.iconStyle,
            settings.iconShape,
            settings.iconRenderScale,
            settings.packFallback,
            settings.monoTint,
            iconAccent.asStateFlow(),
            appCustom.all,
            customImages,
            iconPacks
        )
    val bluetoothAudio = BluetoothAudio(context, clock)
    val places = PlaceSource(context, clock, appScope, settings.placeWanted)
    val launchHistory =
        // La celda solo se guarda con «Sueles abrirla aquí»: «Sitios cercanos» también lee la ubicación,
        // pero no necesita guardar nada.
        LaunchHistory(
            database.launchEvents(),
            clock,
            appScope,
            { at -> if (settings.prefs.value?.nowPlace == true) places.cellForOpening(at) else null }
        ) {
            bluetoothAudio.connected.value
        }

    // Dock y gestos comparten mutex porque ambos escriben en `icon_gesture` y `swipe_stack_item`.
    private val dockWrites = Mutex()
    val homeConfig = HomeConfigRepository(database.homeConfig(), appScope, settings.dockSlots, dockWrites)
    val iconGestures = IconGestureRepository(database.iconGestures(), appScope, dockWrites)
    val usageAccess = UsageAccess(context, clock)
    val glance = GlanceRepository(context, settings.prefs, usageAccess, clock, appScope)
    val dayBriefs = DayBriefRepository(context, glance, clock)
    val contacts = ContactsRepository(context, appScope)
    val nowFeedback = NowFeedbackRepository(database.suggestionFeedback(), appScope)
    val forgotten = ForgottenRepository(database.forgotten(), clock, appScope)
    val backup = BackupRepository(context, database.backup(), settings, customImages, appsRepository)
    val notificationAccess = NotificationAccess(context)
    val mediaSessions =
        MediaSessions(context, notificationAccess, settings.mediaWanted, appScope, settings.chosenMusicApp)
    val music = MusicStarter(context, mediaSessions, settings, appsRepository.apps, launchHistory, clock, appScope)
    val zones = ZonesRepository(database.zones(), appScope)
    val nearby = NearbySource(clock, appScope)
    val callLog = CallLogSource(context, clock, appScope, settings.callBackWanted)
    val systemApps = SystemApps(context)
    val appLock = AppLock(context, settings.prefs, appsRepository.apps, appScope)
    val appPause = AppPause(settings.prefs, usageAccess, clock, appScope)
    val globalActions = GlobalActions(context)
    val notes = NotesRepository(database.homeNotes(), clock, appScope)
    val phoneControls = PhoneControls(context)
    val currencyRates = CurrencyRatesSource(context, clock, appScope)
    val gemini = GeminiNano(clock, appScope)
    val musicTaste = MusicTasteRepository(context, gemini, clock, appScope)
    val wallpaperRotation = WallpaperRotation(context)

    init {
        // Con las notas apagadas, Alisio no sale en la hoja de compartir de las demás apps: no estorba.
        val share = ComponentName(context, ShareNoteActivity::class.java)
        appScope.launch {
            settings.prefs.filterNotNull().map { it.homeNotes }.distinctUntilChanged().collect { on ->
                context.packageManager.setComponentEnabledSetting(
                    share,
                    if (on) {
                        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                    } else {
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    },
                    PackageManager.DONT_KILL_APP
                )
            }
        }
        // Los mensajes de Ahora se vuelven a leer al cambiar sus opciones o el candado: apagarlos
        // borra lo leído al momento, y una app recién excluida u ocultada deja la placa sin esperar.
        appScope.launch {
            combine(
                settings.prefs.filterNotNull().map {
                    listOf(it.quickRepliesOn(), it.quickRepliesGroups, it.notificationAiExcluded)
                },
                // known: al cargar las apps en frío se lee lo que hasta entonces se callaba por prudencia.
                appLock.state.map { Triple(it.enabled, it.locked, it.known) }
            ) { options, lock -> options to lock }
                .distinctUntilChanged()
                .collect { notificationAccess.refreshMessages() }
        }
        // Con «Sueles abrirla aquí» apagada no queda ninguna celda guardada: ni las de antes de apagarla
        // ni las de una copia cargada. Con nada guardado, la sentencia no cambia nada.
        appScope.launch {
            settings.prefs.filterNotNull().map { it.nowPlace }.distinctUntilChanged().collect { on ->
                if (!on) launchHistory.clearPlaces()
            }
        }
        // Sin permiso de ubicación (retirado en los ajustes del sistema, o una copia que la trae
        // encendida) la regla se apaga de verdad, no solo en la fila: si no, al conceder la ubicación
        // para otra cosa (el tiempo, «Sitios cercanos») volvería a guardar celdas sin que el dueño la
        // encienda. Apagarla borra además las celdas guardadas (el colector de arriba).
        appScope.launch {
            combine(
                places.granted,
                settings.prefs.filterNotNull().map {
                    it.nowPlace
                }
            ) { granted, on -> on && !granted }
                .distinctUntilChanged()
                .collect { orphan -> if (orphan) settings.setNowPlace(false) }
        }
    }

    /**
     * Para lo que no debe cortarse aunque la actividad se pare o se rehaga: poner un fondo, aplicar
     * una copia o deshacerla. El ámbito de la actividad lo cancelaría a medias.
     */
    fun launchDetached(block: suspend CoroutineScope.() -> Unit) = appScope.launch(block = block)

    /**
     * Las apps guardan su nombre tal como se leyó; tras un cambio de idioma hay que releerlas. Los
     * demás cambios de configuración (giro, tamaño de letra) no tocan ningún texto guardado, pero un
     * cambio de tema del sistema sí puede cambiar sus iconos (`AppsRepository.reloadIfSystemThemeChanged`).
     */
    fun onConfigurationChanged(config: Configuration) {
        val locales = config.locales.toLanguageTags()
        if (locales == _locales.value) {
            appsRepository.reloadIfSystemThemeChanged()
            return
        }
        _locales.value = locales
        appsRepository.reload()
    }
}
