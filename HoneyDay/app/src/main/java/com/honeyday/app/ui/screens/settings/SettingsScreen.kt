package com.honeyday.app.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.BuildConfig
import com.honeyday.app.core.DateUtils
import com.honeyday.app.notifications.NotificationHelper
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.InfoBanner
import com.honeyday.app.ui.components.LabelValue
import com.honeyday.app.ui.components.SectionHeader
import com.honeyday.app.ui.components.SwitchRow
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.screens.lock.canUseBiometric
import com.honeyday.app.ui.theme.HoneyColors
import java.time.Instant
import java.time.ZoneId

private fun Context.ignoringBatteryOptimizations(): Boolean =
    getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

@Composable
fun SettingsScreen(nav: NavController, vm: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val pendingRestore by vm.pendingRestore.collectAsStateWithLifecycle()
    EventEffect(vm.events)

    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { refresh++; onPauseOrDispose { } }
    val notificationsOk = remember(refresh) { NotificationHelper.canNotify(context) }
    val exactOk = remember(refresh) { vm.scheduler.canScheduleExact() }
    val batteryOk = remember(refresh) { context.ignoringBatteryOptimizations() }

    var name by remember(settings.userName) { mutableStateOf(settings.userName) }
    var backupPasswordDialog by remember { mutableStateOf(false) }
    var plainExportConfirm by remember { mutableStateOf(false) }
    var pendingPassword by remember { mutableStateOf<String?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }
    var confirmDemo by remember { mutableStateOf(false) }
    var confirmRemovePin by remember { mutableStateOf(false) }

    val fileName = "HoneyDay-yedek-${DateUtils.today()}.json"
    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) vm.export(uri, pendingPassword)
        pendingPassword = null
    }
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.readBackup(uri)
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) vm.setHeaderImage(context, uri)
    }

    Scaffold(topBar = { HoneyTopBar("Ayarlar", onBack = { nav.popBackStack() }) }, containerColor = HoneyColors.Background) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = HoneyColors.Brown) }

            item { SectionHeader("Profil") }
            item {
                HoneyCard {
                    HoneyTextField(name, { name = it.take(24) }, "Sana nasıl hitap edelim?")
                    TextButton(onClick = { vm.setName(name) }) { Text("Kaydet", color = HoneyColors.Brown) }
                }
            }

            item { SectionHeader("Görünüm") }
            item {
                HoneyCard {
                    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        com.honeyday.app.ui.components.PoohPicture(settings.headerImageVersion, 72.dp)
                        Spacer(Modifier.padding(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Ana sayfa ve kilit ekranı görseli", style = MaterialTheme.typography.titleSmall)
                            Text("Galerinden sevdiğin bir resmi (ör. kendi Pooh görselin) seçebilirsin. Resim yalnızca bu cihazda saklanır.",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = {
                        vm.lockManager.suppressNextLock()
                        pickImage.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, Modifier.fillMaxWidth(), enabled = !busy) { Text("🖼️ Galeriden görsel seç") }
                    if (settings.headerImageVersion != null) OutlinedButton(onClick = { vm.clearHeaderImage(context) }, Modifier.fillMaxWidth()) {
                        Text("Varsayılan ayıcık görseline dön")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Alt menü sekmeleri", style = MaterialTheme.typography.titleSmall)
                    Text("Ana Sayfa ve Menü sabittir; aradaki 3 sekmeyi istediğin modüllerle değiştirebilirsin.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    val selected = com.honeyday.app.ui.navigation.TabOption.parse(settings.bottomTabs)
                    selected.forEachIndexed { slot, option ->
                        DropdownField("${slot + 1}. sekme", com.honeyday.app.ui.navigation.TabOption.configurable, option,
                            { vm.setTab(slot, it) }, { it.label })
                        Spacer(Modifier.height(4.dp))
                    }
                    TextButton(onClick = { vm.resetTabs() }) { Text("Varsayılana dön (İşlemler, Hesaplar, Kartlar)", color = HoneyColors.Brown) }
                }
            }

            item { SectionHeader("Güvenlik") }
            item {
                HoneyCard {
                    if (settings.pinEnabled) {
                        Text("🔒 PIN kilidi açık", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { nav.navigate(Routes.PIN_SETUP) }, Modifier.fillMaxWidth()) { Text("PIN'i değiştir") }
                        OutlinedButton(onClick = { confirmRemovePin = true }, Modifier.fillMaxWidth()) { Text("PIN kilidini kapat") }
                        SwitchRow(
                            "Parmak izi ile aç", if (canUseBiometric(context)) "Kilit ekranında biyometrik doğrulama" else "Cihazda kayıtlı parmak izi bulunamadı",
                            settings.biometricEnabled, { vm.setBiometric(it) }, enabled = canUseBiometric(context),
                        )
                        DropdownField("Otomatik kilit", listOf(0, 30, 60, 300), settings.lockTimeoutSeconds, { vm.setLockTimeout(it) },
                            { when (it) { 0 -> "Uygulamadan çıkınca hemen"; 30 -> "30 saniye sonra"; 60 -> "1 dakika sonra"; else -> "5 dakika sonra" } })
                    } else {
                        Text("Uygulamayı 4-6 haneli PIN ile kilitle; istersen parmak izi de kullan.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { nav.navigate(Routes.PIN_SETUP) }, Modifier.fillMaxWidth()) { Text("PIN kilidi oluştur") }
                    }
                    SwitchRow("Ekran görüntüsünü engelle", "Son uygulamalar ekranında içerik gizlenir", settings.secureScreen, { vm.setSecureScreen(it) })
                    Text("Veritabanı cihazda AES-256 (SQLCipher) ile şifrelenir; anahtar Android Keystore'da korunur. Uygulama internet izni istemez.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }

            item { SectionHeader("Bildirimler ve alarmlar") }
            item {
                HoneyCard {
                    LabelValue("Bildirim izni", if (notificationsOk) "Açık ✅" else "Kapalı ⚠️")
                    if (!notificationsOk) OutlinedButton(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    }, Modifier.fillMaxWidth()) { Text("Bildirimlere izin ver") }
                    LabelValue("Tam zamanlı alarm izni", if (exactOk) "Açık ✅" else "Kapalı ⚠️")
                    if (!exactOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                    }, Modifier.fillMaxWidth()) { Text("Tam zamanlı alarmlara izin ver") }
                    LabelValue("Pil optimizasyonu", if (batteryOk) "Kısıtlanmıyor ✅" else "Kısıtlanabilir")
                    if (!batteryOk) OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }, Modifier.fillMaxWidth()) { Text("Pil optimizasyonu ayarlarını aç") }
                    Text(
                        "Alarm izni kapalıysa hatırlatıcılar yine gelir ancak Android birkaç dakika geciktirebilir. Bazı üreticiler (Xiaomi, Huawei, Samsung) pil tasarrufunda bildirimleri kısıtlayabilir; HoneyDay'i kısıtlama dışında bırakman önerilir.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            item { SectionHeader("Yedekleme ve geri yükleme") }
            item {
                HoneyCard {
                    InfoBanner("Veriler yalnızca bu cihazda saklanır. Uygulamayı kaldırırsan veya telefonu sıfırlarsan veriler kaybolur. Düzenli yedek al!", emoji = "💾")
                    Spacer(Modifier.height(8.dp))
                    LabelValue("Son yedek", settings.lastBackupAt?.let { DateUtils.formatDate(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()) } ?: "Hiç alınmadı")
                    OutlinedButton(onClick = { backupPasswordDialog = true }, Modifier.fillMaxWidth(), enabled = !busy) { Text("🔐 Şifreli yedek al") }
                    OutlinedButton(onClick = { plainExportConfirm = true }, Modifier.fillMaxWidth(), enabled = !busy) { Text("📄 Şifresiz JSON olarak dışa aktar") }
                    OutlinedButton(onClick = { vm.lockManager.suppressNextLock(); openDoc.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) },
                        Modifier.fillMaxWidth(), enabled = !busy) { Text("♻️ Yedekten geri yükle") }
                    Text("Şifreli yedek AES-256-GCM ile korunur; parolayı unutursan yedek açılamaz.", style = MaterialTheme.typography.bodySmall)
                }
            }

            item { SectionHeader("Veri") }
            item {
                HoneyCard {
                    OutlinedButton(onClick = { nav.navigate(Routes.CATEGORIES) }, Modifier.fillMaxWidth()) { Text("Kategorileri yönet") }
                    OutlinedButton(onClick = { confirmDemo = true }, Modifier.fillMaxWidth(), enabled = !busy) { Text("🐝 Demo verilerini yükle") }
                    Text("Demo modu varsayılan olarak kapalıdır; yalnızca boş uygulamaya örnek veri ekler.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { confirmWipe = true }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Tüm verileri sil", color = HoneyColors.NegativeDark) }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text("HoneyDay ${BuildConfig.VERSION_NAME} • Çevrimdışı kişisel finans 🍯", style = MaterialTheme.typography.bodySmall)
                    Text("Tüm illüstrasyonlar bu uygulama için özgün olarak çizilmiştir.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (backupPasswordDialog) PasswordDialog(
        title = "Yedek parolası", confirmTwice = true,
        message = "Bu parola yedeği açmak için gerekecek. En az 6 karakter.",
        onDismiss = { backupPasswordDialog = false },
        onConfirm = { pw ->
            backupPasswordDialog = false
            pendingPassword = pw
            vm.lockManager.suppressNextLock()
            createDoc.launch(fileName)
        },
    )
    if (plainExportConfirm) ConfirmDialog(
        "Şifresiz dışa aktarım", "JSON dosyası tüm finansal verilerini düz metin olarak içerir. Dosyayı güvenli bir yerde sakla ve kimseyle paylaşma.",
        confirmLabel = "Devam", destructive = false,
        onConfirm = { pendingPassword = null; vm.lockManager.suppressNextLock(); createDoc.launch(fileName.replace(".json", "-sifresiz.json")) },
        onDismiss = { plainExportConfirm = false },
    )
    pendingRestore?.let { (_, encrypted) ->
        if (encrypted) PasswordDialog(
            title = "Yedeği geri yükle", confirmTwice = false,
            message = "Bu yedek şifreli. Parolayı gir. DİKKAT: Mevcut tüm veriler yedektekilerle değiştirilecek.",
            onDismiss = { vm.cancelRestore() }, onConfirm = { vm.restore(it) },
        ) else ConfirmDialog(
            "Yedeği geri yükle", "Mevcut tüm veriler yedekteki verilerle değiştirilecek. Devam edilsin mi?", confirmLabel = "Geri yükle",
            onConfirm = { vm.restore(null) }, onDismiss = { vm.cancelRestore() },
        )
    }
    if (confirmWipe) ConfirmDialog("Tüm veriler silinsin mi?", "Hesaplar, işlemler, kartlar, borçlar, hatırlatıcılar... her şey kalıcı olarak silinecek. Bu işlem geri alınamaz!",
        confirmLabel = "Hepsini sil", onConfirm = vm::wipeAll, onDismiss = { confirmWipe = false })
    if (confirmDemo) ConfirmDialog("Demo verileri yüklensin mi?", "Örnek hesaplar, işlemler, kart, borç ve hatırlatıcılar eklenecek. Gerçek kullanıma geçmeden önce tüm verileri silebilirsin.",
        confirmLabel = "Yükle", destructive = false, onConfirm = vm::loadDemo, onDismiss = { confirmDemo = false })
    if (confirmRemovePin) ConfirmDialog("PIN kilidi kapatılsın mı?", "Uygulama açılırken PIN istenmeyecek.", confirmLabel = "Kapat",
        onConfirm = vm::removePin, onDismiss = { confirmRemovePin = false })
}

@Composable
fun PasswordDialog(title: String, message: String, confirmTwice: Boolean, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HoneyColors.Background,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(message, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(p1, { p1 = it; error = null }, label = { Text("Parola") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (confirmTwice) OutlinedTextField(p2, { p2 = it; error = null }, label = { Text("Parola (tekrar)") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                error?.let { Text(it, color = HoneyColors.NegativeDark, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    confirmTwice && p1.length < 6 -> error = "Parola en az 6 karakter olmalı"
                    confirmTwice && p1 != p2 -> error = "Parolalar eşleşmiyor"
                    p1.isEmpty() -> error = "Parola girin"
                    else -> onConfirm(p1)
                }
            }) { Text("Tamam", fontWeight = FontWeight.Bold, color = HoneyColors.Brown) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
