package dev.jesusmolano.alisio.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

private val GeminiMarkSize = 18.dp

/**
 * La estrella de Gemini en acento: la marca que abre una tarjeta o una pieza de ofertas de Gemini.
 * Es el único icono de acento fuera de los cuatro usos de DISENO §2.5, por decisión del dueño; en
 * filas y chips la estrella va como cualquier otro icono. Decorativa: el texto de al lado la nombra.
 */
@Composable
fun GeminiMark(modifier: Modifier = Modifier, size: Dp = GeminiMarkSize) {
    Icon(
        painter = painterResource(R.drawable.ic_auto_awesome),
        contentDescription = null,
        tint = AlisioTokens.Accent,
        modifier = modifier.size(size)
    )
}
