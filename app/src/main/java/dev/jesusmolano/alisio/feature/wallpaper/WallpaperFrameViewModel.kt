package dev.jesusmolano.alisio.feature.wallpaper

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.jesusmolano.alisio.AppContainer
import dev.jesusmolano.alisio.core.wallpaper.WallpaperFrame
import dev.jesusmolano.alisio.core.wallpaper.WallpaperGeometry
import dev.jesusmolano.alisio.data.wallpaper.WallpaperPhoto
import dev.jesusmolano.alisio.data.wallpaper.WallpaperRotation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class WallpaperFrameStep { OPENING, OPEN_FAILED, READY, SETTING, SET_FAILED }

/** La foto que se está encuadrando; [photo] es `null` hasta que se lee. */
data class WallpaperFrameState(val uri: Uri, val step: WallpaperFrameStep, val photo: WallpaperPhoto? = null)

/**
 * El encuadre del fondo de pantalla: la foto elegida, qué parte se ve y ponerla. Vive aquí y no en la
 * actividad porque poner un fondo cambia los colores del sistema y Android la rehace a mitad.
 *
 * @param detached lo que no debe cortarse aunque la actividad se cierre.
 */
class WallpaperFrameViewModel(
    private val wallpapers: WallpaperRotation,
    private val detached: (suspend CoroutineScope.() -> Unit) -> Unit
) : ViewModel() {
    private val _state = MutableStateFlow<WallpaperFrameState?>(null)

    /** `null` sin nada que encuadrar. */
    val state: StateFlow<WallpaperFrameState?> = _state.asStateFlow()

    /** Se lee al dibujar: seguir al dedo no recompone nada. */
    var frame by mutableStateOf(WallpaperFrame())
        private set

    private var opening: Job? = null

    fun open(uri: Uri) {
        opening?.cancel()
        opening = null
        frame = WallpaperFrame()
        _state.value = WallpaperFrameState(uri, WallpaperFrameStep.OPENING)
    }

    /** Lee la foto cuando ya se sabe lo que mide la pantalla. Otra llamada con la misma foto no hace nada. */
    fun load(screenWidth: Int, screenHeight: Int) {
        val pending = _state.value ?: return
        // La ventana puede medir cero un instante: de ahí saldría una vista de un solo píxel.
        if (screenWidth <= 0 || screenHeight <= 0) return
        if (pending.step != WallpaperFrameStep.OPENING || opening != null) return
        opening =
            viewModelScope.launch {
                val photo = wallpapers.open(pending.uri, screenWidth, screenHeight)
                val step = if (photo == null) WallpaperFrameStep.OPEN_FAILED else WallpaperFrameStep.READY
                _state.compareAndSet(pending, pending.copy(step = step, photo = photo))
            }
    }

    fun move(to: WallpaperFrame) {
        if (_state.value?.step?.movable == true) frame = to
    }

    /** Pone de fondo lo que se ve en la pantalla de [geometry] y, si sale bien, cierra. */
    fun set(geometry: WallpaperGeometry) {
        val chosen = _state.value ?: return
        if (!chosen.step.movable) return
        val setting = chosen.copy(step = WallpaperFrameStep.SETTING)
        _state.value = setting
        val shown = frame
        detached {
            val done = wallpapers.set(chosen.uri, geometry.fit(shown))
            // Si mientras tanto se ha salido o se ha elegido otra foto, lo de ahora no se toca.
            _state.compareAndSet(setting, if (done) null else chosen.copy(step = WallpaperFrameStep.SET_FAILED))
        }
    }

    fun close() {
        opening?.cancel()
        opening = null
        _state.value = null
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                WallpaperFrameViewModel(container.wallpaperRotation) { container.launchDetached(it) }
            }
        }
    }
}

/** Con la foto a la vista y sin estar poniéndola: se puede mover, ampliar y poner. */
internal val WallpaperFrameStep.movable: Boolean
    get() = this == WallpaperFrameStep.READY || this == WallpaperFrameStep.SET_FAILED
