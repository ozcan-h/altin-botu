package com.honeyday.app.ui.screens.home

import androidx.lifecycle.viewModelScope
import com.honeyday.app.core.DateUtils
import com.honeyday.app.data.repository.SnapshotRepository
import com.honeyday.app.domain.BudgetCalculator
import com.honeyday.app.domain.BudgetLevel
import com.honeyday.app.domain.BudgetStatus
import com.honeyday.app.domain.CalendarEvent
import com.honeyday.app.domain.CalendarLogic
import com.honeyday.app.domain.FinanceCalculator
import com.honeyday.app.domain.FinanceSnapshot
import com.honeyday.app.domain.GoalProgress
import com.honeyday.app.domain.Ledger
import com.honeyday.app.domain.LedgerEntry
import com.honeyday.app.domain.MonthTotals
import com.honeyday.app.domain.NetWorth
import com.honeyday.app.settings.UserPreferences
import com.honeyday.app.ui.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class HomeState(
    val loaded: Boolean = false,
    val userName: String = "Honey",
    val snapshot: FinanceSnapshot = FinanceSnapshot(),
    val netWorth: NetWorth = NetWorth(0, 0, 0, 0),
    val month: MonthTotals = MonthTotals(0, 0),
    val upcomingPayments: List<CalendarEvent> = emptyList(),
    val upcomingReminders: List<CalendarEvent> = emptyList(),
    val recent: List<LedgerEntry> = emptyList(),
    val goals: List<GoalProgress> = emptyList(),
    val budgetAlerts: List<BudgetStatus> = emptyList(),
    val showBackupWarning: Boolean = false,
    val headerImageVersion: Long? = null,
    /** Ekstresi kesilmiş ve dönem borcu henüz ödenmemiş kartlar (ödenene kadar ana sayfada uyarı). */
    val cardAlerts: List<com.honeyday.app.domain.CardSummary> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    snapshots: SnapshotRepository,
    private val prefs: UserPreferences,
) : BaseViewModel() {

    val state: StateFlow<HomeState> = combine(snapshots.snapshot, prefs.settings) { s, settings ->
        val today = DateUtils.today()
        val ym = YearMonth.from(today)
        val start = ym.atDay(1)
        val end = ym.atEndOfMonth()
        val spending = FinanceCalculator.expenseByCategory(s.transactions, s.cardPostings, start, end)
        val now = System.currentTimeMillis()
        val lastBackup = settings.lastBackupAt
        val dismissed = settings.backupWarningDismissedAt
        val backupOld = lastBackup == null || now - lastBackup > TimeUnit.DAYS.toMillis(30)
        val dismissedRecently = dismissed != null && now - dismissed < TimeUnit.DAYS.toMillis(14)
        HomeState(
            loaded = s.loaded,
            userName = settings.userName,
            snapshot = s,
            netWorth = s.netWorth(today),
            month = FinanceCalculator.monthTotals(s.transactions, s.cardPostings, start, end),
            upcomingPayments = CalendarLogic.upcomingPayments(s, today).take(6),
            upcomingReminders = CalendarLogic.upcomingReminders(s, today).take(5),
            recent = Ledger.all(s).take(6),
            goals = s.goalProgress.filter { !it.isReached }.take(3).ifEmpty { s.goalProgress.take(2) },
            budgetAlerts = BudgetCalculator.statuses(s.budgets, s.categories, spending).filter { it.level != BudgetLevel.OK },
            showBackupWarning = !s.isEmpty && backupOld && !dismissedRecently,
            headerImageVersion = settings.headerImageVersion,
            cardAlerts = s.cardSummaries(today).filter { !it.card.isArchived && it.remainingStatementDebt > 0 }.sortedBy { it.dueDate },
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeState())

    fun dismissBackupWarning() = viewModelScope.launch { prefs.dismissBackupWarning(System.currentTimeMillis()) }
}
