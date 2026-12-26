package dev.jesusmolano.alisio.data.home

import android.graphics.Bitmap
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.apps.shortcutKey
import dev.jesusmolano.alisio.data.db.IconGesture
import dev.jesusmolano.alisio.data.db.IconGestureDao
import dev.jesusmolano.alisio.data.db.SwipeStackItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Una pila ya resuelta (del dock o propia del gesto de deslizar), lista para pintar y abrir. */
class ResolvedStack(
    val name: String,
    val apps: List<AppEntry>,
    val icon: StackIcon,
    val glyph: String,
    val image: Bitmap? = null,
    val shortcuts: List<ShortcutEntry> = emptyList()
) {
    /** Sin nada que abrir: abrirla lleva a su editor. */
    val isEmpty: Boolean get() = apps.isEmpty() && shortcuts.isEmpty()
}

/** A dónde lleva deslizar hacia arriba sobre un icono o pila del dock: otra app, un acceso o una pila propia. */
sealed interface GestureTarget {
    data class App(val appKey: String) : GestureTarget

    data class Shortcut(val packageName: String, val id: String, val userSerial: Long) : GestureTarget {
        /** La misma clave que lleva el acceso directo en `AppsRepository` y en el historial. */
        val key: String get() = shortcutKey(packageName, id, userSerial)
    }

    /** @param image nombre de la imagen elegida para la pila (`CustomImages`), aunque no esté en uso. */
    data class Stack(
        val name: String,
        val appKeys: List<String>,
        val icon: StackIcon,
        val glyph: String,
        val image: String? = null
    ) : GestureTarget
}

/** Un [GestureTarget] ya resuelto a algo instalado o a una pila propia, que se puede abrir y pintar. */
sealed interface SwipeTarget {
    val label: String

    /** Destino directo elegible desde el selector de swipe (una app o un acceso directo). */
    sealed interface Direct : SwipeTarget

    class App(val app: AppEntry) : Direct {
        override val label: String get() = app.label
    }

    class Shortcut(val shortcut: ShortcutEntry) : Direct {
        override val label: String get() = shortcut.label
    }

    class Stack(val stack: ResolvedStack) : SwipeTarget {
        override val label: String get() = stack.name
    }
}

/**
 * Destino secundario de cada icono o pila del dock. Para apps va por su `AppKey` (al cambiar la app
 * de un hueco no hereda el gesto de la anterior); para pilas del dock va por `stackSwipeOwner(slot)`
 * y se mueve con el hueco en `HomeConfigDao.moveSlots`.
 */
class IconGestureRepository(
    private val dao: IconGestureDao,
    private val scope: CoroutineScope,
    // Compartido con HomeConfigRepository: ambos escriben en `icon_gesture` y `swipe_stack_item`.
    private val writes: Mutex = Mutex()
) {

    /** Por clave del dueño (`AppKey` o `stack:<slot>`). Una fila que no describe ningún destino se ignora. */
    val targets: StateFlow<Map<String, GestureTarget>> =
        combine(dao.all(), dao.stackItems()) { rows, items ->
            val byOwner = items.groupBy({ it.owner }, { it.appKey })
            rows.mapNotNull { row -> row.target(byOwner[row.appKey].orEmpty())?.let { row.appKey to it } }.toMap()
        }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** Sustituye el gesto de [owner] por [target]. Devuelve cómo deshacerlo. */
    fun set(owner: String, target: GestureTarget): () -> Unit {
        var before: Pair<IconGesture?, List<SwipeStackItem>>? = null
        write {
            before = dao.find(owner) to dao.stackOf(owner)
            when (target) {
                is GestureTarget.App -> dao.replace(owner, IconGesture(owner, targetAppKey = target.appKey))

                is GestureTarget.Shortcut ->
                    dao.replace(
                        owner,
                        IconGesture(
                            owner,
                            shortcutPackage = target.packageName,
                            shortcutId = target.id,
                            shortcutUser = target.userSerial
                        )
                    )

                is GestureTarget.Stack -> {
                    val row =
                        IconGesture(
                            appKey = owner,
                            stackName = target.name,
                            stackIcon = target.icon.id,
                            stackGlyph = target.glyph.ifBlank { null },
                            stackImage = target.image
                        )
                    val items = target.appKeys.mapIndexed { index, key -> SwipeStackItem(owner, key, index) }
                    dao.restore(owner, row, items)
                }
            }
        }
        return {
            write {
                before?.let { (gesture, items) -> dao.restore(owner, gesture, items) }
            }
        }
    }

    /** Borra el gesto (y la pila propia, si la tenía) de [owner]. Devuelve cómo deshacerlo. */
    fun clear(owner: String): () -> Unit {
        var before: Pair<IconGesture?, List<SwipeStackItem>>? = null
        write {
            before = dao.find(owner) to dao.stackOf(owner)
            dao.replace(owner, null)
        }
        return {
            write {
                before?.let { (gesture, items) -> dao.restore(owner, gesture, items) }
            }
        }
    }

    /** Crea una pila propia en [owner] y devuelve cómo restaurar el destino anterior. */
    fun makeStack(owner: String, name: String): () -> Unit {
        var before: Pair<IconGesture?, List<SwipeStackItem>>? = null
        write {
            before = dao.find(owner) to dao.stackOf(owner)
            dao.replace(owner, IconGesture(owner, stackName = name))
        }
        return {
            write {
                before?.let { (gesture, items) -> dao.restore(owner, gesture, items) }
            }
        }
    }

    fun renameStack(owner: String, name: String) = write { dao.renameStack(owner, name) }

    fun setStackIcon(owner: String, icon: StackIcon, glyph: String) = write {
        dao.setStackIcon(owner, icon.id, glyph.ifBlank { null })
    }

    /**
     * Pone a la pila propia de [owner] la imagen [image] (`CustomImages`) y la elige como su icono.
     * Devuelve cómo deshacerlo: vuelven el modo y la imagen anteriores.
     */
    fun setStackImage(owner: String, image: String): () -> Unit {
        var before: IconGesture? = null
        write {
            before = dao.find(owner)
            dao.setStackImage(owner, StackIcon.IMAGE.id, image)
        }
        return {
            write {
                before?.let { dao.setStackImage(owner, it.stackIcon ?: StackIcon.FOLDER.id, it.stackImage) }
            }
        }
    }

    fun reorderStack(owner: String, appKeys: List<String>) = write {
        appKeys.forEachIndexed { index, appKey -> dao.setStackPosition(owner, appKey, index) }
    }

    fun toggleInStack(owner: String, appKey: String) = write { dao.toggleInStack(owner, appKey) }

    private fun write(block: suspend () -> Unit) {
        scope.launch { writes.withLock { block() } }
    }

    private fun IconGesture.target(appKeys: List<String>): GestureTarget? = when {
        targetAppKey != null -> GestureTarget.App(targetAppKey)

        shortcutPackage != null && shortcutId != null && shortcutUser != null ->
            GestureTarget.Shortcut(shortcutPackage, shortcutId, shortcutUser)

        stackName != null ->
            GestureTarget.Stack(
                name = stackName,
                appKeys = appKeys,
                icon = StackIcon.parse(stackIcon),
                glyph = stackGlyph.orEmpty(),
                image = stackImage
            )

        else -> null
    }
}
