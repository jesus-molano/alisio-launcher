package dev.jesusmolano.alisio.core.search

/** Qué recientes enseña la barra con el campo vacío. [id] es lo que se guarda. */
enum class SearchRecents(val id: String) {
    APPS("apps"),
    APPS_AND_PEOPLE("apps_people"),
    PEOPLE("people"),
    NONE("none");

    val showsApps: Boolean get() = this == APPS || this == APPS_AND_PEOPLE
    val showsPeople: Boolean get() = this == APPS_AND_PEOPLE || this == PEOPLE

    companion object {
        /** Un valor que no se reconoce (preferencia de otra versión, archivo dañado) cae en [APPS]. */
        fun parse(id: String?): SearchRecents = entries.firstOrNull { it.id == id } ?: APPS
    }
}

/**
 * Las [limit] apps abiertas hace menos, de la más reciente a la más antigua. [apps] ya trae solo
 * las que se pueden sugerir (sin ocultas): una clave que no está en él no sale. Con [skipDock], las
 * de [dockKeys] tampoco, y su sitio lo ocupan las siguientes: ya están a un toque en el Inicio.
 *
 * @param openings las aperturas de cada clave de app.
 * @param removedSince las quitadas a mano de Recientes y desde cuándo ([openedSince]).
 */
fun <A> recentApps(
    openings: Map<String, List<Long>>,
    apps: Map<String, A>,
    dockKeys: Set<String>,
    skipDock: Boolean,
    limit: Int,
    removedSince: Map<String, Long> = emptyMap()
): List<A> = openings.openedSince(removedSince).mostRecentKeys()
    .asSequence()
    .filterNot { skipDock && it in dockKeys }
    .mapNotNull(apps::get)
    .take(limit)
    .toList()

/**
 * Las aperturas sin lo que se ha quitado a mano de Recientes: en cada clave de [removedSince] solo
 * quedan las aperturas desde esa hora, y la clave sin ninguna desaparece. No se borra el historial
 * (la frecencia de la barra lo sigue usando): quitar es esconder hasta la próxima vez que se abra.
 */
fun Map<String, List<Long>>.openedSince(removedSince: Map<String, Long>): Map<String, List<Long>> {
    if (removedSince.isEmpty()) return this
    return mapNotNull { (key, openings) ->
        val since = removedSince[key]
        val kept = if (since == null) openings else openings.filter { it >= since }
        if (kept.isEmpty()) null else key to kept
    }.toMap()
}
