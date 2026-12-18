package dev.jesusmolano.alisio.data.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.drawable.toDrawable
import dev.jesusmolano.alisio.StartupTrace
import dev.jesusmolano.alisio.core.apps.hasPlayListing
import dev.jesusmolano.alisio.core.apps.playStoreLink
import dev.jesusmolano.alisio.core.apps.removalFor
import dev.jesusmolano.alisio.core.icons.CustomIcon
import dev.jesusmolano.alisio.core.icons.IconCache
import dev.jesusmolano.alisio.core.icons.IconKey
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.icons.PackFallback
import dev.jesusmolano.alisio.core.icons.iconLook
import dev.jesusmolano.alisio.core.search.AppCategory
import dev.jesusmolano.alisio.core.theme.MONO_SURFACE
import dev.jesusmolano.alisio.core.theme.MonoColors
import dev.jesusmolano.alisio.core.theme.MonoTint
import dev.jesusmolano.alisio.core.theme.hexOf
import dev.jesusmolano.alisio.core.theme.monoColors
import dev.jesusmolano.alisio.data.db.AppCustom
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Acceso directo de una app (§5.2). Se muestra con el icono de su app.
 *
 * @param isConversation la app lo publica como una conversación con alguien (un chat de WhatsApp),
 *   no como una acción suya: la barra lo trata como una persona.
 */
class ShortcutEntry(
    val key: String,
    val label: String,
    val app: AppEntry,
    val info: ShortcutInfo,
    val isConversation: Boolean
)

/**
 * Los accesos directos propios de [app]: mismo paquete y mismo perfil, cada clave una vez (el índice
 * puede traer un acceso fijado y el mismo dinámico). Sin orden ni límite: los pone quien los enseña.
 */
fun List<ShortcutEntry>.ownedBy(app: AppEntry): List<ShortcutEntry> = filter {
    it.app.component.packageName == app.component.packageName &&
        it.app.key.userSerial == app.key.userSerial
}.distinctBy { it.key }

/** Clave de un acceso directo en el índice, en el historial y en el destino secundario de un icono. */
fun shortcutKey(packageName: String, id: String, userSerial: Long): String = "shortcut:$packageName/$id#$userSerial"

/**
 * Apps con icono de inicio de todos los perfiles y sus accesos directos, al día con instalaciones,
 * desinstalaciones y cambios de accesos directos.
 */
class AppsRepository(
    context: Context,
    private val scope: CoroutineScope,
    private val iconStyle: StateFlow<IconStyle?>,
    private val iconShape: StateFlow<IconShape?>,
    private val iconScale: StateFlow<IconScale?>,
    private val packFallback: StateFlow<PackFallback?>,
    private val monoTint: StateFlow<MonoTint?>,
    private val iconAccent: StateFlow<Int?>,
    private val custom: StateFlow<Map<String, AppCustom>?>,
    private val images: CustomImages,
    private val packs: IconPackCatalog
) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager = appContext.getSystemService(UserManager::class.java)

    // Iconos ya dibujados por actividad y versión: una recarga (Play actualizando apps una tras otra)
    // solo dibuja los que han cambiado. Sin pausa ni atenuado: eso se pone encima en cada carga.
    private val iconCache = IconCache<Bitmap>()

    // La huella del tema del sistema con que se dibujó la última carga (ver `systemThemeToken`).
    @Volatile private var systemTheme: String? = null

    /** `null` mientras se carga la primera vez. Con los nombres e iconos propios ya puestos. */
    private val _apps = MutableStateFlow<List<AppEntry>?>(null)
    val apps: StateFlow<List<AppEntry>?> = _apps.asStateFlow()

    private val _shortcuts = MutableStateFlow<List<ShortcutEntry>>(emptyList())
    val shortcuts: StateFlow<List<ShortcutEntry>> = _shortcuts.asStateFlow()

    // Lo leído del sistema, tal cual (con el estilo de iconos elegido). Lo propio de cada app se pone
    // encima en [applyCustom]: cambiar un nombre o un icono no vuelve a leer ni a dibujar todas las apps.
    private val read = MutableStateFlow<Pair<List<AppEntry>, List<ShortcutEntry>>?>(null)

    // Lo último publicado: si solo cambian los accesos directos, las apps siguen siendo la misma lista
    // y nada que dependa de ella (un Trazo en curso) se reinicia.
    private var applied: Triple<List<AppEntry>, Map<String, AppCustom>, List<AppEntry>>? = null

    // Iconos de las vistas previas de estilo, por estilo y app. Se leen y se escriben desde varios hilos.
    private val previewIcons = ConcurrentHashMap<String, Bitmap>()

    private var reloadJob: Job? = null
    private var shortcutsJob: Job? = null

    private val callback =
        object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String, user: UserHandle) = reload(setOf(packageName))

            override fun onPackageRemoved(packageName: String, user: UserHandle) = reload(setOf(packageName))

            override fun onPackageChanged(packageName: String, user: UserHandle) = reload(setOf(packageName))

            override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) =
                reload(packageNames.toSet())

            override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) =
                reload(packageNames.toSet())

            override fun onShortcutsChanged(packageName: String, shortcuts: List<ShortcutInfo>, user: UserHandle) =
                reloadShortcuts()

            // Bienestar digital pone y quita la pausa de una app: su icono cambia de aspecto.
            override fun onPackagesSuspended(packageNames: Array<String>, user: UserHandle) = reload()

            override fun onPackagesUnsuspended(packageNames: Array<String>, user: UserHandle) = reload()
        }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        // La primera carga espera al estilo, la forma, el tamaño y las apps fuera del paquete guardados;
        // cada cambio de cualquiera vuelve a dibujar los iconos (la caché suelta los del aspecto
        // anterior en `useLook`). Salen de la misma lectura de preferencias: `combine` solo emite
        // cuando están todos, así que el arranque no dibuja dos veces.
        // Los colores del Monocromo solo cuentan con ese estilo: con otro, cambiar el acento no vuelve
        // a dibujar nada. Con el acento, la carga espera a que una actividad lo publique
        // (`rememberActivityAccent`): si no, saldrían un instante en blanco y se dibujarían dos veces.
        val mono =
            combine(iconStyle.filterNotNull(), monoTint.filterNotNull(), iconAccent) { style, tint, accent ->
                if (style != IconStyle.Monochrome || tint == MonoTint.LIGHT) {
                    monoColors(MonoTint.LIGHT, 0)
                } else {
                    accent?.let { monoColors(MonoTint.ACCENT, it) }
                }
            }.filterNotNull()
        scope.launch {
            combine(
                iconStyle.filterNotNull(),
                iconShape.filterNotNull(),
                iconScale.filterNotNull(),
                packFallback.filterNotNull(),
                mono
            ) { style, shape, scale, fallback, colors -> listOf(style, shape, scale, fallback, colors) }
                .distinctUntilChanged()
                .collect { reload() }
        }
        // Lo leído y lo propio de cada app se juntan aquí; un cambio nuevo cancela el que se estaba
        // aplicando. La primera publicación espera también a lo propio: si no, saldrían un instante
        // los nombres y los iconos sin cambiar.
        scope.launch {
            combine(read.filterNotNull(), custom.filterNotNull(), ::Pair).collectLatest { (loaded, own) ->
                val (apps, shortcuts) = withContext(Dispatchers.IO) { applyCustom(loaded.first, loaded.second, own) }
                if (_apps.value == null) StartupTrace.mark("apps e iconos listos (${apps.size})")
                _apps.value = apps
                _shortcuts.value = shortcuts
            }
        }
    }

    /**
     * Vuelve a leer apps y accesos directos; una recarga nueva cancela la que esté en curso. Solo se
     * vuelven a dibujar los iconos de [changed] (los paquetes de los que avisa el sistema) y los de
     * apps con otra versión; el resto sale de la caché.
     */
    fun reload(changed: Set<String> = emptySet()) {
        // Ya, y no dentro de la carga: si otra recarga cancela a esta, tampoco debe reutilizarlos.
        iconCache.forgetPackages(changed)
        shortcutsJob?.cancel()
        reloadJob?.cancel()
        reloadJob =
            scope.launch {
                val loaded =
                    withContext(Dispatchers.IO) {
                        // Un paquete de iconos instalado o quitado cambia lo que hay que ofrecer.
                        packs.forget(changed)
                        val apps = loadApps()
                        apps to loadShortcuts(apps)
                    }
                // Una app actualizada puede traer otro icono: las vistas previas se vuelven a dibujar.
                previewIcons.clear()
                read.value = loaded
            }
    }

    /**
     * Solo los accesos directos: cambian a menudo (cada mensaje de una app de chat) y releer las
     * apps volvería a dibujar todos los iconos y cortaría un Trazo en curso.
     */
    private fun reloadShortcuts() {
        // Una recarga completa en curso ya traerá los accesos directos, y con los iconos nuevos.
        if (reloadJob?.isActive == true) return
        val apps = read.value?.first ?: return
        shortcutsJob?.cancel()
        shortcutsJob = scope.launch { read.value = apps to withContext(Dispatchers.IO) { loadShortcuts(apps) } }
    }

    /**
     * Pone a cada app su nombre e icono propios y su ocultación, y la lista vuelve a ir por orden
     * alfabético del nombre que se ve. Los accesos directos pasan a apuntar a esas apps, para que su
     * secundario diga el nombre propio.
     */
    private fun applyCustom(
        base: List<AppEntry>,
        shortcuts: List<ShortcutEntry>,
        own: Map<String, AppCustom>
    ): Pair<List<AppEntry>, List<ShortcutEntry>> {
        val previous = applied
        val apps =
            if (previous != null && previous.first === base && previous.second == own) {
                previous.third
            } else if (own.isEmpty()) {
                base
            } else {
                base.map { app -> own[app.key.toString()]?.let { app.customized(it) } ?: app }
                    .sortedAlphabetically(label = { it.label }, key = { it.key })
            }
        applied = Triple(base, own, apps)
        if (apps === base) return apps to shortcuts
        val byKey = apps.associateBy { it.key }
        return apps to shortcuts.map { shortcut ->
            val app = byKey[shortcut.app.key]
            if (app == null || app === shortcut.app) {
                shortcut
            } else {
                ShortcutEntry(shortcut.key, shortcut.label, app, shortcut.info, shortcut.isConversation)
            }
        }
    }

    private fun AppEntry.customized(own: AppCustom): AppEntry {
        val chosen = CustomIcon.parse(own.icon)
        // Un icono elegido que ya no está (paquete desinstalado, imagen borrada) deja el de la app.
        val drawn =
            when (chosen) {
                null -> null
                is CustomIcon.Pack -> packs.icon(chosen.packageName, chosen.drawable)
                is CustomIcon.Image -> images.load(chosen.file)
            }
        return AppEntry(
            key = key,
            label = own.label ?: label,
            component = component,
            user = user,
            // Con un icono propio, la copia de otro perfil también debe distinguirse.
            icon = drawn?.let { badged(it, user) }?.let { if (suspended || archived) dimmed(it) else it } ?: icon,
            updatedAt = updatedAt,
            originalLabel = label,
            originalIcon = icon,
            hidden = own.hidden,
            customIcon = chosen.takeIf { drawn != null },
            suspended = suspended,
            archived = archived,
            hideFromSuggestions = hideFromSuggestions,
            removal = removal,
            category = category
        )
    }

    /**
     * El icono de una app en pausa, a α 0,38 como todo lo que no se puede usar (docs/DISENO.md §2.6).
     * Va en el propio dibujo: así se ve igual en el dock, Zonas, Trazo, la barra y el Interior.
     */
    private fun dimmed(icon: Bitmap): Bitmap {
        val out = createBitmap(icon.width, icon.height)
        val paint = Paint().apply { alpha = (AlisioTokens.DISABLED_ALPHA * OPAQUE).roundToInt() }
        Canvas(out).drawBitmap(icon, 0f, 0f, paint)
        return out
    }

    // Cada app pregunta una vez por recarga: el sistema responde por paquete y usuario.
    private fun hiddenFromSuggestions(packageName: String, user: UserHandle): Boolean = try {
        launcherApps.shouldHideFromSuggestions(packageName, user)
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se ha podido saber si $packageName se puede sugerir", e)
        false
    }

    /** Abre la app. Devuelve `false` si ya no existe o el sistema no deja abrirla. */
    fun launch(app: AppEntry): Boolean = try {
        // Sin opciones de animación: One UI 9 las descarta (docs/PLAN.md §11).
        launcherApps.startMainActivity(app.component, app.user, null, null)
        true
    } catch (e: RuntimeException) {
        // SecurityException o ActivityNotFoundException: la app ha cambiado bajo nuestros pies.
        Log.w(TAG, "No se ha podido abrir ${app.key}", e)
        reload()
        false
    }

    fun launch(shortcut: ShortcutEntry): Boolean = try {
        launcherApps.startShortcut(shortcut.info, null, null)
        true
    } catch (e: RuntimeException) {
        // Solo el paquete: el id de un acceso directo de conversación puede llevar datos del contacto.
        Log.w(TAG, "No se ha podido abrir un acceso directo de ${shortcut.info.`package`}", e)
        reload()
        false
    }

    /**
     * Acepta el acceso directo que otra app pide fijar («Añadir a inicio», docs/IDEAS.md §2.3) y
     * devuelve su clave ([shortcutKey]), o `null` si el sistema ya no lo admite. Una vez fijado,
     * sale en la barra como cualquier otro: `loadShortcuts` lee también los fijados.
     */
    fun acceptPin(request: LauncherApps.PinItemRequest): String? {
        val info = request.shortcutInfo ?: return null
        return try {
            if (!request.isValid || !request.accept()) return null
            shortcutKey(info.`package`, info.id, userManager.getSerialNumberForUser(info.userHandle))
        } catch (e: RuntimeException) {
            // Petición caducada o rol de inicio perdido entre medias.
            Log.w(TAG, "No se ha podido fijar un acceso directo de ${info.`package`}", e)
            null
        }
    }

    /** Los accesos directos fijados a Alisio, para la copia de la configuración. */
    fun pinnedShortcuts(): List<Triple<String, String, Long>> = _shortcuts.value
        .filter { it.info.isPinned }
        .map { Triple(it.info.`package`, it.info.id, it.app.key.userSerial) }

    /**
     * Vuelve a fijar accesos directos al cargar una copia. El sistema no los copia, y `pinShortcuts`
     * sustituye los fijados de cada paquete: se suman a los que ya hubiera. El de una app que falta o
     * que ya no lo publica se queda fuera sin más.
     */
    fun repin(pins: List<Triple<String, String, Long>>) {
        if (!launcherApps.hasShortcutHostPermission()) return
        pins.groupBy { it.first to it.third }.forEach { (owner, group) ->
            val (packageName, serial) = owner
            val user = userManager.getUserForSerialNumber(serial) ?: android.os.Process.myUserHandle()
            try {
                val query = ShortcutQuery().setPackage(packageName).setQueryFlags(ShortcutQuery.FLAG_MATCH_PINNED)
                val current = launcherApps.getShortcuts(query, user).orEmpty().map { it.id }
                launcherApps.pinShortcuts(packageName, (current + group.map { it.second }).distinct(), user)
            } catch (e: RuntimeException) {
                Log.w(TAG, "No se han podido volver a fijar los accesos directos de $packageName", e)
            }
        }
        reloadShortcuts()
    }

    /**
     * Deja fijados justo [pins], para deshacer la carga de una copia: [repin] solo suma, y los que
     * trajo la copia se quedarían en la barra. Cada paquete que tiene fijados ahora o en [pins] pasa
     * a tener exactamente los suyos; una lista vacía los desfija todos.
     */
    fun setPinned(pins: List<Triple<String, String, Long>>) {
        if (!launcherApps.hasShortcutHostPermission()) return
        val wanted = pins.groupBy({ it.first to it.third }, { it.second })
        val owners = wanted.keys + pinnedShortcuts().map { it.first to it.third }
        owners.forEach { owner -> pinExactly(owner.first, owner.second, wanted[owner].orEmpty()) }
        reloadShortcuts()
    }

    /**
     * Quita un acceso fijado a Alisio («Añadir a inicio»): fuera de las pilas no hay otra forma de
     * quitarlo, y `pinShortcuts` sustituye los fijados del paquete, así que se pasan los demás.
     */
    fun unpin(shortcut: ShortcutEntry) {
        if (!launcherApps.hasShortcutHostPermission()) return
        val packageName = shortcut.info.`package`
        val serial = shortcut.app.key.userSerial
        val others =
            pinnedShortcuts().filter { it.first == packageName && it.third == serial && it.second != shortcut.info.id }
        pinExactly(packageName, serial, others.map { it.second })
        reloadShortcuts()
    }

    private fun pinExactly(packageName: String, serial: Long, ids: List<String>) {
        val user = userManager.getUserForSerialNumber(serial) ?: android.os.Process.myUserHandle()
        try {
            launcherApps.pinShortcuts(packageName, ids.distinct(), user)
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se han podido cambiar los accesos fijados de $packageName", e)
        }
    }

    /**
     * Si la app se instaló desde Play Store (`hasPlayListing`). Se lee del perfil de Alisio: una app
     * que solo está en otro perfil da `false`.
     */
    suspend fun installedFromPlay(app: AppEntry): Boolean = withContext(Dispatchers.IO) {
        try {
            hasPlayListing(
                appContext.packageManager.getInstallSourceInfo(app.component.packageName).installingPackageName
            )
        } catch (e: PackageManager.NameNotFoundException) {
            false
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se ha podido leer el instalador de ${app.key}", e)
            false
        }
    }

    /** Si [app] es del perfil en el que corre Alisio: los ajustes del sistema solo se abren para ese perfil. */
    fun ownProfile(app: AppEntry): Boolean = app.user == android.os.Process.myUserHandle()

    /** Abre los ajustes de notificaciones de la app en el sistema. Devuelve `false` si no se ha podido. */
    fun openNotificationSettings(app: AppEntry): Boolean = try {
        val intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, app.component.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se han podido abrir las notificaciones de ${app.key}", e)
        false
    }

    /**
     * Comparte el enlace de Play de la app con el selector del sistema. Devuelve `false` si no se ha podido.
     *
     * @param title el título del selector («Compartir WhatsApp»).
     */
    fun shareStoreLink(app: AppEntry, title: String): Boolean = try {
        val send =
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, app.label)
                .putExtra(Intent.EXTRA_TEXT, playStoreLink(app.component.packageName))
        appContext.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se ha podido compartir ${app.key}", e)
        false
    }

    /** Abre la ficha de la app en los ajustes del sistema. Devuelve `false` si no se ha podido. */
    fun openDetails(app: AppEntry): Boolean = try {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se ha podido abrir la ficha de ${app.key}", e)
        false
    }

    /**
     * Pide al sistema desinstalar la app (o, si es del sistema, quitar sus actualizaciones): es el
     * sistema quien pregunta y quien la quita, así que no hay deshacer. Al irse, la lista de apps se
     * recarga sola. Lo que se ofrece lo decide [AppEntry.removal]. Devuelve `false` si no se ha podido pedir.
     */
    fun uninstall(app: AppEntry): Boolean = try {
        val intent =
            Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null))
                // El perfil de la app, como hace Launcher3: sin él, el diálogo actúa sobre la copia del
                // perfil propio. Hoy solo se ofrece en ese perfil (`removalFor`), así que no cambia nada.
                .putExtra(Intent.EXTRA_USER, app.user)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se ha podido pedir desinstalar ${app.key}", e)
        false
    }

    /**
     * El icono propio de un acceso directo, o `null` si no tiene o no se deja leer. Se pide solo
     * para los pocos que enseña el Interior de app; al indexar, todos llevan el icono de su app.
     */
    suspend fun shortcutIcon(shortcut: ShortcutEntry): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val sizePx = iconSizePx(appContext, iconScale.value ?: IconScale.NORMAL)
            launcherApps
                .getShortcutIconDrawable(shortcut.info, appContext.resources.displayMetrics.densityDpi)
                ?.toBitmap(sizePx, sizePx)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Icono de acceso directo imposible de leer", e)
            null
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "Icono de acceso directo demasiado grande", e)
            null
        }
    }

    /**
     * Los iconos de [apps] dibujados con [style] y [shape], sin cambiar lo elegido: es lo que enseña
     * cada opción de estilo, de forma y de tamaño en los ajustes. Son pocos iconos y se guardan en
     * memoria hasta la próxima recarga de apps; una app que ya no está se queda con el icono que tenía.
     * Se dibujan al lado mayor: la muestra del tamaño grande los enseña así sin emborronarse. [mono]
     * es el color del Monocromo que se enseña; `null`, el elegido.
     */
    suspend fun previewIcons(
        style: IconStyle,
        shape: IconShape,
        apps: List<AppEntry>,
        fallback: PackFallback,
        mono: MonoTint? = null
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val sizePx = largestIconSizePx(appContext)
        // El paquete solo se lee si algún icono no está ya dibujado.
        val pack by lazy { (style as? IconStyle.Pack)?.let { packs.pack(it.packageName) } }
        val fallbackId = if (style is IconStyle.Pack) fallback.id else ""
        val colors = currentMono(mono ?: monoTint.value)
        val monoId = if (style == IconStyle.Monochrome) hexOf(colors.tint) else ""
        apps.map { app ->
            previewIcons.getOrPut(style.id + monoId + "|" + fallbackId + "|" + shape.id + "|" + app.key) {
                val info =
                    try {
                        launcherApps
                            .getActivityList(app.component.packageName, app.user)
                            .firstOrNull { it.componentName == app.component }
                    } catch (e: RuntimeException) {
                        // Perfil bloqueado o app desinstalada mientras se pedía.
                        Log.w(TAG, "No se ha podido leer ${app.key} para su vista previa", e)
                        null
                    }
                if (info == null) {
                    app.icon
                } else {
                    val (packIcon, packLayers) = packDrawables(pack, app.component, fallback)
                    safeIcon(info.getIcon(0), packIcon, style, shape, sizePx, colors, packLayers)
                        ?.let { badged(it, app.user) }
                        ?: createBitmap(sizePx, sizePx)
                }
            }
        }
    }

    /**
     * Hasta [limit] apps de [apps] que el paquete [style] no trae, para enseñar cómo quedan con cada
     * opción de «Apps fuera del paquete». Vacío si el paquete no se deja leer, las trae todas o no
     * trae capas para vestirlas: entonces las dos opciones dibujarían lo mismo y el grupo no sale.
     */
    suspend fun uncoveredApps(style: IconStyle.Pack, apps: List<AppEntry>, limit: Int): List<AppEntry> =
        withContext(Dispatchers.IO) {
            val pack = packs.pack(style.packageName) ?: return@withContext emptyList()
            if (!pack.hasFallbackLayers) return@withContext emptyList()
            apps.asSequence().filter { pack.drawableName(it.component) == null }.take(limit).toList()
        }

    /**
     * Las [limit] apps de [apps] cuyo icono del sistema (`IconStyle.System`) más se aparta del de color:
     * la muestra de «Del sistema» en los ajustes, para que no salga igual que «A color». Compara los
     * dos dibujos a [SAMPLE_COMPARE_DP] dp, píxel a píxel. Vacía si ninguna se distingue.
     */
    suspend fun systemSampleApps(apps: List<AppEntry>, shape: IconShape, limit: Int): List<AppEntry> =
        withContext(Dispatchers.IO) {
            val sizePx = (SAMPLE_COMPARE_DP * appContext.resources.displayMetrics.density).roundToInt()
            val mono = currentMono()
            apps
                .mapNotNull { app ->
                    val drawable = iconDrawable(app) ?: return@mapNotNull null
                    val color = tryRender(drawable, null, IconStyle.Color, shape, sizePx, mono)
                    val system = tryRender(drawable, null, IconStyle.System, shape, sizePx, mono)
                    if (color == null || system == null) null else app to pixelDifference(color, system)
                }.filter { it.second > 0L }
                .sortedByDescending { it.second }
                .take(limit)
                .map { it.first }
        }

    /** Las [limit] primeras apps de [apps] con capa monocroma propia (Android 13 y siguientes). */
    suspend fun monochromeLayerApps(apps: List<AppEntry>, limit: Int): List<AppEntry> = withContext(Dispatchers.IO) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
            return@withContext emptyList()
        }
        apps
            .asSequence()
            .filter { app ->
                (iconDrawable(app) as? android.graphics.drawable.AdaptiveIconDrawable)?.monochrome != null
            }.take(limit)
            .toList()
    }

    /** El dibujo del sistema para [app], o `null` si ya no está o su perfil está bloqueado. */
    private fun iconDrawable(app: AppEntry): Drawable? = try {
        launcherApps
            .getActivityList(app.component.packageName, app.user)
            .firstOrNull { it.componentName == app.component }
            ?.getIcon(0)
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se ha podido leer ${app.key} para la muestra", e)
        null
    }

    private fun loadApps(): List<AppEntry> {
        val style = iconStyle.value ?: IconStyle.Color
        val shape = iconShape.value ?: IconShape.ROUNDED
        val sizePx = iconSizePx(appContext, iconScale.value ?: IconScale.NORMAL)
        val packName = (style as? IconStyle.Pack)?.packageName
        val fallback = packFallback.value ?: PackFallback.ORIGINAL
        // Con la versión del paquete en el aspecto, actualizar el paquete vuelve a dibujar todas las apps.
        val packVersion = packName?.let(::updatedAt) ?: 0L
        val mono = currentMono()
        // Las apps fuera del paquete solo cambian de aspecto con un paquete elegido, y el color solo
        // cuenta en el Monocromo: así cambiar el acento no suelta la caché de los otros estilos.
        val lookStyle =
            when {
                packName != null -> style.id + "+" + fallback.id
                style == IconStyle.Monochrome -> style.id + hexOf(mono.tint)
                else -> style.id
            }
        val theme = systemThemeToken().also { systemTheme = it }
        val look = iconLook(lookStyle, shape.id, sizePx, packVersion, theme)
        iconCache.useLook(look)
        val used = HashSet<IconKey>()
        val apps = loadApps(IconRender(look, style, shape, sizePx, fallback, mono, packName), used)
        iconCache.retainOnly(look, used)
        return apps
    }

    /**
     * Tras un cambio de configuración: si cambió el modo oscuro o la paleta del sistema, los iconos
     * del sistema pueden ser otros sin que suba la versión de ninguna app, así que se vuelven a dibujar
     * todos (el aspecto nuevo suelta la caché). Un giro o el tamaño de letra no los tocan.
     */
    fun reloadIfSystemThemeChanged() {
        val loaded = systemTheme ?: return
        if (systemThemeToken() != loaded) reload()
    }

    /**
     * Huella del tema del sistema: modo oscuro y tonos de la paleta dinámica, que siguen al fondo y
     * al tema de One UI. Se lee de los recursos de la app, que el sistema pone al día en cada cambio
     * de configuración.
     */
    private fun systemThemeToken(): String {
        val resources = appContext.resources
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val palette =
            listOf(
                android.R.color.system_accent1_500,
                android.R.color.system_accent2_500,
                android.R.color.system_accent3_500,
                android.R.color.system_neutral1_500
            ).joinToString(",") { resources.getColor(it, null).toString() }
        return "$night:$palette"
    }

    /** Cómo se dibujan los iconos en una carga. El paquete solo se lee si falta algún dibujo. */
    private inner class IconRender(
        val look: String,
        val style: IconStyle,
        val shape: IconShape,
        val sizePx: Int,
        val fallback: PackFallback,
        val mono: MonoColors,
        packName: String?
    ) {
        // `IconPackCatalog` guarda el paquete leído y lo suelta en `forget` cuando se actualiza.
        val pack: IconPack? by lazy { packName?.let { packs.pack(it) } }
    }

    // De uno en uno a propósito: repartir los iconos entre 2, 4 u 8 hilos tardó lo mismo en el S26
    // (docs/PLAN.md §11, fase 5). Casi todo el tiempo se va la primera vez que el proceso lee cada
    // app: una segunda lectura completa tarda la quinta parte. Con la caché, lo normal es no leer
    // ni dibujar casi ninguno.
    private fun loadApps(render: IconRender, used: MutableSet<IconKey>): List<AppEntry> = launcherApps.profiles
        .flatMap { user ->
            val serial = userManager.getSerialNumberForUser(user)
            val unsuggested = HashMap<String, Boolean>()
            val versions = HashMap<String, Long>()
            launcherApps.getActivityList(null, user).map { info ->
                val packageName = info.componentName.packageName
                val flags = info.applicationInfo.flags
                val suspended = flags and ApplicationInfo.FLAG_SUSPENDED != 0
                val archived =
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && info.applicationInfo.isArchived
                val updatedAt = versions.getOrPut(packageName) { updatedAt(packageName) }
                val iconKey = IconKey(packageName, info.componentName.className, serial, updatedAt)
                used += iconKey
                val icon = cachedIcon(info, iconKey, render)
                AppEntry(
                    key = AppKey(packageName, info.componentName.className, serial),
                    label = info.label.toString(),
                    component = info.componentName,
                    user = user,
                    icon = if (suspended || archived) dimmed(icon) else icon,
                    updatedAt = updatedAt,
                    suspended = suspended,
                    archived = archived,
                    hideFromSuggestions = unsuggested.getOrPut(packageName) {
                        hiddenFromSuggestions(packageName, user)
                    },
                    removal =
                        removalFor(
                            system = flags and ApplicationInfo.FLAG_SYSTEM != 0,
                            updated = flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
                            ownProfile = user == android.os.Process.myUserHandle()
                        ),
                    category = appCategory(info.applicationInfo.category)
                )
            }
        }
        .filterNot { it.component.packageName == appContext.packageName }
        .sortedAlphabetically(label = { it.label }, key = { it.key })

    /** La categoría de Android en la de `core`, que no conoce `ApplicationInfo`. */
    private fun appCategory(category: Int): AppCategory = when (category) {
        ApplicationInfo.CATEGORY_GAME -> AppCategory.GAME
        ApplicationInfo.CATEGORY_AUDIO -> AppCategory.AUDIO
        ApplicationInfo.CATEGORY_VIDEO -> AppCategory.VIDEO
        ApplicationInfo.CATEGORY_IMAGE -> AppCategory.IMAGE
        ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> AppCategory.NEWS
        ApplicationInfo.CATEGORY_MAPS -> AppCategory.MAPS
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
        ApplicationInfo.CATEGORY_ACCESSIBILITY -> AppCategory.ACCESSIBILITY
        else -> AppCategory.UNDEFINED
    }

    /** Hora de la última instalación o actualización: la regla «versión nueva» de Ahora sale de aquí. */
    private fun updatedAt(packageName: String): Long = try {
        appContext.packageManager.getPackageInfo(packageName, 0).lastUpdateTime
    } catch (_: PackageManager.NameNotFoundException) {
        // Desinstalada mientras se leía la lista, o de un perfil que este usuario no ve.
        0L
    }

    /**
     * Un dibujo defectuoso de un paquete de iconos (enorme, o que falla al pintarse) no puede tumbar
     * la carga: el estilo está guardado y Alisio se cerraría en cada arranque. Esa app usa su icono a color.
     */
    private fun safeIcon(
        drawable: Drawable,
        packIcon: Drawable?,
        style: IconStyle,
        shape: IconShape,
        sizePx: Int,
        mono: MonoColors,
        packLayers: PackLayers? = null
    ): Bitmap? = tryRender(drawable, packIcon, style, shape, sizePx, mono, packLayers)
        ?: tryRender(drawable, null, IconStyle.Color, shape, sizePx, mono)

    /**
     * Lo que dibuja una app con [pack]: su dibujo del paquete y, si no tiene y se ha pedido vestir
     * las apps fuera del paquete, las capas con que el paquete las viste.
     */
    private fun packDrawables(
        pack: IconPack?,
        component: ComponentName,
        fallback: PackFallback
    ): Pair<Drawable?, PackLayers?> {
        if (pack == null) return null to null
        val icon = pack.iconFor(component)
        if (icon != null || fallback != PackFallback.PACK) return icon to null
        return null to pack.layersFor(component)
    }

    /**
     * El icono de [info] con el aspecto de [render]: de la caché si ya está dibujado y, si no, se lee
     * del sistema y se dibuja. Un icono que no se deja dibujar de ninguna forma sale en blanco antes
     * que cerrar Alisio, y no se guarda: la próxima recarga lo vuelve a intentar.
     */
    private fun cachedIcon(info: LauncherActivityInfo, key: IconKey, render: IconRender): Bitmap {
        iconCache.get(render.look, key)?.let { return it }
        val (packIcon, packLayers) = packDrawables(render.pack, info.componentName, render.fallback)
        val drawn =
            safeIcon(info.getIcon(0), packIcon, render.style, render.shape, render.sizePx, render.mono, packLayers)
                ?.let { badged(it, info.user) }
                ?: return createBitmap(render.sizePx, render.sizePx)
        iconCache.put(render.look, key, drawn)
        return drawn
    }

    /**
     * [icon] con la insignia del perfil de [user] (trabajo, Dual Messenger), dibujada dentro del
     * bitmap para que la copia se distinga igual en el dock, Zonas, Trazo y la barra. Del perfil
     * propio, o si el sistema no la deja dibujar, sale tal cual.
     */
    private fun badged(icon: Bitmap, user: UserHandle): Bitmap {
        if (user == android.os.Process.myUserHandle()) return icon
        return try {
            appContext.packageManager
                .getUserBadgedIcon(icon.toDrawable(appContext.resources), user)
                .toBitmap(icon.width, icon.height, Bitmap.Config.ARGB_8888)
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se ha podido poner la insignia del perfil $user", e)
            icon
        }
    }

    private fun tryRender(
        drawable: Drawable,
        packIcon: Drawable?,
        style: IconStyle,
        shape: IconShape,
        sizePx: Int,
        mono: MonoColors,
        packLayers: PackLayers? = null
    ): Bitmap? = try {
        // La superficie del Monocromo solo se usa en ese estilo; los demás siguen con la de siempre.
        val surface = if (style == IconStyle.Monochrome) mono.surface else MONO_SURFACE
        renderIcon(drawable, packIcon, style, shape, sizePx, mono.tint, surface, packLayers)
    } catch (e: RuntimeException) {
        Log.w(TAG, "Icono imposible de dibujar con $style", e)
        null
    } catch (e: OutOfMemoryError) {
        Log.w(TAG, "Icono demasiado grande con $style", e)
        null
    }

    /** Solo el launcher activo puede leerlos (`hasShortcutHostPermission`); si no, lista vacía. */
    private fun loadShortcuts(apps: List<AppEntry>): List<ShortcutEntry> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        // Con varias actividades de inicio en un paquete, el acceso directo se asocia a la primera.
        val appByPackage = apps.groupBy { it.component.packageName to it.key.userSerial }.mapValues { it.value.first() }
        val query =
            ShortcutQuery().setQueryFlags(
                ShortcutQuery.FLAG_MATCH_DYNAMIC or ShortcutQuery.FLAG_MATCH_MANIFEST or ShortcutQuery.FLAG_MATCH_PINNED
            )
        return launcherApps.profiles.flatMap { user ->
            val serial = userManager.getSerialNumberForUser(user)
            val infos =
                try {
                    launcherApps.getShortcuts(query, user).orEmpty()
                } catch (e: RuntimeException) {
                    // Perfil bloqueado o permiso retirado entre la comprobación y la consulta.
                    Log.w(TAG, "No se han podido leer los accesos directos de $user", e)
                    emptyList()
                }
            infos.mapNotNull { info ->
                val app = appByPackage[info.`package` to serial] ?: return@mapNotNull null
                val label = (info.shortLabel ?: info.longLabel)?.toString()?.takeIf { it.isNotBlank() }
                if (!info.isEnabled || label == null) return@mapNotNull null
                ShortcutEntry(
                    key = shortcutKey(info.`package`, info.id, serial),
                    label = label,
                    app = app,
                    info = info,
                    // Las apps de mensajería publican sus conversaciones con la categoría de conversación o
                    // como destinos para compartir (WhatsApp, Discord y Mensajes usan `…SHARE_TARGET…`).
                    isConversation =
                        info.categories.orEmpty().any {
                            it == CONVERSATION_CATEGORY || it.contains(SHARE_TARGET_MARK, ignoreCase = true)
                        }
                )
            }
        }
    }

    private companion object {
        const val TAG = "AppsRepository"
        const val OPAQUE = 255
        const val CONVERSATION_CATEGORY = "android.shortcut.conversation"
        const val SHARE_TARGET_MARK = "SHARE_TARGET"

        // El lado al que se comparan los dibujos de color y del sistema: el de las teselas de estilo.
        const val SAMPLE_COMPARE_DP = 40
    }

    /** La suma de las diferencias de canal entre dos bitmaps del mismo tamaño: 0 si son iguales. */
    private fun pixelDifference(a: Bitmap, b: Bitmap): Long {
        val count = a.width * a.height
        val left = IntArray(count).also { a.getPixels(it, 0, a.width, 0, 0, a.width, a.height) }
        val right = IntArray(count).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        var total = 0L
        for (i in 0 until count) {
            val x = left[i]
            val y = right[i]
            var shift = 0
            while (shift < Int.SIZE_BITS) {
                total += kotlin.math.abs(((x ushr shift) and OPAQUE) - ((y ushr shift) and OPAQUE))
                shift += Byte.SIZE_BITS
            }
        }
        return total
    }

    /**
     * Los colores del Monocromo con [tint] (por defecto, el elegido). Sin acento publicado aún, el
     * blanco de siempre: la carga ya espera al acento cuando hace falta (ver `init`).
     */
    private fun currentMono(tint: MonoTint? = monoTint.value): MonoColors {
        val accent = iconAccent.value
        return if (tint == MonoTint.ACCENT && accent != null) {
            monoColors(MonoTint.ACCENT, accent)
        } else {
            monoColors(MonoTint.LIGHT, 0)
        }
    }
}
