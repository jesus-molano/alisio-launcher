package dev.jesusmolano.alisio.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.mattePlate

private val FieldMinHeight = 56.dp
private val FieldIconSize = 20.dp

// Del último botón al final de la línea, como en la búsqueda del Inicio: deja sitio a la esquina.
private val OnLineEnd = 16.dp
private val TitleEditIconSize = 18.dp

/**
 * El texto de un campo con su cursor. Solo se rehace si [value] cambia desde fuera (el botón de
 * borrar): reconstruirlo en cada tecla movería el cursor y rompería el texto en composición.
 */
@Composable
private fun rememberFieldValue(
    value: String,
    onValueChange: (String) -> Unit
): Pair<TextFieldValue, (TextFieldValue) -> Unit> {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // Solo se rehace si el texto de fuera no es el del campo (borrado o puesto desde el código). Se
    // conserva la selección, recortada al texto nuevo, para que el cursor no salte al final.
    if (field.text != value) {
        val selection = field.selection
        val atEnd = selection.collapsed && selection.end == field.text.length
        field =
            TextFieldValue(
                value,
                if (atEnd) {
                    TextRange(value.length)
                } else {
                    TextRange(selection.start.coerceAtMost(value.length), selection.end.coerceAtMost(value.length))
                }
            )
    }
    return field to {
        // Se compara con lo que tenía el campo, no con `value`: dos ediciones en un mismo frame
        // (una letra y su borrado) deben avisar las dos.
        val previous = field.text
        field = it
        if (it.text != previous) onValueChange(it.text)
    }
}

/**
 * Campo de texto: en píldora dentro de las hojas y los ajustes, y sin ella donde ya lo subraya la línea
 * ([onLine]): la búsqueda y las notas de Hoy. Con texto muestra el botón para borrarlo y crece si el
 * texto no cabe en su alto mínimo.
 *
 * @param onLine sin placa y con las medidas de la búsqueda del Inicio, a la que releva en su sitio.
 * @param leadingIcon dibujo al principio, como la lupa de un buscador.
 * @param maxLines más de una línea para textos largos, como una dirección.
 * @param onEnter lo que hace la tecla de acción del teclado; `null` la deja como «hecho».
 * @param enterLabel con [onEnter], el nombre de una acción de TalkBack que hace lo mismo que la
 *   tecla: con TalkBack, la tecla de acción del teclado no siempre se encuentra. `null`, sin acción.
 * @param emptyActions botones al final del campo mientras está vacío, en el sitio que después ocupa
 *   el de borrar: atajos que dejan de hacer falta en cuanto se escribe.
 * @param trailingAction botón fijo al final del campo (p. ej. micrófono de voz), tanto vacío como al escribir.
 */
@Composable
fun PillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
    maxLines: Int = 1,
    onLine: Boolean = false,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    onEnter: (() -> Unit)? = null,
    enterLabel: String? = null,
    emptyActions: (@Composable RowScope.() -> Unit)? = null,
    trailingAction: (@Composable RowScope.() -> Unit)? = null
) {
    val (field, onFieldChange) = rememberFieldValue(value, onValueChange)
    // Con el texto del campo, no con `value`: el botón de borrar aparece en la misma tecla.
    val typing = field.text.isNotEmpty()
    val enterAction =
        if (onEnter != null && enterLabel != null) {
            Modifier.semantics {
                customActions =
                    listOf(
                        CustomAccessibilityAction(enterLabel) {
                            onEnter()
                            true
                        }
                    )
            }
        } else {
            Modifier
        }
    BasicTextField(
        value = field,
        onValueChange = onFieldChange,
        modifier = modifier.fillMaxWidth().then(enterAction),
        singleLine = maxLines == 1,
        maxLines = maxLines,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = AlisioTokens.Text),
        cursorBrush = SolidColor(AlisioTokens.Accent),
        keyboardOptions =
            KeyboardOptions(
                capitalization = capitalization,
                autoCorrectEnabled = false,
                imeAction = if (onEnter != null) ImeAction.Go else ImeAction.Done
            ),
        keyboardActions = KeyboardActions(onGo = { onEnter?.invoke() }),
        decorationBox = { innerField ->
            Row(
                Modifier
                    .heightIn(min = FieldMinHeight)
                    .then(
                        if (onLine) {
                            Modifier.padding(start = AlisioTokens.Outset, end = OnLineEnd)
                        } else {
                            Modifier
                                .mattePlate(AlisioTokens.PillShape, AlisioTokens.Fill)
                                .padding(start = 20.dp, end = 4.dp)
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    Icon(
                        painter = painterResource(leadingIcon),
                        contentDescription = null,
                        tint = AlisioTokens.TextSecondary,
                        modifier = Modifier.size(FieldIconSize)
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Box(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    if (!typing) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (onLine) AlisioTokens.TextSecondary else AlisioTokens.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerField()
                }
                AnimatedContent(
                    targetState = typing,
                    transitionSpec = { AlisioMotion.fastChange() },
                    label = "field-actions"
                ) { isTyping ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        when {
                            isTyping ->
                                RoundIconButton(
                                    R.drawable.ic_close,
                                    stringResource(R.string.search_clear),
                                    AlisioTokens.TextSecondary,
                                    onClick = { onValueChange("") },
                                    iconSize = FieldIconSize
                                )

                            emptyActions != null -> emptyActions()

                            trailingAction == null -> Spacer(Modifier.width(16.dp))
                        }
                    }
                }
                // Fijo en el extremo derecho para que el micrófono no salte al escribir la primera letra.
                trailingAction?.invoke(this)
            }
        }
    )
}

/**
 * Un nombre que se edita donde se lee: el título de una hoja (una pila, una isla) con un lápiz que
 * dice que se puede tocar. Sin píldora: es el título, no un campo más de la hoja.
 */
@Composable
fun TitleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onEnter: (() -> Unit)? = null
) {
    val (field, onFieldChange) = rememberFieldValue(value, onValueChange)
    BasicTextField(
        value = field,
        onValueChange = onFieldChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineSmall.copy(color = AlisioTokens.Text),
        cursorBrush = SolidColor(AlisioTokens.Accent),
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                autoCorrectEnabled = false,
                imeAction = if (onEnter != null) ImeAction.Go else ImeAction.Done
            ),
        keyboardActions = KeyboardActions(onGo = { onEnter?.invoke() }),
        decorationBox = { innerField ->
            Row(
                Modifier
                    .heightIn(min = AlisioTokens.MinTouch)
                    .padding(
                        start = if (onBack != null) AlisioTokens.Outset else AlisioTokens.Edge,
                        end = AlisioTokens.Edge
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    RoundIconButton(
                        R.drawable.ic_arrow_back,
                        stringResource(R.string.appmenu_back),
                        AlisioTokens.Text,
                        onBack
                    )
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.headlineSmall,
                            color = AlisioTokens.TextTertiary,
                            maxLines = 1
                        )
                    }
                    innerField()
                }
                Spacer(Modifier.width(12.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = null,
                    tint = AlisioTokens.TextSecondary,
                    modifier = Modifier.size(TitleEditIconSize)
                )
            }
        }
    )
}
