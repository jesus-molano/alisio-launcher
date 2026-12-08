package dev.jesusmolano.alisio.core.media

/**
 * Si ya se sabe qué suena, o si nunca se va a saber. Ahora espera a esto en frío: antes de leer las
 * preferencias y de escuchar las sesiones, la costumbre o Bluetooth propondrían la app que ya suena
 * y la placa se iría un instante después, bajo el pulgar.
 *
 * @param prefsLoaded si se han leído las preferencias del disco (hasta entonces no se sabe si hay que escuchar).
 * @param wanted si hay que escuchar las sesiones: acceso a notificaciones y el reproductor o la pieza encendidos.
 * @param watching si ya se escuchan.
 * @param failed si el sistema ha rechazado la escucha: no se sabrá qué suena hasta reintentar.
 */
fun mediaKnown(prefsLoaded: Boolean, wanted: Boolean, watching: Boolean, failed: Boolean): Boolean =
    prefsLoaded && (!wanted || watching || failed)
