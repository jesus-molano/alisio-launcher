package dev.jesusmolano.alisio.core.now

import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.scene.NightNow

/**
 * De qué placa se explica el porqué en la hoja local de Ahora.
 */
sealed interface WhySubject {
    /** Una sugerencia de Ahora; [name] es la app, el sitio o la persona que nombra la placa. */
    data class Suggested(val suggestion: NowSuggestion, val name: String) : WhySubject

    /** La ruta al evento con el coche conectado. */
    data class Route(val event: CalendarEvent) : WhySubject

    /** Lo copiado. */
    data class Clip(val offer: ClipOffer) : WhySubject

    /** Tu día: la placa de la mañana ([later] `null`) o la de la tarde o la noche. */
    data class Day(val later: DayLater?) : WhySubject

    /** Lo que está en curso; [name] es la app que lo publica (o «App oculta» con el candado). */
    data class Live(val name: String) : WhySubject

    /** Un mensaje sin contestar; [name] es la app por la que llegó. */
    data class Message(val name: String) : WhySubject

    /** La placa de la escena Noche: la próxima alarma y la batería. */
    data class Night(val night: NightNow) : WhySubject
}
