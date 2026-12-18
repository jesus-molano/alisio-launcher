package dev.jesusmolano.alisio.core.gesture

/** Lo que puede hacer un gesto del Inicio al ganar. [APP] abre la app que guarda [GestureAction.app]. */
enum class HomeAction(val id: String) {
    NONE("none"),
    LOCK("lock"),
    NOTIFICATIONS("notifications"),
    SEARCH("search"),
    ZONES("zones"),
    TODAY("today"),
    ASSISTANT("assistant"),
    SETTINGS("settings"),
    APP("app");

    /** Si la ejecuta el servicio de accesibilidad: sin él no hay orden que dar. */
    val needsService: Boolean get() = this == LOCK || this == NOTIFICATIONS
}

/**
 * Los gestos del Inicio que el dueño puede asignar. Deslizar arriba no está: siempre abre la barra,
 * que es la salida de todo lo demás. Cada uno lleva el candidato del árbitro que lo reconoce (que se
 * llama como su acción de serie) y esa acción de serie.
 */
enum class HomeGesture(val candidate: Candidate, val default: HomeAction) {
    DOUBLE_TAP(Candidate.LOCK, HomeAction.LOCK),
    SWIPE_DOWN(Candidate.NOTIFICATIONS, HomeAction.NOTIFICATIONS),
    LONG_PRESS(Candidate.SETTINGS, HomeAction.SETTINGS),
    PINCH(Candidate.ZONES, HomeAction.ZONES);

    companion object {
        /** El gesto asignable que reconoce [candidate]; `null` para deslizar arriba. */
        fun of(candidate: Candidate): HomeGesture? = entries.firstOrNull { it.candidate == candidate }
    }
}

/**
 * La acción elegida para un gesto. Con [HomeAction.APP], [app] es la clave de la app (`AppKey`), que
 * distingue la copia del perfil de trabajo.
 */
data class GestureAction(val action: HomeAction, val app: String? = null) {
    /** Cómo se guarda: el id de la acción, o `app:` y la clave. */
    val id: String get() = if (action == HomeAction.APP) "$APP_PREFIX${app.orEmpty()}" else action.id

    companion object {
        private const val APP_PREFIX = "app:"

        /**
         * Lee lo guardado en [id]. Sin nada guardado vale [fallback]; un id que ya no se entiende, o una
         * app sin clave, es no hacer nada: mejor un gesto quieto que uno que hace otra cosa.
         */
        fun parse(id: String?, fallback: GestureAction): GestureAction {
            if (id == null) return fallback
            if (id.startsWith(APP_PREFIX)) {
                val key = id.removePrefix(APP_PREFIX)
                return if (key.isEmpty()) GestureAction(HomeAction.NONE) else GestureAction(HomeAction.APP, key)
            }
            return HomeAction.entries.firstOrNull { it.id == id && it != HomeAction.APP }
                ?.let(::GestureAction)
                ?: GestureAction(HomeAction.NONE)
        }

        /**
         * La acción de [gesture] antes de poder elegirla: los interruptores antiguos (dos toques,
         * deslizar abajo, pellizcar) solo encendían o apagaban la de serie. [legacyOn] es lo que
         * guardaban; `null` si nunca se tocaron.
         */
        fun legacy(gesture: HomeGesture, legacyOn: Boolean?): GestureAction =
            GestureAction(if (legacyOn == false) HomeAction.NONE else gesture.default)
    }
}

/** Qué hace cada gesto asignable del Inicio. Los valores de serie son los de siempre. */
data class HomeGestureActions(
    val doubleTap: GestureAction = GestureAction(HomeGesture.DOUBLE_TAP.default),
    val swipeDown: GestureAction = GestureAction(HomeGesture.SWIPE_DOWN.default),
    val longPress: GestureAction = GestureAction(HomeGesture.LONG_PRESS.default),
    val pinch: GestureAction = GestureAction(HomeGesture.PINCH.default)
) {
    operator fun get(gesture: HomeGesture): GestureAction = when (gesture) {
        HomeGesture.DOUBLE_TAP -> doubleTap
        HomeGesture.SWIPE_DOWN -> swipeDown
        HomeGesture.LONG_PRESS -> longPress
        HomeGesture.PINCH -> pinch
    }

    /** Si algún gesto usa [action]; sirve para pedir el servicio de accesibilidad solo si hace falta. */
    fun uses(action: HomeAction): Boolean = HomeGesture.entries.any { get(it).action == action }
}

/**
 * Si [action] puede hacer algo ahora. Bloquear y bajar las notificaciones necesitan el servicio
 * ([canLock], [canNotify]); una app, seguir instalada ([installed] recibe su clave).
 */
fun GestureAction.usable(canLock: Boolean, canNotify: Boolean, installed: (String) -> Boolean): Boolean =
    when (action) {
        HomeAction.NONE -> false
        HomeAction.LOCK -> canLock
        HomeAction.NOTIFICATIONS -> canNotify
        HomeAction.APP -> app?.let(installed) == true
        HomeAction.SEARCH, HomeAction.ZONES, HomeAction.TODAY, HomeAction.ASSISTANT, HomeAction.SETTINGS -> true
    }

/**
 * Las opciones del árbitro según lo que hace cada gesto: un gesto que no puede hacer nada ni se
 * escucha, así no le quita el toque a otro (dos toques sin acción no retrasa nada).
 */
fun gestureOptionsFor(
    actions: HomeGestureActions,
    canLock: Boolean,
    canNotify: Boolean,
    installed: (String) -> Boolean
): GestureOptions {
    fun on(gesture: HomeGesture) = actions[gesture].usable(canLock, canNotify, installed)
    return GestureOptions(
        swipeDown = on(HomeGesture.SWIPE_DOWN),
        doubleTap = on(HomeGesture.DOUBLE_TAP),
        pinch = on(HomeGesture.PINCH),
        hold = on(HomeGesture.LONG_PRESS)
    )
}
