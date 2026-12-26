package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import android.os.Process
import android.os.UserHandle
import dev.jesusmolano.alisio.core.icons.CustomIcon
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.icons.PackFallback
import dev.jesusmolano.alisio.core.icons.customLabel
import dev.jesusmolano.alisio.core.lock.LockAction
import dev.jesusmolano.alisio.core.lock.LockTarget
import dev.jesusmolano.alisio.core.lock.encodeLockTarget
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.theme.MonoTint
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.apps.AppCustomRepository
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppsRepository
import dev.jesusmolano.alisio.data.apps.CustomImages
import dev.jesusmolano.alisio.data.apps.IconPackCatalog
import dev.jesusmolano.alisio.data.apps.IconPackInfo
import dev.jesusmolano.alisio.data.apps.PackIcon
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.db.Forgotten
import dev.jesusmolano.alisio.data.history.LaunchHistory
import dev.jesusmolano.alisio.data.home.GestureTarget
import dev.jesusmolano.alisio.data.home.HomeConfigRepository
import dev.jesusmolano.alisio.data.home.IconGestureRepository
import dev.jesusmolano.alisio.data.home.ResolvedStack
import dev.jesusmolano.alisio.data.home.SlotConfig
import dev.jesusmolano.alisio.data.home.StackIcon
import dev.jesusmolano.alisio.data.home.SwipeTarget
import dev.jesusmolano.alisio.data.lock.AppLock
import dev.jesusmolano.alisio.data.media.LiveNow
import dev.jesusmolano.alisio.data.media.MediaSessions
import dev.jesusmolano.alisio.data.media.PendingMessage
import dev.jesusmolano.alisio.data.now.ForgottenRepository
import dev.jesusmolano.alisio.data.now.NowFeedbackRepository
import dev.jesusmolano.alisio.data.pause.AppPause
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.usage.UsageAccess
import dev.jesusmolano.alisio.feature.people.WHATSAPP_FALLBACK_LABEL
import dev.jesusmolano.alisio.feature.people.WHATSAPP_PACKAGE
import dev.jesusmolano.alisio.feature.people.opensWhatsApp
import dev.jesusmolano.alisio.feature.people.whatsappApp

/**
 * Lo que el Inicio y los ajustes piden hacer con apps, accesos directos, el dock, iconos, el candado
 * y las placas de Ahora. Son reenvíos sin estado a los repositorios: [HomeViewModel] los expone por
 * delegación (`HomeAppActions by HomeAppActionsImpl`): quien los llama los ve como miembros suyos.
 */
interface HomeAppActions {
    /** Abre la app y lo apunta en el historial. Devuelve `false` si no se ha podido abrir. */
    fun launch(app: AppEntry): Boolean

    /** Abre el acceso directo y lo apunta en el historial, igual que desde la barra. */
    fun launch(shortcut: ShortcutEntry): Boolean

    /**
     * Fija el destino secundario directo de [owner] (clave de app o `stackSwipeOwner`); `null` lo
     * quita. Devuelve cómo deshacerlo.
     */
    fun setSwipeTarget(owner: String, target: SwipeTarget.Direct?): () -> Unit

    /** Quita el destino secundario (y la pila propia, si la tenía) de [owner]. Devuelve cómo deshacerlo. */
    fun clearSwipeTarget(owner: String): () -> Unit

    fun makeSwipeStack(owner: String, name: String): () -> Unit

    fun renameSwipeStack(owner: String, name: String)

    fun setSwipeStackIcon(owner: String, icon: StackIcon, glyph: String)

    fun reorderSwipeStack(owner: String, apps: List<AppEntry>)

    fun toggleInSwipeStack(owner: String, app: AppEntry)

    fun removeFromSwipeStack(owner: String, shortcut: ShortcutEntry)

    /** Tiempo de uso de hoy, o `null` sin acceso a uso o si la app es de otro perfil. */
    suspend fun usageToday(app: AppEntry): Long?

    fun openAppInfo(app: AppEntry): Boolean

    fun uninstall(app: AppEntry): Boolean

    suspend fun installedFromPlay(app: AppEntry): Boolean

    fun ownProfile(app: AppEntry): Boolean

    fun openNotificationSettings(app: AppEntry): Boolean

    fun shareStoreLink(app: AppEntry, title: String): Boolean

    /**
     * Quita un acceso fijado a Alisio. Devuelve cómo deshacerlo: volver a fijarlo, que el sistema
     * solo admite mientras la app lo siga publicando.
     */
    fun unpinShortcut(shortcut: ShortcutEntry): () -> Unit

    suspend fun shortcutIcon(shortcut: ShortcutEntry): Bitmap?

    /** Los iconos de [apps] en otro estilo o forma, para la vista previa de cada opción en los ajustes. */
    suspend fun previewIcons(
        style: IconStyle,
        shape: IconShape,
        apps: List<AppEntry>,
        fallback: PackFallback,
        mono: MonoTint? = null
    ): List<Bitmap>

    suspend fun uncoveredApps(style: IconStyle.Pack, apps: List<AppEntry>, limit: Int): List<AppEntry>

    /** Las apps cuyo icono del sistema más cambia frente al de color: la muestra de «Del sistema». */
    suspend fun systemSampleApps(apps: List<AppEntry>, shape: IconShape, limit: Int): List<AppEntry>

    /** Las apps con capa monocroma propia: la muestra del color del Monocromo. */
    suspend fun monochromeLayerApps(apps: List<AppEntry>, limit: Int): List<AppEntry>

    fun togglePlayback()

    fun skipToNext()

    /** Para una app que suena pero no tiene icono de inicio en la lista. */
    fun openPlayerApp(): Boolean

    /** Devuelve al motor de Ahora una app silenciada. */
    fun restoreSuggestion(app: AppEntry)

    fun setDockApp(position: Int, app: AppEntry): () -> Unit

    fun makeDockStack(position: Int, name: String)

    fun renameDockStack(position: Int, name: String)

    fun setStackIcon(position: Int, icon: StackIcon, glyph: String)

    /** Cambia el icono de [app]; `null` vuelve al suyo. Devuelve cómo deshacerlo. */
    fun setAppIcon(app: AppEntry, icon: CustomIcon?): () -> Unit

    /** Cambia el nombre de [app] (ver [customLabel]); vacío o el original vuelven al suyo. Devuelve cómo deshacerlo. */
    fun setAppLabel(app: AppEntry, label: String): () -> Unit

    /** Oculta o vuelve a enseñar [app] en Zonas, Trazo, Recientes y Ahora. Devuelve cómo deshacerlo. */
    fun setAppHidden(app: AppEntry, hidden: Boolean): () -> Unit

    /** La app que abriría lo que suena o lo que está en curso; `null` es el perfil principal. */
    fun lockTarget(packageName: String, user: UserHandle?): LockTarget

    fun lockTarget(app: AppEntry): LockTarget

    /**
     * Vuelve a mostrar [app] después de la huella, si el candado la pide. [onShown] recibe cómo
     * deshacerlo, para la barra de «Deshacer».
     */
    fun unhideApp(app: AppEntry, onShown: (() -> Unit) -> Unit)

    /** Enseña la lista de ocultas, pidiendo antes la huella si el candado está encendido. */
    fun revealHiddenList()

    /** Enciende o apaga el candado; siempre después de la huella o el PIN. */
    fun toggleHiddenLock(toggle: () -> Unit)

    /** «Probar»: el diálogo real del candado, sin abrir nada. */
    fun previewHiddenLock()

    /** Si hay huella fuerte o bloqueo de pantalla; sin ellos el candado no se puede encender. */
    fun hiddenLockAvailable(): Boolean

    /** Activa o quita el bloqueo biométrico individual de [app]; quitarlo exige huella o PIN. */
    fun setAppLocked(app: AppEntry, locked: Boolean)

    /** Activa o quita la pausa consciente antes de abrir [app]. */
    fun setAppPaused(app: AppEntry, paused: Boolean)

    /** Ejecuta [action] tras pedir huella/PIN si [packageName] está protegido por candado. */
    fun openLocked(packageName: String, label: String, action: () -> Boolean): Boolean

    /** El dibujo de cada paquete de iconos instalado que tiene uno para [app]. */
    suspend fun packIconsFor(app: AppEntry): List<PackIcon>

    suspend fun iconPacks(): List<IconPackInfo>

    /** Todos los dibujos de un paquete, por su nombre en él. */
    suspend fun packDrawables(packageName: String): List<String>

    suspend fun packIcon(packageName: String, drawable: String): Bitmap?

    fun clearDockSlot(position: Int): () -> Unit

    /**
     * Lleva el hueco [from] a [to] con lo que tenga (app, pila o nada) y corre los de en medio. Lo
     * usan el arrastre del dock y las acciones de TalkBack. Devuelve cómo deshacerlo.
     */
    fun moveDockSlot(from: Int, to: Int): () -> Unit

    fun reorderStack(position: Int, apps: List<AppEntry>)

    fun toggleInStack(position: Int, app: AppEntry)

    /** Quita de la pila un acceso directo fijado en ella. Sigue fijado: sigue saliendo en la barra. */
    fun removeFromStack(position: Int, shortcut: ShortcutEntry)

    /** El rol de inicio da acceso a los accesos directos: hay que volver a leerlos al obtenerlo. */
    fun onHomeRoleGranted()

    /**
     * Contacta por [channel] con [action]. Los canales de WhatsApp pasan por la puerta de WhatsApp
     * (`AppLock.open`, perfil principal, donde se abre el intent): con la app oculta y el
     * candado encendido, el canal de una persona pide la huella como abrir la app.
     */
    fun openChannel(channel: Channel, action: () -> Boolean): Boolean

    /** Abre lo que está en curso por su propia pantalla, con la pausa de su app si la lleva. */
    fun openLive(live: LiveNow, label: String, icon: Bitmap?, send: () -> Boolean): Boolean

    /** Abre la conversación por la notificación, con el candado y la pausa de su app si la lleva. */
    fun openMessage(message: PendingMessage, label: String, icon: Bitmap?, send: () -> Boolean): Boolean

    /**
     * Olvida lo que ha llevado a sugerir [suggestion] (docs/IDEAS.md §2.6): la costumbre o el
     * dispositivo dejan de contar hasta que se vuelvan a aprender. Devuelve cómo deshacerlo.
     */
    fun forgetNow(suggestion: NowSuggestion): () -> Unit

    /**
     * Quita [app] de Recientes en la barra hasta que se vuelva a abrir; el historial no se borra (la
     * barra filtra con `openedSince`). Devuelve cómo deshacerlo.
     */
    fun removeRecent(app: AppEntry): () -> Unit

    /** La X de la placa: oculta la sugerencia solo esta vez. Devuelve cómo deshacerlo. */
    fun dismissNow(suggestion: NowSuggestion): () -> Unit

    /** «No volver a sugerirla», desde la hoja del porqué. Devuelve cómo deshacerlo. */
    fun silenceNow(suggestion: NowSuggestion): () -> Unit
}

internal class HomeAppActionsImpl(
    private val appsRepository: AppsRepository,
    private val homeConfig: HomeConfigRepository,
    private val iconGestures: IconGestureRepository,
    private val history: LaunchHistory,
    private val usageAccess: UsageAccess,
    private val appCustom: AppCustomRepository,
    private val iconPacks: IconPackCatalog,
    private val appLock: AppLock,
    private val appPause: AppPause,
    private val settings: AlisioSettings,
    private val mediaSessions: MediaSessions,
    private val nowFeedback: NowFeedbackRepository,
    private val forgotten: ForgottenRepository,
    private val clock: Clock
) : HomeAppActions {
    override fun launch(app: AppEntry): Boolean = appPause.guard(app) {
        appLock.open(app) {
            val launched = appsRepository.launch(app)
            if (launched) history.record(LaunchHistory.TYPE_APP, app.key.toString())
            launched
        }
    }

    override fun launch(shortcut: ShortcutEntry): Boolean = appLock.open(shortcut) {
        val launched = appsRepository.launch(shortcut)
        if (launched) history.record(LaunchHistory.TYPE_SHORTCUT, shortcut.key)
        launched
    }

    override fun setSwipeTarget(owner: String, target: SwipeTarget.Direct?): () -> Unit = when (target) {
        null -> iconGestures.clear(owner)

        is SwipeTarget.App -> iconGestures.set(owner, GestureTarget.App(target.app.key.toString()))

        is SwipeTarget.Shortcut -> {
            val shortcut = target.shortcut
            // La serie de usuario es la de la app dueña del acceso directo, no la del icono.
            val serial = shortcut.app.key.userSerial
            iconGestures.set(owner, GestureTarget.Shortcut(shortcut.info.`package`, shortcut.info.id, serial))
        }
    }

    override fun clearSwipeTarget(owner: String): () -> Unit = iconGestures.clear(owner)

    override fun makeSwipeStack(owner: String, name: String): () -> Unit = iconGestures.makeStack(owner, name)

    override fun renameSwipeStack(owner: String, name: String) = iconGestures.renameStack(owner, name)

    override fun setSwipeStackIcon(owner: String, icon: StackIcon, glyph: String) =
        iconGestures.setStackIcon(owner, icon, glyph)

    override fun reorderSwipeStack(owner: String, apps: List<AppEntry>) =
        iconGestures.reorderStack(owner, apps.map { it.key.toString() })

    override fun toggleInSwipeStack(owner: String, app: AppEntry) =
        iconGestures.toggleInStack(owner, app.key.toString())

    override fun removeFromSwipeStack(owner: String, shortcut: ShortcutEntry) =
        iconGestures.toggleInStack(owner, shortcut.key)

    override suspend fun usageToday(app: AppEntry): Long? =
        // El sistema solo da el uso del perfil en el que corre Alisio.
        if (app.user == Process.myUserHandle()) usageAccess.todayMillis(app.component.packageName) else null

    override fun openAppInfo(app: AppEntry): Boolean = appsRepository.openDetails(app)

    override fun uninstall(app: AppEntry): Boolean = appsRepository.uninstall(app)

    override suspend fun installedFromPlay(app: AppEntry): Boolean = appsRepository.installedFromPlay(app)

    override fun ownProfile(app: AppEntry): Boolean = appsRepository.ownProfile(app)

    override fun openNotificationSettings(app: AppEntry): Boolean = appsRepository.openNotificationSettings(app)

    override fun shareStoreLink(app: AppEntry, title: String): Boolean = appsRepository.shareStoreLink(app, title)

    override fun unpinShortcut(shortcut: ShortcutEntry): () -> Unit {
        appsRepository.unpin(shortcut)
        val pin = Triple(shortcut.info.`package`, shortcut.info.id, shortcut.app.key.userSerial)
        return { appsRepository.repin(listOf(pin)) }
    }

    override suspend fun shortcutIcon(shortcut: ShortcutEntry): Bitmap? = appsRepository.shortcutIcon(shortcut)

    override suspend fun previewIcons(
        style: IconStyle,
        shape: IconShape,
        apps: List<AppEntry>,
        fallback: PackFallback,
        mono: MonoTint?
    ): List<Bitmap> = appsRepository.previewIcons(style, shape, apps, fallback, mono)

    override suspend fun uncoveredApps(style: IconStyle.Pack, apps: List<AppEntry>, limit: Int): List<AppEntry> =
        appsRepository.uncoveredApps(style, apps, limit)

    override suspend fun systemSampleApps(apps: List<AppEntry>, shape: IconShape, limit: Int): List<AppEntry> =
        appsRepository.systemSampleApps(apps, shape, limit)

    override suspend fun monochromeLayerApps(apps: List<AppEntry>, limit: Int): List<AppEntry> =
        appsRepository.monochromeLayerApps(apps, limit)

    override fun togglePlayback() = mediaSessions.toggle()

    override fun skipToNext() = mediaSessions.skipToNext()

    override fun openPlayerApp(): Boolean {
        val playing = mediaSessions.playing.value ?: return false
        // Las sesiones multimedia no dicen de qué perfil son: cuenta el principal (lockTarget).
        return appLock.open(playing.packageName, user = null, playing.appLabel) { mediaSessions.openApp() }
    }

    override fun restoreSuggestion(app: AppEntry) = nowFeedback.restore(app.key.toString())

    override fun setDockApp(position: Int, app: AppEntry) = homeConfig.setApp(position, app.key.toString())

    override fun makeDockStack(position: Int, name: String) = homeConfig.makeStack(position, name)

    override fun renameDockStack(position: Int, name: String) = homeConfig.renameStack(position, name)

    override fun setStackIcon(position: Int, icon: StackIcon, glyph: String) =
        homeConfig.setStackIcon(position, icon, glyph)

    override fun setAppIcon(app: AppEntry, icon: CustomIcon?): () -> Unit = appCustom.setIcon(app.key.toString(), icon)

    override fun setAppLabel(app: AppEntry, label: String): () -> Unit =
        appCustom.setLabel(app.key.toString(), customLabel(label, app.originalLabel))

    override fun setAppHidden(app: AppEntry, hidden: Boolean): () -> Unit =
        appCustom.setHidden(app.key.toString(), hidden)

    override fun lockTarget(packageName: String, user: UserHandle?): LockTarget = appLock.target(packageName, user)

    override fun lockTarget(app: AppEntry): LockTarget = appLock.target(app)

    override fun unhideApp(app: AppEntry, onShown: (() -> Unit) -> Unit) {
        appLock.guard(LockAction.UNHIDE_APP, appLock.target(app), app.label) {
            onShown(setAppHidden(app, false))
            true
        }
    }

    override fun revealHiddenList() {
        appLock.guard(LockAction.SEE_HIDDEN_LIST, null, null) { true }
    }

    override fun toggleHiddenLock(toggle: () -> Unit) {
        appLock.guard(LockAction.TOGGLE_LOCK, null, null) {
            toggle()
            true
        }
    }

    override fun previewHiddenLock() = appLock.preview()

    override fun hiddenLockAvailable(): Boolean = appLock.available()

    override fun setAppLocked(app: AppEntry, locked: Boolean) {
        val target = appLock.target(app)
        val key = encodeLockTarget(target)
        if (locked) {
            settings.setAppLocked(key, true)
        } else {
            appLock.guard(LockAction.UNLOCK_APP, target, app.label) {
                settings.setAppLocked(key, false)
                true
            }
        }
    }

    override fun openLocked(packageName: String, label: String, action: () -> Boolean): Boolean =
        appLock.open(packageName, null, label, action)

    override fun setAppPaused(app: AppEntry, paused: Boolean) = settings.setAppPaused(app.key.toString(), paused)

    override suspend fun packIconsFor(app: AppEntry): List<PackIcon> = iconPacks.iconsFor(app.component)

    override suspend fun iconPacks(): List<IconPackInfo> = iconPacks.installed()

    override suspend fun packDrawables(packageName: String): List<String> = iconPacks.names(packageName)

    override suspend fun packIcon(packageName: String, drawable: String): Bitmap? =
        iconPacks.iconAsync(packageName, drawable)

    override fun clearDockSlot(position: Int) = homeConfig.clear(position)

    override fun moveDockSlot(from: Int, to: Int): () -> Unit = homeConfig.move(from, to)

    override fun reorderStack(position: Int, apps: List<AppEntry>) =
        homeConfig.reorderStack(position, apps.map { it.key.toString() })

    override fun toggleInStack(position: Int, app: AppEntry) = homeConfig.toggleInStack(position, app.key.toString())

    override fun removeFromStack(position: Int, shortcut: ShortcutEntry) =
        homeConfig.toggleInStack(position, shortcut.key)

    override fun onHomeRoleGranted() = appsRepository.reload()

    override fun openChannel(channel: Channel, action: () -> Boolean): Boolean {
        if (!channel.opensWhatsApp) return action()
        val app = whatsappApp(appsRepository.apps.value)
        return appLock.open(WHATSAPP_PACKAGE, user = null, app?.label ?: WHATSAPP_FALLBACK_LABEL, action)
    }

    override fun openLive(live: LiveNow, label: String, icon: Bitmap?, send: () -> Boolean): Boolean =
        appLock.open(live.packageName, live.user, label, send)

    override fun openMessage(message: PendingMessage, label: String, icon: Bitmap?, send: () -> Boolean): Boolean =
        appLock.open(message.packageName, message.user, label, send)

    override fun forgetNow(suggestion: NowSuggestion): () -> Unit =
        forgotten.forget(suggestion.rule.id, suggestion.appKey)

    override fun removeRecent(app: AppEntry): () -> Unit = forgotten.forget(Forgotten.KIND_RECENT, app.key.toString())

    override fun dismissNow(suggestion: NowSuggestion): () -> Unit =
        nowFeedback.dismiss(suggestion.rule, suggestion.appKey, clock.now())

    override fun silenceNow(suggestion: NowSuggestion): () -> Unit =
        nowFeedback.silence(suggestion.rule, suggestion.appKey, clock.now())
}

/**
 * Los huecos del dock con sus apps, pilas y accesos directos ya resueltos. Fuera del hilo principal:
 * la imagen de una pila se lee del disco la primera vez ([images]).
 */
internal fun resolveSlots(
    apps: List<AppEntry>?,
    shortcuts: List<ShortcutEntry>,
    slots: List<SlotConfig>?,
    images: CustomImages
): List<DockSlot>? {
    if (apps == null || slots == null) return null
    val byKey = apps.associateBy { it.key.toString() }
    val shortcutByKey = shortcuts.associateBy { it.key }
    return slots.map { slot ->
        when (slot) {
            SlotConfig.Empty -> DockSlot.Empty

            is SlotConfig.App -> byKey[slot.appKey]?.let(DockSlot::App) ?: DockSlot.Empty

            is SlotConfig.Stack ->
                DockSlot.Stack(
                    name = slot.name,
                    apps = slot.appKeys.mapNotNull(byKey::get),
                    icon = slot.icon,
                    glyph = slot.glyph,
                    image = slot.image?.let(images::load),
                    // Uno que su app ya no publica no sale, pero sigue guardado por si vuelve.
                    shortcuts = slot.appKeys.mapNotNull(shortcutByKey::get)
                )
        }
    }
}

/**
 * Los destinos de deslizar resueltos a apps, accesos directos y pilas propias. Fuera del hilo
 * principal: la imagen de una pila propia se lee del disco la primera vez ([images]).
 */
internal fun resolveSwipeTargets(
    apps: List<AppEntry>?,
    shortcuts: List<ShortcutEntry>,
    targets: Map<String, GestureTarget>,
    images: CustomImages
): Map<String, SwipeTarget> {
    if (apps == null || targets.isEmpty()) return emptyMap()
    val appByKey = apps.associateBy { it.key.toString() }
    val shortcutByKey = shortcuts.associateBy { it.key }
    return buildMap {
        targets.forEach { (owner, target) ->
            val resolved =
                when (target) {
                    is GestureTarget.App -> appByKey[target.appKey]?.let(SwipeTarget::App)

                    is GestureTarget.Shortcut -> shortcutByKey[target.key]?.let(SwipeTarget::Shortcut)

                    is GestureTarget.Stack ->
                        SwipeTarget.Stack(
                            ResolvedStack(
                                name = target.name,
                                apps = target.appKeys.mapNotNull(appByKey::get),
                                icon = target.icon,
                                glyph = target.glyph,
                                image = target.image?.let(images::load),
                                shortcuts = target.appKeys.mapNotNull(shortcutByKey::get)
                            )
                        )
                }
            if (resolved != null) put(owner, resolved)
        }
    }
}
