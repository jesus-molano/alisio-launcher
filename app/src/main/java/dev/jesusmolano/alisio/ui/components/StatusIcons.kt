package dev.jesusmolano.alisio.ui.components

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat

// Cuántas pantallas piden ahora iconos oscuros. Se cuentan porque dos se cruzan al cambiar: la que se va
// los suelta cuando la que llega ya los ha pedido.
private var wanted = 0

/** Oscurece los iconos de la barra de estado mientras [on]: solo sobre un fondo claro sin velo. */
@Composable
internal fun DarkStatusIcons(on: Boolean) {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity, on) {
        if (on) activity.applyStatusIcons(+1)
        onDispose { if (on) activity.applyStatusIcons(-1) }
    }
}

private fun Activity.applyStatusIcons(change: Int) {
    wanted += change
    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = wanted > 0
}
