package dev.jesusmolano.alisio.core.pause

/** Clave de DataStore con las apps (`AppKey.toString()`) que piden una pausa breve antes de abrir. */
const val PAUSED_APPS_KEY = "paused_apps"

/** Segundos de espera serena antes de habilitar el botón «Continuar». */
const val MINDFUL_PAUSE_SECONDS = 3

/** Margen de gracia tras pulsar «Continuar» para no repetir la pausa al instante. */
const val PAUSE_BYPASS_MILLIS = 15_000L

/**
 * Decide si abrir [appKey] debe detenerse unos segundos en la pantalla de pausa consciente.
 * Si el usuario acaba de pulsar «Continuar» antes de [bypassUntil], abre sin pausar otra vez.
 */
fun shouldPause(appKey: String, pausedApps: Set<String>, bypassUntil: Long?, nowMillis: Long): Boolean {
    if (appKey !in pausedApps) return false
    return bypassUntil == null || nowMillis >= bypassUntil
}
