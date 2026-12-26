package dev.jesusmolano.alisio.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.home.StackIcon
import dev.jesusmolano.alisio.ui.components.ImageTarget
import dev.jesusmolano.alisio.ui.components.LocalPickImage
import dev.jesusmolano.alisio.ui.components.LocalUndo

/** Acciones para crear, editar y quitar la pila propia del gesto de deslizar de un hueco o app del dock. */
class SwipeStackActions(
    val defaultName: String,
    val onCreate: () -> (() -> Unit),
    val onRename: (String) -> Unit,
    val onSetIcon: (StackIcon, String) -> Unit,
    val onPickImage: () -> Unit,
    val onToggleApp: (AppEntry) -> Unit,
    val onReorder: (List<AppEntry>) -> Unit,
    val onRemoveShortcut: (ShortcutEntry) -> Unit,
    val onRemove: () -> Unit
)

/** Crea las acciones de la pila propia de [owner] conectadas a [viewModel], al selector de fotos y a deshacer. */
@Composable
fun rememberSwipeStackActions(owner: String, viewModel: HomeViewModel): SwipeStackActions {
    val undo = LocalUndo.current
    val pickImage = LocalPickImage.current
    val resources = LocalResources.current
    return remember(owner, viewModel, undo, pickImage, resources) {
        val defaultName = resources.getString(R.string.stack_default_name)
        SwipeStackActions(
            defaultName = defaultName,
            onCreate = { viewModel.makeSwipeStack(owner, defaultName) },
            onRename = { viewModel.renameSwipeStack(owner, it) },
            onSetIcon = { icon, glyph -> viewModel.setSwipeStackIcon(owner, icon, glyph) },
            onPickImage = { pickImage(ImageTarget.SwipeStack(owner)) {} },
            onToggleApp = { viewModel.toggleInSwipeStack(owner, it) },
            onReorder = { viewModel.reorderSwipeStack(owner, it) },
            onRemoveShortcut = { viewModel.removeFromSwipeStack(owner, it) },
            onRemove = {
                undo.show(resources.getString(R.string.undo_stack_removed), viewModel.clearSwipeTarget(owner))
            }
        )
    }
}
