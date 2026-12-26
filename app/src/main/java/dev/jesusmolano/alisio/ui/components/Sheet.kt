package dev.jesusmolano.alisio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ui.SheetDismissPolicy
import dev.jesusmolano.alisio.core.ui.SheetDragGate
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlinx.coroutines.launch

private val HandleTop = 12.dp
private val HandleBottom = 16.dp
private val HandleWidth = 32.dp
private val HandleHeight = 4.dp

/**
 * Impide que el sobrante de scroll o fling de una lista dentro de una hoja cierre `ModalBottomSheet`
 * por accidente al llegar al tope. El asa y la cabecera fija quedan fuera de la barrera y siguen
 * cerrando con naturalidad.
 */
@Composable
fun Modifier.sheetScrollBarrier(policy: SheetDismissPolicy = SheetDismissPolicy.HANDLE_AND_HEADER_ONLY): Modifier {
    val gate = remember { SheetDragGate(policy) }
    gate.policy = policy
    val connection =
        remember(gate) {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                    if (gate.shouldConsumePostScroll(available.y, consumed.y)) {
                        Offset(0f, available.y)
                    } else {
                        Offset.Zero
                    }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                    if (gate.shouldConsumePostFling(available.y)) {
                        Velocity(0f, available.y)
                    } else {
                        Velocity.Zero
                    }

                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // Cualquier arrastre hacia arriba que no ha salido del tope marca el gesto como scroll.
                    if (available.y < 0f && source == NestedScrollSource.UserInput) gate.onContentScrolled(available.y)
                    return Offset.Zero
                }
            }
        }
    return nestedScroll(connection)
}

/**
 * La hoja inferior de la app (docs/DISENO.md §4.6): una sola superficie, un asa discreta y el
 * contenido en filas. Nunca se abre una hoja sobre otra: un segundo paso cambia el contenido de la
 * misma y pone [SheetTitle] con su botón de volver.
 *
 * El gesto atrás sigue al dedo como en la barra y en Zonas ([FollowingBackHandler]): la hoja baja
 * y pierde alfa, en lugar de encogerse como hace por su cuenta la de Material (DISENO §2.7).
 *
 * @param expanded `true` la abre entera, sin el paso intermedio a media altura; es lo que necesita
 *   una hoja con lista o con campo de texto.
 * @param onBack con valor, la hoja está en un segundo paso: atrás vuelve al primero en vez de cerrarla.
 * @param header cabecera fija situada fuera de la barrera de scroll: arrastrarla cierra la hoja.
 * @param dismissFromContent si es `true`, las hojas cortas dejan cerrar arrastrando desde el contenido
 *   solo cuando el gesto empezó arriba del todo; por defecto solo cierran asa, cabecera, velo y atrás.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlisioSheet(
    onDismiss: () -> Unit,
    expanded: Boolean = true,
    onBack: (() -> Unit)? = null,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    dismissFromContent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = expanded)
    val scope = rememberCoroutineScope()
    val back = rememberBackFollow()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val policy =
        if (dismissFromContent) SheetDismissPolicy.CONTENT_FROM_TOP else SheetDismissPolicy.HANDLE_AND_HEADER_ONLY
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        modifier = Modifier.followBack(back, SheetLayer, SHEET_BACK_FADE),
        // El atrás propio de Material escala la hoja: lo sustituye el de abajo, que la baja.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        shape = AlisioTokens.SheetShape,
        containerColor = AlisioTokens.Surface,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = HandleTop, bottom = HandleBottom)
                    .size(width = HandleWidth, height = HandleHeight)
                    .background(AlisioTokens.Handle, CircleShape)
            )
        }
    ) {
        // Dentro de la hoja: así escucha el atrás de su ventana, que es la que tiene el foco.
        FollowingBackHandler(back, layer = { SheetLayer }) {
            val step = onBack
            if (step != null) {
                step()
                back.settle()
            } else {
                // Baja con la animación de la hoja, como al arrastrarla, y después se da por cerrada.
                scope.launch { state.hide() }.invokeOnCompletion { currentOnDismiss() }
            }
        }
        header?.invoke(this)
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .sheetScrollBarrier(policy),
            content = content
        )
    }
}

// La única capa de cada hoja: cada una lleva su propio estado del gesto.
private object SheetLayer

/**
 * Título de una hoja, en el filo.
 *
 * @param onBack con valor, la hoja está en un segundo paso: el título lleva delante el botón de volver.
 */
@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = AlisioTokens.MinTouch)
            // El botón de volver trae su propio aire: su dibujo cae en el filo.
            .padding(start = if (onBack != null) AlisioTokens.Outset else AlisioTokens.Edge, end = AlisioTokens.Edge)
            .padding(bottom = AlisioTokens.SheetTitleGap - 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            RoundIconButton(R.drawable.ic_arrow_back, stringResource(R.string.appmenu_back), AlisioTokens.Text, onBack)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.headlineSmall,
            color = AlisioTokens.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )
    }
}
