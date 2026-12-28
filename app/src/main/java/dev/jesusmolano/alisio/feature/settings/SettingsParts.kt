package dev.jesusmolano.alisio.feature.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.settings.geminiCount
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.ThreadWidth
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.onWallpaper

// Ancho de una app en una rejilla de los ajustes: su icono y sitio para el nombre.
private val AppTileWidth = AlisioTokens.DockIconSize + 20.dp

// Con esto el primer icono de una rejilla cae en el filo, como el primer dibujo de una fila.
private val AppGridInset = AlisioTokens.Edge - AlisioTokens.Outset - (AppTileWidth - AlisioTokens.DockIconSize) / 2

/**
 * Muestra u oculta un bloque condicional dentro de Ajustes con fundido y despliegue vertical
 * serenos, evitando que filas o grupos enteros aparezcan y desaparezcan de golpe.
 */
@Composable
internal fun SettingReveal(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
        exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit()),
        modifier = modifier
    ) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

/** Las filas y opciones de un grupo, sueltas sobre la página: el hilo de cada opción las ordena. */
@Composable
internal fun SettingsBlock(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), content = content)
}

/**
 * Un grupo de una página de ajustes (docs/DISENO.md §4.2): su etiqueta, con el aire de los ajustes
 * ([AlisioTokens.SettingsGroupGap]), y sus filas ([SettingsBlock]). Cada
 * grupo es de una sola cosa y lo más usado va arriba. Sin título solo deja el aire.
 *
 * @param first el primero de la página, pegado a la cabecera.
 * @param id su id en el registro (`core/settings/SettingOption.kt`): el buscador y los enlaces pueden
 *   llevar a él, y es el sitio de reserva cuando la fila buscada no sale.
 */
@Composable
internal fun SettingsGroup(
    title: String?,
    first: Boolean = false,
    id: String? = null,
    content: @Composable () -> Unit
) {
    when {
        title != null -> SectionLabel(title, first = first, gap = AlisioTokens.SettingsGroupGap)
        !first -> Spacer(Modifier.height(AlisioTokens.SettingsGroupGap))
    }
    if (id == null) {
        SettingsBlock { content() }
    } else {
        // La etiqueta queda fuera del sitio de llegada: el resalte cubre solo las filas del bloque.
        SettingAnchor(id) {
            SettingsBlock {
                SettingDependencyNote(id)
                content()
            }
        }
    }
}

/**
 * Una opción con interruptor que depende de un acceso (docs/DISENO.md §2.6, «sin requisito»). Sin
 * el acceso, la fila se atenúa y no enseña estado: encendida o no, no hace nada, y decir «sí»
 * sería mentir. Lo que falta lo dice la fila de [RequirementRow] que va antes en su grupo.
 *
 * @param met el acceso del que depende está concedido.
 * @param subtitleLines en Ajustes el secundario dice para qué sirve la opción y no se corta nunca.
 */
@Composable
internal fun DependentSwitch(
    @StringRes title: Int,
    @DrawableRes icon: Int,
    on: Boolean,
    met: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleLines: Int = Int.MAX_VALUE
) {
    ItemRow(
        title = AnnotatedString(stringResource(title)),
        modifier = modifier,
        leadingIcon = icon,
        subtitle = subtitle,
        // Un título largo («Con Gemini cuando no se entiende») cortado ya no dice qué cambia.
        titleLines = 2,
        subtitleLines = subtitleLines,
        checked = on.takeIf { met },
        enabled = met,
        onClick = onToggle
    )
}

/**
 * Lo que le falta a un grupo de opciones, como primera fila del grupo, con la acción que lo arregla.
 * Lleva la marca de que se sale a otra pantalla.
 *
 * @param action el verbo de la acción: «Permitir» para un acceso del sistema, «Abrir» para una
 *   opción que está en otra página de los ajustes.
 */
@Composable
internal fun RequirementRow(
    @StringRes title: Int,
    onGrant: () -> Unit,
    @StringRes action: Int = R.string.settings_allow
) {
    ItemRow(
        title = AnnotatedString(stringResource(title)),
        leadingIcon = R.drawable.ic_info,
        // El título nombra la opción que falta; cortado no se sabe cuál es.
        titleLines = 2,
        titleMark = R.drawable.ic_open_in_new,
        trailing = stringResource(action),
        onClick = onGrant
    )
}

/**
 * Ni toques ni ripple para un ejemplo: una capa encima de las piezas de dentro, que son las reales y
 * responderían. Compose entrega el dedo solo al hermano de más arriba que lo recibe, así que las de
 * debajo no lo ven; la capa no consume nada, y el desplazamiento de la página (un antecesor) sigue
 * recibiendo el arrastre y el levantar, también para el lanzamiento.
 */
internal fun Modifier.exampleShield(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent() }
}

/**
 * El ejemplo de una opción de Ajustes (docs/DISENO.md §4.5): las piezas reales, a escala 1 y sin
 * atenuar, colgadas de un tramo de hilo con la etiqueta «Ejemplo». Se ve siempre, con la opción
 * encendida o no: el estado lo dice el interruptor. No se toca; TalkBack lee «Ejemplo:» y [description].
 */
@Composable
internal fun SettingsExample(
    description: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val spoken = stringResource(R.string.settings_example_description, description)
    val thread = AlisioTokens.Line.color.copy(alpha = EXAMPLE_THREAD_ALPHA)
    Box(
        modifier
            .fillMaxWidth()
            .padding(vertical = AlisioTokens.LabelGap)
            .drawBehind {
                val x = ExampleInset.toPx()
                drawLine(thread, Offset(x, 0f), Offset(x, size.height), ThreadWidth.toPx(), StrokeCap.Round)
            }
            .padding(start = ExampleInset)
            .clearAndSetSemantics { contentDescription = spoken }
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.settings_example),
                style = MaterialTheme.typography.labelMedium,
                color = AlisioTokens.TextSecondary,
                modifier = Modifier.padding(start = ExampleInset, end = ExampleInset, bottom = 4.dp)
            )
            content()
        }
        // Va después del contenido para quedar encima.
        Spacer(Modifier.matchParentSize().exampleShield())
    }
}

private const val EXAMPLE_THREAD_ALPHA = 0.4f

// El margen de la etiqueta «Ejemplo», el mismo que llevan dentro las filas: todo queda alineado.
internal val ExampleInset = 12.dp

/**
 * La fila-enlace discreta de una página de origen al panel de Gemini, al final de su grupo. Dice el
 * estado en el secundario: el general apagado, el modelo sin preparar o cuántas de esas funciones
 * están encendidas.
 *
 * @param features las funciones de Gemini de ese grupo: se cuentan las que trabajan
 *   (`Prefs.geminiFeatures`).
 * @param onOpen abre el panel de Gemini en [section].
 */
@Composable
internal fun GeminiLink(
    @StringRes title: Int,
    section: GeminiSection,
    features: List<GeminiFeature>,
    prefs: Prefs,
    gemini: GeminiNano,
    onOpen: (GeminiSection) -> Unit
) {
    val status by gemini.status.collectAsStateWithLifecycle()
    val count = geminiCount(prefs.geminiFeatures(), features)
    val subtitle =
        when {
            !prefs.geminiAnswers -> stringResource(R.string.settings_gemini_link_off)

            status.availability != NanoAvailability.AVAILABLE -> geminiShortStatus(status)

            // Con una sola función, «1 de 1» se lee raro: basta su estado.
            count.total == 1 ->
                stringResource(
                    if (count.on ==
                        1
                    ) {
                        R.string.settings_gemini_link_single_on
                    } else {
                        R.string.settings_gemini_link_single_off
                    }
                )

            else -> pluralStringResource(R.plurals.settings_gemini_link_count, count.on, count.on, count.total)
        }
    ItemRow(
        title = AnnotatedString(stringResource(title)),
        leadingIcon = R.drawable.ic_auto_awesome,
        subtitle = subtitle,
        subtitleLines = Int.MAX_VALUE,
        onClickLabel = stringResource(R.string.settings_gemini_link_open),
        onClick = { onOpen(section) }
    )
}

/**
 * Rejilla de apps dentro de una página de ajustes, con el aspecto que tienen en el dock. Pasa a otra
 * línea si no caben: una fila con desplazamiento escondería las últimas.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppGrid(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier.fillMaxWidth().padding(horizontal = AppGridInset),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content
    )
}

/**
 * Una app de una [AppGrid]: su icono como en el dock y su nombre debajo.
 *
 * @param description lo que hace tocarla, para TalkBack: el nombre solo no lo dice.
 * @param interaction cómo responde al toque (botón o interruptor). No se llama `modifier` porque no
 *   es el de fuera: va dentro del recorte, para que la onda del toque respete las esquinas.
 * @param dimmed la app está apagada para lo que la rejilla elige.
 * @param swipeMark lleva la marca de destino al deslizar del dock, como en el Inicio.
 * @param onWallpaper la rejilla va sobre el fondo de muestra del Inicio: el nombre lleva su estilo.
 * @param icon el icono y, si hace falta, su distintivo.
 */
@Suppress("ModifierParameter")
@Composable
internal fun AppTile(
    label: String,
    description: String,
    interaction: Modifier,
    dimmed: Boolean = false,
    unread: Boolean = false,
    unreadCount: Int? = null,
    swipeMark: Boolean = false,
    onWallpaper: Boolean = false,
    icon: @Composable () -> Unit
) {
    DockIcon(
        label = label,
        showLabel = true,
        unread = unread,
        unreadCount = unreadCount,
        swipeMark = swipeMark,
        onWallpaper = onWallpaper,
        modifier =
            Modifier
                .width(AppTileWidth)
                .clip(AlisioTokens.RowShape)
                .then(interaction)
                .semantics { contentDescription = description }
                .padding(vertical = 8.dp)
                .alpha(if (dimmed) AlisioTokens.DISABLED_ALPHA else 1f),
        icon = icon
    )
}
