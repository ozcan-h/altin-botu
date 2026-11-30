package com.honeyday.app.ui.screens.lock

import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.honeyday.app.R
import com.honeyday.app.security.LockManager
import com.honeyday.app.security.PinHasher
import com.honeyday.app.settings.AppSettings
import com.honeyday.app.settings.UserPreferences
import com.honeyday.app.ui.theme.HoneyColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class LockViewModel @Inject constructor(
    private val prefs: UserPreferences,
    private val lockManager: LockManager,
) : ViewModel() {
    val settings: StateFlow<AppSettings?> = prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private var failures = 0
    var lockedUntil = 0L
        private set

    suspend fun verify(pin: String): Boolean {
        val s = prefs.current()
        val ok = s.pinHash != null && s.pinSalt != null &&
            withContext(Dispatchers.Default) { PinHasher.verify(pin, s.pinSalt, s.pinHash) }
        if (ok) { failures = 0; lockManager.unlock() }
        else if (++failures >= 5) { lockedUntil = SystemClock.elapsedRealtime() + 30_000; failures = 0 }
        return ok
    }

    fun unlockWithBiometric() = lockManager.unlock()
}

fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

fun canUseBiometric(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

fun showBiometricPrompt(activity: FragmentActivity, title: String, onSuccess: () -> Unit) {
    val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
    })
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle("Parmak izinle devam et")
        .setNegativeButtonText("PIN kullan")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        .build()
    prompt.authenticate(info)
}

@Composable
fun LockScreen(vm: LockViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val biometricAvailable = settings?.biometricEnabled == true && canUseBiometric(context)
    val promptBiometric = {
        context.findFragmentActivity()?.let { showBiometricPrompt(it, "HoneyDay kilidini aç") { vm.unlockWithBiometric() } }
        Unit
    }
    LaunchedEffect(biometricAvailable) { if (biometricAvailable) promptBiometric() }
    LaunchedEffect(pin) {
        val s = settings ?: return@LaunchedEffect
        if (pin.length == s.pinLength && !checking) {
            if (SystemClock.elapsedRealtime() < vm.lockedUntil) {
                error = "Çok fazla hatalı deneme. Lütfen 30 saniye bekleyin."; pin = ""; return@LaunchedEffect
            }
            checking = true
            val ok = vm.verify(pin)
            checking = false
            if (!ok) { error = "PIN hatalı"; delay(250); pin = "" }
        }
    }

    Column(
        Modifier.fillMaxSize().background(HoneyColors.Background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        com.honeyday.app.ui.components.PoohPicture(settings?.headerImageVersion, 130.dp)
        Spacer(Modifier.height(12.dp))
        Text("HoneyDay kilitli", style = MaterialTheme.typography.headlineSmall)
        Text("Devam etmek için PIN'ini gir", style = MaterialTheme.typography.bodyMedium, color = HoneyColors.TextSoft)
        Spacer(Modifier.height(24.dp))
        PinDots(pin.length, max = settings?.pinLength ?: 4, error = error != null)
        Spacer(Modifier.height(10.dp))
        Text(error ?: " ", color = HoneyColors.NegativeDark, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))
        PinPad(
            onDigit = { d -> if (pin.length < (settings?.pinLength ?: 6) && !checking) { pin += d; error = null } },
            onDelete = { pin = pin.dropLast(1) },
            onBiometric = if (biometricAvailable) promptBiometric else null,
        )
    }
}
