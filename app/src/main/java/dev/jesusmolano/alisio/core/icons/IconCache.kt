package dev.jesusmolano.alisio.core.icons

/**
 * Qué identifica el dibujo de una actividad de inicio. [updatedAt] es la hora de la última
 * instalación o actualización del paquete: una versión nueva puede traer otro icono.
 */
data class IconKey(val packageName: String, val className: String, val userSerial: Long, val updatedAt: Long)

/**
 * Todo lo que cambia el dibujo de todas las apps a la vez: estilo, forma, lado en píxeles, la
 * versión del paquete de iconos elegido (0 sin paquete) y [systemTheme], una huella del tema del
 * sistema (modo oscuro y paleta): el sistema puede cambiar los iconos sin cambiar la versión de la app.
 */
fun iconLook(styleId: String, shapeId: String, sizePx: Int, packUpdatedAt: Long, systemTheme: String): String =
    "$styleId|$shapeId|$sizePx|$packUpdatedAt|$systemTheme"

/**
 * Iconos ya dibujados por actividad, para que una recarga de apps solo dibuje lo que ha cambiado.
 * Todo lo guardado vale para un único aspecto ([iconLook]): al pedir otro se suelta entero. Se usa
 * desde varios hilos (una recarga cancelada puede seguir terminando mientras empieza la siguiente),
 * así que cada operación va sincronizada y lo de un aspecto ya viejo se ignora.
 */
class IconCache<V : Any> {
    private var look: String? = null
    private val entries = HashMap<IconKey, V>()

    /** Fija el aspecto de la recarga que empieza; si es otro, lo dibujado antes deja de valer. */
    @Synchronized
    fun useLook(look: String) {
        if (look == this.look) return
        entries.clear()
        this.look = look
    }

    /** El dibujo guardado para [key] con [look], o `null` si falta o el aspecto ya es otro. */
    @Synchronized
    fun get(look: String, key: IconKey): V? = if (look == this.look) entries[key] else null

    /** Guarda un dibujo; si mientras se dibujaba cambió el aspecto, no se guarda. */
    @Synchronized
    fun put(look: String, key: IconKey, value: V) {
        if (look == this.look) entries[key] = value
    }

    /**
     * Tras una recarga completa con [look], suelta lo que ya no se usa: versiones anteriores de una
     * app y apps desinstaladas.
     */
    @Synchronized
    fun retainOnly(look: String, keys: Set<IconKey>) {
        if (look == this.look) entries.keys.retainAll(keys)
    }

    /**
     * Olvida los dibujos de esos paquetes: el sistema avisa de un cambio que puede no subir la
     * versión (una actividad activada o desactivada).
     */
    @Synchronized
    fun forgetPackages(packages: Set<String>) {
        if (packages.isNotEmpty()) entries.keys.removeAll { it.packageName in packages }
    }

    @Synchronized
    fun size(): Int = entries.size
}
