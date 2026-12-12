package dev.jesusmolano.alisio.core.theme

/** De dónde sale el acento que pinta Alisio en un momento dado ([accentSource]). */
enum class AccentSource {
    /** El color propio que se está eligiendo, aún sin guardar. */
    ACCENT_DRAFT,

    /** El tono de la noche que se está eligiendo: se ve a cualquier hora, de día no se vería. */
    NIGHT_DRAFT,

    /** La calma de la escena Noche ([calmAccent]). */
    CALM,

    /** El color del día, que pasa del acento al tono de la noche con el sol. */
    DAY,

    /** El acento guardado. */
    CHOSEN
}

/**
 * La prioridad del acento, la misma en todas las actividades: lo que se elige con el dedo manda,
 * luego la calma de la escena Noche, luego el color del día y, al final, el acento guardado.
 */
fun accentSource(accentDraft: Boolean, nightDraft: Boolean, calm: Boolean, dayAccent: Boolean): AccentSource = when {
    accentDraft -> AccentSource.ACCENT_DRAFT
    nightDraft -> AccentSource.NIGHT_DRAFT
    calm -> AccentSource.CALM
    dayAccent -> AccentSource.DAY
    else -> AccentSource.CHOSEN
}
