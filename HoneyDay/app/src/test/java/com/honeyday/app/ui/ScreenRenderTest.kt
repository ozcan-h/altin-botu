package com.honeyday.app.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.honeyday.app.data.DemoDataSeeder
import com.honeyday.app.data.FakeScheduler
import com.honeyday.app.data.db.HoneyDayDatabase
import com.honeyday.app.data.repository.FinanceRepository
import com.honeyday.app.data.repository.SnapshotRepository
import com.honeyday.app.settings.UserPreferences
import com.honeyday.app.ui.screens.calendar.CalendarScreen
import com.honeyday.app.ui.screens.cards.CardDetailScreen
import com.honeyday.app.ui.screens.cards.CardsScreen
import com.honeyday.app.ui.screens.debts.ObligationDetailScreen
import com.honeyday.app.ui.screens.debts.ObligationMode
import com.honeyday.app.ui.screens.home.HomeScreen
import com.honeyday.app.ui.screens.home.HomeViewModel
import com.honeyday.app.ui.screens.more.MoreScreen
import com.honeyday.app.ui.screens.reports.ReportsScreen
import com.honeyday.app.ui.screens.reports.ReportsViewModel
import com.honeyday.app.ui.screens.budget.BudgetScreen
import com.honeyday.app.ui.screens.savings.SavingsDetailScreen
import com.honeyday.app.ui.screens.transactions.TransactionEditScreen
import com.honeyday.app.ui.screens.transactions.TransactionsScreen
import com.honeyday.app.ui.screens.recurring.RecurringScreen
import com.honeyday.app.ui.screens.calendar.ReminderEditScreen
import com.honeyday.app.ui.screens.accounts.AccountsScreen
import com.honeyday.app.ui.theme.HoneyDayTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Ekranları gerçek ViewModel'ler ve demo verisiyle Robolectric üzerinde çizer. Her ekranın
 * hatasız oluşturulduğunu doğrular; -PscreenshotDir verilirse PNG görüntüleri kaydeder.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenRenderTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private lateinit var db: HoneyDayDatabase
    private lateinit var snapshots: SnapshotRepository
    private lateinit var repo: FinanceRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, HoneyDayDatabase::class.java).addCallback(HoneyDayDatabase.SEED_CALLBACK).allowMainThreadQueries().build()
        repo = FinanceRepository(db, FakeScheduler())
        snapshots = SnapshotRepository(db, scope)
        runBlocking { DemoDataSeeder(repo).seed() }
    }

    @After fun tearDown() = db.close()

    private fun financeVm() = FinanceViewModel(snapshots, repo)

    private fun render(name: String, waitForData: Boolean = true, content: @Composable () -> Unit) {
        compose.setContent {
            HoneyDayTheme {
                CompositionLocalProvider(LocalSnackbar provides SnackbarHostState()) { content() }
            }
        }
        if (waitForData) compose.waitUntil(10_000) { snapshots.snapshot.value.loaded }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        saveShot(name)
    }

    private fun saveShot(name: String, dialog: Boolean = false) {
        compose.mainClock.advanceTimeBy(1_000)
        if (compose.mainClock.autoAdvance) compose.waitForIdle()
        val dir = System.getProperty("honeyday.screenshotDir") ?: return
        val view = if (dialog) org.robolectric.shadows.ShadowDialog.getLatestDialog()!!.window!!.decorView else compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        File(dir).mkdirs()
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun home() = render("01_ana_sayfa") {
        HomeScreen(rememberNavController(), HomeViewModel(snapshots, UserPreferences(ApplicationProvider.getApplicationContext())))
    }
    @Test fun transactions() = render("02_islemler") { TransactionsScreen(rememberNavController(), financeVm()) }
    @Test fun transactionForm() = render("03_gider_ekle") { TransactionEditScreen(rememberNavController(), "EXPENSE", 0, financeVm()) }
    @Test fun calendar() = render("04_takvim") { CalendarScreen(rememberNavController(), financeVm()) }
    @Test fun reports() = render("05_raporlar") { ReportsScreen(rememberNavController(), ReportsViewModel(snapshots)) }
    @Test fun cards() = render("06_kartlar") { CardsScreen(rememberNavController(), financeVm()) }
    @Test fun cardDetail() = render("07_kart_detay") { CardDetailScreen(rememberNavController(), 1, financeVm()) }
    @Test fun debtDetail() = render("08_borc_detay") { ObligationDetailScreen(rememberNavController(), ObligationMode.DEBT, 1, financeVm()) }
    @Test fun budget() = render("09_butce") { BudgetScreen(rememberNavController(), financeVm()) }
    @Test fun savings() = render("10_birikim") { SavingsDetailScreen(rememberNavController(), 1, financeVm()) }
    @Test fun recurring() = render("11_duzenli_odemeler") { RecurringScreen(rememberNavController(), financeVm()) }
    @Test fun reminderForm() = render("12_hatirlatici") { ReminderEditScreen(rememberNavController(), 0, -1, financeVm()) }
    @Test fun accounts() = render("13_hesaplar") { AccountsScreen(rememberNavController(), financeVm()) }
    @Test fun settings() = render("16_ayarlar", waitForData = false) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UserPreferences(ctx)
        com.honeyday.app.ui.screens.settings.SettingsScreen(
            rememberNavController(),
            com.honeyday.app.ui.screens.settings.SettingsViewModel(
                prefs, com.honeyday.app.backup.BackupManager(ctx, db, FakeScheduler()), DemoDataSeeder(repo), snapshots,
                com.honeyday.app.notifications.AlarmReminderScheduler(ctx) { db }, com.honeyday.app.security.LockManager(prefs),
            ),
        )
    }

    @Test fun installmentForm() = render("17_taksitli_harcama") { com.honeyday.app.ui.screens.cards.CardTransactionEditScreen(rememberNavController(), 1, 5, "PURCHASE", financeVm()) }

    /** Kart ödeme diyaloğu: Robolectric diyalog penceresini çizemediği için diyalog, kart detayının üstünde gerçek boyutlarıyla gösterilir. */
    @Test fun cardPaymentDialogLook() = render("15_kart_odeme") {
        val s by snapshots.snapshot.collectAsState()
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
            CardDetailScreen(rememberNavController(), 1, financeVm())
            s.cardSummaries(com.honeyday.app.core.DateUtils.today()).firstOrNull()?.let { sm ->
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    androidx.compose.material3.Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                        color = com.honeyday.app.ui.theme.HoneyColors.Background,
                        modifier = androidx.compose.ui.Modifier.padding(horizontal = 24.dp),
                    ) {
                        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(24.dp)) {
                            androidx.compose.material3.Text("${sm.card.cardName} ödemesi", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                            androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(16.dp))
                            com.honeyday.app.ui.screens.cards.CardPaymentContent(sm, s.accounts)
                        }
                    }
                }
            }
        }
    }

    @Test fun more() = render("14_menu") { MoreScreen(rememberNavController(), financeVm()) }
}
