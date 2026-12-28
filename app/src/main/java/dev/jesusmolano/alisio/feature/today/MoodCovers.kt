package dev.jesusmolano.alisio.feature.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.theme.coverInks
import dev.jesusmolano.alisio.core.today.MoodPlaylist
import dev.jesusmolano.alisio.core.today.moodWave
import dev.jesusmolano.alisio.ui.components.pressScale
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.onWallpaper

private const val COVERS_PER_ROW = 4
private const val WAVE_STEPS = 96

// Algo por encima del medio: deja sitio al «play» de la esquina.
private const val WAVE_AT = 0.43f
private val CoverGap = 10.dp
private val CoverCorner = 8.dp
private val CoverLine = 2.dp

/** Las mezclas como carátulas de disco. La línea las cruza todas, ondulando según la música (`MoodWave`). */
@Composable
internal fun MoodCovers(
    moods: List<MoodPlaylist>,
    label: @Composable (MoodPlaylist) -> String,
    onPick: (MoodPlaylist) -> Unit,
    modifier: Modifier = Modifier
) {
    // Van por sitio, no por mezcla: dos seguidas nunca coinciden y al renovarlas cambia el dibujo, no el color.
    val accent = AlisioTokens.Accent.toArgb()
    val inks = remember(accent) { coverInks(accent).map(::Color) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        moods.chunked(COVERS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(CoverGap)) {
                row.forEachIndexed { index, mood ->
                    MoodCover(mood, inks[index % inks.size], label(mood), {
                        onPick(mood)
                    }, Modifier.weight(1f))
                }
                repeat(COVERS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MoodCover(mood: MoodPlaylist, ink: Color, label: String, onClick: () -> Unit, modifier: Modifier) {
    val interactions = remember { MutableInteractionSource() }
    val wave = remember(mood) { moodWave(mood) }
    Column(
        modifier.clickable(
            interactionSource = interactions,
            indication = null,
            role = Role.Button,
            onClickLabel = stringResource(R.string.player_play),
            onClick = onClick
        )
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .pressScale(interactions)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(CoverCorner))
                .drawWithCache {
                    val line = Path()
                    for (step in 0..WAVE_STEPS) {
                        val t = step / WAVE_STEPS.toFloat()
                        val x = size.width * t
                        val y = size.height * (WAVE_AT - wave.at(t))
                        if (step == 0) line.moveTo(x, y) else line.lineTo(x, y)
                    }
                    val stroke = Stroke(CoverLine.toPx(), cap = StrokeCap.Butt, join = StrokeJoin.Round)
                    onDrawBehind {
                        drawRect(ink)
                        drawPath(line, Color.White, style = stroke)
                    }
                }
        ) {
            Icon(
                painterResource(R.drawable.ic_play),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.onWallpaper(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
