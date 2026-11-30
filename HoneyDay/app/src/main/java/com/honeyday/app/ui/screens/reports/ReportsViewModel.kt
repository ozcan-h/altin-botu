package com.honeyday.app.ui.screens.reports

import androidx.lifecycle.viewModelScope
import com.honeyday.app.core.Money
import com.honeyday.app.data.repository.SnapshotRepository
import com.honeyday.app.domain.BudgetCalculator
import com.honeyday.app.domain.BudgetStatus
import com.honeyday.app.domain.CardCalculator
import com.honeyday.app.domain.FinanceCalculator
import com.honeyday.app.domain.MonthTotals
import com.honeyday.app.ui.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import javax.inject.Inject

data class CategorySlice(val categoryId: Long?, val name: String, val iconKey: String?, val amount: Long, val previous: Long)

data class ReportState(
    val month: YearMonth = YearMonth.now(),
    val totals: MonthTotals = MonthTotals(0, 0),
    val previous: MonthTotals = MonthTotals(0, 0),
    val categories: List<CategorySlice> = emptyList(),
    val history: List<Pair<YearMonth, MonthTotals>> = emptyList(),
    val debtChange: Long = 0,
    val receivableChange: Long = 0,
    val cardUsed: Long = 0,
    val cardLimit: Long = 0,
    val budgets: List<BudgetStatus> = emptyList(),
    val loaded: Boolean = false,
) {
    val savings: Long get() = totals.income - totals.expense
    val savingsRate: Int get() = if (totals.income > 0) ((savings * 100) / totals.income).toInt() else 0
    val cardUtilization: Int get() = Money.percent(cardUsed, cardLimit)
}

/** Seçilen ay için rapor hesaplamaları (bir önceki ayla karşılaştırmalı). */
@HiltViewModel
class ReportsViewModel @Inject constructor(snapshots: SnapshotRepository) : BaseViewModel() {
    val month = MutableStateFlow(YearMonth.now())

    val state: StateFlow<ReportState> = combine(snapshots.snapshot, month) { s, ym ->
        val start = ym.atDay(1)
        val end = ym.atEndOfMonth()
        val prev = ym.minusMonths(1)
        val totals = FinanceCalculator.monthTotals(s.transactions, s.cardTransactions, start, end)
        val previous = FinanceCalculator.monthTotals(s.transactions, s.cardTransactions, prev.atDay(1), prev.atEndOfMonth())
        val cats = FinanceCalculator.expenseByCategory(s.transactions, s.cardTransactions, start, end)
        val prevCats = FinanceCalculator.expenseByCategory(s.transactions, s.cardTransactions, prev.atDay(1), prev.atEndOfMonth())
        val slices = (cats.keys + prevCats.keys).distinct().map { id ->
            val c = id?.let { s.categoryById[it] }
            CategorySlice(id, c?.name ?: "Kategorisiz", c?.iconKey, (cats[id] ?: 0L).coerceAtLeast(0), (prevCats[id] ?: 0L).coerceAtLeast(0))
        }.filter { it.amount > 0 || it.previous > 0 }.sortedByDescending { it.amount }
        val history = (5 downTo 0).map { back ->
            val m = ym.minusMonths(back.toLong())
            m to FinanceCalculator.monthTotals(s.transactions, s.cardTransactions, m.atDay(1), m.atEndOfMonth())
        }
        val activeCards = s.cards.filter { !it.isArchived }
        val cardUsed = activeCards.sumOf { CardCalculator.debtAsOf(it, s.cardTransactions.filter { t -> t.cardId == it.id },
            s.cardPayments.filter { p -> p.cardId == it.id }, end).coerceAtLeast(0) }
        ReportState(
            month = ym, totals = totals, previous = previous, categories = slices, history = history,
            debtChange = FinanceCalculator.debtChange(s.debts, s.debtPayments, start, end),
            receivableChange = FinanceCalculator.receivableChange(s.receivables, s.collections, start, end),
            cardUsed = cardUsed, cardLimit = activeCards.sumOf { it.limit },
            budgets = BudgetCalculator.statuses(s.budgets, s.categories, cats),
            loaded = s.loaded,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReportState())

    fun setMonth(ym: YearMonth) { month.value = ym }
}
