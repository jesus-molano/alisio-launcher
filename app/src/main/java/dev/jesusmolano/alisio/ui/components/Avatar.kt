package dev.jesusmolano.alisio.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.core.people.initials
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn

/**
 * Avatar de una persona, igual en las filas de la barra, en su cabecera y en los ajustes: su
 * [photo], que llega ya recortada en círculo, o sus iniciales. Decorativo: el nombre va siempre al lado.
 *
 * @param onWallpaper va directo sobre el fondo de pantalla (las favoritas del Inicio): las iniciales
 *   van sobre la placa, porque el relleno de las filas no se vería sobre una foto.
 */
@Composable
fun Avatar(name: String, size: Dp, modifier: Modifier = Modifier, photo: Bitmap? = null, onWallpaper: Boolean = false) {
    Crossfade(
        targetState = photo,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        modifier = modifier,
        label = "avatar"
    ) { bitmap ->
        if (bitmap != null) {
            AppIcon(bitmap, size)
        } else {
            Box(
                Modifier
                    .size(size)
                    .background(if (onWallpaper) AlisioTokens.Plate else AlisioTokens.Fill, CircleShape)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials(name),
                    style = if (size >=
                        56.dp
                    ) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = AlisioTokens.Text
                )
            }
        }
    }
}
