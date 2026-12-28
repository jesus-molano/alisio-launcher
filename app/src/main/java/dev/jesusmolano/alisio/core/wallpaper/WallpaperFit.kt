package dev.jesusmolano.alisio.core.wallpaper

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Una imagen reducida a [width] × [height] y, dentro de ella, el trozo que se ve en la pantalla. */
data class WallpaperFit(
    val width: Int,
    val height: Int,
    val left: Int,
    val top: Int,
    val cropWidth: Int,
    val cropHeight: Int
)

/**
 * Qué parte de una imagen se ve de fondo, sin medidas de pantalla: así vale igual para la foto entera y
 * para la reducida que se enseña al encuadrar.
 *
 * @property zoom cuánto se amplía sobre lo justo para cubrir la pantalla.
 * @property centerX el punto de la imagen, de 0 a 1, que cae en el centro de la pantalla.
 */
data class WallpaperFrame(val zoom: Float = 1f, val centerX: Float = 0.5f, val centerY: Float = 0.5f)

/** Dónde se dibuja la imagen entera, en píxeles de pantalla: lo que sobresale no se ve. */
data class WallpaperPlacement(val left: Float, val top: Float, val width: Float, val height: Float)

/** Más ampliada, una foto de 12 Mpx ya se ve borrosa a pantalla completa. */
const val MAX_WALLPAPER_ZOOM = 4f

// La foto que se enseña al encuadrar: nítida hasta el doble de ampliación, sin pasar de unos 50 MB ni de
// lo que admite de lado una textura.
private const val PREVIEW_SHARPNESS = 2f
private const val PREVIEW_MAX_PIXELS = 12_000_000f
private const val PREVIEW_MAX_SIDE = 8_192f

/**
 * Una imagen y la pantalla que tiene que cubrir. El encuadre nunca deja huecos: se corrige al entrar.
 *
 * @property systemZoom lo que el sistema amplía el fondo por su cuenta, desde el centro. Lo que va a
 *   recortar por los lados se añade a la imagen puesta, y así en pantalla queda lo que se encuadró.
 */
data class WallpaperGeometry(
    val imageWidth: Int,
    val imageHeight: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val systemZoom: Float = 1f
) {
    // La pantalla con los bordes que recortará el sistema.
    private val fullWidth = screenWidth * systemZoom
    private val fullHeight = screenHeight * systemZoom

    /** De píxeles de la imagen a píxeles de pantalla, lo justo para cubrirla. */
    private val cover = maxOf(fullWidth / imageWidth, fullHeight / imageHeight)

    /** [frame] con la ampliación en su sitio y sin que asome nada fuera de la imagen. */
    fun settle(frame: WallpaperFrame): WallpaperFrame {
        val zoom = frame.zoom.coerceIn(1f, MAX_WALLPAPER_ZOOM)
        return WallpaperFrame(
            zoom,
            settleCenter(frame.centerX, fullWidth / (imageWidth * cover * zoom)),
            settleCenter(frame.centerY, fullHeight / (imageHeight * cover * zoom))
        )
    }

    /** Lo que se ve de un lado, [visible], es una parte de 1: su centro no puede acercarse más al borde. */
    private fun settleCenter(center: Float, visible: Float): Float {
        val half = visible.coerceAtMost(1f) / 2f
        return center.coerceIn(half, 1f - half)
    }

    fun place(frame: WallpaperFrame): WallpaperPlacement {
        val (zoom, centerX, centerY) = settle(frame)
        val width = imageWidth * cover * zoom
        val height = imageHeight * cover * zoom
        return WallpaperPlacement(
            screenWidth / 2f - centerX * width,
            screenHeight / 2f - centerY * height,
            width,
            height
        )
    }

    /**
     * El gesto de uno o dos dedos: la imagen sigue al dedo ([panX], [panY]) y se amplía por [zoomBy]
     * alrededor de ([focusX], [focusY]), que no se mueve de debajo de los dedos.
     */
    fun drag(
        frame: WallpaperFrame,
        panX: Float,
        panY: Float,
        zoomBy: Float = 1f,
        focusX: Float = screenWidth / 2f,
        focusY: Float = screenHeight / 2f
    ): WallpaperFrame {
        val from = settle(frame)
        val zoom = (from.zoom * zoomBy).coerceIn(1f, MAX_WALLPAPER_ZOOM)
        val now = cover * from.zoom
        val next = cover * zoom
        val awayX = focusX - screenWidth / 2f
        val awayY = focusY - screenHeight / 2f
        return settle(
            WallpaperFrame(
                zoom,
                from.centerX + (awayX / now - (awayX + panX) / next) / imageWidth,
                from.centerY + (awayY / now - (awayY + panY) / next) / imageHeight
            )
        )
    }

    /**
     * La imagen decodificada para poner [frame] de fondo. Una imagen pequeña no se amplía aquí: solo toma
     * la proporción de la pantalla y la amplía el sistema.
     */
    fun fit(frame: WallpaperFrame): WallpaperFit {
        val (zoom, centerX, centerY) = settle(frame)
        val shown = cover * zoom
        val scale = shown.coerceAtMost(1f)
        val width = (imageWidth * scale).roundToInt().coerceAtLeast(1)
        val height = (imageHeight * scale).roundToInt().coerceAtLeast(1)
        val cropWidth = (fullWidth * scale / shown).roundToInt().coerceIn(1, width)
        val cropHeight = (fullHeight * scale / shown).roundToInt().coerceIn(1, height)
        return WallpaperFit(
            width,
            height,
            floor(centerX * width - cropWidth / 2f).toInt().coerceIn(0, width - cropWidth),
            floor(centerY * height - cropHeight / 2f).toInt().coerceIn(0, height - cropHeight),
            cropWidth,
            cropHeight
        )
    }

    /** Cuánto se reduce la imagen para enseñarla mientras se encuadra: una de 50 Mpx no cabe en memoria. */
    fun previewScale(): Float = minOf(
        1f,
        cover * PREVIEW_SHARPNESS,
        sqrt(PREVIEW_MAX_PIXELS / (imageWidth.toFloat() * imageHeight)),
        PREVIEW_MAX_SIDE / maxOf(imageWidth, imageHeight)
    )
}

/**
 * Encaja una imagen en la pantalla sin encuadrarla: la cubre entera y se queda con el centro.
 * Sin recorte, el sistema enseña el borde izquierdo de una foto apaisada, porque Alisio no desplaza el fondo.
 */
fun fitWallpaper(imageWidth: Int, imageHeight: Int, screenWidth: Int, screenHeight: Int): WallpaperFit =
    WallpaperGeometry(imageWidth, imageHeight, screenWidth, screenHeight).fit(WallpaperFrame())
