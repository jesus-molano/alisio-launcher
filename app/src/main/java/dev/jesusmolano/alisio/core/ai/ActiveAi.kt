package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.search.frecency

private const val SELF_PACKAGE = "dev.jesusmolano.alisio"

/** Asistentes nativos conocidos; las PWAs y apps remotas (p. ej. Antigravity) se detectan por nombre. */
val KNOWN_AI_PACKAGES: Set<String> =
    setOf(
        "com.anthropic.claude",
        "com.openai.chatgpt",
        "com.google.android.apps.bard",
        "ai.perplexity.app.android",
        "ai.x.grok",
        "com.deepseek.chat",
        "com.microsoft.copilot",
        "ai.mistral.chat"
    )

private val AI_LABEL_TOKENS =
    setOf(
        "antigravity",
        "claude",
        "chatgpt",
        "gemini",
        "perplexity",
        "grok",
        "deepseek",
        "copilot",
        "mistral"
    )

private val TOKEN_SPLIT = Regex("[^a-z0-9]+")

/** App candidata para el selector dinámico «Tu IA activa» y atajos locales. */
data class AiCandidate(val packageName: String, val label: String, val appKey: String)

/**
 * Indica si una app corresponde a un asistente de IA o cliente remoto (como Antigravity, Claude,
 * ChatGPT o Gemini), ya sea por paquete conocido o por su nombre visible en el lanzador.
 */
fun isAiApp(packageName: String, label: String): Boolean {
    if (packageName.isBlank() || packageName == SELF_PACKAGE) return false
    if (packageName in KNOWN_AI_PACKAGES) return true
    val tokens = label.lowercase().split(TOKEN_SPLIT).filter { it.isNotEmpty() }
    return tokens.any { it in AI_LABEL_TOKENS }
}

/**
 * Ordena las apps de IA instaladas según su frecencia reciente (`frecency`), de modo que la IA más
 * utilizada en el día a día pase a ser la activa sin reconfigurar ajustes manualmente.
 */
fun rankActiveAi(
    candidates: List<AiCandidate>,
    openings: Map<String, List<Long>>,
    nowMillis: Long,
    preferredPackage: String? = null
): List<AiCandidate> = candidates
    .asSequence()
    .filter { isAiApp(it.packageName, it.label) }
    .distinctBy { it.appKey }
    .map { candidate ->
        Triple(candidate, frecency(openings[candidate.appKey].orEmpty(), nowMillis), candidate.label.lowercase())
    }
    .sortedWith(
        compareByDescending<Triple<AiCandidate, Double, String>> { it.second }
            .thenByDescending { it.first.packageName == preferredPackage }
            .thenBy { it.third }
            .thenBy { it.first.packageName }
            .thenBy { it.first.appKey }
    )
    .map { it.first }
    .toList()
