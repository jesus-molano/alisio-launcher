package dev.jesusmolano.alisio.core.search

import dev.jesusmolano.alisio.core.text.normalize

/** Lo que una orden escrita pide hacer con una app, además de abrirla. */
enum class AppVerb { UNINSTALL, INFO }

/** Una orden sobre una app: [name] es lo escrito tras el verbo, ya normalizado, para buscarla. */
data class AppCommand(val verb: AppVerb, val name: String)

// Pocos verbos y fijos, en los dos idiomas, ya normalizados. Los de varias palabras van primero:
// «app info x» no debe leerse como el verbo «app».
private val APP_VERBS: List<Pair<String, AppVerb>> =
    listOf(
        "app info" to AppVerb.INFO,
        "informacion de" to AppVerb.INFO,
        "info de" to AppVerb.INFO,
        "ficha de" to AppVerb.INFO,
        "informacion" to AppVerb.INFO,
        "info" to AppVerb.INFO,
        "ficha" to AppVerb.INFO,
        "desinstalar" to AppVerb.UNINSTALL,
        "desinstala" to AppVerb.UNINSTALL,
        "uninstall" to AppVerb.UNINSTALL
    )

/**
 * La orden «desinstalar spotify» o «info spotify», o `null` si lo escrito no empieza por uno de sus
 * verbos. Como los canales de las personas, el verbo solo cuenta seguido de un espacio y de algo más:
 * «info» solo o «infojobs» siguen siendo búsquedas normales. No distingue mayúsculas ni acentos.
 */
fun parseAppCommand(query: String): AppCommand? {
    val normalized = normalize(query)
    for ((verb, kind) in APP_VERBS) {
        if (!normalized.startsWith("$verb ")) continue
        val name = normalized.substring(verb.length + 1).trim()
        return if (name.isEmpty()) null else AppCommand(kind, name)
    }
    return null
}

/**
 * Si lo escrito nombra de verdad a la app, por su nombre entero o por su principio, en alguno de
 * sus [labels] (el que se ve y el de siempre, si está renombrada). Solo entonces la barra enseña
 * sus accesos propios: con unas letras sueltas, la app puede no ser la que se busca.
 */
fun namesApp(query: String, labels: List<String>): Boolean {
    val normalized = normalize(query)
    if (normalized.isEmpty()) return false
    return labels.any { label -> (match(normalized, normalize(label))?.quality ?: 0.0) >= QUALITY_PREFIX }
}
