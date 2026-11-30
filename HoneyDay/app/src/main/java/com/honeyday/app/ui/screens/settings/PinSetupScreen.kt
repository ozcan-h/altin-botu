package com.honeyday.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.security.PinHasher
import com.honeyday.app.ui.LocalSnackbar
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.screens.lock.PinDots
import com.honeyday.app.ui.screens.lock.PinPad
import com.honeyday.app.ui.theme.HoneyColors
import kotlinx.coroutines.launch

private enum class PinStep { CURRENT, NEW, CONFIRM }

@Composable
fun PinSetupScreen(nav: NavController, vm: SettingsViewModel = hiltViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    var step by remember { mutableStateOf(if (settings.pinEnabled) PinStep.CURRENT else PinStep.NEW) }
    var pin by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val maxLen = if (step == PinStep.CURRENT) settings.pinLength else 6

    fun submit() {
        when (step) {
            PinStep.CURRENT -> scope.launch {
                if (vm.checkPin(pin)) { step = PinStep.NEW; error = null } else error = "Mevcut PIN hatalı"
                pin = ""
            }
            PinStep.NEW -> {
                if (!PinHasher.isValidPin(pin)) { error = "PIN 4-6 haneli olmalı" } else { first = pin; step = PinStep.CONFIRM; error = null }
                pin = ""
            }
            PinStep.CONFIRM -> {
                if (pin == first) scope.launch {
                    vm.savePin(pin)
                    snackbar.showSnackbar("PIN kilidi ayarlandı 🔒")
                    nav.popBackStack()
                } else { error = "PIN'ler eşleşmedi, tekrar dene"; step = PinStep.NEW; pin = "" }
            }
        }
    }

    Scaffold(topBar = { HoneyTopBar("PIN kilidi", onBack = { nav.popBackStack() }) }, containerColor = HoneyColors.Background) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                when (step) {
                    PinStep.CURRENT -> "Mevcut PIN'ini gir"
                    PinStep.NEW -> "Yeni PIN belirle (4-6 hane)"
                    PinStep.CONFIRM -> "Yeni PIN'i tekrar gir"
                },
                style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            PinDots(pin.length, max = if (step == PinStep.CONFIRM) first.length else maxLen.coerceAtLeast(4), error = error != null)
            Spacer(Modifier.height(8.dp))
            Text(error ?: " ", color = HoneyColors.NegativeDark, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(16.dp))
            PinPad(onDigit = { d ->
                val limit = when (step) { PinStep.CONFIRM -> first.length; PinStep.CURRENT -> settings.pinLength; else -> 6 }
                if (pin.length < limit) {
                    pin += d; error = null
                    if ((step == PinStep.CONFIRM && pin.length == first.length) || (step == PinStep.CURRENT && pin.length == settings.pinLength)) submit()
                }
            }, onDelete = { pin = pin.dropLast(1) })
            Spacer(Modifier.height(12.dp))
            if (step == PinStep.NEW) TextButton(onClick = { submit() }, enabled = pin.length >= 4) { Text("Devam", color = HoneyColors.Brown) }
        }
    }
}
