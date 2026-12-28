package dev.jesusmolano.alisio

import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricPrompt
import android.os.Bundle
import android.os.CancellationSignal
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.data.lock.AppLock
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.theme.AlisioTheme
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Pantalla opaca de bloqueo que intercepta la entrada desde Recientes (o tras desbloquear el móvil)
 * a una app protegida por huella o PIN. No muestra la app subyacente hasta validar la biometría.
 */
class AppLockGateActivity : ComponentActivity() {
    private var targetPackage by mutableStateOf("")
    private var targetLabel by mutableStateOf("")
    private var cancellation: CancellationSignal? = null
    private var prompting = false
    private var pausedByLifecycle = false

    private val lock: AppLock
        get() = (application as AlisioApp).container.appLock

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        readExtras(intent)
        if (targetPackage.isBlank()) {
            finish()
            return
        }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    goHomeAndFinish()
                }
            }
        )
        val container = (application as AlisioApp).container
        setContent {
            val prefsState by container.settings.prefs.collectAsStateWithLifecycle()
            val prefs = prefsState ?: Prefs()
            val accent = rememberActivityAccent(container, prefs, calm = false)
            AlisioTheme(
                accent = accent.color,
                instantAccent = accent.instant,
                font = prefs.font,
                iconShape = prefs.iconShape,
                iconScale = prefs.iconScale,
                surfaceTone = prefs.surfaceTone,
                surfaceTint = prefs.surfaceTint,
                motion = prefs.motion,
                haptics = prefs.haptics,
                lineTint = prefs.lineTint,
                lineCustom = prefs.lineCustom,
                lineWidth = prefs.lineWidth
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(AlisioTokens.Background)
                        .systemBarsPadding()
                        .padding(horizontal = AlisioTokens.Edge),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AlisioTokens.SubGroupGap)
                    ) {
                        Box(
                            Modifier
                                .size(64.dp)
                                .clip(AlisioTokens.CardShape)
                                .background(AlisioTokens.Fill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lock),
                                contentDescription = null,
                                tint = AlisioTokens.Accent,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.app_lock_prompt_title, targetLabel),
                                style = MaterialTheme.typography.titleLarge,
                                color = AlisioTokens.Text,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.semantics { heading() }
                            )
                            Spacer(Modifier.height(AlisioTokens.InlineGap))
                            Text(
                                text = stringResource(R.string.app_lock_gate_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AlisioTokens.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(AlisioTokens.InlineGap))
                        PrimaryButton(
                            text = stringResource(R.string.app_lock_gate_unlock),
                            icon = R.drawable.ic_lock,
                            onClick = ::launchPrompt
                        )
                        TextAction(
                            text = stringResource(R.string.app_lock_gate_home),
                            secondary = true,
                            onClick = ::goHomeAndFinish
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
        prompting = false
    }

    override fun onResume() {
        super.onResume()
        pausedByLifecycle = false
        launchPrompt()
    }

    override fun onPause() {
        pausedByLifecycle = true
        cancellation?.cancel()
        cancellation = null
        prompting = false
        super.onPause()
    }

    override fun onDestroy() {
        cancellation?.cancel()
        cancellation = null
        if (targetPackage.isNotBlank()) lock.clearGate(targetPackage)
        super.onDestroy()
    }

    private fun readExtras(intent: Intent?) {
        targetPackage = intent?.getStringExtra(EXTRA_PACKAGE).orEmpty()
        targetLabel = intent?.getStringExtra(EXTRA_LABEL).orEmpty().ifBlank { targetPackage }
    }

    private fun launchPrompt() {
        if (prompting || targetPackage.isBlank()) return
        val pkg = targetPackage
        val signal = CancellationSignal()
        cancellation = signal
        prompting = true
        val prompt =
            BiometricPrompt.Builder(this)
                .setTitle(getString(R.string.app_lock_prompt_title, targetLabel))
                .setSubtitle(getString(R.string.hidden_lock_subtitle))
                .setAllowedAuthenticators(AppLock.AUTHENTICATORS)
                .build()
        prompt.authenticate(
            signal,
            mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    prompting = false
                    cancellation = null
                    lock.markForegroundUnlocked(pkg)
                    lock.clearGate(pkg)
                    finish()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    prompting = false
                    cancellation = null
                    if (!pausedByLifecycle && !isFinishing) {
                        goHomeAndFinish()
                    }
                }
            }
        )
    }

    private fun goHomeAndFinish() {
        val pkg = targetPackage
        cancellation?.cancel()
        cancellation = null
        prompting = false
        if (pkg.isNotBlank()) lock.clearGate(pkg)
        runCatching {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            )
        }
        finish()
    }

    companion object {
        private const val EXTRA_PACKAGE = "locked_package"
        private const val EXTRA_LABEL = "locked_label"

        /** Intent para levantar la puerta biométrica sobre [packageName] desde accesibilidad. */
        fun intent(context: Context, packageName: String, label: String): Intent =
            Intent(context, AppLockGateActivity::class.java)
                .putExtra(EXTRA_PACKAGE, packageName)
                .putExtra(EXTRA_LABEL, label)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
    }
}
