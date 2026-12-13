package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.clip.copiedRecently
import dev.jesusmolano.alisio.core.now.ClipOffer
import dev.jesusmolano.alisio.core.now.clipOffer
import dev.jesusmolano.alisio.core.now.clipOfferShown
import dev.jesusmolano.alisio.core.now.imageClipOffer
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lo copiado entendido y cuándo lo vio el Inicio por primera vez. */
private class ClipSeen(val offer: ClipOffer?, val seenAt: Long)

/**
 * Lo copiado que ofrece Ahora, para [HomeViewModel]. [clipOffer] empieza a escuchar al crearse, en
 * [scope].
 */
internal class HomeClipboardOffers(
    private val settings: AlisioSettings,
    private val gemini: GeminiNano,
    private val clock: Clock,
    private val scope: CoroutineScope
) {
    // La última copia mirada, por su clave: el texto solo se lee una vez por copia (Android lo avisa).
    private var lastClipKey: String? = null

    private val clipSeen = MutableStateFlow<ClipSeen?>(null)
    private val closedClips = MutableStateFlow<Set<String>>(emptySet())

    // La hora de la última vuelta: con ella caduca lo copiado ([CLIP_OFFER_MILLIS]). La escribe
    // HomeViewModel.refreshNow.
    internal val clipCheck = MutableStateFlow(0L)

    /** Ver [HomeViewModel.clipOffer]. */
    val clipOffer: StateFlow<ClipOffer?> =
        combine(
            clipSeen,
            closedClips,
            clipCheck,
            settings.prefs,
            combine(gemini.status, gemini.imageInput, ::Pair)
        ) { seen, closed, at, prefs, (nano, images) ->
            seen?.offer?.takeIf {
                // La copia vista tras la última vuelta (el foco llega después de onResume) cuenta desde que se vio.
                prefs != null && clipOfferAllowed(it, prefs, nano.availability == NanoAvailability.AVAILABLE, images) &&
                    clipOfferShown(it, seen.seenAt, maxOf(at, seen.seenAt), closed)
            }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    // Cada clase de oferta con su opción: la dirección y la fecha con «Lo copiado»; el texto y la imagen
    // con «Lo copiado en el Inicio» (la imagen, además, con «Imágenes copiadas»). Sus chips los hace
    // Nano en la barra, que no lanza nada sin el modelo listo (SearchScreen, `clipToolsOn`): sin él, o
    // con un Nano que rechaza imágenes, la placa abriría una barra vacía y gastaría la copia.
    private fun clipOfferAllowed(offer: ClipOffer, prefs: Prefs, nanoReady: Boolean, images: Boolean?): Boolean =
        when (offer) {
            is ClipOffer.Place, is ClipOffer.Event -> prefs.nowEnabled && prefs.nowClip
            is ClipOffer.Text -> prefs.nowClipToolsOn() && nanoReady
            is ClipOffer.Image -> prefs.nowClipToolsOn() && prefs.clipImages() && nanoReady && images != false
        }

    /** Ver [HomeViewModel.onClipboard]. */
    fun onClipboard(textKey: String?, imageKey: String?, copiedAt: Long?, clockNow: Long, read: () -> String?) {
        val prefs = settings.prefs.value ?: return
        val places = prefs.nowEnabled && prefs.nowClip
        val tools = prefs.nowClipToolsOn()
        if (!places && !tools) return
        val key = textKey ?: imageKey
        if (key == null) {
            clipSeen.value = null
            lastClipKey = null
            return
        }
        if (key == lastClipKey) return
        lastClipKey = key
        val fresh = copiedRecently(copiedAt, clockNow)
        val seenAt = clock.now()
        if (textKey == null) {
            clipSeen.value = ClipSeen(imageClipOffer(key, tools && prefs.clipImages(), copiedAt, clockNow), seenAt)
            return
        }
        // Sin «Lo copiado», una copia vieja no da nada: ni se lee, porque Android avisa de cada lectura.
        // La oferta de la copia anterior tampoco sigue: el portapapeles ya guarda otra.
        if (!places && !fresh) {
            clipSeen.value = null
            return
        }
        val text = read() ?: return
        scope.launch {
            val offer =
                withContext(Dispatchers.Default) {
                    clipOffer(text, key, zonedNow(clock), places, tools, copiedAt, clockNow)
                }
            clipSeen.value = ClipSeen(offer, seenAt)
        }
    }

    /** Ver [HomeViewModel.closeClip]. */
    fun closeClip(offer: ClipOffer): () -> Unit {
        closedClips.update { it + offer.key }
        return { closedClips.update { it - offer.key } }
    }
}
