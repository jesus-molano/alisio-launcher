package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.media.musicKey
import dev.jesusmolano.alisio.core.now.CallRecord
import dev.jesusmolano.alisio.core.now.ConnectedAudio
import dev.jesusmolano.alisio.core.now.NowApp
import dev.jesusmolano.alisio.core.now.NowFeedback
import dev.jesusmolano.alisio.core.now.NowInput
import dev.jesusmolano.alisio.core.now.NowMusic
import dev.jesusmolano.alisio.core.now.NowNearby
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.core.now.PlaceCell
import dev.jesusmolano.alisio.core.now.PlacedOpening
import dev.jesusmolano.alisio.core.now.homeCell
import dev.jesusmolano.alisio.core.now.nearbyKind
import dev.jesusmolano.alisio.core.now.nowNearby
import dev.jesusmolano.alisio.core.now.suggest
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.location.Here
import dev.jesusmolano.alisio.data.media.MusicStarter
import dev.jesusmolano.alisio.data.now.NearbySource
import java.time.ZoneId

// Las entradas del motor de Ahora que junta HomeViewModel con `combine` y el cálculo puro de la
// sugerencia con ellas (`computeNow`). Los flujos siguen en el ViewModel, en su orden.

internal class NowExtras(
    val devKeys: Set<String>,
    val forgotten: Map<Pair<NowRule, String>, Long>,
    val seenAt: Map<String, Long>,
    val generation: Int,
    val here: PlaceCell?,
    val placedOpenings: Map<String, List<PlacedOpening>>,
    val habitEnabled: Boolean = false
)

/**
 * @param app la app de música por defecto; `null` sin ninguna.
 * @param playedAt por paquete, cuándo sonó por última vez ([MusicStarter.playedAt]).
 * @param headphonesSince con la escena Auriculares, desde cuándo están conectados; si no, `null`.
 */
internal class MusicNow(
    val app: AppEntry?,
    val playing: Boolean,
    val lastPlayedAt: Long?,
    val playedAt: Map<String, Long>,
    val media: MediaNow,
    val headphonesSince: Long?,
    val headphones: String?
)

internal data class NowHandlers(val maps: String?, val dialer: String?)

internal class NearbyRaw(
    val on: Boolean,
    val here: Here?,
    val car: Boolean,
    val handlers: NowHandlers,
    val hasDeliveryApp: Boolean = false
)

/** @param dockKeys las apps del dock que se ve (`visibleDockKeys`); `null` hasta leer el guardado. */
internal class NowInputs(
    val dockKeys: Set<String>?,
    val feedback: Map<Pair<NowRule, String>, NowFeedback>,
    val bluetooth: ConnectedAudio?,
    val bluetoothOpenings: Map<String, Map<String, Int>>,
    val extras: NowExtras,
    val music: MusicNow?,
    val nearby: NearbyRaw,
    val calls: List<CallRecord>
)

/**
 * La sugerencia calculada, con lo que la ha dado: [input] sirve para ver con el tic de minuto si
 * ha caducado. [generation] es la lectura de lo visto fuera de Alisio con la que se calculó. La
 * app es `null` en lo que no es una app (un sitio cercano, una llamada) si no hay mapa o marcador.
 * [owner] reúne lo que solo cambia con un toque del dueño (descartes, olvidos, el dock que se ve):
 * si cambia, la placa puede pasar a otra sugerencia con el Inicio a la vista (`nextNowView`).
 */
internal class NowComputed(
    val input: NowInput?,
    val shown: Pair<NowSuggestion, AppEntry?>?,
    val generation: Int,
    val owner: Any?
)

/**
 * Lo que «Sitios cercanos» propone ahora: el tipo de sitio ([nearbyKind]) y, con la ubicación
 * precisa y una respuesta guardada de esta celda, el más cercano ([nowNearby]). La casa sale de
 * las celdas de «Sueles abrirla aquí»; sin esa regla no se conoce.
 */
internal fun nearbyNow(
    raw: NearbyRaw,
    placed: Map<String, List<PlacedOpening>>,
    now: Long,
    zone: ZoneId,
    nearby: NearbySource
): NowNearby? {
    if (!raw.on) return null
    val home = homeCell(now, zone, placed)
    val kind = nearbyKind(now, zone, raw.here?.cell, home, raw.car, raw.hasDeliveryApp) ?: return null
    val precise = raw.here?.takeIf { it.precise }
    return nowNearby(
        now,
        zone,
        kind,
        precise?.latitude,
        precise?.longitude,
        precise?.let {
            nearby.cached(it.cell, kind)
        }
    )
}

/**
 * La sugerencia de Ahora con lo que la alimenta, para `HomeViewModel.nowComputed`. [audio] son los
 * paquetes de música. Lee la hora de [clock] en cada cálculo.
 */
internal fun computeNow(
    apps: List<AppEntry>?,
    openings: Map<String, List<Long>>,
    inputs: NowInputs,
    audio: Set<String>,
    clock: Clock,
    nearby: NearbySource
): NowComputed {
    val generation = inputs.extras.generation
    val dockKeys = inputs.dockKeys
    val sound = inputs.music
    val owner = Triple(inputs.feedback, inputs.extras.forgotten, dockKeys)
    if (apps == null || dockKeys == null || sound == null) {
        return NowComputed(null, null, generation, owner)
    }
    // Las sesiones dicen el paquete; se tapan todas sus copias (perfil de trabajo, Carpeta segura).
    val keysByPackage = apps.groupBy({ it.component.packageName }, { it.key.toString() })
    val heard = sound.media
    // Una app oculta no se sugiere: Ahora la sacaría a la vista sin que nadie la busque. Tampoco
    // una en pausa por Bienestar digital ni una que el sistema pide no sugerir (docs/IDEAS.md §2.8).
    val shown = apps.filterNot { it.hidden || it.suspended || it.hideFromSuggestions }
    val byKey = shown.associateBy { it.key.toString() }
    val nowMillis = clock.now()
    val zone = ZoneId.systemDefault()
    val input =
        NowInput(
            now = nowMillis,
            zone = zone,
            apps = shown.map { NowApp(it.key.toString(), it.updatedAt) },
            openings = openings,
            dockKeys = dockKeys,
            bluetooth = inputs.bluetooth,
            bluetoothOpenings = inputs.bluetoothOpenings,
            feedback = inputs.feedback,
            newVersionKeys = inputs.extras.devKeys,
            seenAt = inputs.extras.seenAt,
            forgotten = inputs.extras.forgotten,
            here = inputs.extras.here,
            placedOpenings = inputs.extras.placedOpenings,
            music =
                sound.app?.let {
                    NowMusic(
                        appKey = it.key.toString(),
                        starts = openings[musicKey(it.component.packageName)].orEmpty(),
                        playing = sound.playing,
                        lastPlayedAt = sound.lastPlayedAt,
                        watching = heard.watching,
                        headphonesSince = sound.headphonesSince,
                        headphones = sound.headphones
                    )
                },
            nearby = nearbyNow(inputs.nearby, inputs.extras.placedOpenings, nowMillis, zone, nearby),
            calls = inputs.calls,
            // Solo hacen falta las aprendidas con el dispositivo conectado: son las únicas que la
            // regla de Bluetooth puede proponer.
            audioKeys =
                inputs.bluetooth?.let { connected ->
                    inputs.bluetoothOpenings[connected.name].orEmpty().keys.filterTo(HashSet()) { key ->
                        byKey[key]?.let { it.component.packageName in audio } == true
                    }
                }.orEmpty(),
            inUse =
                (heard.playingApps + listOfNotNull(heard.playerApp))
                    .flatMapTo(HashSet()) { keysByPackage[it].orEmpty() },
            playerShown = heard.playerApp != null,
            playerIsMusic = heard.playerIsMusic,
            playedAt =
                buildMap {
                    sound.playedAt.forEach { (packageName, at) ->
                        keysByPackage[packageName].orEmpty().forEach { put(it, at) }
                    }
                },
            habitEnabled = inputs.extras.habitEnabled
        )
    val handlers = inputs.nearby.handlers
    val result: Pair<NowSuggestion, AppEntry?>? =
        suggest(input)?.let { suggestion ->
            when (suggestion.rule) {
                // No es una app: lleva el icono de la app de mapas, si está a la vista.
                NowRule.NEARBY -> suggestion to shown.firstOrNull { it.component.packageName == handlers.maps }

                // Una persona: la placa lleva su foto o sus iniciales; la app es el marcador.
                NowRule.CALL_BACK ->
                    suggestion to shown.firstOrNull { it.component.packageName == handlers.dialer }

                else -> byKey[suggestion.appKey]?.let { suggestion to it }
            }
        }
    return NowComputed(input, result, generation, owner)
}
