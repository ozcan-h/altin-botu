package com.honeyday.app.data.repository

import com.honeyday.app.data.db.HoneyDayDatabase
import com.honeyday.app.di.ApplicationScope
import com.honeyday.app.domain.FinanceSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/** Bütün tabloları tek bir reaktif anlık görüntüde birleştirir (tek kaynak). */
@Singleton
class SnapshotRepository @Inject constructor(
    db: HoneyDayDatabase,
    @ApplicationScope scope: CoroutineScope,
) {
    private val flows: List<Flow<Any>> = listOf(
        db.accountDao().observeAll(),
        db.accountDao().observeFlows(),
        db.categoryDao().observeAll(),
        db.transactionDao().observeAll(),
        db.debtDao().observeAll(),
        db.debtDao().observeAllPayments(),
        db.receivableDao().observeAll(),
        db.receivableDao().observeAllCollections(),
        db.cardDao().observeAll(),
        db.cardDao().observeAllTransactions(),
        db.cardDao().observeAllPayments(),
        db.budgetDao().observeAll(),
        db.savingsDao().observeGoals(),
        db.savingsDao().observeTransactions(),
        db.reminderDao().observeAll(),
        db.recurringPaymentDao().observeAll(),
        db.specialDateDao().observeAll(),
    )

    @Suppress("UNCHECKED_CAST")
    val snapshot: StateFlow<FinanceSnapshot> = combine(flows) { a ->
        FinanceSnapshot(
            accounts = a[0] as List<com.honeyday.app.data.db.AccountEntity>,
            accountFlows = a[1] as List<com.honeyday.app.data.db.AccountFlows>,
            categories = a[2] as List<com.honeyday.app.data.db.CategoryEntity>,
            transactions = a[3] as List<com.honeyday.app.data.db.TransactionEntity>,
            debts = a[4] as List<com.honeyday.app.data.db.DebtEntity>,
            debtPayments = a[5] as List<com.honeyday.app.data.db.DebtPaymentEntity>,
            receivables = a[6] as List<com.honeyday.app.data.db.ReceivableEntity>,
            collections = a[7] as List<com.honeyday.app.data.db.ReceivableCollectionEntity>,
            cards = a[8] as List<com.honeyday.app.data.db.CreditCardEntity>,
            cardTransactions = a[9] as List<com.honeyday.app.data.db.CardTransactionEntity>,
            cardPayments = a[10] as List<com.honeyday.app.data.db.CardPaymentEntity>,
            budgets = a[11] as List<com.honeyday.app.data.db.BudgetEntity>,
            goals = a[12] as List<com.honeyday.app.data.db.SavingsGoalEntity>,
            savingsTransactions = a[13] as List<com.honeyday.app.data.db.SavingsTransactionEntity>,
            reminders = a[14] as List<com.honeyday.app.data.db.ReminderEntity>,
            recurring = a[15] as List<com.honeyday.app.data.db.RecurringPaymentEntity>,
            specialDates = a[16] as List<com.honeyday.app.data.db.SpecialDateEntity>,
            loaded = true,
        )
    }.stateIn(scope, SharingStarted.WhileSubscribed(10_000), FinanceSnapshot())
}
