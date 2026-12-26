package dev.jesusmolano.alisio.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.jesusmolano.alisio.core.dock.remapSwipeOwner
import dev.jesusmolano.alisio.core.dock.stackSwipeOwner
import dev.jesusmolano.alisio.core.search.moved
import dev.jesusmolano.alisio.core.zones.ZoneId
import kotlinx.coroutines.flow.Flow

/** Una apertura desde Alisio. [key] es la clave del índice de búsqueda (app, acceso directo o ajuste). */
@Entity(tableName = "launch_event", indices = [Index("at")])
data class LaunchEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val key: String,
    val at: Long,
    // Solo en las aperturas hechas al poco de conectar ese dispositivo de audio (regla Bluetooth de Ahora).
    @ColumnInfo(name = "bluetooth_device") val bluetoothDevice: String? = null,
    // Celda aproximada (`PlaceCell.id`, ~300 m) donde se abrió, solo con «Sueles abrirla aquí»
    // encendido. Nunca coordenadas: el historial no dice dónde se estuvo con más detalle que eso.
    @ColumnInfo(name = "place_cell") val placeCell: String? = null
)

/**
 * Hueco del dock. Con [appKey] es una app; con [stackName] es una pila, cuyas apps están en
 * [StackItem]. Un hueco vacío no tiene fila.
 */
@Entity(tableName = "dock_slot")
data class DockSlot(
    @PrimaryKey val position: Int,
    @ColumnInfo(name = "app_key") val appKey: String? = null,
    @ColumnInfo(name = "stack_name") val stackName: String? = null,
    // Cómo se dibuja el icono de la pila (`StackIcon.id`) y su símbolo propio; `null` es el valor por defecto.
    @ColumnInfo(name = "stack_icon") val stackIcon: String? = null,
    @ColumnInfo(name = "stack_glyph") val stackGlyph: String? = null,
    // Nombre del archivo de la imagen elegida para la pila (en `CustomImages`). Se conserva al cambiar
    // a otro modo, para que volver a «Imagen» no obligue a elegirla otra vez.
    @ColumnInfo(name = "stack_image") val stackImage: String? = null
)

/**
 * Lo que el dueño ha cambiado de una app: su nombre ([label]), su icono ([icon], un `CustomIcon.id`)
 * y si está oculta. Una app sin nada cambiado no tiene fila.
 */
@Entity(tableName = "app_custom")
data class AppCustom(
    @PrimaryKey @ColumnInfo(name = "app_key") val appKey: String,
    val label: String? = null,
    val icon: String? = null,
    val hidden: Boolean = false
) {
    /** Sin nada que la distinga de la app tal cual: no hace falta guardarla. */
    val isEmpty: Boolean get() = label == null && icon == null && !hidden
}

/** App de la pila que ocupa el hueco [slot]. */
@Entity(tableName = "stack_item", primaryKeys = ["slot", "app_key"])
data class StackItem(val slot: Int, @ColumnInfo(name = "app_key") val appKey: String, val position: Int)

/**
 * Algo aprendido que el dueño ha pedido olvidar en el sitio donde se ve (docs/IDEAS.md §2.6): lo
 * anterior a [since] deja de contar para esa decisión, sin borrar el historial. [kind] es la regla de
 * Ahora (`NowRule.id`), [KIND_CHANNEL] para el canal aprendido de una persona o [KIND_RECENT] para
 * algo quitado de Recientes en la barra; [key], su app o persona.
 */
@Entity(tableName = "forgotten", primaryKeys = ["kind", "key"])
data class Forgotten(val kind: String, val key: String, val since: Long) {
    companion object {
        const val KIND_CHANNEL = "channel"

        /** Clave de app (`AppKey`) o de persona (`personKey`): no se pisan, la de persona lleva su prefijo. */
        const val KIND_RECENT = "recent"
    }
}

/** Una nota del Inicio: sale bajo la hora hasta que se tacha. [text] puede llevar un enlace. */
@Entity(tableName = "home_note")
data class HomeNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

/** Cuántas veces se ha descartado una sugerencia de Ahora (regla y app) y cuándo fue la última. */
@Entity(tableName = "suggestion_feedback", primaryKeys = ["rule", "key"])
data class SuggestionFeedback(
    val rule: String,
    val key: String,
    val dismissals: Int,
    @ColumnInfo(name = "last_dismissed_at") val lastDismissedAt: Long
)

/**
 * Destino secundario del icono o pila [appKey] (deslizar hacia arriba sobre él): otra app
 * ([targetAppKey]), un acceso directo (paquete, id y serie de usuario) o una pila propia
 * ([stackName], cuyas apps están en [SwipeStackItem]).
 */
@Entity(tableName = "icon_gesture")
data class IconGesture(
    @PrimaryKey @ColumnInfo(name = "app_key") val appKey: String,
    @ColumnInfo(name = "target_app_key") val targetAppKey: String? = null,
    @ColumnInfo(name = "shortcut_package") val shortcutPackage: String? = null,
    @ColumnInfo(name = "shortcut_id") val shortcutId: String? = null,
    @ColumnInfo(name = "shortcut_user") val shortcutUser: Long? = null,
    @ColumnInfo(name = "stack_name") val stackName: String? = null,
    @ColumnInfo(name = "stack_icon") val stackIcon: String? = null,
    @ColumnInfo(name = "stack_glyph") val stackGlyph: String? = null,
    @ColumnInfo(name = "stack_image") val stackImage: String? = null
)

/** App o acceso directo fijado dentro de la pila propia del gesto de [owner]. */
@Entity(tableName = "swipe_stack_item", primaryKeys = ["owner", "app_key"])
data class SwipeStackItem(val owner: String, @ColumnInfo(name = "app_key") val appKey: String, val position: Int)

/** Isla de Zonas creada por el usuario. Las demás (Diario, las pilas, Dev, Sistema y Resto) se calculan. */
@Entity(tableName = "zone")
data class ZoneRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val position: Int)

/** Isla elegida a mano para la app [appKey]. [zone] es un `ZoneId` codificado (`dev`, `custom:3`…). */
@Entity(tableName = "zone_assignment")
data class ZoneAssignment(@PrimaryKey @ColumnInfo(name = "app_key") val appKey: String, val zone: String)

class KeyAt(val key: String, val at: Long)

class DeviceKeyAt(@ColumnInfo(name = "bluetooth_device") val device: String, val key: String, val at: Long)

class CellKeyAt(@ColumnInfo(name = "place_cell") val cell: String, val key: String, val at: Long)

/** De la 2 a la 3: el icono de las pilas. Con migración, para no borrar el dock ya configurado. */
val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE dock_slot ADD COLUMN stack_icon TEXT")
            db.execSQL("ALTER TABLE dock_slot ADD COLUMN stack_glyph TEXT")
        }
    }

/** De la 3 a la 4: los descartes de Ahora. */
val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `suggestion_feedback` (" +
                    "`rule` TEXT NOT NULL, `key` TEXT NOT NULL, `dismissals` INTEGER NOT NULL, " +
                    "`last_dismissed_at` INTEGER NOT NULL, PRIMARY KEY(`rule`, `key`))"
            )
        }
    }

/** De la 4 a la 5: el destino secundario de los iconos. */
val MIGRATION_4_5 =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `icon_gesture` (" +
                    "`app_key` TEXT NOT NULL, `target_app_key` TEXT, `shortcut_package` TEXT, " +
                    "`shortcut_id` TEXT, `shortcut_user` INTEGER, PRIMARY KEY(`app_key`))"
            )
        }
    }

/** De la 5 a la 6: las islas propias de Zonas y la isla elegida a mano para cada app. */
val MIGRATION_5_6 =
    object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `zone` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`position` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `zone_assignment` (" +
                    "`app_key` TEXT NOT NULL, `zone` TEXT NOT NULL, PRIMARY KEY(`app_key`))"
            )
        }
    }

/**
 * De la 6 a la 7: el nombre, el icono y la ocultación de cada app, y la imagen de una pila. Las
 * columnas y la tabla nacen vacías: nada de lo ya guardado cambia.
 */
val MIGRATION_6_7 =
    object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE dock_slot ADD COLUMN stack_image TEXT")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `app_custom` (" +
                    "`app_key` TEXT NOT NULL, `label` TEXT, `icon` TEXT, `hidden` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`app_key`))"
            )
        }
    }

/**
 * De la 7 a la 8: lo olvidado a mano, y las reglas de Ahora pasan a guardarse por su id estable en
 * vez del nombre de la entrada del enum. Los descartes ya guardados se traducen, no se pierden.
 */
val MIGRATION_7_8 =
    object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `forgotten` (" +
                    "`kind` TEXT NOT NULL, `key` TEXT NOT NULL, `since` INTEGER NOT NULL, PRIMARY KEY(`kind`, `key`))"
            )
            db.execSQL("UPDATE suggestion_feedback SET rule = 'new-version' WHERE rule = 'NEW_VERSION'")
            db.execSQL("UPDATE suggestion_feedback SET rule = 'bluetooth' WHERE rule = 'BLUETOOTH'")
            db.execSQL("UPDATE suggestion_feedback SET rule = 'habit' WHERE rule = 'HABIT'")
        }
    }

/** De la 8 a la 9: las notas del Inicio. La tabla nace vacía: nada de lo ya guardado cambia. */
val MIGRATION_8_9 =
    object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `home_note` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL, " +
                    "`created_at` INTEGER NOT NULL)"
            )
        }
    }

/**
 * De la 9 a la 10: la celda aproximada de cada apertura, para «Sueles abrirla aquí». Lo ya guardado
 * no la tiene y se queda sin ella: la regla aprende con las aperturas de después.
 */
val MIGRATION_9_10 =
    object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE launch_event ADD COLUMN place_cell TEXT")
        }
    }

/**
 * De la 10 a la 11: los gestos del dock admiten pilas propias (tanto en apps como en pilas del
 * dock). Las columnas nuevas de `icon_gesture` y la tabla `swipe_stack_item` nacen vacías.
 */
val MIGRATION_10_11 =
    object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE icon_gesture ADD COLUMN stack_name TEXT")
            db.execSQL("ALTER TABLE icon_gesture ADD COLUMN stack_icon TEXT")
            db.execSQL("ALTER TABLE icon_gesture ADD COLUMN stack_glyph TEXT")
            db.execSQL("ALTER TABLE icon_gesture ADD COLUMN stack_image TEXT")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `swipe_stack_item` (" +
                    "`owner` TEXT NOT NULL, `app_key` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`owner`, `app_key`))"
            )
        }
    }

@Dao
interface HomeNoteDao {
    @Query("SELECT * FROM home_note ORDER BY created_at DESC, id DESC")
    fun all(): Flow<List<HomeNote>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(note: HomeNote): Long

    @Query("DELETE FROM home_note WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ForgottenDao {
    @Query("SELECT * FROM forgotten")
    fun all(): Flow<List<Forgotten>>

    @Query("SELECT * FROM forgotten WHERE kind = :kind AND `key` = :key")
    suspend fun find(kind: String, key: String): Forgotten?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(row: Forgotten)

    @Query("DELETE FROM forgotten WHERE kind = :kind AND `key` = :key")
    suspend fun clear(kind: String, key: String)
}

/**
 * Lo que va en la copia de la configuración (docs/IDEAS.md, A16): leerlo todo de una vez y
 * sustituirlo todo en una sola transacción, para que una copia a medias no deje un dock sin sus pilas.
 */
@Dao
abstract class BackupDao {
    @Query("SELECT * FROM dock_slot")
    abstract suspend fun slots(): List<DockSlot>

    @Query("SELECT * FROM stack_item")
    abstract suspend fun stackItems(): List<StackItem>

    @Query("SELECT * FROM icon_gesture")
    abstract suspend fun gestures(): List<IconGesture>

    @Query("SELECT * FROM swipe_stack_item")
    abstract suspend fun swipeStackItems(): List<SwipeStackItem>

    @Query("SELECT * FROM zone")
    abstract suspend fun zones(): List<ZoneRow>

    @Query("SELECT * FROM zone_assignment")
    abstract suspend fun assignments(): List<ZoneAssignment>

    @Query("SELECT * FROM app_custom")
    abstract suspend fun custom(): List<AppCustom>

    @Query("DELETE FROM dock_slot")
    protected abstract suspend fun clearSlots()

    @Query("DELETE FROM stack_item")
    protected abstract suspend fun clearStackItems()

    @Query("DELETE FROM icon_gesture")
    protected abstract suspend fun clearGestures()

    @Query("DELETE FROM swipe_stack_item")
    protected abstract suspend fun clearSwipeStackItems()

    @Query("DELETE FROM zone")
    protected abstract suspend fun clearZones()

    @Query("DELETE FROM zone_assignment")
    protected abstract suspend fun clearAssignments()

    @Query("DELETE FROM app_custom")
    protected abstract suspend fun clearCustom()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertSlots(rows: List<DockSlot>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertStackItems(rows: List<StackItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertGestures(rows: List<IconGesture>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertSwipeStackItems(rows: List<SwipeStackItem>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertZones(rows: List<ZoneRow>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertAssignments(rows: List<ZoneAssignment>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertCustom(rows: List<AppCustom>)

    /** Sustituye toda la configuración. El historial, los descartes y lo olvidado no se tocan. */
    @Transaction
    open suspend fun replaceAll(
        slots: List<DockSlot>,
        stackItems: List<StackItem>,
        gestures: List<IconGesture>,
        swipeStackItems: List<SwipeStackItem>,
        zones: List<ZoneRow>,
        assignments: List<ZoneAssignment>,
        custom: List<AppCustom>
    ) {
        clearSlots()
        clearStackItems()
        clearGestures()
        clearSwipeStackItems()
        clearZones()
        clearAssignments()
        clearCustom()
        insertSlots(slots)
        insertStackItems(stackItems)
        insertGestures(gestures)
        insertSwipeStackItems(swipeStackItems)
        insertZones(zones)
        insertAssignments(assignments)
        insertCustom(custom)
    }
}

@Dao
interface AppCustomDao {
    @Query("SELECT * FROM app_custom")
    fun all(): Flow<List<AppCustom>>

    @Query("SELECT * FROM app_custom WHERE app_key = :appKey")
    suspend fun find(appKey: String): AppCustom?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(custom: AppCustom)

    @Query("DELETE FROM app_custom WHERE app_key = :appKey")
    suspend fun clear(appKey: String)

    /** Las imágenes que aún usa alguna app o pila (también las de deslizar): las demás se pueden borrar del disco. */
    @Query(
        "SELECT icon FROM app_custom WHERE icon IS NOT NULL " +
            "UNION SELECT 'image:' || stack_image FROM dock_slot WHERE stack_image IS NOT NULL " +
            "UNION SELECT 'image:' || stack_image FROM icon_gesture WHERE stack_image IS NOT NULL"
    )
    suspend fun usedIcons(): List<String>
}

@Dao
interface ZoneDao {
    @Query("SELECT * FROM zone ORDER BY position, id")
    fun zones(): Flow<List<ZoneRow>>

    /** La isla nueva va al final: su posición se decide en la misma sentencia que la crea. */
    @Query("INSERT INTO zone(name, position) VALUES(:name, (SELECT COALESCE(MAX(position), -1) + 1 FROM zone))")
    suspend fun create(name: String)

    @Query("UPDATE zone SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM zone WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM zone ORDER BY position, id")
    suspend fun zoneRows(): List<ZoneRow>

    @Query("UPDATE zone SET position = :position WHERE id = :id")
    suspend fun place(id: Long, position: Int)

    /**
     * Sube la isla [id] un puesto. Vuelve a numerar todas de 0 en adelante: tras deshacer un borrado
     * dos islas pueden compartir puesto, y cambiar solo dos números no las separaría.
     */
    @Transaction
    suspend fun raise(id: Long) {
        val rows = zoneRows()
        val index = rows.indexOfFirst { it.id == id }
        if (index <= 0) return
        rows.moved(index, index - 1).forEachIndexed { position, row ->
            if (row.position != position) place(row.id, position)
        }
    }

    /** Baja la isla [id] un puesto, con la misma renumeración que [raise]. */
    @Transaction
    suspend fun lower(id: Long) {
        val rows = zoneRows()
        val index = rows.indexOfFirst { it.id == id }
        if (index < 0 || index >= rows.lastIndex) return
        rows.moved(index, index + 1).forEachIndexed { position, row ->
            if (row.position != position) place(row.id, position)
        }
    }

    @Query("SELECT * FROM zone_assignment")
    fun assignments(): Flow<List<ZoneAssignment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun assign(assignment: ZoneAssignment)

    @Query("DELETE FROM zone_assignment WHERE app_key = :appKey")
    suspend fun clear(appKey: String)

    @Query("DELETE FROM zone_assignment WHERE zone = :zone")
    suspend fun clearZone(zone: String)

    @Query("SELECT * FROM zone WHERE id = :id")
    suspend fun find(id: Long): ZoneRow?

    @Query("SELECT * FROM zone_assignment WHERE zone = :zone")
    suspend fun assignedTo(zone: String): List<ZoneAssignment>

    /** Devuelve una isla borrada con su mismo id y su mismo puesto: lo asignado a ella vuelve a valer. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restore(zone: ZoneRow)

    /** Como [create], pero devuelve el id de la isla nueva: «Ordenar con Gemini» asigna apps a ella. */
    @Query("INSERT INTO zone(name, position) VALUES(:name, (SELECT COALESCE(MAX(position), -1) + 1 FROM zone))")
    suspend fun insertZone(name: String): Long

    @Query("SELECT * FROM zone_assignment WHERE app_key IN (:appKeys)")
    suspend fun assignmentsOf(appKeys: List<String>): List<ZoneAssignment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun assignAll(assignments: List<ZoneAssignment>)

    @Query("DELETE FROM zone_assignment WHERE app_key IN (:appKeys)")
    suspend fun clearAll(appKeys: List<String>)

    @Query("DELETE FROM zone_assignment WHERE zone IN (:zones)")
    suspend fun clearZones(zones: List<String>)

    @Query("DELETE FROM zone WHERE id IN (:ids)")
    suspend fun deleteAll(ids: List<Long>)

    /**
     * Aplica un orden de Gemini de una vez: crea las islas [newZones], lleva las apps de [existing] a su
     * isla y las de [toNew] (clave → nombre de la isla nueva) a la recién creada. En una transacción,
     * para que un fallo a medias no deje islas vacías ni apps apuntando a una isla que no existe.
     * Devuelve lo necesario para deshacerlo con [undoSort].
     */
    @Transaction
    suspend fun applySort(
        newZones: List<String>,
        existing: List<ZoneAssignment>,
        toNew: Map<String, String>
    ): AppliedSort {
        val keys = existing.map { it.appKey } + toNew.keys
        val previous = assignmentsOf(keys)
        val created = newZones.distinct().associateWith { insertZone(it) }
        val assigned = toNew.mapNotNull { (key, name) ->
            created[name]?.let { ZoneAssignment(key, ZoneId.Custom(it).encode()) }
        }
        assignAll(existing + assigned)
        return AppliedSort(keys, previous, created.values.toList())
    }

    /**
     * Deshace [applySort]: cada app vuelve a la isla que tenía (o a ninguna asignación) y las islas
     * creadas se borran con lo que se haya asignado a ellas después.
     */
    @Transaction
    suspend fun undoSort(applied: AppliedSort) {
        clearAll(applied.keys)
        assignAll(applied.previous)
        clearZones(applied.created.map { ZoneId.Custom(it).encode() })
        deleteAll(applied.created)
    }
}

/** Lo que hizo `ZoneDao.applySort`: las apps tocadas, sus asignaciones de antes y las islas creadas. */
class AppliedSort(val keys: List<String>, val previous: List<ZoneAssignment>, val created: List<Long>)

@Dao
interface IconGestureDao {
    @Query("SELECT * FROM icon_gesture")
    fun all(): Flow<List<IconGesture>>

    @Query("SELECT * FROM swipe_stack_item ORDER BY owner, position")
    fun stackItems(): Flow<List<SwipeStackItem>>

    @Query("SELECT * FROM icon_gesture WHERE app_key = :owner")
    suspend fun find(owner: String): IconGesture?

    @Query("SELECT * FROM swipe_stack_item WHERE owner = :owner ORDER BY position")
    suspend fun stackOf(owner: String): List<SwipeStackItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(gesture: IconGesture)

    @Query("DELETE FROM icon_gesture WHERE app_key = :appKey")
    suspend fun clear(appKey: String)

    @Query("UPDATE icon_gesture SET stack_name = :name WHERE app_key = :owner AND stack_name IS NOT NULL")
    suspend fun renameStack(owner: String, name: String)

    @Query(
        "UPDATE icon_gesture SET stack_icon = :icon, stack_glyph = :glyph " +
            "WHERE app_key = :owner AND stack_name IS NOT NULL"
    )
    suspend fun setStackIcon(owner: String, icon: String, glyph: String?)

    @Query(
        "UPDATE icon_gesture SET stack_icon = :icon, stack_image = :image " +
            "WHERE app_key = :owner AND stack_name IS NOT NULL"
    )
    suspend fun setStackImage(owner: String, icon: String, image: String?)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToStack(item: SwipeStackItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStackItems(items: List<SwipeStackItem>)

    @Query("UPDATE swipe_stack_item SET position = :position WHERE owner = :owner AND app_key = :appKey")
    suspend fun setStackPosition(owner: String, appKey: String, position: Int)

    @Query("DELETE FROM swipe_stack_item WHERE owner = :owner AND app_key = :appKey")
    suspend fun removeFromStack(owner: String, appKey: String)

    @Query("SELECT EXISTS(SELECT 1 FROM swipe_stack_item WHERE owner = :owner AND app_key = :appKey)")
    suspend fun isInStack(owner: String, appKey: String): Boolean

    @Query("DELETE FROM swipe_stack_item WHERE owner = :owner")
    suspend fun clearStack(owner: String)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM swipe_stack_item WHERE owner = :owner")
    suspend fun nextStackPosition(owner: String): Int

    /**
     * Añade o quita [appKey] de la pila propia de [owner] en una transacción; no inserta nada si la
     * fila del gesto ya no existe o dejó de ser una pila, evitando huérfanos en `swipe_stack_item`.
     */
    @Transaction
    suspend fun toggleInStack(owner: String, appKey: String) {
        if (isInStack(owner, appKey)) {
            removeFromStack(owner, appKey)
        } else if (find(owner)?.stackName != null) {
            addToStack(SwipeStackItem(owner, appKey, nextStackPosition(owner)))
        }
    }

    /** Sustituye o borra el gesto de [owner] y limpia cualquier app de su pila anterior. */
    @Transaction
    suspend fun replace(owner: String, gesture: IconGesture?) {
        clearStack(owner)
        if (gesture == null) clear(owner) else set(gesture)
    }

    /** Restaura en una sola transacción el gesto y los elementos de su pila propia. */
    @Transaction
    suspend fun restore(owner: String, gesture: IconGesture?, items: List<SwipeStackItem>) {
        clearStack(owner)
        if (gesture == null) clear(owner) else set(gesture)
        if (items.isNotEmpty()) insertStackItems(items)
    }
}

@Dao
interface SuggestionFeedbackDao {
    @Query("SELECT * FROM suggestion_feedback")
    fun all(): Flow<List<SuggestionFeedback>>

    /**
     * Apunta la X a la hora [at] sin tocar el contador: la X dice «ya lo he visto» y nunca silencia.
     * Una sola sentencia, sin leer antes la fila.
     */
    @Query(
        "INSERT INTO suggestion_feedback(rule, `key`, dismissals, last_dismissed_at) VALUES(:rule, :key, 0, :at) " +
            "ON CONFLICT(rule, `key`) DO UPDATE SET last_dismissed_at = :at"
    )
    suspend fun markSeen(rule: String, key: String, at: Long)

    /** «No volver a sugerirla»: deja el contador en [dismissals] (`SILENCED_DISMISSALS`, core/now). */
    @Query(
        "INSERT INTO suggestion_feedback(rule, `key`, dismissals, last_dismissed_at) " +
            "VALUES(:rule, :key, :dismissals, :at) " +
            "ON CONFLICT(rule, `key`) DO UPDATE SET dismissals = :dismissals, last_dismissed_at = :at"
    )
    suspend fun silence(rule: String, key: String, dismissals: Int, at: Long)

    @Query("DELETE FROM suggestion_feedback WHERE rule = :rule AND `key` = :key")
    suspend fun forget(rule: String, key: String)

    @Query(
        "UPDATE suggestion_feedback SET dismissals = :dismissals, last_dismissed_at = :at " +
            "WHERE rule = :rule AND `key` = :key"
    )
    suspend fun restore(rule: String, key: String, dismissals: Int, at: Long)
}

@Dao
interface LaunchEventDao {
    @Insert
    suspend fun insert(event: LaunchEvent)

    @Query("SELECT `key`, at FROM launch_event WHERE at >= :since ORDER BY at")
    fun since(since: Long): Flow<List<KeyAt>>

    /** Aperturas de [type] que llevan dispositivo Bluetooth: las hechas al poco de conectarlo. */
    @Query(
        "SELECT bluetooth_device, `key`, at FROM launch_event " +
            "WHERE bluetooth_device IS NOT NULL AND type = :type AND at >= :since ORDER BY at"
    )
    fun withBluetooth(type: String, since: Long): Flow<List<DeviceKeyAt>>

    /** Aperturas de [type] que llevan la celda donde se hicieron. */
    @Query(
        "SELECT place_cell, `key`, at FROM launch_event " +
            "WHERE place_cell IS NOT NULL AND type = :type AND at >= :since ORDER BY at"
    )
    fun withPlace(type: String, since: Long): Flow<List<CellKeyAt>>

    /** Borra todas las celdas guardadas, sin tocar las aperturas: se hace al apagar «Sueles abrirla aquí». */
    @Query("UPDATE launch_event SET place_cell = NULL WHERE place_cell IS NOT NULL")
    suspend fun clearPlaces()

    @Query("DELETE FROM launch_event WHERE at < :before")
    suspend fun deleteBefore(before: Long)
}

@Dao
interface HomeConfigDao {
    @Query("SELECT * FROM dock_slot ORDER BY position")
    fun dock(): Flow<List<DockSlot>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setSlot(slot: DockSlot)

    @Query("UPDATE dock_slot SET stack_name = :name WHERE position = :position AND stack_name IS NOT NULL")
    suspend fun renameStack(position: Int, name: String)

    @Query(
        "UPDATE dock_slot SET stack_icon = :icon, stack_glyph = :glyph " +
            "WHERE position = :position AND stack_name IS NOT NULL"
    )
    suspend fun setStackIcon(position: Int, icon: String, glyph: String?)

    @Query(
        "UPDATE dock_slot SET stack_icon = :icon, stack_image = :image " +
            "WHERE position = :position AND stack_name IS NOT NULL"
    )
    suspend fun setStackImage(position: Int, icon: String, image: String?)

    @Query("DELETE FROM dock_slot WHERE position = :position")
    suspend fun clearSlot(position: Int)

    @Query("SELECT * FROM dock_slot WHERE position = :position")
    suspend fun slot(position: Int): DockSlot?

    @Query("SELECT * FROM stack_item WHERE slot = :slot")
    suspend fun stackOf(slot: Int): List<StackItem>

    @Query("SELECT * FROM stack_item ORDER BY slot, position")
    fun stackItems(): Flow<List<StackItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToStack(item: StackItem)

    @Query("UPDATE stack_item SET position = :position WHERE slot = :slot AND app_key = :appKey")
    suspend fun setStackPosition(slot: Int, appKey: String, position: Int)

    @Query("DELETE FROM stack_item WHERE slot = :slot AND app_key = :appKey")
    suspend fun removeFromStack(slot: Int, appKey: String)

    @Query("SELECT EXISTS(SELECT 1 FROM stack_item WHERE slot = :slot AND app_key = :appKey)")
    suspend fun isInStack(slot: Int, appKey: String): Boolean

    @Query("DELETE FROM stack_item WHERE slot = :slot")
    suspend fun clearStack(slot: Int)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM stack_item WHERE slot = :slot")
    suspend fun nextStackPosition(slot: Int): Int

    @Query("SELECT * FROM dock_slot WHERE position BETWEEN :lo AND :hi")
    suspend fun slotsBetween(lo: Int, hi: Int): List<DockSlot>

    @Query("SELECT * FROM stack_item WHERE slot BETWEEN :lo AND :hi")
    suspend fun stackItemsBetween(lo: Int, hi: Int): List<StackItem>

    @Query("DELETE FROM dock_slot WHERE position BETWEEN :lo AND :hi")
    suspend fun clearSlotsBetween(lo: Int, hi: Int)

    @Query("DELETE FROM stack_item WHERE slot BETWEEN :lo AND :hi")
    suspend fun clearStacksBetween(lo: Int, hi: Int)

    @Insert
    suspend fun insertSlots(slots: List<DockSlot>)

    @Insert
    suspend fun insertStackItems(items: List<StackItem>)

    @Query("SELECT * FROM icon_gesture WHERE app_key = :owner")
    suspend fun gesture(owner: String): IconGesture?

    @Query("SELECT * FROM swipe_stack_item WHERE owner = :owner ORDER BY position")
    suspend fun swipeStackOf(owner: String): List<SwipeStackItem>

    @Query("SELECT * FROM icon_gesture WHERE app_key IN (:owners)")
    suspend fun gesturesOf(owners: List<String>): List<IconGesture>

    @Query("SELECT * FROM swipe_stack_item WHERE owner IN (:owners)")
    suspend fun swipeStackItemsOf(owners: List<String>): List<SwipeStackItem>

    @Query("DELETE FROM icon_gesture WHERE app_key = :owner")
    suspend fun clearGesture(owner: String)

    @Query("DELETE FROM swipe_stack_item WHERE owner = :owner")
    suspend fun clearSwipeStack(owner: String)

    @Query("DELETE FROM icon_gesture WHERE app_key IN (:owners)")
    suspend fun clearGesturesOf(owners: List<String>)

    @Query("DELETE FROM swipe_stack_item WHERE owner IN (:owners)")
    suspend fun clearSwipeStackItemsOf(owners: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGesture(gesture: IconGesture)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGestures(rows: List<IconGesture>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSwipeStackItems(rows: List<SwipeStackItem>)

    @Transaction
    suspend fun clearStackGesture(owner: String) {
        clearSwipeStack(owner)
        clearGesture(owner)
    }

    /** Pone una app en [position], borrando la pila anterior y su gesto de pila en una transacción. */
    @Transaction
    suspend fun setAppSlot(position: Int, appKey: String, owner: String) {
        clearStack(position)
        clearStackGesture(owner)
        setSlot(DockSlot(position, appKey = appKey))
    }

    /** Vacía [position] junto con su pila y su gesto de pila en una transacción. */
    @Transaction
    suspend fun clearSlotWithGesture(position: Int, owner: String) {
        clearStack(position)
        clearStackGesture(owner)
        clearSlot(position)
    }

    /** Convierte [position] en una pila conservando la app previa como primer elemento si la había. */
    @Transaction
    suspend fun makeStackSlot(position: Int, name: String, owner: String) {
        val seed = slot(position)?.appKey
        clearStack(position)
        clearStackGesture(owner)
        setSlot(DockSlot(position, stackName = name))
        if (seed != null) addToStack(StackItem(position, seed, 0))
    }

    /** Restaura el hueco junto con el gesto de pila que tenía antes del cambio. */
    @Transaction
    suspend fun restoreSlotWithGesture(
        position: Int,
        slot: DockSlot?,
        items: List<StackItem>,
        owner: String,
        gesture: IconGesture?,
        swipeItems: List<SwipeStackItem>
    ) {
        clearStack(position)
        if (slot == null) clearSlot(position) else setSlot(slot)
        if (items.isNotEmpty()) insertStackItems(items)
        clearSwipeStack(owner)
        if (gesture == null) clearGesture(owner) else insertGesture(gesture)
        if (swipeItems.isNotEmpty()) insertSwipeStackItems(swipeItems)
    }

    /**
     * Cambia de puesto los huecos según [moves] (puesto viejo → nuevo, `dockMoves`), cada uno con su
     * pila, su icono, sus apps y el gesto asociado a esa pila. Lee el tramo, lo borra y lo vuelve a
     * escribir en una transacción: a medias, una pila quedaría sin sus apps o con el gesto de al lado.
     * Los huecos vacíos no tienen fila, así que viajan solos.
     */
    @Transaction
    suspend fun moveSlots(moves: Map<Int, Int>) {
        if (moves.isEmpty()) return
        val lo = moves.keys.min()
        val hi = moves.keys.max()
        val owners = (lo..hi).map(::stackSwipeOwner)
        val slots = slotsBetween(lo, hi)
        val items = stackItemsBetween(lo, hi)
        val gestures = gesturesOf(owners)
        val swipeItems = swipeStackItemsOf(owners)
        clearSlotsBetween(lo, hi)
        clearStacksBetween(lo, hi)
        clearGesturesOf(owners)
        clearSwipeStackItemsOf(owners)
        insertSlots(slots.map { it.copy(position = moves[it.position] ?: it.position) })
        insertStackItems(items.map { it.copy(slot = moves[it.slot] ?: it.slot) })
        insertGestures(gestures.map { it.copy(appKey = remapSwipeOwner(it.appKey, moves)) })
        insertSwipeStackItems(swipeItems.map { it.copy(owner = remapSwipeOwner(it.owner, moves)) })
    }
}

@Database(
    entities = [
        LaunchEvent::class,
        DockSlot::class,
        StackItem::class,
        SuggestionFeedback::class,
        IconGesture::class,
        SwipeStackItem::class,
        ZoneRow::class,
        ZoneAssignment::class,
        AppCustom::class,
        Forgotten::class,
        HomeNote::class
    ],
    version = 11,
    exportSchema = false
)
abstract class AlisioDatabase : RoomDatabase() {
    abstract fun launchEvents(): LaunchEventDao

    abstract fun homeConfig(): HomeConfigDao

    abstract fun suggestionFeedback(): SuggestionFeedbackDao

    abstract fun iconGestures(): IconGestureDao

    abstract fun zones(): ZoneDao

    abstract fun appCustom(): AppCustomDao

    abstract fun forgotten(): ForgottenDao

    abstract fun backup(): BackupDao

    abstract fun homeNotes(): HomeNoteDao
}
