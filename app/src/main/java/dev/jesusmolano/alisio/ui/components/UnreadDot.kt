package dev.jesusmolano.alisio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.core.notify.unreadBadgeText
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// Lo justo para una cifra en `labelSmall` dentro del aro; con «9+» crece a lo ancho.
private val BadgeSize = 18.dp

/**
 * Punto de acento en la esquina de un icono: la app tiene algo sin leer (§6). Decorativo; quien lo
 * usa lo cuenta en la descripción del icono.
 *
 * @param ring color de lo que hay detrás: un aro fino lo separa del icono, que puede ser del mismo tono.
 * @param count con un número, el punto pasa a contador con ese número (`unreadBadgeText`); sin él, o
 *   a cero, es el punto de siempre.
 */
@Composable
fun BoxScope.UnreadDot(ring: Color = AlisioTokens.Background, count: Int? = null, modifier: Modifier = Modifier) {
    if (count == null || count <= 0) {
        Box(
            modifier
                .align(Alignment.TopEnd)
                // Asoma un poco por fuera de la esquina redondeada, donde el icono ya no tapa.
                .offset(x = 3.dp, y = (-3).dp)
                .size(13.dp)
                .background(AlisioTokens.Accent, CircleShape)
                .border(2.dp, ring, CircleShape)
        )
        return
    }
    Box(
        modifier
            .align(Alignment.TopEnd)
            // Más grande que el punto: asoma más para tapar lo mismo del dibujo del icono.
            .offset(x = 5.dp, y = (-5).dp)
            .sizeIn(minWidth = BadgeSize, minHeight = BadgeSize)
            .background(AlisioTokens.Accent, CircleShape)
            .border(2.dp, ring, CircleShape)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        // Sobre el acento va el mismo tono que el visto de un acento elegido (`OnAccent`).
        Text(
            text = unreadBadgeText(count),
            style = MaterialTheme.typography.labelSmall,
            color = AlisioTokens.OnAccent,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
