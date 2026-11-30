package com.honeyday.app.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.honeyday.app.backup.BackupCodec
import com.honeyday.app.backup.BackupManager
import com.honeyday.app.data.DemoDataSeeder
import com.honeyday.app.data.repository.FinanceException
import com.honeyday.app.data.repository.SnapshotRepository
import com.honeyday.app.notifications.AlarmReminderScheduler
import com.honeyday.app.security.LockManager
import com.honeyday.app.security.PinHasher
import com.honeyday.app.settings.AppSettings
import com.honeyday.app.settings.UserPreferences
import com.honeyday.app.ui.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: UserPreferences,
    private val backup: BackupManager,
    private val demo: DemoDataSeeder,
    private val snapshots: SnapshotRepository,
    val scheduler: AlarmReminderScheduler,
    val lockManager: LockManager,
) : BaseViewModel() {

    val settings: StateFlow<AppSettings> = prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val busy = MutableStateFlow(false)

    /** Geri yükleme için okunan yedek metni ve şifreli olup olmadığı. */
    val pendingRestore = MutableStateFlow<Pair<String, Boolean>?>(null)

    fun setName(name: String) = viewModelScope.launch { prefs.setUserName(name) }
    fun setBiometric(enabled: Boolean) = viewModelScope.launch { prefs.setBiometric(enabled) }
    fun setLockTimeout(seconds: Int) = viewModelScope.launch { prefs.setLockTimeout(seconds) }
    fun setSecureScreen(enabled: Boolean) = viewModelScope.launch { prefs.setSecureScreen(enabled) }

    fun setTab(slot: Int, option: com.honeyday.app.ui.navigation.TabOption) = viewModelScope.launch {
        val current = com.honeyday.app.ui.navigation.TabOption.parse(settings.value.bottomTabs).toMutableList()
        val existing = current.indexOf(option)
        if (existing >= 0) current[existing] = current[slot] // seçilen sekme zaten başka yuvadaysa yer değiştir
        current[slot] = option
        prefs.setBottomTabs(current.joinToString(",") { it.name })
    }

    fun resetTabs() = viewModelScope.launch {
        prefs.setBottomTabs(com.honeyday.app.ui.navigation.TabOption.DEFAULT.joinToString(",") { it.name })
    }

    fun setHeaderImage(context: android.content.Context, uri: Uri) = runBusy("Görsel ayarlandı 🍯") {
        withContext(Dispatchers.IO) { com.honeyday.app.settings.HeaderImageStore.save(context, uri) }
        prefs.setHeaderImageVersion(System.currentTimeMillis())
    }

    fun clearHeaderImage(context: android.content.Context) = runBusy("Varsayılan ayıcık görseline dönüldü") {
        withContext(Dispatchers.IO) { com.honeyday.app.settings.HeaderImageStore.clear(context) }
        prefs.setHeaderImageVersion(null)
    }

    fun removePin() = launchSafe("PIN kilidi kapatıldı") { prefs.clearPin(); lockManager.unlock() }

    suspend fun savePin(pin: String) {
        val salt = PinHasher.newSalt()
        val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin, salt) }
        prefs.setPin(hash, salt, pin.length)
    }

    suspend fun checkPin(pin: String): Boolean {
        val s = prefs.current()
        return s.pinHash != null && s.pinSalt != null && withContext(Dispatchers.Default) { PinHasher.verify(pin, s.pinSalt, s.pinHash) }
    }

    fun export(uri: Uri, password: String?) = runBusy("Yedek başarıyla kaydedildi 💾") {
        backup.export(uri, password?.toCharArray())
        prefs.setLastBackup(System.currentTimeMillis())
    }

    fun readBackup(uri: Uri) = runBusy(null) {
        val text = backup.readText(uri)
        pendingRestore.value = text to BackupCodec.isEncrypted(text)
    }

    fun restore(password: String?) {
        val (text, _) = pendingRestore.value ?: return
        runBusy("Yedek geri yüklendi. Tüm hatırlatıcılar yeniden kuruldu.") {
            backup.restore(text, password?.toCharArray())
            pendingRestore.value = null
        }
    }

    fun cancelRestore() { pendingRestore.value = null }

    fun loadDemo() = runBusy("Demo verileri yüklendi 🐝") {
        if (!snapshots.snapshot.value.isEmpty) throw FinanceException("Demo verileri yalnızca boş bir uygulamaya yüklenebilir. Önce tüm verileri silin.")
        demo.seed()
        prefs.setDemoMode(true)
    }

    fun wipeAll() = runBusy("Tüm veriler silindi") {
        backup.wipeAll()
        prefs.setDemoMode(false)
    }

    private fun runBusy(done: String?, block: suspend () -> Unit) {
        busy.value = true
        launchSafe(done) {
            try { block() } finally { busy.value = false }
        }
    }
}
