package dev.jesusmolano.alisio.core.notify

/**
 * Lo único que Alisio mira de una notificación para los puntos de no leído (§5.5): de quién es y de
 * qué clase. Nunca su título ni su texto.
 *
 * @param media es el aviso de un reproductor (lleva una sesión multimedia o es de categoría transporte).
 */
data class NotificationFacts(
    val packageName: String,
    val ongoing: Boolean = false,
    val foregroundService: Boolean = false,
    val groupSummary: Boolean = false,
    val media: Boolean = false
)

/**
 * Si la notificación cuenta como algo sin leer. No cuentan las permanentes ni las de servicio en
 * primer plano (una descarga, una ruta: no hay nada que leer), ni el resumen de un grupo, que
 * duplicaría a sus hijas. Tampoco el aviso de un reproductor: en pausa deja de ser permanente y
 * dejaría un punto fijo en la app de música.
 */
fun NotificationFacts.countsAsUnread(): Boolean = !ongoing && !foregroundService && !groupSummary && !media

/** Cuántas notificaciones sin leer tiene cada paquete; los que no tienen ninguna no aparecen. */
fun unreadByPackage(notifications: Collection<NotificationFacts>): Map<String, Int> =
    notifications.filter { it.countsAsUnread() }.groupingBy { it.packageName }.eachCount()

/** Los paquetes que enseñan punto: tienen algo sin leer y su punto no está apagado en los ajustes. */
fun packagesWithDot(unread: Map<String, Int>, muted: Set<String>): Set<String> = unreadShown(unread, muted).keys

/** Lo sin leer que se enseña en el dock: por paquete, sin los que no tienen nada ni los de punto apagado. */
fun unreadShown(unread: Map<String, Int>, muted: Set<String>): Map<String, Int> =
    unread.filterTo(HashMap()) { (packageName, count) -> count > 0 && packageName !in muted }

/**
 * Cuántos avisos sin leer suma un hueco del dock con [packages] (una app o las de una pila). Un
 * paquete repetido cuenta una vez: la copia de una app en el perfil de trabajo comparte paquete y
 * [unreadByPackage] ya junta sus avisos.
 */
fun unreadCountFor(packages: Collection<String>, shown: Map<String, Int>): Int =
    packages.toSet().sumOf { shown[it] ?: 0 }

// Más de esto no cabe en el círculo del contador sin taparle medio icono a la app.
private const val MAX_BADGE_COUNT = 9

/** El texto del contador del dock: el número hasta [MAX_BADGE_COUNT] y, por encima, «9+». */
fun unreadBadgeText(count: Int): String = if (count > MAX_BADGE_COUNT) "$MAX_BADGE_COUNT+" else count.toString()

/**
 * Cómo marca el dock lo sin leer: con el punto de siempre o con el número de avisos. Cuenta
 * notificaciones, no mensajes: un chat que junta cinco mensajes en una sola notificación da 1.
 * [id] es lo que se guarda.
 */
enum class UnreadStyle(val id: String) {
    DOT("dot"),
    COUNT("count");

    companion object {
        fun parse(id: String?): UnreadStyle = entries.firstOrNull { it.id == id } ?: DOT
    }
}
