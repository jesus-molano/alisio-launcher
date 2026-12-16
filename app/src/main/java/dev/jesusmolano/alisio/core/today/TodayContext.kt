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
data class MoodPlaylist(
    val id: String,
    val query: String,
    val customLabel: String? = null,
    val directLabel: Boolean = false
)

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

/**
 * Devuelve siempre 4 playlists dinámicas adaptadas al [mode], la [hour] (`0..23`) y, si existe, el
 * último artista reproducido ([recentArtist]) para cuadrícula simétrica 2×2.
 */
fun moodPlaylistsFor(mode: TodayAudioMode, hour: Int, recentArtist: String? = null): List<MoodPlaylist> {
    val base =
        when (mode) {
            TodayAudioMode.CAR -> listOf(
                MoodPlaylist("car_drive", "driving mix discovery"),
                MoodPlaylist("car_energy", "road trip hits radio"),
                MoodPlaylist("car_news", "chill indie electronic mix"),
                MoodPlaylist("car_chill", "sunset cruise synthwave mix")
            )

            TodayAudioMode.HEADPHONES_NIGHT -> listOf(
                MoodPlaylist("night_chill", "late night chill lofi mix"),
                MoodPlaylist("night_ambient", "ambient electronic focus night"),
                MoodPlaylist("night_discovery", "calm indie discovery mix"),
                MoodPlaylist("night_lofi", "night synth deep beats")
            )

            TodayAudioMode.HEADPHONES_DAY, TodayAudioMode.DEFAULT -> when {
                hour in MORNING_FROM until AFTERNOON_FROM -> listOf(
                    MoodPlaylist("morning_focus", "deep focus instrumental mix"),
                    MoodPlaylist("morning_energy", "upbeat morning discovery"),
                    MoodPlaylist("morning_mix", "new releases mix"),
                    MoodPlaylist("morning_chill", "coffee acoustic morning mix")
                )

                hour in AFTERNOON_FROM until NIGHT_FROM -> listOf(
                    MoodPlaylist("afternoon_flow", "electronic flow mix"),
                    MoodPlaylist("afternoon_fresh", "fresh indie pop discovery"),
                    MoodPlaylist("afternoon_rhythm", "coding beats radio"),
                    MoodPlaylist("afternoon_ambient", "ambient electronic groove")
                )

                else -> listOf(
                    MoodPlaylist("night_chill", "late night chill lofi mix"),
                    MoodPlaylist("night_ambient", "ambient electronic focus night"),
                    MoodPlaylist("night_discovery", "calm indie discovery mix"),
                    MoodPlaylist("night_lofi", "night synth deep beats")
                )
            }
        }
    val artist = recentArtist?.trim()?.takeIf { it.isNotEmpty() } ?: return base
    return listOf(MoodPlaylist("artist_mix", "$artist mix", customLabel = artist)) + base.take(3)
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
