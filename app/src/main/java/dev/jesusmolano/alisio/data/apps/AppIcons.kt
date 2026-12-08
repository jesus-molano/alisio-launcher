package dev.jesusmolano.alisio.data.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.icons.PathOp
import dev.jesusmolano.alisio.core.icons.centerSquare

/** Lado de los iconos de app tal como se dibujan y se guardan: el del dock (`AlisioTokens.DockIconSize`). */
internal const val ICON_SIZE_DP = 52

/**
 * Dibuja el icono de una app según [style], recortado a [shape].
 *
 * @param packIcon el icono que el paquete de iconos tiene para esta app, si lo hay; manda sobre [style]
 *   y no se recorta.
 * @param tint color de la capa monocroma; [surface] es el fondo donde hace falta uno.
 */
internal fun renderIcon(
    drawable: Drawable,
    packIcon: Drawable?,
    style: IconStyle,
    shape: IconShape,
    sizePx: Int,
    tint: Int,
    surface: Int
): Bitmap {
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    when {
        // Los paquetes traen el icono ya con su forma: se dibuja tal cual.
        packIcon != null -> drawWhole(canvas, packIcon, sizePx)

        // El dibujo del sistema ya viene con la máscara de One UI; se recorta además a la forma
        // elegida para que no desentone con los iconos propios y las pilas, que sí la siguen.
        style == IconStyle.System -> canvas.withClip(shapePath(shape, sizePx)) { drawWhole(this, drawable, sizePx) }

        style == IconStyle.Monochrome -> drawMonochrome(canvas, drawable, shape, sizePx, tint, surface)

        else -> drawUniform(canvas, drawable, shape, sizePx, surface)
    }
    return bitmap
}

/** Un dibujo de un paquete de iconos elegido para una sola app: ya trae su forma y va tal cual. */
internal fun renderPackIcon(packIcon: Drawable, sizePx: Int): Bitmap {
    val bitmap = createBitmap(sizePx, sizePx)
    drawWhole(Canvas(bitmap), packIcon, sizePx)
    return bitmap
}

/**
 * Una imagen de la galería como icono: su cuadrado central, a [sizePx] y sin recortar. Se guarda así
 * para poder recortarla a cualquier forma ([clipToShape]) al leerla: la forma se puede cambiar después.
 */
internal fun renderImageIcon(image: Bitmap, sizePx: Int): Bitmap {
    val square = centerSquare(image.width, image.height)
    val bitmap = createBitmap(sizePx, sizePx)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    Canvas(bitmap).drawBitmap(
        image,
        Rect(square.left, square.top, square.left + square.size, square.top + square.size),
        Rect(0, 0, sizePx, sizePx),
        paint
    )
    return bitmap
}

/**
 * Una copia de [icon] recortada a [shape], para que una imagen propia no desentone junto a los
 * demás iconos. Las imágenes guardadas antes de poder elegir forma ya venían con el cuadrado
 * redondeado; recortarlas otra vez solo puede quitar, nunca devolver lo que se recortó entonces.
 */
internal fun clipToShape(icon: Bitmap, shape: IconShape): Bitmap {
    val bitmap = createBitmap(icon.width, icon.height)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    Canvas(bitmap).withClip(shapePath(shape, icon.width, icon.height)) { drawBitmap(icon, 0f, 0f, paint) }
    return bitmap
}

private fun drawWhole(canvas: Canvas, drawable: Drawable, sizePx: Int) {
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
}

/** Los adaptativos se recortan a la forma; los antiguos, con silueta propia, se encajan sobre [surface]. */
private fun drawUniform(canvas: Canvas, drawable: Drawable, shape: IconShape, sizePx: Int, surface: Int) {
    canvas.withClip(shapePath(shape, sizePx)) {
        if (drawable is AdaptiveIconDrawable) {
            listOfNotNull(drawable.background, drawable.foreground).forEach { drawLayer(this, it, sizePx) }
        } else {
            drawPaint(Paint().apply { color = surface })
            val inset = (sizePx * LEGACY_INSET).toInt()
            drawable.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            drawable.draw(this)
        }
    }
}

private fun drawMonochrome(canvas: Canvas, drawable: Drawable, shape: IconShape, sizePx: Int, tint: Int, surface: Int) {
    val monochrome =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable is AdaptiveIconDrawable) {
            drawable.monochrome
        } else {
            null
        }
    if (monochrome != null) {
        canvas.withClip(shapePath(shape, sizePx)) {
            drawPaint(Paint().apply { color = surface })
            drawLayer(this, monochrome.mutate().apply { setTint(tint) }, sizePx)
        }
        return
    }
    // Sin capa temática: el icono a color pasado a grises, para que no desentone con los demás.
    val color = createBitmap(sizePx, sizePx)
    drawUniform(Canvas(color), drawable, shape, sizePx, surface)
    val gray = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }
    canvas.drawBitmap(color, 0f, 0f, gray)
}

/** Cada capa adaptativa mide 108 dp y solo se ven los 72 centrales: se dibuja a 1,5× y centrada. */
private fun drawLayer(canvas: Canvas, layer: Drawable, sizePx: Int) {
    val inset = -(sizePx * LAYER_OVERDRAW).toInt()
    layer.setBounds(inset, inset, sizePx - inset, sizePx - inset)
    layer.draw(canvas)
}

/**
 * La silueta de [shape] como `Path` de Android. Sale de `IconShape.outline`, la misma geometría que
 * usa la forma de Compose (`IconOutlineShape`): así el bitmap y su fondo o su anillo casan.
 */
private fun shapePath(shape: IconShape, widthPx: Int, heightPx: Int = widthPx): Path = Path().apply {
    shape.outline(widthPx.toFloat(), heightPx.toFloat()).forEach { op ->
        when (op) {
            is PathOp.MoveTo -> moveTo(op.x, op.y)
            is PathOp.LineTo -> lineTo(op.x, op.y)
            is PathOp.CubicTo -> cubicTo(op.x1, op.y1, op.x2, op.y2, op.x, op.y)
            PathOp.Close -> close()
        }
    }
}

private const val LAYER_OVERDRAW = 0.25f
private const val LEGACY_INSET = 0.12f
