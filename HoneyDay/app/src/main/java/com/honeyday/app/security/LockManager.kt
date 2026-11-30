package com.honeyday.app.security

import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.honeyday.app.settings.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/** Uygulama kilidi durumu. Uygulama açılışında ve arka plandan dönüşte kilitler. */
@Singleton
class LockManager @Inject constructor(private val prefs: UserPreferences) : DefaultLifecycleObserver {

    private val _locked = MutableStateFlow(runBlocking { prefs.current().pinEnabled })
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var backgroundedAt: Long? = null
    @Volatile private var suppress = false

    override fun onStop(owner: LifecycleOwner) {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart(owner: LifecycleOwner) {
        val since = backgroundedAt ?: return
        backgroundedAt = null
        if (suppress) { suppress = false; return }
        val s = runBlocking { prefs.current() }
        if (s.pinEnabled && SystemClock.elapsedRealtime() - since >= s.lockTimeoutSeconds * 1000L) {
            _locked.value = true
        }
    }

    fun unlock() { _locked.value = false }

    /** Dosya seçici gibi sistem ekranlarına gidilirken kilitlenmeyi önlemek için. */
    fun suppressNextLock() { suppress = true }

    fun lockNow() { _locked.value = runBlocking { prefs.current().pinEnabled } }
}
