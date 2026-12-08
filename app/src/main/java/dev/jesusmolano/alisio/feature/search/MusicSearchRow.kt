package dev.jesusmolano.alisio.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.media.searchTargets
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Los destinos de música instalados entre [apps] ([searchTargets]), con su app. De cada paquete vale
 * cualquier actividad: solo se usan su nombre, su icono y su paquete.
 *
 * @param musicApp el paquete de la app de música por defecto: va delante.
 */
internal fun musicDestinations(apps: List<AppEntry>, musicApp: String?): List<MusicDestination> {
    val byPackage = apps.associateBy { it.component.packageName }
    return searchTargets(byPackage.keys, musicApp).mapNotNull { destination ->
        byPackage[destination.packageName]?.let { MusicDestination(destination.target, it) }
    }
}

// Como el botón de WhatsApp de las personas (`ChannelButton`): el icono de la app dice a dónde va.
private val DestinationIconSize = 28.dp

/**
 * La fila de «pon …»: el título dice qué se pone y en qué app, con su icono; tocarla lo pone ahí. Los
 * botones buscan lo mismo en cada destino, para elegir otra app o una versión concreta. La usan la
 * barra (con Enter o como oferta sin él) y la vista previa de los ajustes.
 *
 * @param quick lleva al menos un destino: sin ninguno la barra no la crea.
 */
@Composable
internal fun MusicSearchRow(
    quick: Quick.MusicSearch,
    enter: Boolean,
    onPlay: () -> Unit,
    onSearchIn: (MusicDestination) -> Unit
) {
    val first = quick.destinations.first()
    ItemRow(
        title = AnnotatedString(stringResource(R.string.search_music_play, quick.query, first.app.label)),
        icon = first.app.icon,
        // Si la app no sabe poner lo buscado, el toque solo abre su búsqueda (`playMusicSearch`).
        subtitle =
            stringResource(
                if (first.playsFromSearch) R.string.search_music_play_hint else R.string.search_music_search_hint
            ),
        // El título lleva lo escrito: con la letra grande, en una línea se cortaría.
        titleLines = 2,
        enterTarget = enter,
        stateDescription = if (enter) stringResource(R.string.search_enter_target) else null,
        onClick = onPlay,
        actions = {
            quick.destinations.forEach { destination ->
                DestinationButton(destination, onClick = { onSearchIn(destination) })
            }
        }
    )
}

@Composable
private fun DestinationButton(destination: MusicDestination, onClick: () -> Unit) {
    val description = stringResource(R.string.search_music_in, destination.app.label)
    Box(
        Modifier
            .size(AlisioTokens.MinTouch)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        AppIcon(destination.app.icon, DestinationIconSize)
    }
}
