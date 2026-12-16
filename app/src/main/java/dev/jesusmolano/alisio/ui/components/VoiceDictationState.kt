package dev.jesusmolano.alisio.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

/**
 * Estado del dictado por voz en tiempo real mediante [SpeechRecognizer]. Gestiona el permiso de
 * micrófono, el ciclo de vida del reconocedor y la entrega de transcripciones parciales o finales.
 */
@Stable
class VoiceDictationState internal constructor(
    private val hasPermission: () -> Boolean,
    private val askPermission: (onGranted: () -> Unit) -> Unit,
    private val beginListening: () -> Boolean,
    private val stopListening: () -> Unit
) {
    var listening by mutableStateOf(false)
        internal set

    fun toggle() {
        if (listening) {
            stop()
            return
        }
        if (!hasPermission()) {
            askPermission { beginListening() }
            return
        }
        beginListening()
    }

    fun stop() {
        if (!listening) return
        listening = false
        stopListening()
    }
}

/** Recuerda y mantiene un [SpeechRecognizer] ligado a la composición para dictado continuo. */
@Composable
fun rememberVoiceDictation(
    onResult: (text: String, isFinal: Boolean) -> Unit,
    onAskPermission: (onGranted: () -> Unit) -> Unit,
    onUnavailable: () -> Unit = {}
): VoiceDictationState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnResult by rememberUpdatedState(onResult)
    val currentAskPermission by rememberUpdatedState(onAskPermission)
    val currentUnavailable by rememberUpdatedState(onUnavailable)
    val recognizerHolder = remember { arrayOfNulls<SpeechRecognizer>(1) }
    val sessionToken = remember { intArrayOf(0) }
    lateinit var state: VoiceDictationState
    state =
        remember {
            VoiceDictationState(
                hasPermission = {
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                },
                askPermission = { onGranted -> currentAskPermission(onGranted) },
                beginListening = {
                    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                        currentUnavailable()
                        false
                    } else {
                        val token = ++sessionToken[0]
                        val engine =
                            recognizerHolder[0]
                                ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizerHolder[0] = it }
                        engine.setRecognitionListener(
                            object : RecognitionListener {
                                override fun onReadyForSpeech(params: Bundle?) = Unit

                                override fun onBeginningOfSpeech() = Unit

                                override fun onRmsChanged(rmsdB: Float) = Unit

                                override fun onBufferReceived(buffer: ByteArray?) = Unit

                                override fun onEndOfSpeech() = Unit

                                override fun onError(error: Int) {
                                    if (token != sessionToken[0]) return
                                    state.listening = false
                                    if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                                        if (ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            currentAskPermission { state.toggle() }
                                        } else {
                                            currentUnavailable()
                                        }
                                    } else if (error != SpeechRecognizer.ERROR_NO_MATCH &&
                                        error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT &&
                                        error != SpeechRecognizer.ERROR_CLIENT
                                    ) {
                                        currentUnavailable()
                                    }
                                }

                                override fun onResults(results: Bundle?) {
                                    if (token != sessionToken[0] || !state.listening) return
                                    state.listening = false
                                    val spoken =
                                        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                                    if (!spoken.isNullOrBlank()) currentOnResult(spoken, true)
                                }

                                override fun onPartialResults(partialResults: Bundle?) {
                                    if (token != sessionToken[0] || !state.listening) return
                                    val spoken =
                                        partialResults
                                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                            ?.firstOrNull()
                                    if (!spoken.isNullOrBlank()) currentOnResult(spoken, false)
                                }

                                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                            }
                        )
                        val intent =
                            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                        state.listening = true
                        engine.startListening(intent)
                        true
                    }
                },
                stopListening = {
                    // Anula callbacks tardíos del reconocedor y libera el micrófono al instante.
                    sessionToken[0]++
                    recognizerHolder[0]?.cancel()
                }
            )
        }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) state.stop()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    DisposableEffect(Unit) {
        onDispose {
            sessionToken[0]++
            state.listening = false
            recognizerHolder[0]?.cancel()
            recognizerHolder[0]?.destroy()
            recognizerHolder[0] = null
        }
    }
    return state
}
