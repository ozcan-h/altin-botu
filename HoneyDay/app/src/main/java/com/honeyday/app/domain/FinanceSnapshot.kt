package com.honeyday.app.domain

import com.honeyday.app.data.db.AccountEntity
import com.honeyday.app.data.db.AccountFlows
import com.honeyday.app.data.db.BudgetEntity
import com.honeyday.app.data.db.CardPaymentEntity
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CategoryEntity
import com.honeyday.app.data.db.CreditCardEntity
import com.honeyday.app.data.db.DebtEntity
import com.honeyday.app.data.db.DebtPaymentEntity
import com.honeyday.app.data.db.ReceivableCollectionEntity
import com.honeyday.app.data.db.ReceivableEntity
import com.honeyday.app.data.db.RecurringPaymentEntity
import com.honeyday.app.data.db.ReminderEntity
import com.honeyday.app.data.db.SavingsGoalEntity
import com.honeyday.app.data.db.SavingsTransactionEntity
import com.honeyday.app.data.db.SpecialDateEntity
import com.honeyday.app.data.db.TransactionEntity
import java.time.LocalDate

/**
 * Veritabanının tek bir anlık görüntüsü. Herhangi bir tablo değiştiğinde yeniden üretilir;
 * böylece kayıt eklendiği anda bütün ekranlar otomatik güncellenir.
 */
data class FinanceSnapshot(
    val accounts: List<AccountEntity> = emptyList(),
    val accountFlows: List<AccountFlows> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val receivables: List<ReceivableEntity> = emptyList(),
    val collections: List<ReceivableCollectionEntity> = emptyList(),
    val cards: List<CreditCardEntity> = emptyList(),
    val cardTransactions: List<CardTransactionEntity> = emptyList(),
    val cardPayments: List<CardPaymentEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val savingsTransactions: List<SavingsTransactionEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val recurring: List<RecurringPaymentEntity> = emptyList(),
    val specialDates: List<SpecialDateEntity> = emptyList(),
    val loaded: Boolean = false,
) {
    val categoryById: Map<Long, CategoryEntity> by lazy { categories.associateBy { it.id } }
    val accountById: Map<Long, AccountEntity> by lazy { accounts.associateBy { it.id } }
    val cardById: Map<Long, CreditCardEntity> by lazy { cards.associateBy { it.id } }

    val accountsWithBalance: List<AccountWithBalance> by lazy {
        FinanceCalculator.accountsWithBalance(accounts, accountFlows)
    }
    val debtSummaries: List<DebtSummary> by lazy { FinanceCalculator.debtSummaries(debts, debtPayments) }
    val receivableSummaries: List<ReceivableSummary> by lazy {
        FinanceCalculator.receivableSummaries(receivables, collections)
    }
    /** Gelir/gider hesapları için taksitlere açılmış kart işlemleri. */
    val cardPostings: List<CardTransactionEntity> by lazy { CardCalculator.expandForAccounting(cards, cardTransactions) }

    val goalProgress: List<GoalProgress> by lazy { SavingsCalculator.progress(goals, savingsTransactions) }

    private val cardCache = HashMap<LocalDate, List<CardSummary>>()
    fun cardSummaries(today: LocalDate): List<CardSummary> = synchronized(cardCache) {
        cardCache.getOrPut(today) { cards.map { CardCalculator.summarize(it, cardTransactions, cardPayments, today) } }
    }

    fun netWorth(today: LocalDate): NetWorth = FinanceCalculator.netWorth(
        accountsWithBalance, debtSummaries, receivableSummaries,
        CardCalculator.totalCardDebt(cardSummaries(today)),
    )

    fun categoryName(id: Long?): String = id?.let { categoryById[it]?.name } ?: "Kategorisiz"

    val isEmpty: Boolean get() = accounts.isEmpty() && cards.isEmpty() && debts.isEmpty() && receivables.isEmpty() &&
        reminders.isEmpty() && goals.isEmpty() && recurring.isEmpty()
}
