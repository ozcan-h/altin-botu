package com.honeyday.app.data.repository

import androidx.room.withTransaction
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.RepeatType
import com.honeyday.app.data.db.AccountEntity
import com.honeyday.app.data.db.BudgetEntity
import com.honeyday.app.data.db.CardPaymentEntity
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.data.db.CategoryEntity
import com.honeyday.app.data.db.CategoryKind
import com.honeyday.app.data.db.CreditCardEntity
import com.honeyday.app.data.db.DebtEntity
import com.honeyday.app.data.db.DebtPaymentEntity
import com.honeyday.app.data.db.HoneyDayDatabase
import com.honeyday.app.data.db.ReceivableCollectionEntity
import com.honeyday.app.data.db.ReceivableEntity
import com.honeyday.app.data.db.RecurringPaymentEntity
import com.honeyday.app.data.db.ReminderCategory
import com.honeyday.app.data.db.ReminderEntity
import com.honeyday.app.data.db.SavingsGoalEntity
import com.honeyday.app.data.db.SavingsTransactionEntity
import com.honeyday.app.data.db.SpecialDateEntity
import com.honeyday.app.data.db.TransactionEntity
import com.honeyday.app.data.db.TxType
import com.honeyday.app.domain.RecurringLogic
import com.honeyday.app.domain.ReminderScheduler
import com.honeyday.app.domain.SavingsCalculator
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bütün finansal yazma işlemleri. Her çok adımlı işlem tek bir veritabanı transaction'ı
 * içinde yapılır; doğrulama hataları [FinanceException] olarak fırlatılır.
 */
@Singleton
class FinanceRepository @Inject constructor(
    private val db: HoneyDayDatabase,
    private val scheduler: ReminderScheduler,
) {
    companion object { const val MAX_INSTALLMENTS = 36 }

    private val accounts = db.accountDao()
    private val categories = db.categoryDao()
    private val transactions = db.transactionDao()
    private val debts = db.debtDao()
    private val receivables = db.receivableDao()
    private val cards = db.cardDao()
    private val budgets = db.budgetDao()
    private val savings = db.savingsDao()
    private val reminders = db.reminderDao()
    private val recurring = db.recurringPaymentDao()
    private val specialDates = db.specialDateDao()

    // ---------------- Hesaplar ----------------

    suspend fun saveAccount(a: AccountEntity): Long {
        require(a.name.isNotBlank()) { "Hesap adı boş olamaz" }
        return if (a.id == 0L) accounts.insert(a.copy(name = a.name.trim(), bankName = a.bankName.trim()))
        else { accounts.update(a.copy(name = a.name.trim(), bankName = a.bankName.trim())); a.id }
    }

    suspend fun deleteAccount(id: Long) = db.withTransaction {
        val a = accounts.getById(id) ?: return@withTransaction
        require(accounts.movementCount(id) == 0) {
            "Bu hesaba bağlı hareketler var. Finansal bütünlük için silinemez; bunun yerine arşivleyebilirsiniz."
        }
        accounts.delete(a)
    }

    suspend fun setAccountArchived(id: Long, archived: Boolean) {
        val a = accounts.getById(id) ?: return
        accounts.update(a.copy(isArchived = archived))
    }

    // ---------------- Gelir / Gider / Transfer ----------------

    suspend fun saveTransaction(t: TransactionEntity): Long = db.withTransaction {
        require(t.title.isNotBlank()) { "İşlem adı boş olamaz" }
        require(t.amount > 0) { "Tutar sıfırdan büyük olmalı" }
        require(accounts.getById(t.accountId) != null) { "Lütfen bir hesap seçin" }
        val fixed = when (t.type) {
            TxType.TRANSFER -> {
                require(t.toAccountId != null) { "Hedef hesap seçin" }
                require(t.toAccountId != t.accountId) { "Kaynak ve hedef hesap aynı olamaz" }
                require(accounts.getById(t.toAccountId!!) != null) { "Hedef hesap bulunamadı" }
                t.copy(categoryId = null)
            }
            TxType.INCOME, TxType.EXPENSE -> {
                t.categoryId?.let { cid ->
                    val cat = categories.getAll().firstOrNull { it.id == cid }
                    val expected = if (t.type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                    require(cat != null && cat.kind == expected) { "Kategori işlem türüyle uyumlu değil" }
                }
                t.copy(toAccountId = null)
            }
        }.copy(title = t.title.trim())
        if (fixed.id == 0L) transactions.insert(fixed) else { transactions.update(fixed); fixed.id }
    }

    suspend fun deleteTransaction(id: Long) {
        transactions.getById(id)?.let { transactions.delete(it) }
    }

    suspend fun getTransaction(id: Long) = transactions.getById(id)

    // ---------------- Borçlar ----------------

    suspend fun saveDebt(d: DebtEntity, createReminder: Boolean): Long = db.withTransaction {
        require(d.creditor.isNotBlank()) { "Borçlu olunan kişi/kurum boş olamaz" }
        require(d.amount > 0) { "Borç tutarı sıfırdan büyük olmalı" }
        require(d.dueDate == null || !d.dueDate.isBefore(d.date)) { "Son ödeme tarihi borç tarihinden önce olamaz" }
        val id = if (d.id == 0L) debts.insert(d.copy(creditor = d.creditor.trim()))
        else {
            val paid = debts.getPayments(d.id).sumOf { it.amount }
            require(d.amount >= paid) { "Borç tutarı yapılan ödemelerden (${com.honeyday.app.core.Money.format(paid)}) az olamaz" }
            debts.update(d.copy(creditor = d.creditor.trim())); d.id
        }
        if (createReminder && d.dueDate != null && reminders.getActiveForDebt(id).isEmpty()) {
            val rid = reminders.insert(
                ReminderEntity(
                    title = "${d.creditor.trim()} borç ödemesi",
                    description = d.description,
                    date = d.dueDate, timeMinutes = 10 * 60,
                    category = ReminderCategory.DEBT_PAYMENT,
                    notifyOffsetMinutes = 1440, debtId = id,
                )
            )
            reminders.getById(rid)?.let { scheduler.schedule(it) }
        }
        id
    }

    suspend fun deleteDebt(id: Long) = db.withTransaction {
        val d = debts.getById(id) ?: return@withTransaction
        reminders.getActiveForDebt(id).forEach { scheduler.cancel(it.id) }
        debts.delete(d) // ödemeler CASCADE ile silinir
    }

    suspend fun addDebtPayment(p: DebtPaymentEntity) = db.withTransaction {
        val debt = debts.getById(p.debtId) ?: throw FinanceException("Borç bulunamadı")
        require(p.amount > 0) { "Ödeme tutarı sıfırdan büyük olmalı" }
        val paid = debts.getPayments(p.debtId).sumOf { it.amount }
        val remaining = debt.amount - paid
        require(p.amount <= remaining) { "Ödeme kalan borçtan (${com.honeyday.app.core.Money.format(remaining)}) fazla olamaz" }
        p.accountId?.let { require(accounts.getById(it) != null) { "Hesap bulunamadı" } }
        debts.insertPayment(p)
        if (p.amount == remaining) {
            // Borç kapandı: bağlı hatırlatıcıları tamamla
            reminders.getActiveForDebt(debt.id).forEach {
                reminders.update(it.copy(isCompleted = true, completedAt = System.currentTimeMillis()))
                scheduler.cancel(it.id)
            }
        }
    }

    suspend fun deleteDebtPayment(p: DebtPaymentEntity) = debts.deletePayment(p)

    // ---------------- Alacaklar ----------------

    suspend fun saveReceivable(r: ReceivableEntity, createReminder: Boolean): Long = db.withTransaction {
        require(r.debtor.isNotBlank()) { "Kişi adı boş olamaz" }
        require(r.amount > 0) { "Alacak tutarı sıfırdan büyük olmalı" }
        require(r.expectedDate == null || !r.expectedDate.isBefore(r.date)) { "Tahsilat tarihi alacak tarihinden önce olamaz" }
        val id = if (r.id == 0L) receivables.insert(r.copy(debtor = r.debtor.trim()))
        else {
            val got = receivables.getCollections(r.id).sumOf { it.amount }
            require(r.amount >= got) { "Alacak tutarı tahsil edilenden (${com.honeyday.app.core.Money.format(got)}) az olamaz" }
            receivables.update(r.copy(debtor = r.debtor.trim())); r.id
        }
        if (createReminder && r.expectedDate != null && reminders.getActiveForReceivable(id).isEmpty()) {
            val rid = reminders.insert(
                ReminderEntity(
                    title = "${r.debtor.trim()} alacak tahsilatı",
                    description = r.description,
                    date = r.expectedDate, timeMinutes = 10 * 60,
                    category = ReminderCategory.OTHER,
                    notifyOffsetMinutes = 1440, receivableId = id,
                )
            )
            reminders.getById(rid)?.let { scheduler.schedule(it) }
        }
        id
    }

    suspend fun deleteReceivable(id: Long) = db.withTransaction {
        val r = receivables.getById(id) ?: return@withTransaction
        reminders.getActiveForReceivable(id).forEach { scheduler.cancel(it.id) }
        receivables.delete(r)
    }

    suspend fun addCollection(c: ReceivableCollectionEntity) = db.withTransaction {
        val r = receivables.getById(c.receivableId) ?: throw FinanceException("Alacak bulunamadı")
        require(c.amount > 0) { "Tahsilat tutarı sıfırdan büyük olmalı" }
        val got = receivables.getCollections(c.receivableId).sumOf { it.amount }
        val remaining = r.amount - got
        require(c.amount <= remaining) { "Tahsilat kalan alacaktan (${com.honeyday.app.core.Money.format(remaining)}) fazla olamaz" }
        c.accountId?.let { require(accounts.getById(it) != null) { "Hesap bulunamadı" } }
        receivables.insertCollection(c)
        if (c.amount == remaining) {
            reminders.getActiveForReceivable(r.id).forEach {
                reminders.update(it.copy(isCompleted = true, completedAt = System.currentTimeMillis()))
                scheduler.cancel(it.id)
            }
        }
    }

    suspend fun deleteCollection(c: ReceivableCollectionEntity) = receivables.deleteCollection(c)

    // ---------------- Kredi kartları ----------------

    suspend fun saveCard(c: CreditCardEntity): Long {
        require(c.cardName.isNotBlank()) { "Kart adı boş olamaz" }
        require(c.bankName.isNotBlank()) { "Banka adı boş olamaz" }
        require(c.limit > 0) { "Kart limiti sıfırdan büyük olmalı" }
        require(c.openingDebt >= 0) { "Mevcut borç negatif olamaz" }
        require(c.openingStatementDebt in 0..c.openingDebt) { "Ekstreye ait kısım mevcut borçtan büyük olamaz" }
        require(c.statementDay in 1..31 && c.dueDay in 1..31) { "Gün değerleri 1-31 arasında olmalı" }
        require(c.minPaymentPercent in 0..100) { "Asgari ödeme oranı 0-100 arasında olmalı" }
        val fixed = c.copy(cardName = c.cardName.trim(), bankName = c.bankName.trim())
        return if (c.id == 0L) cards.insert(fixed) else { cards.update(fixed); c.id }
    }

    suspend fun deleteCard(id: Long) = db.withTransaction {
        val c = cards.getById(id) ?: return@withTransaction
        require(cards.movementCount(id) == 0) {
            "Bu karta ait harcama/ödeme kayıtları var. Finansal bütünlük için silinemez; arşivleyebilirsiniz."
        }
        cards.delete(c)
    }

    suspend fun setCardArchived(id: Long, archived: Boolean) {
        val c = cards.getById(id) ?: return
        cards.update(c.copy(isArchived = archived))
    }

    /** Kart harcaması veya iadesi. Harcama gider olarak sayılır; iade gideri azaltır. */
    suspend fun saveCardTransaction(t: CardTransactionEntity): Long {
        require(t.title.isNotBlank()) { "Açıklama / işlem adı boş olamaz" }
        require(t.amount > 0) { "Tutar sıfırdan büyük olmalı" }
        require(cards.getById(t.cardId) != null) { "Kart bulunamadı" }
        require(t.installments in 1..MAX_INSTALLMENTS) { "Taksit sayısı 1-$MAX_INSTALLMENTS arasında olmalı" }
        require(t.installments == 1 || t.amount >= t.installments) { "Tutar taksit sayısından küçük olamaz" }
        val fixed = t.copy(title = t.title.trim(), installments = if (t.type == CardTxType.REFUND) 1 else t.installments)
        return if (t.id == 0L) cards.insertTransaction(fixed) else { cards.updateTransaction(fixed); t.id }
    }

    suspend fun deleteCardTransaction(id: Long) {
        cards.getTransaction(id)?.let { cards.deleteTransaction(it) }
    }

    suspend fun getCardTransaction(id: Long) = cards.getTransaction(id)

    /**
     * Kart ödemesi: hesaptan karta borç kapatma işlemidir. Hesap bakiyesi ve kart borcu
     * birlikte azalır; GİDER OLARAK YAZILMAZ (harcama zaten gider olarak sayıldı).
     */
    suspend fun payCard(p: CardPaymentEntity): Long = db.withTransaction {
        require(p.amount > 0) { "Ödeme tutarı sıfırdan büyük olmalı" }
        require(cards.getById(p.cardId) != null) { "Kart bulunamadı" }
        require(accounts.getById(p.accountId) != null) { "Ödemenin yapılacağı hesabı seçin" }
        cards.insertPayment(p)
    }

    suspend fun deleteCardPayment(p: CardPaymentEntity) = cards.deletePayment(p)

    // ---------------- Bütçe ----------------

    suspend fun saveBudget(categoryId: Long, limit: Long) {
        require(limit > 0) { "Bütçe tutarı sıfırdan büyük olmalı" }
        val existing = budgets.getForCategory(categoryId)
        budgets.upsert(BudgetEntity(id = existing?.id ?: 0, categoryId = categoryId, monthlyLimit = limit))
    }

    suspend fun deleteBudget(b: BudgetEntity) = budgets.delete(b)

    // ---------------- Birikim ----------------

    suspend fun saveGoal(g: SavingsGoalEntity): Long {
        require(g.name.isNotBlank()) { "Hedef adı boş olamaz" }
        require(g.targetAmount > 0) { "Hedef tutar sıfırdan büyük olmalı" }
        val fixed = g.copy(name = g.name.trim())
        return if (g.id == 0L) savings.insertGoal(fixed) else { savings.updateGoal(fixed); g.id }
    }

    suspend fun deleteGoal(id: Long) {
        savings.getGoal(id)?.let { savings.deleteGoal(it) }
    }

    /** [amount] pozitif: ekleme, [withdraw] true ise çıkarma. */
    suspend fun addSavings(goalId: Long, amount: Long, withdraw: Boolean, date: LocalDate, note: String) = db.withTransaction {
        require(amount > 0) { "Tutar sıfırdan büyük olmalı" }
        require(savings.getGoal(goalId) != null) { "Hedef bulunamadı" }
        if (withdraw) {
            val saved = savings.balance(goalId)
            require(SavingsCalculator.canWithdraw(saved, amount)) { "Çıkarılacak tutar mevcut birikimi aşamaz" }
        }
        savings.insertTransaction(SavingsTransactionEntity(goalId = goalId, amount = if (withdraw) -amount else amount, date = date, note = note))
    }

    suspend fun deleteSavingsTransaction(t: SavingsTransactionEntity) = db.withTransaction {
        // Bir eklemenin silinmesi bakiyeyi negatife düşürmemeli
        val saved = savings.balance(t.goalId)
        require(saved - t.amount >= 0) { "Bu kayıt silinirse birikim negatife düşer" }
        savings.deleteTransaction(t)
    }

    // ---------------- Tekrarlayan ödemeler ----------------

    suspend fun saveRecurring(p: RecurringPaymentEntity, startFromToday: Boolean = true): Long {
        require(p.name.isNotBlank()) { "Ödeme adı boş olamaz" }
        require(p.amount > 0) { "Tutar sıfırdan büyük olmalı" }
        require(p.repeat != RepeatType.NONE) { "Tekrarlama aralığı seçin" }
        require(p.repeatInterval >= 1) { "Tekrar aralığı en az 1 olmalı" }
        require(p.endDate == null || !p.endDate.isBefore(p.startDate)) { "Bitiş tarihi başlangıçtan önce olamaz" }
        val today = DateUtils.today()
        return if (p.id == 0L) {
            recurring.insert(RecurringLogic.initialize(p.copy(name = p.name.trim()), today, startFromToday))
        } else {
            val old = recurring.getById(p.id) ?: throw FinanceException("Plan bulunamadı")
            val scheduleChanged = old.startDate != p.startDate || old.repeat != p.repeat ||
                old.repeatInterval != p.repeatInterval || old.endDate != p.endDate
            val updated = if (scheduleChanged) RecurringLogic.initialize(p, today, true) else p
            recurring.update(updated.copy(name = p.name.trim())); p.id
        }
    }

    suspend fun deleteRecurring(id: Long) {
        recurring.getById(id)?.let { recurring.delete(it) } // gerçekleşmiş ödemeler korunur (SET NULL)
    }

    /** "Ödendi": gider işlemi oluşturur ve planı bir sonraki vadeye taşır (tek transaction). */
    suspend fun markRecurringPaid(id: Long, amount: Long, date: LocalDate, accountId: Long) = db.withTransaction {
        val p = recurring.getById(id) ?: throw FinanceException("Plan bulunamadı")
        require(p.isActive) { "Bu plan tamamlanmış" }
        require(amount > 0) { "Tutar sıfırdan büyük olmalı" }
        require(accounts.getById(accountId) != null) { "Ödemenin yapıldığı hesabı seçin" }
        transactions.insert(
            TransactionEntity(
                title = p.name, amount = amount, date = date, type = TxType.EXPENSE,
                categoryId = p.categoryId, accountId = accountId,
                description = "Düzenli ödeme (${DateUtils.formatDate(p.nextDueDate)} vadesi)",
                recurringPaymentId = p.id,
            )
        )
        recurring.update(RecurringLogic.advance(p))
    }

    suspend fun skipRecurring(id: Long) {
        val p = recurring.getById(id) ?: return
        recurring.update(RecurringLogic.advance(p))
    }

    // ---------------- Hatırlatıcılar ----------------

    suspend fun saveReminder(r: ReminderEntity): Long {
        require(r.title.isNotBlank()) { "Başlık boş olamaz" }
        require(r.timeMinutes in 0 until 24 * 60) { "Geçersiz saat" }
        require(r.notifyOffsetMinutes >= 0) { "Geçersiz bildirim zamanı" }
        require(r.repeat != RepeatType.CUSTOM_DAYS || r.repeatInterval >= 1) { "Özel aralık en az 1 gün olmalı" }
        val id = if (r.id == 0L) reminders.insert(r.copy(title = r.title.trim()))
        else {
            val old = reminders.getById(r.id)
            // Zamanlama değiştiyse bildirim geçmişini sıfırla ki yeni tarih için bildirim gelsin
            val reset = old != null && (old.date != r.date || old.timeMinutes != r.timeMinutes ||
                old.repeat != r.repeat || old.repeatInterval != r.repeatInterval || old.notifyOffsetMinutes != r.notifyOffsetMinutes)
            reminders.update(if (reset) r.copy(title = r.title.trim(), lastNotifiedDate = null) else r.copy(title = r.title.trim()))
            r.id
        }
        reminders.getById(id)?.let { scheduler.schedule(it) }
        return id
    }

    suspend fun deleteReminder(id: Long) {
        val r = reminders.getById(id) ?: return
        scheduler.cancel(id)
        reminders.delete(r)
    }

    /**
     * Hatırlatıcıyı tamamlar. Tek seferlikler tamamlandı olarak işaretlenir; tekrarlayanlar için
     * tamamlanan tekrar geçmişe bir kopya olarak kaydedilir ve hatırlatıcı sonraki tekrara geçer.
     */
    suspend fun completeReminder(id: Long, today: LocalDate = DateUtils.today()) = db.withTransaction {
        val r = reminders.getById(id) ?: return@withTransaction
        if (r.isCompleted) return@withTransaction
        val now = System.currentTimeMillis()
        if (r.repeat == RepeatType.NONE) {
            reminders.update(r.copy(isCompleted = true, completedAt = now))
            scheduler.cancel(id)
        } else {
            val current = com.honeyday.app.domain.ReminderLogic.currentOccurrence(r) ?: return@withTransaction
            // Kaçırılan tekrarlar varsa bugüne kadarki en son tekrar tamamlanır
            val target = if (current.isAfter(today)) current
            else com.honeyday.app.core.Recurrence.occurrencesBetween(r.date, r.repeat, r.repeatInterval, current, today).lastOrNull() ?: current
            reminders.insert(
                r.copy(
                    id = 0, date = target, repeat = RepeatType.NONE, repeatInterval = 1,
                    isCompleted = true, completedAt = now, parentId = r.id,
                    lastNotifiedDate = target, lastCompletedDate = null, createdAt = now,
                )
            )
            val updated = r.copy(lastCompletedDate = target)
            reminders.update(updated)
            scheduler.schedule(updated)
        }
    }

    /** Tamamlanmış tek seferlik hatırlatıcıyı yeniden etkinleştirir. */
    suspend fun reopenReminder(id: Long) {
        val r = reminders.getById(id) ?: return
        if (r.parentId != null) return
        val updated = r.copy(isCompleted = false, completedAt = null)
        reminders.update(updated)
        scheduler.schedule(updated)
    }

    suspend fun getReminder(id: Long) = reminders.getById(id)

    // ---------------- Özel günler ----------------

    suspend fun saveSpecialDate(s: SpecialDateEntity): Long {
        require(s.title.isNotBlank()) { "Başlık boş olamaz" }
        require(s.month in 1..12) { "Geçersiz ay" }
        val maxDay = java.time.Month.of(s.month).maxLength()
        require(s.day in 1..maxDay) { "Geçersiz gün" }
        val fixed = s.copy(title = s.title.trim())
        return if (s.id == 0L) specialDates.insert(fixed) else { specialDates.update(fixed); s.id }
    }

    suspend fun deleteSpecialDate(s: SpecialDateEntity) = specialDates.delete(s)

    // ---------------- Kategoriler ----------------

    suspend fun addCategory(name: String, kind: CategoryKind): Long {
        require(name.isNotBlank()) { "Kategori adı boş olamaz" }
        val exists = categories.getAll().any { it.kind == kind && it.name.equals(name.trim(), ignoreCase = true) }
        require(!exists) { "Bu isimde bir kategori zaten var" }
        return categories.insert(CategoryEntity(name = name.trim(), kind = kind, iconKey = "custom"))
    }

    suspend fun deleteCategory(c: CategoryEntity) = db.withTransaction {
        require(!c.isDefault) { "Varsayılan kategoriler silinemez" }
        require(categories.usageCount(c.id) == 0) { "Bu kategori işlemlerde kullanılıyor; silinemez" }
        categories.delete(c) // ilgili bütçe CASCADE ile silinir
    }
}
