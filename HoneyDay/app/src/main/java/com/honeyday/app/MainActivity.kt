package com.honeyday.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.honeyday.app.notifications.NotificationHelper
import com.honeyday.app.settings.UserPreferences
import com.honeyday.app.ui.HoneyDayRoot
import com.honeyday.app.ui.theme.HoneyDayTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** BiometricPrompt FragmentActivity gerektirdiği için ComponentActivity yerine kullanılır. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var prefs: UserPreferences

    /** Bildirime tıklanınca açılacak ekran. */
    val pendingRoute = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingRoute.value = intent?.getStringExtra(NotificationHelper.EXTRA_ROUTE)
        lifecycleScope.launch {
            prefs.settings.collect { s ->
                if (s.secureScreen) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        setContent {
            HoneyDayTheme {
                HoneyDayRoot(pendingRoute = pendingRoute, onRouteConsumed = { pendingRoute.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(NotificationHelper.EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }
}
