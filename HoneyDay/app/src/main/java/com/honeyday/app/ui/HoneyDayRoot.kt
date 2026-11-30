package com.honeyday.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.honeyday.app.R
import com.honeyday.app.security.LockManager
import com.honeyday.app.settings.AppSettings
import com.honeyday.app.settings.UserPreferences
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.navigation.TabOption
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.screens.accounts.AccountDetailScreen
import com.honeyday.app.ui.screens.accounts.AccountEditScreen
import com.honeyday.app.ui.screens.accounts.AccountsScreen
import com.honeyday.app.ui.screens.budget.BudgetScreen
import com.honeyday.app.ui.screens.calendar.CalendarScreen
import com.honeyday.app.ui.screens.calendar.ReminderEditScreen
import com.honeyday.app.ui.screens.calendar.RemindersScreen
import com.honeyday.app.ui.screens.cards.CardDetailScreen
import com.honeyday.app.ui.screens.cards.CardEditScreen
import com.honeyday.app.ui.screens.cards.CardTransactionEditScreen
import com.honeyday.app.ui.screens.cards.CardsScreen
import com.honeyday.app.ui.screens.debts.ObligationDetailScreen
import com.honeyday.app.ui.screens.debts.ObligationEditScreen
import com.honeyday.app.ui.screens.debts.ObligationListScreen
import com.honeyday.app.ui.screens.debts.ObligationMode
import com.honeyday.app.ui.screens.home.HomeScreen
import com.honeyday.app.ui.screens.lock.LockScreen
import com.honeyday.app.ui.screens.more.MoreScreen
import com.honeyday.app.ui.screens.recurring.RecurringEditScreen
import com.honeyday.app.ui.screens.recurring.RecurringScreen
import com.honeyday.app.ui.screens.reports.ReportsScreen
import com.honeyday.app.ui.screens.savings.SavingsDetailScreen
import com.honeyday.app.ui.screens.savings.SavingsEditScreen
import com.honeyday.app.ui.screens.savings.SavingsScreen
import com.honeyday.app.ui.screens.settings.CategoriesScreen
import com.honeyday.app.ui.screens.settings.PinSetupScreen
import com.honeyday.app.ui.screens.settings.SettingsScreen
import com.honeyday.app.ui.screens.settings.SpecialDatesScreen
import com.honeyday.app.ui.screens.transactions.TransactionEditScreen
import com.honeyday.app.ui.screens.transactions.TransactionsScreen
import com.honeyday.app.ui.theme.HoneyColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("SnackbarHostState yok") }

/** Şu an alt menüde bulunan ekran rotaları. */
val LocalTabRoutes = androidx.compose.runtime.compositionLocalOf { TabOption.bar(TabOption.DEFAULT).map { it.route }.toSet() }

/** Ekran alt menüdeyse geri düğmesi gösterilmez; değilse geri gider. */
@Composable
fun tabAwareBack(nav: NavController, route: String): (() -> Unit)? =
    if (route in LocalTabRoutes.current) null else ({ nav.popBackStack() })

@HiltViewModel
class RootViewModel @Inject constructor(
    val lockManager: LockManager,
    private val prefs: UserPreferences,
) : androidx.lifecycle.ViewModel() {
    val settings: StateFlow<AppSettings?> = prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    fun finishOnboarding(name: String) = viewModelScope.launch {
        prefs.setUserName(name)
        prefs.setOnboardingDone()
    }
}

/** ViewModel olaylarını dinler: mesajları snackbar'da gösterir, Done olayında ekranı kapatır. */
@Composable
fun EventEffect(events: Flow<UiEvent>, onDone: () -> Unit = {}) {
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(events) {
        events.collect { e ->
            when (e) {
                is UiEvent.Message -> scope.launch { snackbar.showSnackbar(e.text) }
                is UiEvent.Done -> {
                    e.text?.let { scope.launch { snackbar.showSnackbar(it) } }
                    onDone()
                }
            }
        }
    }
}

fun NavController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun HoneyDayRoot(pendingRoute: StateFlow<String?>, onRouteConsumed: () -> Unit) {
    val vm: RootViewModel = hiltViewModel()
    val locked by vm.lockManager.locked.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val route by pendingRoute.collectAsState()
    val tabs = TabOption.bar(TabOption.parse(settings?.bottomTabs))
    val tabRoutes = tabs.map { it.route }.toSet()

    LaunchedEffect(route, locked) {
        val r = route
        if (r != null && !locked) {
            runCatching { nav.navigate(r) }
            onRouteConsumed()
        }
    }

    CompositionLocalProvider(LocalSnackbar provides snackbar, LocalTabRoutes provides tabRoutes) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = HoneyColors.Background,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    if (currentRoute in tabRoutes) {
                        NavigationBar(containerColor = androidx.compose.ui.graphics.Color.White, tonalElevation = 0.dp) {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = { nav.navigateTab(tab.route) },
                                    icon = { Icon(tab.icon, tab.label) },
                                    label = { Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelSmall.copy(fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp))) },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = HoneyColors.Honey,
                                        selectedIconColor = HoneyColors.Text,
                                        selectedTextColor = HoneyColors.Text,
                                        unselectedIconColor = HoneyColors.TextSoft,
                                        unselectedTextColor = HoneyColors.TextSoft,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
                    graph(nav)
                }
            }

            AnimatedVisibility(locked, enter = fadeIn(), exit = fadeOut()) { LockScreen() }

            val s = settings
            if (s != null && !s.onboardingDone && !locked) OnboardingDialog(onFinish = vm::finishOnboarding)
        }
    }
}

private fun androidx.navigation.NavGraphBuilder.graph(nav: NavController) {
    val idArg = navArgument("id") { type = NavType.LongType; defaultValue = 0L }
    composable(Routes.HOME) { HomeScreen(nav) }
    composable(Routes.TRANSACTIONS) { TransactionsScreen(nav) }
    composable(Routes.CALENDAR) { CalendarScreen(nav) }
    composable(Routes.REPORTS) { ReportsScreen(nav) }
    composable(Routes.MORE) { MoreScreen(nav) }

    composable(Routes.TRANSACTION_EDIT, listOf(navArgument("type") { type = NavType.StringType; defaultValue = "EXPENSE" }, idArg)) {
        TransactionEditScreen(nav, it.arguments?.getString("type") ?: "EXPENSE", it.arguments?.getLong("id") ?: 0)
    }

    composable(Routes.ACCOUNTS) { AccountsScreen(nav) }
    composable(Routes.ACCOUNT_EDIT, listOf(idArg)) { AccountEditScreen(nav, it.arguments?.getLong("id") ?: 0) }
    composable(Routes.ACCOUNT_DETAIL, listOf(idArg)) { AccountDetailScreen(nav, it.arguments?.getLong("id") ?: 0) }

    composable(Routes.CARDS) { CardsScreen(nav) }
    composable(Routes.CARD_EDIT, listOf(idArg)) { CardEditScreen(nav, it.arguments?.getLong("id") ?: 0) }
    composable(Routes.CARD_DETAIL, listOf(idArg)) { CardDetailScreen(nav, it.arguments?.getLong("id") ?: 0) }
    composable(
        Routes.CARD_TX_EDIT,
        listOf(
            navArgument("cardId") { type = NavType.LongType; defaultValue = 0L }, idArg,
            navArgument("type") { type = NavType.StringType; defaultValue = "PURCHASE" },
        ),
    ) {
        CardTransactionEditScreen(nav, it.arguments?.getLong("cardId") ?: 0, it.arguments?.getLong("id") ?: 0, it.arguments?.getString("type") ?: "PURCHASE")
    }

    composable(Routes.DEBTS) { ObligationListScreen(nav, ObligationMode.DEBT) }
    composable(Routes.DEBT_EDIT, listOf(idArg)) { ObligationEditScreen(nav, ObligationMode.DEBT, it.arguments?.getLong("id") ?: 0) }
    composable(Routes.DEBT_DETAIL, listOf(idArg)) { ObligationDetailScreen(nav, ObligationMode.DEBT, it.arguments?.getLong("id") ?: 0) }
    composable(Routes.RECEIVABLES) { ObligationListScreen(nav, ObligationMode.RECEIVABLE) }
    composable(Routes.RECEIVABLE_EDIT, listOf(idArg)) { ObligationEditScreen(nav, ObligationMode.RECEIVABLE, it.arguments?.getLong("id") ?: 0) }
    composable(Routes.RECEIVABLE_DETAIL, listOf(idArg)) { ObligationDetailScreen(nav, ObligationMode.RECEIVABLE, it.arguments?.getLong("id") ?: 0) }

    composable(Routes.REMINDERS) { RemindersScreen(nav) }
    composable(Routes.REMINDER_EDIT, listOf(idArg, navArgument("date") { type = NavType.LongType; defaultValue = -1L })) {
        ReminderEditScreen(nav, it.arguments?.getLong("id") ?: 0, it.arguments?.getLong("date") ?: -1)
    }

    composable(Routes.RECURRING) { RecurringScreen(nav) }
    composable(Routes.RECURRING_EDIT, listOf(idArg)) { RecurringEditScreen(nav, it.arguments?.getLong("id") ?: 0) }

    composable(Routes.BUDGETS) { BudgetScreen(nav) }

    composable(Routes.SAVINGS) { SavingsScreen(nav) }
    composable(Routes.SAVINGS_EDIT, listOf(idArg)) { SavingsEditScreen(nav, it.arguments?.getLong("id") ?: 0) }
    composable(Routes.SAVINGS_DETAIL, listOf(idArg)) { SavingsDetailScreen(nav, it.arguments?.getLong("id") ?: 0) }

    composable(Routes.SPECIAL_DATES) { SpecialDatesScreen(nav) }
    composable(Routes.SETTINGS) { SettingsScreen(nav) }
    composable(Routes.PIN_SETUP) { PinSetupScreen(nav) }
    composable(Routes.CATEGORIES) { CategoriesScreen(nav) }
}

@Composable
private fun OnboardingDialog(onFinish: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var step by rememberSaveable { mutableStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onFinish(name) }
    AlertDialog(
        onDismissRequest = {},
        containerColor = HoneyColors.Background,
        icon = { Image(painterResource(if (step == 0) R.drawable.art_pooh_bear else R.drawable.art_honey_jar), null, Modifier.size(120.dp)) },
        title = { Text(if (step == 0) "HoneyDay'e hoş geldin! 🍯" else "Önemli: Yedekleme", fontWeight = FontWeight.Bold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (step == 0) {
                    Text("Paranı, borçlarını, kartlarını ve hatırlatmalarını tek bir tatlı yerde topla. Sana nasıl hitap edelim?",
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    HoneyTextField(name, { name = it.take(24) }, "Adın (opsiyonel)", placeholder = "Honey")
                } else {
                    Text(
                        "HoneyDay tamamen çevrimdışı çalışır; verilerin yalnızca bu cihazda, şifreli olarak saklanır. " +
                            "Uygulama kaldırılırsa veya telefon sıfırlanırsa veriler KAYBOLUR.\n\n" +
                            "Ayarlar > Yedekleme bölümünden düzenli olarak şifreli yedek alıp güvenli bir yere (ör. bilgisayarın) kaydetmeyi unutma.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (step == 0) step = 1
                else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else onFinish(name)
            }) { Text(if (step == 0) "Devam" else "Anladım, başlayalım", fontWeight = FontWeight.Bold, color = HoneyColors.Brown) }
        },
    )
}
