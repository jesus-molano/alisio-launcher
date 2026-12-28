package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.now.NowSlot
import java.time.LocalTime

/**
 * Lo que una opción recién tocada pide a la miniatura de los ajustes ([HomePreview]) para que su
 * efecto se vea: qué placa o pieza enseñar, a qué hora o con qué muestra.
 */
sealed interface PreviewHint {
    /** La placa de Ahora de esa opción manda, aunque otra de más prioridad esté encendida. */
    data class Now(val slot: NowSlot) : PreviewHint

    /** La sugerencia de muestra es la de esa regla de Ahora, no la de la última encendida. */
    data class NowRule(val rule: dev.jesusmolano.alisio.core.now.NowRule) : PreviewHint

    /** Esa pieza de la línea bajo la hora pasa a la primera posición y se resalta. */
    data class Glance(val piece: GlanceItem) : PreviewHint

    /** La hora que enseña el reloj de la miniatura, para opciones que dependen de ella. */
    data class SampleTime(val time: LocalTime) : PreviewHint

    /** El velo de noche que se está eligiendo, en porcentaje, antes de guardarlo. */
    data class NightDimDraft(val percent: Int) : PreviewHint

    /** El color de la línea que se está eligiendo, antes de guardarlo; `null` vuelve al guardado. */
    data class LineDraft(val argb: Int?) : PreviewHint

    /** Enseñar el punto de no leído de muestra aunque falte el acceso a las notificaciones. */
    data object UnreadSample : PreviewHint
}

/**
 * Las pistas vivas de una página de los ajustes: cada tipo guarda la última. [stamp] cambia con cada
 * pista, para que el resalte vuelva a empezar aunque se toque dos veces la misma opción.
 *
 * @param glow lo que lleva el halo de acento: la placa de Ahora o una pieza de la línea.
 */
data class PreviewHints(
    val now: NowSlot? = null,
    val nowRule: dev.jesusmolano.alisio.core.now.NowRule? = null,
    val glance: GlanceItem? = null,
    val sampleTime: LocalTime? = null,
    val nightDimDraft: Int? = null,
    val lineDraft: Int? = null,
    val unreadSample: Boolean = false,
    val glow: PreviewGlow? = null,
    val stamp: Int = 0
) {
    /** Estas pistas con [hint] encima. */
    fun with(hint: PreviewHint): PreviewHints {
        val next =
            when (hint) {
                is PreviewHint.Now -> copy(now = hint.slot, glow = PreviewGlow.NOW)

                // La regla se ve en la placa de la sugerencia: esa placa pasa a mandar.
                is PreviewHint.NowRule -> copy(nowRule = hint.rule, now = NowSlot.HABIT, glow = PreviewGlow.NOW)

                is PreviewHint.Glance -> copy(glance = hint.piece, glow = PreviewGlow.GLANCE)

                is PreviewHint.SampleTime -> copy(sampleTime = hint.time)

                is PreviewHint.NightDimDraft -> copy(nightDimDraft = hint.percent)

                is PreviewHint.LineDraft -> copy(lineDraft = hint.argb)

                PreviewHint.UnreadSample -> copy(unreadSample = true)
            }
        return next.copy(stamp = stamp + 1)
    }
}

/** Qué parte de la miniatura lleva el halo de la última pista. */
enum class PreviewGlow { NOW, GLANCE }
