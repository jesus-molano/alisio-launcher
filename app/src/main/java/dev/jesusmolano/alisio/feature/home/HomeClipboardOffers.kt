package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.now.ClipOffer
import dev.jesusmolano.alisio.core.now.clipOffer
import dev.jesusmolano.alisio.core.now.clipOfferShown
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.settings.AlisioSettings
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
            settings.prefs
        ) { seen, closed, at, prefs ->
            seen?.offer?.takeIf {
                // La copia vista tras la última vuelta (el foco llega después de onResume) cuenta desde que se vio.
                prefs != null && prefs.nowEnabled && prefs.nowClip &&
                    clipOfferShown(it, seen.seenAt, maxOf(at, seen.seenAt), closed)
            }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Ver [HomeViewModel.onClipboard]. */
    fun onClipboard(textKey: String?, read: () -> String?) {
        val prefs = settings.prefs.value ?: return
        if (!(prefs.nowEnabled && prefs.nowClip)) return
        if (textKey == null) {
            clipSeen.value = null
            lastClipKey = null
            return
        }
        if (textKey == lastClipKey) return
        lastClipKey = textKey
        val seenAt = clock.now()
        val text = read() ?: return
        scope.launch {
            val offer = withContext(Dispatchers.Default) { clipOffer(text, textKey, zonedNow(clock)) }
            clipSeen.value = ClipSeen(offer, seenAt)
        }
    }

    /** Ver [HomeViewModel.closeClip]. */
    fun closeClip(offer: ClipOffer): () -> Unit {
        closedClips.update { it + offer.key }
        return { closedClips.update { it - offer.key } }
    }
}
