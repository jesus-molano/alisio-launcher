package dev.jesusmolano.alisio.core.media

import java.net.URLEncoder

/**
 * Dónde se puede buscar música desde la barra. El orden del enum es el de los botones cuando la app
 * de música por defecto no es ninguno de ellos. Cada destino lista sus paquetes con la versión
 * oficial primero; la de ReVanced es la que tiene instalada el S26.
 */
enum class MusicSearchTarget(val packages: List<String>) {
    YT_MUSIC(listOf("com.google.android.apps.youtube.music", "app.revanced.android.apps.youtube.music")),
    SPOTIFY(listOf("com.spotify.music")),
    YOUTUBE(listOf("com.google.android.youtube", "app.revanced.android.youtube"))
}

/** Un destino instalado y el paquete con el que se abre. */
data class MusicSearchDestination(val target: MusicSearchTarget, val packageName: String)

/**
 * Los destinos instalados, con el de la app de música por defecto ([musicApp]) delante y los demás en
 * el orden de [MusicSearchTarget]. De cada destino se usa la versión oficial si están las dos, salvo
 * que la elegida sea la otra: quien usa ReVanced no quiere que se abra la oficial.
 *
 * @param installed los paquetes con icono de inicio.
 */
fun searchTargets(installed: Set<String>, musicApp: String?): List<MusicSearchDestination> {
    val destinations =
        MusicSearchTarget.entries.mapNotNull { target ->
            val pkg = musicApp?.takeIf { it in target.packages && it in installed }
                ?: target.packages.firstOrNull { it in installed }
            pkg?.let { MusicSearchDestination(target, it) }
        }
    return destinations.sortedBy { it.packageName != musicApp }
}

/**
 * La dirección web que busca [query] en [target]. Se abre dirigida al paquete y, si falla, en el
 * navegador. Spotify lleva la consulta en la ruta, donde «+» no es un espacio: ahí va `%20`.
 */
fun searchUrl(target: MusicSearchTarget, query: String): String {
    // `URLEncoder.encode(String, Charset)` es de API 33; minSdk es 31.
    val encoded = URLEncoder.encode(query.trim(), "UTF-8")
    return when (target) {
        MusicSearchTarget.YT_MUSIC -> "https://music.youtube.com/search?q=$encoded"
        MusicSearchTarget.SPOTIFY -> "https://open.spotify.com/search/${encoded.replace("+", "%20")}"
        MusicSearchTarget.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
    }
}

// Menos letras que estas suele ser una búsqueda a medio escribir o una errata: la fila saldría en
// cada tecla sin resultados.
private const val MIN_OFFER_LETTERS = 3

/**
 * La consulta que se ofrece poner en la app de música cuando la barra no encuentra nada, o `null` si
 * no se ofrece. Solo sale con la opción encendida ([enabled]), sin ningún otro resultado ni orden
 * ([nothingElse]), con algún sitio donde ponerla ([hasDestination]) y con al menos tres letras: los
 * números y signos («2+2», «...») no cuentan.
 */
fun musicOffer(query: String, enabled: Boolean, nothingElse: Boolean, hasDestination: Boolean): String? {
    if (!enabled || !nothingElse || !hasDestination) return null
    val text = query.replace(Regex("""\s+"""), " ").trim()
    return text.takeIf { it.count(Char::isLetter) >= MIN_OFFER_LETTERS }
}
