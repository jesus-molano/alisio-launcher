package dev.jesusmolano.alisio.data.apps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import dev.jesusmolano.alisio.core.icons.APP_ICON_DP
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.icons.PathOp
import dev.jesusmolano.alisio.core.icons.centerSquare
import dev.jesusmolano.alisio.core.icons.packInset
import dev.jesusmolano.alisio.core.theme.MonoTint
import dev.jesusmolano.alisio.core.theme.monoColors
import kotlin.math.roundToInt

/**
 * Lado en píxeles al que se dibujan los iconos de app con [scale]: el mayor al que se enseñan, el
 * del dock con pocos huecos (`dockIconSize`). Dibujarlos más pequeños y ampliarlos los emborronaría.
 */
internal fun iconSizePx(context: Context, scale: IconScale): Int =
    (scale.sizeDp(APP_ICON_DP) * context.resources.displayMetrics.density).roundToInt()

/**
 * Lado en píxeles de lo que se guarda para una app concreta (una imagen propia, un dibujo de paquete
 * elegido a mano): el de la escala mayor, para que se vea nítido con cualquier tamaño de icono.
 */
internal fun largestIconSizePx(context: Context): Int = iconSizePx(context, IconScale.LARGEST)

/**
 * Dibuja el icono de una app según [style], recortado a [shape].
 *
 * @param packIcon el icono que el paquete de iconos tiene para esta app, si lo hay; manda sobre [style]
 *   y no se recorta.
 * @param tint color de la capa monocroma; [surface] es el fondo donde hace falta uno.
 * @param packLayers con qué viste el paquete elegido una app que no cubre; solo se usa sin [packIcon].
 */
internal fun renderIcon(
    drawable: Drawable,
    packIcon: Drawable?,
    style: IconStyle,
    shape: IconShape,
    sizePx: Int,
    tint: Int,
    surface: Int,
    packLayers: PackLayers? = null
): Bitmap {
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    when {
        // Los paquetes traen el icono ya con su forma: se dibuja tal cual.
        packIcon != null -> drawWhole(canvas, packIcon, sizePx)

        // El fondo y la máscara del paquete ya dan la silueta: no se recorta a la forma de Alisio.
        packLayers != null -> drawPackLayers(canvas, drawable, packLayers, sizePx)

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

/**
 * Viste una app como lo hacen ADW y Nova: el fondo del paquete, encima el icono original encogido a
 * la escala del paquete y recortado por la máscara (lo opaco de la máscara borra icono), y encima de
 * todo la capa superior. La máscara se aplica en una capa aparte para que no borre también el fondo.
 */
private fun drawPackLayers(canvas: Canvas, drawable: Drawable, layers: PackLayers, sizePx: Int) {
    layers.back?.let { drawWhole(canvas, it, sizePx) }
    val icon = createBitmap(sizePx, sizePx)
    val iconCanvas = Canvas(icon)
    val inset = packInset(sizePx, layers.scale)
    drawable.setBounds(inset, inset, sizePx - inset, sizePx - inset)
    drawable.draw(iconCanvas)
    layers.mask?.let { mask ->
        val maskBitmap = createBitmap(sizePx, sizePx)
        drawWhole(Canvas(maskBitmap), mask, sizePx)
        iconCanvas.drawBitmap(
            maskBitmap,
            0f,
            0f,
            Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            }
        )
    }
    canvas.drawBitmap(icon, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
    layers.upon?.let { drawWhole(canvas, it, sizePx) }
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
    // Sin capa temática: el icono a color pasado a grises, para que no desentone con los demás. Con
    // un tinte que no es el blanco de siempre (Monocromo con el acento), los grises van además hacia
    // ese color: el blanco sale en el acento y el negro sigue negro, como las apps con capa.
    val color = createBitmap(sizePx, sizePx)
    drawUniform(Canvas(color), drawable, shape, sizePx, surface)
    val matrix = ColorMatrix().apply { setSaturation(0f) }
    if (tint != LIGHT_MONO_TINT) {
        val scale =
            ColorMatrix().apply {
                setScale(
                    Color.red(tint) / CHANNEL_MAX,
                    Color.green(tint) / CHANNEL_MAX,
                    Color.blue(tint) / CHANNEL_MAX,
                    1f
                )
            }
        matrix.postConcat(scale)
    }
    canvas.drawBitmap(color, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) })
}

// El tinte del Monocromo blanco (`monoColors`): con él los grises se quedan como están.
private val LIGHT_MONO_TINT = monoColors(MonoTint.LIGHT, 0).tint
private const val CHANNEL_MAX = 255f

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
