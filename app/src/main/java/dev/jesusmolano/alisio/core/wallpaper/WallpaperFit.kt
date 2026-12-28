package dev.jesusmolano.alisio.core.wallpaper

import kotlin.math.roundToInt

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
 * Encaja una imagen en la pantalla: la cubre entera y se queda con el centro. Sin recorte, el sistema
 * enseña el borde izquierdo de una foto apaisada, porque Alisio no desplaza el fondo. Una imagen
 * pequeña no se amplía aquí: solo toma la proporción de la pantalla y la amplía el sistema.
 */
fun fitWallpaper(imageWidth: Int, imageHeight: Int, screenWidth: Int, screenHeight: Int): WallpaperFit {
    val cover = maxOf(screenWidth.toFloat() / imageWidth, screenHeight.toFloat() / imageHeight)
    val scale = cover.coerceAtMost(1f)
    val width = (imageWidth * scale).roundToInt().coerceAtLeast(1)
    val height = (imageHeight * scale).roundToInt().coerceAtLeast(1)
    val cropWidth = (screenWidth * scale / cover).roundToInt().coerceIn(1, width)
    val cropHeight = (screenHeight * scale / cover).roundToInt().coerceIn(1, height)
    return WallpaperFit(width, height, (width - cropWidth) / 2, (height - cropHeight) / 2, cropWidth, cropHeight)
}
