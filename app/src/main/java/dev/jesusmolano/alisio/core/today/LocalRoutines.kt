package dev.jesusmolano.alisio.core.today

import dev.jesusmolano.alisio.core.ai.AiCandidate
import dev.jesusmolano.alisio.core.media.MusicSearchTarget
import dev.jesusmolano.alisio.core.scene.SceneKind

private const val SELF_PACKAGE = "dev.jesusmolano.alisio"
private const val X_PACKAGE = "com.twitter.android"
private val EXPENSE_KEYWORDS = listOf("expense", "gasto")

/** Tipo de rutina contextual sugerida en Hoy según las apps instaladas y la hora. */
enum class RoutineKind { EXPENSES, AI_NEWS, NIGHT_YOUTUBE }

/** Atajo local mostrado en la fila de rutinas de Hoy. */
data class RoutineHint(val kind: RoutineKind, val packageName: String, val appKey: String, val label: String)

/** Indica si una app corresponde al gestor de gastos del usuario (nativa o WebAPK/PWA). */
fun isExpensesApp(packageName: String, label: String): Boolean {
    if (packageName.isBlank() || packageName == SELF_PACKAGE) return false
    val pkg = packageName.lowercase()
    val name = label.lowercase()
    return EXPENSE_KEYWORDS.any { it in pkg || it in name }
}

/**
 * Detecta rutinas cotidianas útiles en «Hoy» sin salir al navegador: gastos, X para noticias de IA
 * durante la jornada y YouTube nocturno cuando no está ya destacado en la tarjeta de auriculares.
 */
fun detectLocalRoutines(
    apps: List<AiCandidate>,
    hour: Int,
    headphonesConnected: Boolean,
    scene: SceneKind?
): List<RoutineHint> {
    if (scene == SceneKind.CAR) return emptyList()
    val audioMode = resolveAudioMode(scene, headphonesConnected, hour)
    val hints = mutableListOf<RoutineHint>()

    apps.firstOrNull { isExpensesApp(it.packageName, it.label) }?.let { app ->
        hints += RoutineHint(RoutineKind.EXPENSES, app.packageName, app.appKey, app.label)
    }

    if (hour in 7..22) {
        apps.firstOrNull { it.packageName == X_PACKAGE }?.let { app ->
            hints += RoutineHint(RoutineKind.AI_NEWS, app.packageName, app.appKey, app.label)
        }
    }

    if ((hour >= NIGHT_FROM || hour < MORNING_FROM) && audioMode != TodayAudioMode.HEADPHONES_NIGHT) {
        MusicSearchTarget.YOUTUBE.packages
            .firstNotNullOfOrNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
            ?.let { app ->
                hints += RoutineHint(RoutineKind.NIGHT_YOUTUBE, app.packageName, app.appKey, app.label)
            }
    }

    return hints
}
