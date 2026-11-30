package com.honeyday.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Bir hesabın bakiyesini oluşturan tüm akışların toplamları (kuruş). */
data class AccountFlows(
    val accountId: Long,
    val initial: Long,
    val income: Long,
    val expense: Long,
    val transferOut: Long,
    val transferIn: Long,
    val debtReceived: Long,
    val debtPaid: Long,
    val lent: Long,
    val collected: Long,
    val cardPaid: Long,
)

data class CategorySum(val categoryId: Long?, val total: Long)

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY isArchived, type = 'CASH', name")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY name")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id")
    fun observeById(id: Long): Flow<AccountEntity?>

    @Insert
    suspend fun insert(a: AccountEntity): Long

    @Update
    suspend fun update(a: AccountEntity)

    @Delete
    suspend fun delete(a: AccountEntity)

    @Query(
        """
        SELECT a.id AS accountId, a.initialBalance AS initial,
         COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.accountId = a.id AND t.type = 'INCOME'), 0) AS income,
         COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.accountId = a.id AND t.type = 'EXPENSE'), 0) AS expense,
         COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.accountId = a.id AND t.type = 'TRANSFER'), 0) AS transferOut,
         COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.toAccountId = a.id AND t.type = 'TRANSFER'), 0) AS transferIn,
         COALESCE((SELECT SUM(d.amount) FROM debts d WHERE d.accountId = a.id), 0) AS debtReceived,
         COALESCE((SELECT SUM(p.amount) FROM debt_payments p WHERE p.accountId = a.id), 0) AS debtPaid,
         COALESCE((SELECT SUM(r.amount) FROM receivables r WHERE r.accountId = a.id), 0) AS lent,
         COALESCE((SELECT SUM(c.amount) FROM receivable_collections c WHERE c.accountId = a.id), 0) AS collected,
         COALESCE((SELECT SUM(cp.amount) FROM card_payments cp WHERE cp.accountId = a.id), 0) AS cardPaid
        FROM accounts a
        """
    )
    fun observeFlows(): Flow<List<AccountFlows>>

    @Query(
        """
        SELECT (SELECT COUNT(*) FROM transactions WHERE accountId = :id OR toAccountId = :id)
         + (SELECT COUNT(*) FROM debts WHERE accountId = :id)
         + (SELECT COUNT(*) FROM debt_payments WHERE accountId = :id)
         + (SELECT COUNT(*) FROM receivables WHERE accountId = :id)
         + (SELECT COUNT(*) FROM receivable_collections WHERE accountId = :id)
         + (SELECT COUNT(*) FROM card_payments WHERE accountId = :id)
        """
    )
    suspend fun movementCount(id: Long): Int

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(items: List<AccountEntity>)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY isDefault DESC, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun getAll(): List<CategoryEntity>

    @Insert
    suspend fun insert(c: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<CategoryEntity>)

    @Update
    suspend fun update(c: CategoryEntity)

    @Delete
    suspend fun delete(c: CategoryEntity)

    @Query(
        """
        SELECT (SELECT COUNT(*) FROM transactions WHERE categoryId = :id)
         + (SELECT COUNT(*) FROM card_transactions WHERE categoryId = :id)
         + (SELECT COUNT(*) FROM debts WHERE categoryId = :id)
        """
    )
    suspend fun usageCount(id: Long): Int

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Insert
    suspend fun insert(t: TransactionEntity): Long

    @Update
    suspend fun update(t: TransactionEntity)

    @Delete
    suspend fun delete(t: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE date BETWEEN :start AND :end ORDER BY date DESC, createdAt DESC")
    fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE date BETWEEN :start AND :end")
    suspend fun getBetween(start: LocalDate, end: LocalDate): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId OR toAccountId = :accountId ORDER BY date DESC, createdAt DESC")
    fun observeByAccount(accountId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE recurringPaymentId = :id ORDER BY date DESC")
    fun observeByRecurring(id: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions")
    suspend fun getAll(): List<TransactionEntity>

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(items: List<TransactionEntity>)
}

@Dao
interface DebtDao {
    @Insert suspend fun insert(d: DebtEntity): Long
    @Update suspend fun update(d: DebtEntity)
    @Delete suspend fun delete(d: DebtEntity)

    @Query("SELECT * FROM debts WHERE id = :id") suspend fun getById(id: Long): DebtEntity?
    @Query("SELECT * FROM debts ORDER BY date DESC, id DESC") fun observeAll(): Flow<List<DebtEntity>>
    @Query("SELECT * FROM debts") suspend fun getAll(): List<DebtEntity>

    @Insert suspend fun insertPayment(p: DebtPaymentEntity): Long
    @Delete suspend fun deletePayment(p: DebtPaymentEntity)
    @Query("SELECT * FROM debt_payments ORDER BY date DESC, id DESC") fun observeAllPayments(): Flow<List<DebtPaymentEntity>>
    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId") suspend fun getPayments(debtId: Long): List<DebtPaymentEntity>
    @Query("SELECT * FROM debt_payments") suspend fun getAllPayments(): List<DebtPaymentEntity>

    @Query("DELETE FROM debt_payments") suspend fun deleteAllPayments()
    @Query("DELETE FROM debts") suspend fun deleteAll()
    @Insert suspend fun insertAll(items: List<DebtEntity>)
    @Insert suspend fun insertAllPayments(items: List<DebtPaymentEntity>)
}

@Dao
interface ReceivableDao {
    @Insert suspend fun insert(r: ReceivableEntity): Long
    @Update suspend fun update(r: ReceivableEntity)
    @Delete suspend fun delete(r: ReceivableEntity)

    @Query("SELECT * FROM receivables WHERE id = :id") suspend fun getById(id: Long): ReceivableEntity?
    @Query("SELECT * FROM receivables ORDER BY date DESC, id DESC") fun observeAll(): Flow<List<ReceivableEntity>>
    @Query("SELECT * FROM receivables") suspend fun getAll(): List<ReceivableEntity>

    @Insert suspend fun insertCollection(c: ReceivableCollectionEntity): Long
    @Delete suspend fun deleteCollection(c: ReceivableCollectionEntity)
    @Query("SELECT * FROM receivable_collections ORDER BY date DESC, id DESC") fun observeAllCollections(): Flow<List<ReceivableCollectionEntity>>
    @Query("SELECT * FROM receivable_collections WHERE receivableId = :id") suspend fun getCollections(id: Long): List<ReceivableCollectionEntity>
    @Query("SELECT * FROM receivable_collections") suspend fun getAllCollections(): List<ReceivableCollectionEntity>

    @Query("DELETE FROM receivable_collections") suspend fun deleteAllCollections()
    @Query("DELETE FROM receivables") suspend fun deleteAll()
    @Insert suspend fun insertAll(items: List<ReceivableEntity>)
    @Insert suspend fun insertAllCollections(items: List<ReceivableCollectionEntity>)
}

@Dao
interface CardDao {
    @Insert suspend fun insert(c: CreditCardEntity): Long
    @Update suspend fun update(c: CreditCardEntity)
    @Delete suspend fun delete(c: CreditCardEntity)
    @Query("SELECT * FROM credit_cards WHERE id = :id") suspend fun getById(id: Long): CreditCardEntity?
    @Query("SELECT * FROM credit_cards ORDER BY isArchived, bankName, cardName") fun observeAll(): Flow<List<CreditCardEntity>>
    @Query("SELECT * FROM credit_cards") suspend fun getAll(): List<CreditCardEntity>

    @Insert suspend fun insertTransaction(t: CardTransactionEntity): Long
    @Update suspend fun updateTransaction(t: CardTransactionEntity)
    @Delete suspend fun deleteTransaction(t: CardTransactionEntity)
    @Query("SELECT * FROM card_transactions WHERE id = :id") suspend fun getTransaction(id: Long): CardTransactionEntity?
    @Query("SELECT * FROM card_transactions ORDER BY date DESC, createdAt DESC") fun observeAllTransactions(): Flow<List<CardTransactionEntity>>
    @Query("SELECT * FROM card_transactions") suspend fun getAllTransactions(): List<CardTransactionEntity>

    @Insert suspend fun insertPayment(p: CardPaymentEntity): Long
    @Delete suspend fun deletePayment(p: CardPaymentEntity)
    @Query("SELECT * FROM card_payments ORDER BY date DESC, id DESC") fun observeAllPayments(): Flow<List<CardPaymentEntity>>
    @Query("SELECT * FROM card_payments") suspend fun getAllPayments(): List<CardPaymentEntity>

    @Query("SELECT (SELECT COUNT(*) FROM card_transactions WHERE cardId = :id) + (SELECT COUNT(*) FROM card_payments WHERE cardId = :id)")
    suspend fun movementCount(id: Long): Int

    @Query("DELETE FROM card_payments") suspend fun deleteAllPayments()
    @Query("DELETE FROM card_transactions") suspend fun deleteAllTransactions()
    @Query("DELETE FROM credit_cards") suspend fun deleteAll()
    @Insert suspend fun insertAll(items: List<CreditCardEntity>)
    @Insert suspend fun insertAllTransactions(items: List<CardTransactionEntity>)
    @Insert suspend fun insertAllPayments(items: List<CardPaymentEntity>)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets") fun observeAll(): Flow<List<BudgetEntity>>
    @Query("SELECT * FROM budgets") suspend fun getAll(): List<BudgetEntity>
    @Upsert suspend fun upsert(b: BudgetEntity)
    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId") suspend fun getForCategory(categoryId: Long): BudgetEntity?
    @Delete suspend fun delete(b: BudgetEntity)
    @Query("DELETE FROM budgets") suspend fun deleteAll()
    @Insert suspend fun insertAll(items: List<BudgetEntity>)
}

@Dao
interface SavingsDao {
    @Insert suspend fun insertGoal(g: SavingsGoalEntity): Long
    @Update suspend fun updateGoal(g: SavingsGoalEntity)
    @Delete suspend fun deleteGoal(g: SavingsGoalEntity)
    @Query("SELECT * FROM savings_goals WHERE id = :id") suspend fun getGoal(id: Long): SavingsGoalEntity?
    @Query("SELECT * FROM savings_goals ORDER BY createdAt DESC, id DESC") fun observeGoals(): Flow<List<SavingsGoalEntity>>
    @Query("SELECT * FROM savings_goals") suspend fun getAllGoals(): List<SavingsGoalEntity>

    @Insert suspend fun insertTransaction(t: SavingsTransactionEntity): Long
    @Delete suspend fun deleteTransaction(t: SavingsTransactionEntity)
    @Query("SELECT * FROM savings_transactions ORDER BY date DESC, id DESC") fun observeTransactions(): Flow<List<SavingsTransactionEntity>>
    @Query("SELECT COALESCE(SUM(amount), 0) FROM savings_transactions WHERE goalId = :goalId") suspend fun balance(goalId: Long): Long
    @Query("SELECT * FROM savings_transactions") suspend fun getAllTransactions(): List<SavingsTransactionEntity>

    @Query("DELETE FROM savings_transactions") suspend fun deleteAllTransactions()
    @Query("DELETE FROM savings_goals") suspend fun deleteAllGoals()
    @Insert suspend fun insertAllGoals(items: List<SavingsGoalEntity>)
    @Insert suspend fun insertAllTransactions(items: List<SavingsTransactionEntity>)
}

@Dao
interface ReminderDao {
    @Insert suspend fun insert(r: ReminderEntity): Long
    @Update suspend fun update(r: ReminderEntity)
    @Delete suspend fun delete(r: ReminderEntity)
    @Query("SELECT * FROM reminders WHERE id = :id") suspend fun getById(id: Long): ReminderEntity?
    @Query("SELECT * FROM reminders ORDER BY date, timeMinutes") fun observeAll(): Flow<List<ReminderEntity>>
    @Query("SELECT * FROM reminders WHERE isCompleted = 0") suspend fun getActive(): List<ReminderEntity>
    @Query("SELECT * FROM reminders WHERE debtId = :debtId AND isCompleted = 0") suspend fun getActiveForDebt(debtId: Long): List<ReminderEntity>
    @Query("SELECT * FROM reminders WHERE receivableId = :id AND isCompleted = 0") suspend fun getActiveForReceivable(id: Long): List<ReminderEntity>
    @Query("UPDATE reminders SET lastNotifiedDate = :date WHERE id = :id") suspend fun markNotified(id: Long, date: LocalDate)
    @Query("SELECT * FROM reminders") suspend fun getAll(): List<ReminderEntity>
    @Query("DELETE FROM reminders") suspend fun deleteAll()
    @Insert suspend fun insertAll(items: List<ReminderEntity>)
}

@Dao
interface RecurringPaymentDao {
    @Insert suspend fun insert(r: RecurringPaymentEntity): Long
    @Update suspend fun update(r: RecurringPaymentEntity)
    @Delete suspend fun delete(r: RecurringPaymentEntity)
    @Query("SELECT * FROM recurring_payments WHERE id = :id") suspend fun getById(id: Long): RecurringPaymentEntity?
    @Query("SELECT * FROM recurring_payments ORDER BY isActive DESC, nextDueDate") fun observeAll(): Flow<List<RecurringPaymentEntity>>
    @Query("SELECT * FROM recurring_payments WHERE isActive = 1") suspend fun getActive(): List<RecurringPaymentEntity>
    @Query("SELECT * FROM recurring_payments") suspend fun getAll(): List<RecurringPaymentEntity>
    @Query("DELETE FROM recurring_payments") suspend fun deleteAll()
    @Insert suspend fun insertAll(items: List<RecurringPaymentEntity>)
}

@Dao
interface SpecialDateDao {
    @Insert suspend fun insert(s: SpecialDateEntity): Long
    @Update suspend fun update(s: SpecialDateEntity)
    @Delete suspend fun delete(s: SpecialDateEntity)
    @Query("SELECT * FROM special_dates ORDER BY month, day") fun observeAll(): Flow<List<SpecialDateEntity>>
    @Query("SELECT * FROM special_dates") suspend fun getAll(): List<SpecialDateEntity>
    @Query("DELETE FROM special_dates") suspend fun deleteAll()
    @Insert suspend fun insertAll(items: List<SpecialDateEntity>)
}
