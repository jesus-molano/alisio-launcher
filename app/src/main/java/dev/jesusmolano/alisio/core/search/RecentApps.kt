package dev.jesusmolano.alisio.core.search

/** Qué recientes enseña la barra con el campo vacío. [id] es lo que se guarda. */
enum class SearchRecents(val id: String) {
    APPS_AND_PEOPLE("apps_people"),
    PEOPLE("people"),
    NONE("none");

    val showsApps: Boolean get() = this == APPS_AND_PEOPLE
    val showsPeople: Boolean get() = this != NONE

    companion object {
        /** Un valor que no se reconoce (preferencia de otra versión, archivo dañado) cae en [APPS_AND_PEOPLE]. */
        fun parse(id: String?): SearchRecents = entries.firstOrNull { it.id == id } ?: APPS_AND_PEOPLE
    }
}

/**
 * Las [limit] apps abiertas hace menos, de la más reciente a la más antigua. [apps] ya trae solo
 * las que se pueden sugerir (sin ocultas): una clave que no está en él no sale. Con [skipDock], las
 * de [dockKeys] tampoco, y su sitio lo ocupan las siguientes: ya están a un toque en el Inicio.
 *
 * @param openings las aperturas de cada clave de app.
 */
fun <A> recentApps(
    openings: Map<String, List<Long>>,
    apps: Map<String, A>,
    dockKeys: Set<String>,
    skipDock: Boolean,
    limit: Int
): List<A> = openings.mostRecentKeys()
    .asSequence()
    .filterNot { skipDock && it in dockKeys }
    .mapNotNull(apps::get)
    .take(limit)
    .toList()
