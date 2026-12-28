package dev.jesusmolano.alisio

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import dev.jesusmolano.alisio.core.backup.BackupProblem
import dev.jesusmolano.alisio.core.backup.backupFileName
import dev.jesusmolano.alisio.core.icons.CustomIcon
import dev.jesusmolano.alisio.core.lock.LockAction
import dev.jesusmolano.alisio.data.backup.BackupFailed
import dev.jesusmolano.alisio.data.backup.BackupLoaded
import dev.jesusmolano.alisio.feature.settings.BackupActions
import dev.jesusmolano.alisio.feature.settings.BackupResult
import dev.jesusmolano.alisio.feature.settings.WallpaperActions
import dev.jesusmolano.alisio.ui.components.ImageTarget
import java.time.LocalDate
import kotlinx.coroutines.launch

private const val BACKUP_MIME = "application/json"

/**
 * Los selectores del sistema que devuelven un archivo o una imagen (fotos, carpeta de fondos, copia
 * de la configuración, fondo de pantalla) y lo que se hace con lo elegido. Registra sus selectores al
 * construirse: va como inicializador de propiedad de [MainActivity], justo después de
 * [PermissionRequests], para no cambiar el orden de registro.
 */
internal class SystemPickers(private val activity: MainActivity) {
    // A quién va la imagen pedida al selector de fotos. Se guarda con el estado de la actividad: si se
    // rehace con el selector abierto, el resultado llega a la instancia nueva y esta sabe qué hacer.
    var imageTarget: ImageTarget? = null

    // Lo que quien la pidió hace después (cerrar su hoja); solo existe en la instancia que la pidió.
    private var onImagePicked: (() -> Unit)? = null
    private val pickImageRequest =
        activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            // Si el selector salió a media pantalla no hubo onStop que gastara la marca: se gasta aquí.
            activity.leavingForSystemSettings = false
            val target = imageTarget
            val then = onImagePicked
            imageTarget = null
            onImagePicked = null
            if (uri != null && target != null) activity.lifecycleScope.launch { onImageChosen(target, uri, then) }
        }

    /**
     * La carpeta de los fondos que rotan, con el selector de carpetas del sistema. Se guarda su
     * permiso para siempre y se pone la primera imagen en el acto, para ver el resultado al volver.
     */
    private val pickWallpaperFolder =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            activity.leavingForSystemSettings = false
            val container = (activity.application as AlisioApp).container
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

    val wallpaperActions by lazy {
        WallpaperActions(
            rotation = (activity.application as AlisioApp).container.wallpaperRotation,
            pickFolder = {
                activity.leavingForSystemSettings = true
                try {
                    pickWallpaperFolder.launch(null)
                } catch (_: ActivityNotFoundException) {
                    activity.leavingForSystemSettings = false
                    activity.pendingNotice = activity.getString(R.string.backup_no_picker)
                }
            },
            openApps = ::openWallpaperApps,
            next = {
                val container = (activity.application as AlisioApp).container
                container.settings.prefs.value?.let { prefs ->
                    container.launchDetached { container.wallpaperRotation.rotateIfDue(prefs, force = true) }
                }
            }
        )
    }

    // Cada selector de la copia atiende su resultado aquí mismo, sin depender de quien lo abrió: si
    // la actividad se rehace con el selector abierto, el archivo elegido llega a la instancia nueva.
    private val createBackupFile =
        activity.registerForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME)) { uri ->
            // Como con el selector de fotos: si no hubo onStop que gastara la marca, se gasta aquí.
            activity.leavingForSystemSettings = false
            if (uri != null) activity.lifecycleScope.launch { saveBackup(uri) }
        }
    private val openBackupFile =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            activity.leavingForSystemSettings = false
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
    val backupActions =
        BackupActions(
            save = {
                (activity.application as AlisioApp).container.appLock.guard(LockAction.SEE_HIDDEN_LIST, null, null) {
                    pickBackupFile { createBackupFile.launch(backupFileName(LocalDate.now())) }
                    true
                }
            },
            load = {
                (activity.application as AlisioApp).container.appLock.guard(LockAction.UNHIDE_APP, null, null) {
                    pickBackupFile {
                        openBackupFile.launch(arrayOf(BACKUP_MIME, "text/plain", "application/octet-stream"))
                    }
                    true
                }
            }
        )

    /** Lanza el selector de documentos con [launch]. */
    private fun pickBackupFile(launch: () -> Unit) {
        activity.leavingForSystemSettings = true
        try {
            launch()
        } catch (_: ActivityNotFoundException) {
            activity.leavingForSystemSettings = false
            activity.pendingNotice = activity.getString(R.string.backup_no_picker)
        }
    }

    private suspend fun saveBackup(uri: Uri) {
        val saved = (activity.application as AlisioApp).container.backup.export(uri)
        val message = if (saved) R.string.backup_saved else R.string.backup_save_failed
        activity.pendingNotice = activity.getString(message)
    }

    /**
     * Carga la copia en el ámbito de la aplicación: rehacer la actividad a mitad dejaría la
     * configuración a medias. Si faltan apps, su hoja sale antes que la barra de deshacer, que solo
     * aparece al cerrarla: abierta, la hoja la taparía y sus segundos correrían sin verse.
     */
    private fun loadBackup(uri: Uri) {
        val container = (activity.application as AlisioApp).container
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
                        activity.pendingNotice = activity.getString(message)
                        return@launchDetached
                    }
                }
            val result = BackupResult(loaded.missing) { container.launchDetached { loaded.undo() } }
            if (result.missing.isEmpty()) {
                activity.pendingUndo = activity.getString(R.string.backup_loaded) to result.undo
            } else {
                activity.backupMissing = result
            }
        }
    }

    /**
     * Guarda la imagen elegida en el selector de fotos y la pone en [target], con su «Deshacer».
     * [then] es lo que hace después quien la pidió, si sigue ahí.
     */
    private suspend fun onImageChosen(target: ImageTarget, uri: Uri, then: (() -> Unit)?) {
        val container = (activity.application as AlisioApp).container
        if (target is ImageTarget.Wallpaper) {
            // Fuera del ámbito de la actividad: poner el fondo la rehace, y eso no debe cortarlo.
            container.launchDetached {
                if (!container.wallpaperRotation.set(uri)) {
                    activity.pendingNotice = activity.getString(R.string.wallpaper_failed)
                }
            }
            then?.invoke()
            return
        }
        val image = container.customImages.import(uri)
        if (image == null) {
            activity.pendingNotice = activity.getString(R.string.icon_image_failed)
            return
        }
        activity.pendingUndo =
            when (target) {
                is ImageTarget.App -> {
                    val label =
                        container.appsRepository.apps.value
                            ?.firstOrNull { it.key.toString() == target.key }
                            ?.label
                            .orEmpty()
                    activity.getString(R.string.undo_icon_changed, label) to
                        container.appCustom.setIcon(target.key, CustomIcon.Image(image))
                }

                is ImageTarget.Stack ->
                    activity.getString(R.string.undo_stack_image) to
                        container.homeConfig.setStackImage(target.position, image)

                is ImageTarget.SwipeStack ->
                    activity.getString(R.string.undo_stack_image) to
                        container.iconGestures.setStackImage(target.owner, image)

                ImageTarget.Wallpaper -> return
            }
        then?.invoke()
    }

    /**
     * El selector de fotos del sistema, solo imágenes. No pide permisos: el sistema da acceso a la
     * elegida y nada más. Al volver siguen abiertos los ajustes o Zonas, como al volver de los ajustes
     * del sistema.
     */
    fun pickImage(target: ImageTarget, onPicked: () -> Unit) {
        imageTarget = target
        onImagePicked = onPicked
        activity.leavingForSystemSettings = true
        try {
            pickImageRequest.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            activity.leavingForSystemSettings = false
            imageTarget = null
            onImagePicked = null
            activity.pendingNotice = activity.getString(R.string.icon_image_failed)
        }
    }

    /** Una foto como fondo del Inicio: la pone Alisio, sin pasar por otra app. */
    fun pickWallpaper() = pickImage(ImageTarget.Wallpaper) {}

    /**
     * Las apps que ponen fondos, para lo que una foto no cubre (fondos animados, colecciones). El
     * resultado depende de la app elegida: Google Fotos, por ejemplo, puede fallar con su propio aviso.
     */
    fun openWallpaperApps() {
        activity.leavingForSystemSettings = true
        // El selector existe siempre: si ninguna app pone fondos, es él quien lo dice.
        activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null))
    }
}
