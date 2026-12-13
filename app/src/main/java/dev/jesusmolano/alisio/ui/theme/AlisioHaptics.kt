package dev.jesusmolano.alisio.ui.theme

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.ChecksSdkIntAtLeast
import dev.jesusmolano.alisio.core.theme.HapticKind
import dev.jesusmolano.alisio.core.theme.HapticLevel

/**
 * Vocabulario háptico de Alisio (docs/IDEAS.md §2.1): cada vibración tiene un significado fijo y
 * se pide por él, no por la constante. Las constantes semánticas de Android 14 (API 34) van con su
 * comprobación de versión porque `minSdk` es 31; por debajo queda la de siempre. Todas respetan el
 * ajuste de vibración táctil del sistema, porque pasan por [View.performHapticFeedback], y además el
 * nivel elegido en Alisio ([level]).
 */
object AlisioHaptics {
    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private val semantic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    /**
     * El nivel de `Prefs.haptics`. Lo pone `AlisioTheme` al componer; es global y no un
     * CompositionLocal porque las vibraciones se piden desde callbacks con solo una [View] a mano.
     */
    @Volatile
    var level: HapticLevel = HapticLevel.NORMAL

    /** Paso: cambiar de letra o de app en Trazo, o pasar sobre una isla que acepta la app arrastrada. */
    fun step(view: View) {
        play(view, HapticKind.STEP, level) {
            when {
                level.firmTicks -> HapticFeedbackConstants.VIRTUAL_KEY
                semantic && level.lightTicks -> HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                semantic -> HapticFeedbackConstants.SEGMENT_TICK
                else -> HapticFeedbackConstants.CLOCK_TICK
            }
        }
    }

    /**
     * Hecho: el gesto ha terminado en una acción (soltar sobre una app, Enter, soltar en una isla) o
     * una espera ha terminado (la cuenta atrás de la pausa llega a cero y ya se puede abrir).
     */
    fun done(view: View) {
        play(view, HapticKind.DONE, level) { HapticFeedbackConstants.CONFIRM }
    }

    /** Límite: lo pedido no se puede hacer (soltar donde no cabe, un gesto que el sistema ignora). */
    fun limit(view: View, with: HapticLevel = level) {
        play(view, HapticKind.LIMIT, with) { HapticFeedbackConstants.REJECT }
    }

    /**
     * Umbral de un deslizar: [armed] al cruzarlo (soltar ya hace algo) y `false` al volver atrás. Así
     * se nota también cuándo se ha desarmado, no solo cuándo se ha armado. [with] solo cambia en la
     * muestra de las teselas de Vibración.
     */
    fun threshold(view: View, armed: Boolean, with: HapticLevel = level) {
        play(view, HapticKind.THRESHOLD, with) {
            if (semantic) {
                if (armed) {
                    HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                } else {
                    HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
                }
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        }
    }

    /** Empieza un arrastre: una app de Zonas o una app de una pila se despega de su sitio. */
    fun dragStart(view: View) {
        play(view, HapticKind.DRAG_START, level) {
            if (semantic) HapticFeedbackConstants.DRAG_START else HapticFeedbackConstants.LONG_PRESS
        }
    }

    /**
     * Mantener sin despegar nada: el plazo de una pulsación larga que abre un menú al soltar. Es la
     * misma vibración que da `combinedClickable` a su pulsación larga.
     */
    fun hold(view: View) {
        play(view, HapticKind.HOLD, level) { HapticFeedbackConstants.LONG_PRESS }
    }

    /**
     * Elegir: una tesela, un chip o un color pasa a ser la opción elegida. Solo al cambiar la elección;
     * tocar la que ya está elegida no vibra.
     */
    fun select(view: View) {
        select(view, level)
    }

    /**
     * La vibración de elegir con [with] en lugar del nivel guardado: las teselas de Vibración la usan
     * como su propia muestra, antes de que el nivel nuevo llegue a [level].
     */
    fun select(view: View, with: HapticLevel) {
        play(view, HapticKind.SELECT, with) {
            when {
                with.firmTicks -> HapticFeedbackConstants.VIRTUAL_KEY

                // Suave con el tic más corto: si no, al elegir sonaría igual que Normal.
                with.lightTicks -> HapticFeedbackConstants.CLOCK_TICK

                semantic -> HapticFeedbackConstants.SEGMENT_FREQUENT_TICK

                else -> HapticFeedbackConstants.CLOCK_TICK
            }
        }
    }

    /** Un interruptor cambia: encendido y apagado suenan distinto donde el sistema lo permite. */
    fun toggle(view: View, on: Boolean) {
        play(view, HapticKind.TOGGLE, level) {
            if (semantic) {
                if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
        }
    }

    private inline fun play(view: View, kind: HapticKind, level: HapticLevel, constant: () -> Int) {
        if (level.allows(kind)) view.performHapticFeedback(constant())
    }
}
