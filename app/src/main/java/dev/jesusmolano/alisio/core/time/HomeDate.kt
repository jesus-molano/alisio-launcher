package dev.jesusmolano.alisio.core.time

/**
 * Dónde va la seña del Inicio (la hora, la fecha, la línea de piezas y las notas), en bloque. El filo
 * es el de docs/DISENO.md §6.1; el centro es una opción del dueño. [id] es lo que se guarda.
 */
enum class ClockAlign(val id: String) {
    START("start"),
    CENTER("center");

    companion object {
        fun parse(id: String?): ClockAlign = entries.firstOrNull { it.id == id } ?: START
    }
}

/** Cómo se escribe la fecha bajo la hora del Inicio. [id] es lo que se guarda. */
enum class DateStyle(val id: String) {
    /** «Lunes, 16 de noviembre». */
    LONG("long"),

    /** «Lun, 16 nov». */
    SHORT("short"),

    /** Sin fecha: la línea de piezas sube bajo la hora. */
    HIDDEN("hidden");

    companion object {
        fun parse(id: String?): DateStyle = entries.firstOrNull { it.id == id } ?: LONG
    }
}

/**
 * El esqueleto de la fecha para `DateFormat.getBestDateTimePattern`, que lo ordena y puntúa según el
 * idioma; `null` si la fecha va oculta.
 */
fun dateSkeleton(style: DateStyle): String? = when (style) {
    DateStyle.LONG -> "EEEEdMMMM"
    DateStyle.SHORT -> "EEEdMMM"
    DateStyle.HIDDEN -> null
}

/** Los esqueletos de la fecha en dos renglones, el día de la semana y el del mes; `null` si va oculta. */
fun datePartSkeletons(style: DateStyle): Pair<String, String>? = when (style) {
    DateStyle.LONG -> "EEEE" to "dMMMM"
    DateStyle.SHORT -> "EEE" to "dMMM"
    DateStyle.HIDDEN -> null
}
