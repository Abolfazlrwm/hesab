package io.github.abolfazlrwm.hesab.ui.lock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Asks for a fingerprint, a face or the phone's screen lock when the returned function is called. Android does the
 * checking and only reports whether it succeeded.
 */
@Composable
fun rememberOwnerCheck(title: String, onConfirmed: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnConfirmed by rememberUpdatedState(onConfirmed)
    val cancellation = remember { CancellationSignal() }
    DisposableEffect(cancellation) { onDispose { cancellation.cancel() } }
    val lockScreen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { answer ->
        if (answer.resultCode == Activity.RESULT_OK) currentOnConfirmed()
    }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            showPrompt(context, title, cancellation) { currentOnConfirmed() }
        } else {
            // The prompt can't fall back to the PIN on these versions. The phone's own lock screen can.
            lockScreenIntent(context, title)?.let { lockScreen.launch(it) }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun showPrompt(context: Context, title: String, cancellation: CancellationSignal, onConfirmed: () -> Unit) {
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onConfirmed()
    }
    BiometricPrompt.Builder(context)
        .setTitle(title)
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
        .setConfirmationRequired(false)
        .build()
        .authenticate(cancellation, context.mainExecutor, callback)
}

@Suppress("DEPRECATION")
private fun lockScreenIntent(context: Context, title: String): Intent? =
    context.getSystemService(KeyguardManager::class.java).createConfirmDeviceCredentialIntent(title, null)

/** Whether the phone has a PIN, pattern or password. It is set outside the app, so it is read on every return. */
@Composable
fun rememberPhoneIsSecure(): Boolean {
    val keyguard = LocalContext.current.getSystemService(KeyguardManager::class.java)
    var secure by remember { mutableStateOf(keyguard.isDeviceSecure) }
    LifecycleResumeEffect(keyguard) {
        secure = keyguard.isDeviceSecure
        onPauseOrDispose { }
    }
    return secure
}
