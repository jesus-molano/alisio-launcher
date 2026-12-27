package dev.jesusmolano.alisio.ui.components

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.scene.NightIcons
import dev.jesusmolano.alisio.core.scene.nightIconMatrix
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.LocalCalm

// Relleno interior de una fila: con el margen exterior `Outset`, su contenido empieza en el filo.
private val RowInset = 12.dp
private val RowVectorSize = 24.dp
private val TrailingMarkSize = 20.dp
private val TitleMarkSize = 16.dp
private val ReadingTickWidth = 3.dp
private val ReadingTickHeight = 20.dp
private val EnterTickHeight = 24.dp
private val ReadingTickInset = 4.dp

/**
 * Firma visual «La Muesca» de Alisio Instrumento: una barra vertical corta de acento que señala el
 * foco activo (destino de Enter, elemento en curso o siguiente evento) sin añadir bordes ni cajas.
 */
@Composable
fun ReadingTick(modifier: Modifier = Modifier, height: Dp = ReadingTickHeight, color: Color = AlisioTokens.Accent) {
    Box(
        modifier
            .size(width = ReadingTickWidth, height = height)
            .clip(CircleShape)
            .background(color)
    )
}

/**
 * Icono de app ya renderizado. Decorativo: quien lo usa pone el nombre al lado o debajo. Con
 * [LocalCalm] (la escena Noche) sale como se eligió: en grises, tenue o a color.
 */
@Composable
fun AppIcon(icon: Bitmap, size: Dp, modifier: Modifier = Modifier) {
    Image(
        bitmap = remember(icon) { icon.asImageBitmap() },
        contentDescription = null,
        colorFilter = LocalCalm.current?.let { CalmFilters[it.icons] },
        modifier = modifier.size(size)
    )
}

// Un filtro por aspecto, creado una vez y compartido por todos los iconos (nightIconMatrix).
private val CalmFilters: Map<NightIcons, ColorFilter> =
    NightIcons.entries.mapNotNull { look ->
        nightIconMatrix(look)?.let { look to ColorFilter.colorMatrix(ColorMatrix(it)) }
    }.toMap()

/**
 * Etiqueta de un grupo de filas (docs/DISENO.md §4.2). Lleva su aire: quien la usa no añade
 * separadores. TalkBack la trata como encabezado, para saltar de grupo en grupo.
 *
 * @param first la primera de una pantalla o de una hoja no lleva el aire de separación de grupos.
 * @param gap el aire de separación: [AlisioTokens.GroupGap] o, en los ajustes, `SettingsGroupGap`.
 */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, first: Boolean = false, gap: Dp = AlisioTokens.GroupGap) {
    Text(
        text = text,
        style = AlisioTokens.SectionLabel,
        // Dos líneas: con la letra del sistema al máximo, títulos como «Con el servicio de
        // accesibilidad» no caben en una y cortados no se entienden.
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier
                .padding(
                    start = RowInset,
                    end = RowInset,
                    top = if (first) 0.dp else gap,
                    bottom = AlisioTokens.LabelGap
                )
                .semantics { heading() }
    )
}

/**
 * Sub-etiqueta dentro de un grupo (docs/DISENO.md §4.2): el nombre del control que la sigue, como
 * «Grosor» bajo «Hora». Pesa menos que [SectionLabel] y no es texto de ayuda ([Note]). También es
 * encabezado para TalkBack.
 *
 * @param first justo bajo la etiqueta del grupo, sin el aire de separación.
 */
@Composable
fun SubLabel(text: String, modifier: Modifier = Modifier, first: Boolean = false) {
    Text(
        text = text,
        style = AlisioTokens.SubLabel,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier
                .padding(
                    start = RowInset,
                    end = RowInset,
                    top = if (first) 0.dp else AlisioTokens.SubGroupGap,
                    bottom = AlisioTokens.TightGap
                )
                .semantics { heading() }
    )
}

/** Texto de apoyo entre las filas de un grupo, alineado con ellas. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = AlisioTokens.TextSecondary,
        modifier = modifier.padding(horizontal = RowInset, vertical = AlisioTokens.TightGap)
    )
}

/**
 * La fila de la app (docs/DISENO.md §4.3): resultado, opción de ajustes o elemento de una hoja. Sin
 * fondo ni borde; solo el destino de Enter lleva relleno.
 *
 * Al principio va, como mucho, una de estas cosas: [leading], [avatarName] (con [icon] como foto),
 * [icon] o [leadingIcon]. Al final va, como mucho, una de estas: [checked], [selected], [enterTarget] o
 * [trailing]; [actions] son botones propios y pueden acompañar a cualquiera.
 *
 * @param avatarName nombre de una persona: la fila enseña su avatar, con [icon] como foto si la hay.
 * @param titleMark dibujo pequeño pegado al título, como la marca de que la fila abre una pantalla
 *   del sistema.
 * @param titleLines 1 casi siempre; 2 donde el título lleva lo escrito y cortarlo esconde qué hará.
 * @param subtitleLines 1 en listas de resultados; 2 donde el secundario dice un estado completo.
 * @param trailing una acción con verbo («Permitir», «Cambiar»), nunca un estado.
 * @param enterTarget es lo que abre la tecla Enter. Solo una fila a la vista lo lleva.
 * @param stateDescription el estado que dice TalkBack tras el título, como que la fila es la de
 *   Enter: su marca ↵ es solo un dibujo.
 * @param checked la fila es un interruptor y [onClick] lo cambia.
 * @param selected la fila es una opción de una lista y [onClick] la elige.
 * @param multiple con [selected], se pueden marcar varias: TalkBack la lee como casilla.
 * @param enabled sin requisito cumplido la fila se atenúa y no responde.
 * @param secondary una acción destructiva: va en el color secundario, no en rojo.
 * @param numeral el título es una cifra que se mira, como el resultado de una cuenta.
 * @param onClickLabel el verbo que TalkBack dice al tocar («Abrir», «Copiar»). Solo en filas sin
 *   [checked] ni [selected], que ya dicen lo que hacen con su papel.
 * @param actions botones propios de la fila, al final: tocar uno no dispara [onClick].
 * @param readOnly la fila solo enseña algo (lo entendido en una hoja, con su botón aparte): ni se toca
 *   ni TalkBack la anuncia como botón, y [onClick] no se usa.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ItemRow(
    title: AnnotatedString,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Bitmap? = null,
    avatarName: String? = null,
    @DrawableRes leadingIcon: Int? = null,
    leading: (@Composable () -> Unit)? = null,
    @DrawableRes titleMark: Int? = null,
    subtitle: String? = null,
    titleLines: Int = 1,
    subtitleLines: Int = 1,
    trailing: String? = null,
    enterTarget: Boolean = false,
    stateDescription: String? = null,
    checked: Boolean? = null,
    selected: Boolean? = null,
    multiple: Boolean = false,
    enabled: Boolean = true,
    secondary: Boolean = false,
    numeral: Boolean = false,
    onClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    readOnly: Boolean = false
) {
    val shape = AlisioTokens.RowShape
    val view = LocalView.current
    val interaction =
        when {
            readOnly -> Modifier

            checked != null ->
                Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch) { on ->
                    AlisioHaptics.toggle(view, on)
                    onClick()
                }

            // Marcar varias es un interruptor por fila; elegir una, como una tesela: solo si cambia.
            selected != null && multiple ->
                Modifier.toggleable(value = selected, enabled = enabled, role = Role.Checkbox) { on ->
                    AlisioHaptics.toggle(view, on)
                    onClick()
                }

            selected != null ->
                Modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton) {
                    if (!selected) AlisioHaptics.select(view)
                    onClick()
                }

            else ->
                Modifier.combinedClickable(
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    onLongClickLabel = onLongClickLabel,
                    onLongClick = onLongClick,
                    onClick = onClick
                )
        }
    val fastFloat = if (LocalAnimationsOn.current) AlisioMotion.fast<Float>() else snap()
    val fastColor = if (LocalAnimationsOn.current) AlisioMotion.fast<Color>() else snap()
    val rowBg by animateColorAsState(
        if (enterTarget) AlisioTokens.AccentSoft else Color.Transparent,
        fastColor,
        label = "row-enter-bg"
    )
    val rowAlpha by animateFloatAsState(
        if (enabled) 1f else AlisioTokens.DISABLED_ALPHA,
        fastFloat,
        label = "row-alpha"
    )
    val tickAlpha by animateFloatAsState(if (enterTarget) 1f else 0f, fastFloat, label = "row-tick")
    val checkAlpha by animateFloatAsState(if (selected == true) 1f else 0f, fastFloat, label = "row-check")
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = AlisioTokens.RowMinHeight)
                .clip(shape)
                .background(rowBg, shape)
                .then(interaction)
                .then(
                    if (stateDescription != null) {
                        Modifier.semantics { this.stateDescription = stateDescription }
                    } else {
                        Modifier
                    }
                )
                .graphicsLayer { alpha = rowAlpha }
    ) {
        if (tickAlpha > 0f) {
            ReadingTick(
                modifier =
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = ReadingTickInset)
                        .graphicsLayer { alpha = tickAlpha },
                height = EnterTickHeight
            )
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = AlisioTokens.RowMinHeight)
                    .padding(horizontal = RowInset, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null || avatarName != null || icon != null || leadingIcon != null) {
                Box(Modifier.size(AlisioTokens.IconSlot), contentAlignment = Alignment.Center) {
                    when {
                        leading != null -> leading()

                        avatarName != null -> Avatar(avatarName, AlisioTokens.IconSlot, photo = icon)

                        icon != null -> AppIcon(icon, AlisioTokens.IconSlot)

                        // Un vector va suelto, sin recuadro: la caja alrededor no dice nada.
                        leadingIcon != null ->
                            Icon(
                                painter = painterResource(leadingIcon),
                                contentDescription = null,
                                tint = AlisioTokens.TextSecondary,
                                modifier = Modifier.size(RowVectorSize)
                            )
                    }
                }
                Spacer(Modifier.width(AlisioTokens.IconGap))
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = if (numeral) AlisioTokens.Numeral else MaterialTheme.typography.titleMedium,
                        color = if (secondary) AlisioTokens.TextSecondary else AlisioTokens.Text,
                        maxLines = titleLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (titleMark != null) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            painter = painterResource(titleMark),
                            contentDescription = null,
                            tint = AlisioTokens.TextSecondary,
                            modifier = Modifier.size(TitleMarkSize)
                        )
                    }
                }
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlisioTokens.TextSecondary,
                        maxLines = subtitleLines,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (actions != null) actions()
            when {
                checked != null -> {
                    Spacer(Modifier.width(12.dp))
                    // Sin acción propia: el interruptor es de toda la fila.
                    Switch(checked = checked, onCheckedChange = null, colors = switchColors())
                }

                selected != null -> TrailingMark(R.drawable.ic_check, Modifier.graphicsLayer { alpha = checkAlpha })

                // Sin nombre para TalkBack: lo que hará la fila lo dice [onClickLabel].
                enterTarget -> TrailingMark(R.drawable.ic_keyboard_return)

                trailing != null -> {
                    Spacer(Modifier.width(12.dp))
                    Text(text = trailing, style = MaterialTheme.typography.labelLarge, color = AlisioTokens.Accent)
                }
            }
        }
    }
}

/** La marca de acento al final de una fila: lo elegido o lo que hace Enter. */
@Composable
private fun TrailingMark(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Spacer(Modifier.width(12.dp))
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = AlisioTokens.Accent,
        modifier = modifier.size(TrailingMarkSize)
    )
    Spacer(Modifier.width(AlisioTokens.TightGap))
}

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedTrackColor = AlisioTokens.Accent,
    checkedThumbColor = AlisioTokens.OnAccent,
    uncheckedTrackColor = AlisioTokens.Fill,
    uncheckedThumbColor = AlisioTokens.TextSecondary,
    uncheckedBorderColor = Color.Transparent
)
