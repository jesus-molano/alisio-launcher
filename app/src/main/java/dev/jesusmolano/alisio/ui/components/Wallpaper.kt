package dev.jesusmolano.alisio.ui.components

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import dev.jesusmolano.alisio.core.theme.WALLPAPER_ACCENT
import dev.jesusmolano.alisio.core.theme.wallpaperAccent
import dev.jesusmolano.alisio.core.wallpaper.VEIL_MIDDLE
import dev.jesusmolano.alisio.core.wallpaper.previewVeilStops
import dev.jesusmolano.alisio.core.wallpaper.veilStops
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.GraphiteSurfaces
import dev.jesusmolano.alisio.ui.theme.accentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * El velo que oscurece el fondo de pantalla para que el texto claro se lea (docs/DISENO.md §3): un
 * degradado vertical del color de fondo, más denso abajo. Lo usan el Inicio y sus vistas previas.
 *
 * @param dim factor de la opción elegida en los ajustes.
 * @param lightWallpaper lo que devuelve [rememberLightWallpaper].
 * @param overHome el velo se pinta encima del Inicio real, que ya lleva el suyo (la miniatura de los
 *   ajustes): solo añade lo que falta para que el conjunto se vea como el Inicio.
 * @param bleed lo que el velo sigue por debajo, tapado por otra cosa (la hoja de los ajustes): el
 *   degradado acaba [bleed] antes del borde y ese tramo lleva el tono de abajo, así lo visible se ve
 *   igual que sin él.
 * @param clear cuánto se quita del velo de arriba ([veilStops]); se lee al dibujar.
 */
fun Modifier.wallpaperVeil(
    dim: Float,
    lightWallpaper: Boolean,
    overHome: Boolean = false,
    bleed: Dp = 0.dp,
    clear: () -> Float = { 0f }
): Modifier {
    // Siempre el grafito, sin tinte ni tono: el velo es para leer sobre el fondo y debe oscurecer
    // igual con cualquier superficie elegida.
    val veil = GraphiteSurfaces.background
    return drawBehind {
        val stops =
            if (overHome) previewVeilStops(dim, lightWallpaper, clear()) else veilStops(dim, lightWallpaper, clear())
        drawRect(
            Brush.verticalGradient(
                0f to veil.copy(alpha = stops.top),
                VEIL_MIDDLE to veil.copy(alpha = stops.middle),
                1f to veil.copy(alpha = stops.bottom),
                // Pasado endY el degradado se queda en su último color (TileMode.Clamp).
                endY = (size.height - bleed.toPx()).coerceAtLeast(0f)
            )
        )
    }
}

/**
 * «Atenuar el Inicio» de la escena Noche: un velo uniforme del mismo grafito que [wallpaperVeil],
 * encima de él y debajo del contenido. [alpha] se lee al dibujar, así su fundido no recompone.
 */
fun Modifier.nightDim(alpha: () -> Float): Modifier = drawBehind {
    val a = alpha()
    if (a > 0f) drawRect(GraphiteSurfaces.background.copy(alpha = a.coerceAtMost(1f)))
}

/**
 * Si el fondo de pantalla es claro, según el sistema (su pista de «admite texto oscuro»). Se entera
 * cuando el usuario cambia de fondo. Sin datos (fondo animado, lectura fallida) se toma por oscuro:
 * el velo se queda como lo elija el usuario.
 */
@Composable
fun rememberLightWallpaper(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { WallpaperManager.getInstance(context) }
    var light by remember { mutableStateOf(manager.systemColors().supportsDarkText()) }
    DisposableEffect(manager) {
        val listener =
            WallpaperManager.OnColorsChangedListener { colors, which ->
                if (which and WallpaperManager.FLAG_SYSTEM != 0) light = colors.supportsDarkText()
            }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.removeOnColorsChangedListener(listener) }
    }
    return light
}

/**
 * Los colores principales del fondo de pantalla (ARGB, del más al menos presente), para proponer un
 * acento o sacarlo del fondo. Los da el sistema sin permiso; One UI con una paleta fija no los da, y
 * entonces se sacan de la imagen si el dueño dejó leerla ([canReadWallpaperImage]). Vacía sin datos.
 *
 * Escucha los cambios solo con la pantalla a la vista (de `ON_START` a `ON_STOP`), sin sondeo: al volver
 * lee los colores de nuevo, por si el fondo cambió mientras tanto. Un cambio con Alisio delante (los
 * fondos que rotan, `WallpaperRotation`, ponen el suyo al volver al Inicio) llega por el escuchador.
 */
@Composable
fun rememberWallpaperColors(): List<Int> {
    val context = LocalContext.current
    val manager = remember(context) { WallpaperManager.getInstance(context) }
    var colors by remember { mutableStateOf(manager.systemColors().mainColors()) }
    // Sube en cada vuelta a la vista y con cada aviso de fondo nuevo: vuelve a mirar la imagen.
    var checks by remember { mutableIntStateOf(0) }
    LifecycleStartEffect(manager) {
        colors = manager.systemColors().mainColors()
        checks++
        val listener =
            WallpaperManager.OnColorsChangedListener { changed, which ->
                if (which and WallpaperManager.FLAG_SYSTEM != 0) {
                    colors = changed.mainColors()
                    checks++
                }
            }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onStopOrDispose { manager.removeOnColorsChangedListener(listener) }
    }
    // Empieza con lo guardado del último fondo: sin ello, cada pantalla nueva pintaba un fotograma sin acento.
    val fromImage by produceState(cachedImageColors(), colors, checks) {
        value =
            if (colors.isEmpty() && canReadWallpaperImage() && manager.wallpaperInfo == null) {
                withContext(Dispatchers.IO) { imageColors(manager) }
            } else {
                // Sin permiso (retirado) o con fondo animado, cuya imagen estática no es la que se ve.
                // Se olvida lo guardado: una pantalla nueva empezaría con el acento de un fondo viejo.
                imageColorsCache = null
                emptyList()
            }
    }
    return colors.ifEmpty { fromImage }
}

/**
 * Si Alisio puede leer la imagen del fondo de pantalla: Android solo la da con «Acceso a todos los
 * archivos» (`MANAGE_EXTERNAL_STORAGE`), que el dueño concede desde Ajustes → Aspecto → Acento o
 * desde Permisos, donde también se retira.
 */
fun canReadWallpaperImage(): Boolean = Environment.isExternalStorageManager()

/** La pantalla del sistema donde el dueño concede a Alisio leer el fondo ([canReadWallpaperImage]). */
fun wallpaperImageAccessIntent(context: Context): Intent =
    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))

// Los colores de la imagen, guardados por fondo: decodificarla cuesta, y el Inicio vuelve a la vista
// muchas veces con el mismo fondo.
// Volátil y sin cerrojo al leer: `imageColors` lo retiene mientras decodifica (cientos de ms) y la
// lectura inicial de `produceState` se hace en el hilo principal en cada recomposición.
@Volatile
private var imageColorsCache: Pair<Int, List<Int>>? = null

private fun cachedImageColors(): List<Int> = imageColorsCache?.second.orEmpty()

@Synchronized
private fun imageColors(manager: WallpaperManager): List<Int> = try {
    val id = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    imageColorsCache?.takeIf { it.first == id }?.second
        ?: manager.drawable?.let { WallpaperColors.fromDrawable(it).mainColors() }.orEmpty().also {
            imageColorsCache = id to it
        }
} catch (_: RuntimeException) {
    // SecurityException si el permiso se retiró entre la comprobación y la lectura, o el sistema caído.
    emptyList()
} finally {
    // `drawable` deja la imagen entera guardada en el proceso (decenas de MB); solo hacían falta sus colores.
    manager.forgetLoadedWallpaper()
}

/**
 * El acento que sale del fondo de pantalla, ya legible con el texto de los botones encima
 * ([wallpaperAccent]); `null` si el fondo no tiene color (gris, animado, sin datos) y toca la paleta.
 */
@Composable
fun rememberWallpaperAccent(): Int? {
    val colors = rememberWallpaperColors()
    return remember(colors) { wallpaperAccent(colors, AlisioTokens.OnAccent.toArgb()) }
}

/**
 * El acento elegido ([accentColor]) con el color del fondo resuelto. Solo escucha al fondo cuando el
 * acento es el del fondo ([WALLPAPER_ACCENT]): con otro, no hay nada que seguir.
 */
@Composable
fun rememberAccentColor(index: Int, custom: Int?): Color {
    val wallpaper = if (index == WALLPAPER_ACCENT) rememberWallpaperAccent() else null
    return accentColor(index, custom, wallpaper)
}

private fun WallpaperColors?.mainColors(): List<Int> =
    if (this == null) emptyList() else listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { it.toArgb() }

private fun WallpaperManager.systemColors(): WallpaperColors? = try {
    getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
} catch (_: RuntimeException) {
    // Algún sistema falla al leer los colores de un fondo que no puede decodificar.
    null
}

private fun WallpaperColors?.supportsDarkText(): Boolean =
    this != null && colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
