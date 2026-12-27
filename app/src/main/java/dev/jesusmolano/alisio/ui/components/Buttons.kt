package dev.jesusmolano.alisio.ui.components

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn

private val PrimaryHeight = 56.dp
private val ChipHeight = 40.dp
private val ButtonIconSize = 20.dp
private val BusySize = 16.dp

/**
 * La acción principal de una pantalla: relleno de acento. Como mucho una por pantalla.
 *
 * @param icon dibujo antes del texto.
 * @param trailingIcon dibujo en el extremo final, como la marca de Enter cuando el botón es su
 *   destino. Pensado para un botón de ancho completo.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    @DrawableRes trailingIcon: Int? = null
) {
    val shape = AlisioTokens.PillShape
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else AlisioTokens.DISABLED_ALPHA,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        label = "primary-button-alpha"
    )
    Row(
        modifier
            .heightIn(min = PrimaryHeight)
            .graphicsLayer { this.alpha = alpha }
            .clip(shape)
            .background(AlisioTokens.Accent, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = AlisioTokens.Edge, vertical = AlisioTokens.ControlPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Con marca al final, un hueco igual al principio deja el texto centrado en el botón.
        if (trailingIcon != null) Spacer(Modifier.width(ButtonIconSize))
        Row(
            Modifier.weight(1f, fill = trailingIcon != null),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                ButtonIcon(icon, AlisioTokens.OnAccent)
                Spacer(Modifier.width(AlisioTokens.InlineGap))
            }
            AnimatedContent(
                targetState = text,
                transitionSpec = { AlisioMotion.fastChange() },
                modifier = Modifier.weight(1f, fill = false),
                label = "primary-button-text"
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = AlisioTokens.OnAccent,
                    textAlign = TextAlign.Center
                )
            }
        }
        if (trailingIcon != null) ButtonIcon(trailingIcon, AlisioTokens.OnAccent)
    }
}

/**
 * Una acción secundaria con forma de botón: relleno discreto, icono y texto en el color del texto.
 *
 * @param enabled sin lo que necesita (un nombre, algo marcado) se atenúa y no responde.
 */
@Composable
fun TonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true
) {
    val shape = AlisioTokens.PillShape
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else AlisioTokens.DISABLED_ALPHA,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        label = "tonal-button-alpha"
    )
    Row(
        modifier
            .heightIn(min = AlisioTokens.MinTouch)
            .graphicsLayer { this.alpha = alpha }
            .clip(shape)
            .background(AlisioTokens.Fill, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = AlisioTokens.PillPadding, vertical = AlisioTokens.ControlPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            ButtonIcon(icon, AlisioTokens.Text)
            Spacer(Modifier.width(AlisioTokens.InlineGap))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = AlisioTokens.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Una acción escrita, sin caja.
 *
 * @param secondary una acción destructiva o de menor peso: va en el color secundario, no en acento.
 * @param plain en el color del texto, sobre un fondo que puede ser del propio acento (la bienvenida).
 */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondary: Boolean = false,
    plain: Boolean = false,
    enabled: Boolean = true
) {
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else AlisioTokens.DISABLED_ALPHA,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        label = "text-action-alpha"
    )
    Box(
        modifier
            .heightIn(min = AlisioTokens.MinTouch)
            .graphicsLayer { this.alpha = alpha }
            .clip(AlisioTokens.PillShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = AlisioTokens.Outset, vertical = AlisioTokens.ControlPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color =
                when {
                    plain -> AlisioTokens.Text
                    secondary -> AlisioTokens.TextSecondary
                    else -> AlisioTokens.Accent
                },
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Botón redondo de 48 dp con solo un dibujo; [description] es lo que lee TalkBack.
 *
 * @param container color de un círculo de fondo; sin él, el dibujo va suelto.
 * @param state lo que TalkBack añade tras el nombre cuando el relleno dice algo («Principal»).
 * @param enabled apagado no atiende toques, pero deja pasar los gestos a quien lo contiene.
 */
@Composable
fun RoundIconButton(
    @DrawableRes icon: Int,
    description: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    container: Color? = null,
    state: String? = null,
    enabled: Boolean = true
) {
    Box(
        modifier
            .size(AlisioTokens.MinTouch)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                if (state != null) stateDescription = state
            },
        contentAlignment = Alignment.Center
    ) {
        if (container != null) Box(Modifier.size(ChipHeight).background(container, CircleShape))
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Una sola línea de chips que no salta de línea ni corta textos: cada chip va a su ancho y los que no
 * caben entero se quedan fuera (sin colocar, así TalkBack tampoco los lee). El primero siempre sale,
 * encogido si hace falta. Sirve donde la altura debe ser fija, como las placas de Ahora, y un chip a
 * medias («Tra…», «Can't t…») no dice qué hará o qué se enviará.
 */
@Composable
fun ChipLine(modifier: Modifier = Modifier, spacing: Dp = AlisioTokens.InlineGap, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placed = mutableListOf<Placeable>()
        var used = 0
        for (measurable in measurables) {
            val start = if (placed.isEmpty()) 0 else used + gap
            val room = constraints.maxWidth - start
            if (placed.isNotEmpty() && measurable.maxIntrinsicWidth(loose.maxHeight) > room) break
            val placeable = measurable.measure(loose.copy(maxWidth = room.coerceAtLeast(0)))
            placed += placeable
            used = start + placeable.width
        }
        val height = maxOf(placed.maxOfOrNull { it.height } ?: 0, constraints.minHeight)
        layout(constraints.maxWidth, height) {
            var x = 0
            placed.forEach {
                it.placeRelative(x, (height - it.height) / 2)
                x += it.width + gap
            }
        }
    }
}

/**
 * Píldora pequeña: 40 dp a la vista dentro de 48 dp de toque.
 *
 * @param selected `null` es una salida (una acción, como «Web»); con valor, la píldora es una opción
 *   entre varias y TalkBack dice si está elegida.
 * @param multiple con [selected], se pueden marcar varias: TalkBack la lee como casilla.
 * @param icon dibujo antes del texto.
 * @param appIcon icono de una app antes del texto; tiene preferencia sobre [icon].
 * @param contentDescription lo que dice TalkBack en lugar de [label], cuando el texto corto no
 *   basta para saber qué hará («Web» no dice que busca lo escrito).
 * @param enabled sin su requisito cumplido se atenúa, no responde y TalkBack la anuncia desactivada.
 * @param busy trabajando: una rueda en el sitio del icono y sin toque, pero sin atenuar, porque no
 *   está desactivada sino esperando (p. ej. «Gemini está pensando…»).
 */
@Composable
fun Chip(
    label: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    appIcon: Bitmap? = null,
    selected: Boolean? = null,
    multiple: Boolean = false,
    contentDescription: String? = null,
    enabled: Boolean = true,
    busy: Boolean = false,
    fillWidth: Boolean = false,
    onClick: () -> Unit
) {
    val shape = AlisioTokens.PillShape
    // El toque es de la caja de 48 dp, pero la respuesta se pinta sobre la píldora que se ve.
    val interactions = remember { MutableInteractionSource() }
    val view = LocalView.current
    val press =
        if (selected == null) {
            Modifier.clickable(
                interactions,
                indication = null,
                enabled = enabled && !busy,
                role = Role.Button,
                onClick = onClick
            )
        } else if (multiple) {
            // Casilla: marcar y desmarcar cambian algo, así que vibran los dos, como un interruptor.
            Modifier.toggleable(
                selected,
                interactions,
                indication = null,
                enabled = enabled && !busy,
                role = Role.Checkbox
            ) { on ->
                AlisioHaptics.toggle(view, on)
                onClick()
            }
        } else {
            Modifier.selectable(
                selected,
                interactions,
                indication = null,
                enabled = enabled && !busy,
                role = Role.RadioButton
            ) {
                if (!selected) AlisioHaptics.select(view)
                onClick()
            }
        }
    val described = contentDescription?.let { d -> Modifier.semantics { this.contentDescription = d } } ?: Modifier
    val specColor = if (LocalAnimationsOn.current) AlisioMotion.fast<Color>() else snap()
    val specFloat = if (LocalAnimationsOn.current) AlisioMotion.fast<Float>() else snap()
    val alpha by animateFloatAsState(if (enabled) 1f else AlisioTokens.DISABLED_ALPHA, specFloat, label = "chip-alpha")
    val container by animateColorAsState(
        if (selected == true) AlisioTokens.AccentSoft else AlisioTokens.Fill,
        specColor,
        label = "chip-bg"
    )
    val contentColor by animateColorAsState(
        if (selected == true) AlisioTokens.Accent else AlisioTokens.Text,
        specColor,
        label = "chip-fg"
    )
    val iconColor by animateColorAsState(
        if (selected == true) AlisioTokens.Accent else AlisioTokens.TextSecondary,
        specColor,
        label = "chip-icon"
    )
    Box(
        modifier
            .heightIn(min = AlisioTokens.MinTouch)
            .graphicsLayer { this.alpha = alpha }
            .then(press)
            .then(described),
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                // Con descripción propia, el texto visible no se lee además de ella.
                .then(if (contentDescription != null) Modifier.clearAndSetSemantics {} else Modifier)
                .heightIn(min = ChipHeight)
                .clip(shape)
                .background(container, shape)
                .indication(interactions, ripple())
                .padding(
                    start = if (busy || icon != null ||
                        appIcon != null
                    ) {
                        AlisioTokens.Outset
                    } else {
                        AlisioTokens.PillPadding
                    },
                    end = AlisioTokens.PillPadding
                ),
            horizontalArrangement = if (fillWidth) Arrangement.Center else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                busy -> {
                    // La rueda ocupa la caja del icono (20 dp) para que la píldora no cambie de ancho.
                    Box(Modifier.size(ButtonIconSize), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(BusySize),
                            color = AlisioTokens.Accent,
                            strokeWidth = 2.dp
                        )
                    }
                    Spacer(Modifier.width(AlisioTokens.InlineGap))
                }

                appIcon != null -> {
                    AppIcon(appIcon, ButtonIconSize)
                    Spacer(Modifier.width(AlisioTokens.InlineGap))
                }

                icon != null -> {
                    ButtonIcon(icon, iconColor)
                    Spacer(Modifier.width(AlisioTokens.InlineGap))
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ButtonIcon(@DrawableRes icon: Int, tint: Color) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(ButtonIconSize)
    )
}
