package dev.jesusmolano.alisio.data.wallpaper

import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import android.util.Size
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.jesusmolano.alisio.core.wallpaper.WallpaperFit
import dev.jesusmolano.alisio.core.wallpaper.WallpaperGeometry
import dev.jesusmolano.alisio.core.wallpaper.fitWallpaper
import dev.jesusmolano.alisio.core.wallpaper.isWallpaperImage
import dev.jesusmolano.alisio.core.wallpaper.nextWallpaper
import dev.jesusmolano.alisio.core.wallpaper.wallpaperOrder
import dev.jesusmolano.alisio.data.settings.Prefs
import java.io.IOException
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Context.wallpaperStore by preferencesDataStore("wallpaper")

private const val TAG = "WallpaperRotation"

// Para saber si es clara basta la foto a una décima parte.
private const val COLOR_SAMPLE = 10

// Una ampliación mayor sería una lectura rara, no lo que hace el sistema.
private const val MAX_SYSTEM_ZOOM = 1.5f
private val LAST_DAY = longPreferencesKey("last_day")
private val LAST_INDEX = intPreferencesKey("last_index")

/** Una imagen de la carpeta de fondos. */
class FolderImage(val uri: Uri, val name: String)

/**
 * Una foto elegida para el fondo, reducida para encuadrarla.
 *
 * @property geometry la foto original, que es la que se pone, en la pantalla para la que se abrió.
 * @property light si con ella el sistema dará el fondo por claro: el velo del Inicio depende de eso.
 */
class WallpaperPhoto(val bitmap: Bitmap, val geometry: WallpaperGeometry, val light: Boolean)

/**
 * Fondos que rotan (docs/IDEAS.md, bloque «Seña propia»): una imagen nueva de la carpeta elegida
 * cada día, puesta al salir del Inicio. No hay trabajo en segundo plano: si un día no se mira el
 * Inicio, ese día no cambia. Lo puesto y cuándo se guarda aparte de las preferencias, porque no es
 * una opción y no debe viajar en la copia de la configuración.
 */
class WallpaperRotation(context: Context) {
    private val appContext = context.applicationContext
    private val store = appContext.wallpaperStore

    // Volver al Inicio dos veces seguidas no pone dos fondos.
    private val changing = Mutex()

    /** Si la carpeta sigue concedida: el permiso se pierde al borrarla o al quitarlo en el sistema. */
    fun hasAccess(folder: String): Boolean =
        appContext.contentResolver.persistedUriPermissions.any { it.uri.toString() == folder && it.isReadPermission }

    /** Guarda el permiso de la carpeta recién elegida para que dure más allá de este arranque. */
    fun keepAccess(folder: Uri): Boolean = try {
        appContext.contentResolver.takePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        true
    } catch (e: SecurityException) {
        Log.w(TAG, "El sistema no deja guardar el permiso de la carpeta", e)
        false
    }

    /** El nombre de la carpeta, como lo enseña el selector del sistema; `null` si ya no se puede leer. */
    suspend fun folderName(folder: String): String? = withContext(Dispatchers.IO) {
        try {
            val tree = folder.toUri()
            val document = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            appContext.contentResolver.query(
                document,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se ha podido leer el nombre de la carpeta", e)
            null
        }
    }

    /** Las imágenes de la carpeta (sin entrar en subcarpetas), en su orden. Vacía si no se puede leer. */
    suspend fun images(folder: String): List<FolderImage> = withContext(Dispatchers.IO) {
        try {
            val tree = folder.toUri()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(
                tree,
                DocumentsContract.getTreeDocumentId(tree)
            )
            val found =
                appContext.contentResolver.query(
                    children,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    buildList {
                        while (cursor.moveToNext()) {
                            val name = cursor.getString(1)
                            if (!isWallpaperImage(name, cursor.getString(2))) continue
                            add(
                                FolderImage(
                                    DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0)),
                                    name
                                )
                            )
                        }
                    }
                }.orEmpty()
            wallpaperOrder(found) { it.name }
        } catch (e: RuntimeException) {
            // Carpeta borrada, permiso retirado o proveedor que ya no está.
            Log.w(TAG, "No se ha podido leer la carpeta de fondos", e)
            emptyList()
        }
    }

    /** La posición de la imagen puesta ahora, o `null` si aún no se ha puesto ninguna. */
    suspend fun currentIndex(): Int? {
        val stored = store.data.catch { emit(emptyPreferences()) }.first()
        return if (stored[LAST_DAY] == null) null else stored[LAST_INDEX]
    }

    /**
     * Al salir del Inicio: si está encendido y hoy aún no se ha cambiado, pone la siguiente imagen.
     * Con [force] la pone aunque ya se haya cambiado hoy («Pasar a la siguiente» de los ajustes).
     * Devuelve `true` si ha cambiado el fondo.
     */
    suspend fun rotateIfDue(prefs: Prefs, force: Boolean = false): Boolean {
        val folder = prefs.wallpaperFolder ?: return false
        if (!prefs.wallpaperRotation) return false
        return changing.withLock {
            val stored = store.data.catch { emit(emptyPreferences()) }.first()
            val today = LocalDate.now().toEpochDay()
            val lastDay = stored[LAST_DAY].takeUnless { force }
            // Ya cambiado hoy: ni se pregunta al proveedor de la carpeta, que es lo que tarda.
            if (lastDay != null && lastDay >= today) return@withLock false
            // Los permisos guardados se piden al sistema: fuera del hilo principal.
            if (!withContext(Dispatchers.IO) { hasAccess(folder) }) return@withLock false
            val images = images(folder)
            val index =
                if (force) {
                    nextWallpaper(today, lastDay = today - 1, lastIndex = stored[LAST_INDEX] ?: -1, count = images.size)
                } else {
                    nextWallpaper(today, lastDay, stored[LAST_INDEX] ?: 0, images.size)
                }
                    ?: return@withLock false
            val metrics = appContext.resources.displayMetrics
            // El Inicio es vertical: con el teléfono apaisado, la pantalla se mide igual.
            val screenWidth = minOf(metrics.widthPixels, metrics.heightPixels)
            val screenHeight = maxOf(metrics.widthPixels, metrics.heightPixels)
            val done =
                apply(images[index].uri) { width, height -> fitWallpaper(width, height, screenWidth, screenHeight) }
            if (!done) return@withLock false
            try {
                store.edit {
                    it[LAST_DAY] = today
                    it[LAST_INDEX] = index
                }
            } catch (e: IOException) {
                Log.w(TAG, "No se ha podido apuntar el fondo puesto", e)
            }
            true
        }
    }

    /**
     * Lee una foto para encuadrarla en una pantalla de [screenWidth] × [screenHeight]; `null` si no se
     * puede. Una de la nube se descarga aquí, así que puede tardar.
     */
    suspend fun open(uri: Uri, screenWidth: Int, screenHeight: Int): WallpaperPhoto? = withContext(Dispatchers.IO) {
        try {
            lateinit var geometry: WallpaperGeometry
            val source = ImageDecoder.createSource(appContext.contentResolver, uri)
            val bitmap =
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val (width, height) = info.size.width to info.size.height
                    geometry = WallpaperGeometry(width, height, screenWidth, screenHeight, systemZoom())
                    val scale = geometry.previewScale()
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            WallpaperPhoto(bitmap, geometry, isLight(source, screenWidth, screenHeight))
        } catch (e: IOException) {
            Log.w(TAG, "No se ha podido abrir la foto", e)
            null
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se ha podido abrir la foto", e)
            null
        }
    }

    /**
     * Cuánto amplía el sistema el fondo del Inicio: Android lo dibuja algo mayor que la pantalla para poder
     * alejarlo al abrir la persiana. No hay API que lo diga, solo este recurso de Android; sin él, nada.
     */
    @SuppressLint("DiscouragedApi")
    private fun systemZoom(): Float {
        val resources = Resources.getSystem()
        val id = resources.getIdentifier("config_wallpaperMaxScale", "dimen", "android")
        if (id == 0) return 1f
        return try {
            resources.getFloat(id).coerceIn(1f, MAX_SYSTEM_ZOOM)
        } catch (e: Resources.NotFoundException) {
            Log.w(TAG, "No se ha podido leer cuánto amplía el sistema el fondo", e)
            1f
        }
    }

    /** La misma cuenta que hará el sistema con el fondo puesto, sobre una muestra pequeña de su centro. */
    private fun isLight(source: ImageDecoder.Source, screenWidth: Int, screenHeight: Int): Boolean {
        val sample =
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // En memoria normal: `WallpaperColors` lee los píxeles, y los de una imagen en la GPU no se dejan.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.crop(
                    fitWallpaper(
                        info.size.width,
                        info.size.height,
                        (screenWidth / COLOR_SAMPLE).coerceAtLeast(1),
                        (screenHeight / COLOR_SAMPLE).coerceAtLeast(1)
                    )
                )
            }
        return WallpaperColors.fromBitmap(sample).colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
    }

    /**
     * Pone una imagen elegida a mano y encuadrada ([open]). Cuenta como el cambio de hoy: con los fondos que rotan
     * encendidos, al salir del Inicio la carpeta la taparía en el acto. Devuelve `false` si no se
     * puede leer.
     */
    suspend fun set(uri: Uri, fit: WallpaperFit): Boolean = changing.withLock {
        if (!apply(uri) { _, _ -> fit }) return@withLock false
        try {
            store.edit { it[LAST_DAY] = LocalDate.now().toEpochDay() }
        } catch (e: IOException) {
            Log.w(TAG, "No se ha podido apuntar el fondo puesto", e)
        }
        true
    }

    /** Una miniatura de la imagen para la vista previa de los ajustes; `null` si no se puede leer. */
    suspend fun thumbnail(uri: Uri, sizePx: Int): Bitmap? = withContext(Dispatchers.IO) {
        try {
            appContext.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
        } catch (e: IOException) {
            Log.w(TAG, "No se ha podido leer la miniatura de un fondo", e)
            null
        } catch (e: RuntimeException) {
            Log.w(TAG, "No se ha podido leer la miniatura de un fondo", e)
            null
        }
    }

    /**
     * Pone la imagen como fondo del Inicio (no de la pantalla de bloqueo). Se decodifica ya
     * recortada a la pantalla ([fit]): una foto de 50 Mpx no cabe entera en memoria. El velo del
     * Inicio se ajusta solo, porque escucha el cambio de colores del fondo (`rememberLightWallpaper`).
     */
    private suspend fun apply(uri: Uri, fit: (width: Int, height: Int) -> WallpaperFit): Boolean = withContext(
        Dispatchers.IO
    ) {
        try {
            val bitmap =
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(appContext.contentResolver, uri)) {
                        decoder,
                        info,
                        _
                    ->
                    decoder.crop(fit(info.size.width, info.size.height))
                }
            WallpaperManager.getInstance(appContext).setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
            true
        } catch (e: IOException) {
            Log.w(TAG, "No se ha podido poner el fondo", e)
            false
        } catch (e: RuntimeException) {
            // Imagen dañada, en la nube sin descargar o demasiado grande incluso reducida.
            Log.w(TAG, "No se ha podido poner el fondo", e)
            false
        }
    }
}

private fun ImageDecoder.crop(fit: WallpaperFit) {
    setTargetSize(fit.width, fit.height)
    crop = Rect(fit.left, fit.top, fit.left + fit.cropWidth, fit.top + fit.cropHeight)
}
