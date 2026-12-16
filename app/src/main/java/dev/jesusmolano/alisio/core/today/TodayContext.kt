package dev.jesusmolano.alisio.core.today

import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.scene.SceneKind

/**
 * Modo de contexto de audio y pantalla para el panel «Hoy» y las recomendaciones de música/vídeo.
 * En [HEADPHONES_NIGHT] se muestran YouTube y música chill lado a lado; en [CAR] nunca YouTube.
 */
enum class TodayAudioMode {
    DEFAULT,
    CAR,
    HEADPHONES_DAY,
    HEADPHONES_NIGHT
}

/** Sugerencia dinámica de playlist por mood y franja horaria para lanzar en la app de música. */
data class MoodPlaylist(val id: String, val query: String)

internal const val MORNING_FROM = 6
private const val AFTERNOON_FROM = 12
internal const val NIGHT_FROM = 22

/**
 * Resuelve el modo de audio activo combinando la escena actual, auriculares Bluetooth conectados y
 * la hora local ([hour] en `0..23`). El coche siempre tiene prioridad y excluye vídeo.
 */
fun resolveAudioMode(scene: SceneKind?, headphonesConnected: Boolean, hour: Int): TodayAudioMode = when {
    scene == SceneKind.CAR -> TodayAudioMode.CAR

    (scene == SceneKind.HEADPHONES || headphonesConnected) &&
        (hour >= NIGHT_FROM || hour < MORNING_FROM || scene == SceneKind.NIGHT) -> TodayAudioMode.HEADPHONES_NIGHT

    scene == SceneKind.HEADPHONES || headphonesConnected -> TodayAudioMode.HEADPHONES_DAY

    else -> TodayAudioMode.DEFAULT
}

/** Devuelve 3 playlists dinámicas de descubrimiento/mood adaptadas al [mode] y la [hour] (`0..23`). */
fun moodPlaylistsFor(mode: TodayAudioMode, hour: Int): List<MoodPlaylist> = when (mode) {
    TodayAudioMode.CAR -> listOf(
        MoodPlaylist("car_drive", "driving mix discovery"),
        MoodPlaylist("car_energy", "road trip hits radio"),
        MoodPlaylist("car_news", "chill indie electronic mix")
    )

    TodayAudioMode.HEADPHONES_NIGHT -> listOf(
        MoodPlaylist("night_chill", "late night chill lofi mix"),
        MoodPlaylist("night_ambient", "ambient electronic focus night"),
        MoodPlaylist("night_discovery", "calm indie discovery mix")
    )

    TodayAudioMode.HEADPHONES_DAY, TodayAudioMode.DEFAULT -> when {
        hour in MORNING_FROM until AFTERNOON_FROM -> listOf(
            MoodPlaylist("morning_focus", "deep focus instrumental mix"),
            MoodPlaylist("morning_energy", "upbeat morning discovery"),
            MoodPlaylist("morning_mix", "new releases mix")
        )

        hour in AFTERNOON_FROM until NIGHT_FROM -> listOf(
            MoodPlaylist("afternoon_flow", "electronic flow mix"),
            MoodPlaylist("afternoon_fresh", "fresh indie pop discovery"),
            MoodPlaylist("afternoon_rhythm", "coding beats radio")
        )

        else -> listOf(
            MoodPlaylist("night_chill", "late night chill lofi mix"),
            MoodPlaylist("night_ambient", "ambient electronic focus night"),
            MoodPlaylist("night_discovery", "calm indie discovery mix")
        )
    }
}

/**
 * Elige la acción directa a un toque para un contacto del «Círculo cercano»: usa el canal
 * aprendido si existe y sigue disponible, o prioriza videollamada WhatsApp directa para llamar sin
 * entrar en la app.
 */
fun preferredCloseCircleChannel(available: List<Channel>, learnedTop: Channel?): Channel? {
    if (available.isEmpty()) return null
    if (learnedTop != null && learnedTop in available) return learnedTop
    val fallbackOrder =
        listOf(
            Channel.WHATSAPP_VIDEO,
            Channel.WHATSAPP_CALL,
            Channel.CALL,
            Channel.WHATSAPP_CHAT,
            Channel.SMS
        )
    return fallbackOrder.firstOrNull { it in available } ?: available.first()
}
