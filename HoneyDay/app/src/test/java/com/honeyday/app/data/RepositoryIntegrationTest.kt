package com.honeyday.app.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.honeyday.app.backup.BackupCodec
import com.honeyday.app.backup.BackupManager
import com.honeyday.app.core.RepeatType
import com.honeyday.app.d
import com.honeyday.app.data.db.AccountEntity
import com.honeyday.app.data.db.AccountType
import com.honeyday.app.data.db.CardPaymentEntity
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.data.db.CreditCardEntity
import com.honeyday.app.data.db.DebtEntity
import com.honeyday.app.data.db.DebtPaymentEntity
import com.honeyday.app.data.db.DefaultCategories
import com.honeyday.app.data.db.HoneyDayDatabase
import com.honeyday.app.data.db.ReceivableCollectionEntity
import com.honeyday.app.data.db.ReceivableEntity
import com.honeyday.app.data.db.RecurringPaymentEntity
import com.honeyday.app.data.db.ReminderCategory
import com.honeyday.app.data.db.ReminderEntity
import com.honeyday.app.data.db.SavingsGoalEntity
import com.honeyday.app.data.db.TransactionEntity
import com.honeyday.app.data.db.TxType
import com.honeyday.app.data.repository.FinanceException
import com.honeyday.app.data.repository.FinanceRepository
import com.honeyday.app.domain.CardCalculator
import com.honeyday.app.domain.FinanceCalculator
import com.honeyday.app.domain.FinanceSnapshot
import com.honeyday.app.domain.ReminderScheduler
import com.honeyday.app.tl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

class FakeScheduler : ReminderScheduler {
    val scheduled = mutableListOf<Long>()
    val cancelled = mutableListOf<Long>()
    override fun schedule(reminder: ReminderEntity) { scheduled += reminder.id }
    override fun cancel(reminderId: Long) { cancelled += reminderId }
    override suspend fun rescheduleAll() {}
}

/** Gerçek Room SQL sorguları ve kısıtlarıyla (bellek içi veritabanı) uçtan uca finansal senaryolar. */
@RunWith(RobolectricTestRunner::class)
class RepositoryIntegrationTest {
    private lateinit var db: HoneyDayDatabase
    private lateinit var repo: FinanceRepository
    private lateinit var scheduler: FakeScheduler
    private val today = LocalDate.now()

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, HoneyDayDatabase::class.java)
            .addCallback(HoneyDayDatabase.SEED_CALLBACK)
            .allowMainThreadQueries()
            .build()
        scheduler = FakeScheduler()
        repo = FinanceRepository(db, scheduler)
    }

    @After fun tearDown() = db.close()

    private suspend fun snapshot() = FinanceSnapshot(
        accounts = db.accountDao().getAll(), accountFlows = db.accountDao().observeFlows().first(),
        categories = db.categoryDao().getAll(), transactions = db.transactionDao().getAll(),
        debts = db.debtDao().getAll(), debtPayments = db.debtDao().getAllPayments(),
        receivables = db.receivableDao().getAll(), collections = db.receivableDao().getAllCollections(),
        cards = db.cardDao().getAll(), cardTransactions = db.cardDao().getAllTransactions(), cardPayments = db.cardDao().getAllPayments(),
        budgets = db.budgetDao().getAll(), goals = db.savingsDao().getAllGoals(), savingsTransactions = db.savingsDao().getAllTransactions(),
        reminders = db.reminderDao().getAll(), recurring = db.recurringPaymentDao().getAll(), specialDates = db.specialDateDao().getAll(), loaded = true,
    )

    private suspend fun balance(id: Long) = snapshot().accountsWithBalance.first { it.account.id == id }.balance
    private suspend fun newAccount(initial: Long, name: String = "Hesap") =
        repo.saveAccount(AccountEntity(name = name, bankName = "Banka", type = AccountType.CHECKING, initialBalance = initial, createdAt = today))

    @Test fun `varsayilan kategoriler olusturulur`() = runBlocking {
        val cats = db.categoryDao().getAll()
        assertEquals(DefaultCategories.all.size, cats.size)
        assertTrue(cats.any { it.name == "Market" && it.id == DefaultCategories.MARKET })
    }

    @Test fun `gelir gider ve transfer bakiyeleri SQL ile dogru hesaplanir`() = runBlocking {
        val akbank = newAccount(tl(10_000), "Akbank")
        val ziraat = newAccount(tl(2_000), "Ziraat")
        repo.saveTransaction(TransactionEntity(title = "Maaş", amount = tl(30_000), date = today, type = TxType.INCOME, categoryId = DefaultCategories.SALARY, accountId = ziraat))
        repo.saveTransaction(TransactionEntity(title = "Market", amount = tl(1_250), date = today, type = TxType.EXPENSE, categoryId = DefaultCategories.MARKET, accountId = akbank))
        val totalBefore = snapshot().netWorth(today).assets
        repo.saveTransaction(TransactionEntity(title = "Aktarım", amount = tl(5_000), date = today, type = TxType.TRANSFER, categoryId = null, accountId = akbank, toAccountId = ziraat))
        assertEquals(tl(10_000 - 1_250 - 5_000), balance(akbank))
        assertEquals(tl(2_000 + 30_000 + 5_000), balance(ziraat))
        assertEquals(totalBefore, snapshot().netWorth(today).assets) // transfer toplamı değiştirmez
        val m = FinanceCalculator.monthTotals(snapshot().transactions, emptyList(), today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()))
        assertEquals(tl(1_250), m.expense) // transfer gider değil
    }

    @Test fun `ayni hesaba transfer ve uyumsuz kategori reddedilir`() = runBlocking {
        val a = newAccount(tl(100))
        try { repo.saveTransaction(TransactionEntity(title = "x", amount = 100, date = today, type = TxType.TRANSFER, categoryId = null, accountId = a, toAccountId = a)); fail() } catch (e: FinanceException) {}
        try { repo.saveTransaction(TransactionEntity(title = "x", amount = 100, date = today, type = TxType.INCOME, categoryId = DefaultCategories.MARKET, accountId = a)); fail() } catch (e: FinanceException) {}
        try { repo.saveTransaction(TransactionEntity(title = "x", amount = 0, date = today, type = TxType.EXPENSE, categoryId = DefaultCategories.MARKET, accountId = a)); fail() } catch (e: FinanceException) {}
    }

    @Test fun `kart harcamasi bir kez gider sayilir, kart odemesi gider degildir`() = runBlocking {
        val acc = newAccount(tl(20_000))
        val card = repo.saveCard(CreditCardEntity(bankName = "QNB", cardName = "Bonus", limit = tl(30_000), statementDay = 20, dueDay = 30, createdAt = today))
        repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "Elbise", amount = tl(2_000), date = today, type = CardTxType.PURCHASE, categoryId = DefaultCategories.CLOTHING))
        repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "İade", amount = tl(500), date = today, type = CardTxType.REFUND, categoryId = DefaultCategories.CLOTHING))
        val start = today.withDayOfMonth(1); val end = today.withDayOfMonth(today.lengthOfMonth())
        val before = snapshot()
        val expenseBefore = FinanceCalculator.monthTotals(before.transactions, before.cardTransactions, start, end).expense
        assertEquals(tl(1_500), expenseBefore)
        assertEquals(tl(1_500), before.cardSummaries(today).single().currentDebt)
        val netBefore = before.netWorth(today).net

        repo.payCard(CardPaymentEntity(cardId = card, accountId = acc, amount = tl(1_500), date = today))
        val after = snapshot()
        assertEquals(tl(18_500), balance(acc))                                            // hesap azaldı
        assertEquals(0L, after.cardSummaries(today).single().currentDebt)                // kart borcu kapandı
        assertEquals(expenseBefore, FinanceCalculator.monthTotals(after.transactions, after.cardTransactions, start, end).expense) // ikinci kez gider yok
        assertEquals(netBefore, after.netWorth(today).net)                               // net durum değişmez
        assertEquals(tl(30_000), CardCalculator.summarize(after.cards.single(), after.cardTransactions, after.cardPayments, today).availableLimit)
    }

    @Test fun `taksitli kart harcamasi ekstreye taksit taksit gelir ve gider bir kez sayilir`() = runBlocking {
        val card = repo.saveCard(CreditCardEntity(bankName = "QNB", cardName = "Bonus", limit = tl(50_000), statementDay = 20, dueDay = 30, createdAt = today))
        repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "Telefon", amount = tl(12_000), date = today, type = CardTxType.PURCHASE,
            categoryId = DefaultCategories.SHOPPING, installments = 6))
        val s = snapshot()
        val sm = s.cardSummaries(today).single()
        assertEquals(tl(12_000), sm.currentDebt)
        assertEquals(tl(38_000), sm.availableLimit)
        assertEquals(6, s.cardPostings.size)
        assertEquals(tl(12_000), s.cardPostings.sumOf { it.amount })
        val ledger = com.honeyday.app.domain.Ledger.all(s)
        assertEquals(tl(12_000), -ledger.filter { !it.neutral && it.kind == com.honeyday.app.domain.EntryKind.CARD_PURCHASE }.sumOf { it.amount })
        try { repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "x", amount = tl(100), date = today, type = CardTxType.PURCHASE, categoryId = null, installments = 37)); fail() } catch (e: FinanceException) {}
        val refundId = repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "İade", amount = tl(100), date = today, type = CardTxType.REFUND, categoryId = null, installments = 4))
        assertEquals(1, db.cardDao().getTransaction(refundId)!!.installments)
    }

    @Test fun `kismi borc odemesi, fazla odeme engeli ve hatirlaticinin kapanmasi`() = runBlocking {
        val acc = newAccount(tl(10_000))
        val debtId = repo.saveDebt(DebtEntity(creditor = "Annem", amount = tl(10_000), date = today, dueDate = today.plusDays(10)), createReminder = true)
        val reminder = db.reminderDao().getActiveForDebt(debtId).single()
        assertTrue(reminder.id in scheduler.scheduled)

        repo.addDebtPayment(DebtPaymentEntity(debtId = debtId, amount = tl(3_000), date = today, accountId = acc))
        var s = snapshot().debtSummaries.single()
        assertEquals(tl(7_000), s.remaining)
        assertEquals(tl(7_000), balance(acc))
        try { repo.addDebtPayment(DebtPaymentEntity(debtId = debtId, amount = tl(7_001), date = today)); fail() } catch (e: FinanceException) {}

        repo.addDebtPayment(DebtPaymentEntity(debtId = debtId, amount = tl(7_000), date = today, accountId = acc))
        s = snapshot().debtSummaries.single()
        assertTrue(s.isClosed)
        assertEquals(2, s.payments.size) // her ödeme ayrı kayıt
        assertTrue(db.reminderDao().getById(reminder.id)!!.isCompleted)
        assertTrue(reminder.id in scheduler.cancelled)
        // Borç ödemesi gider değildir
        assertEquals(0L, FinanceCalculator.monthTotals(snapshot().transactions, emptyList(), today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth())).expense)
    }

    @Test fun `borc silinince odemeleri silinir ve hesap bakiyesi geri gelir`() = runBlocking {
        val acc = newAccount(tl(5_000))
        val debtId = repo.saveDebt(DebtEntity(creditor = "Banka", amount = tl(2_000), date = today, accountId = acc), createReminder = false)
        assertEquals(tl(7_000), balance(acc)) // alınan borç hesaba girdi
        repo.addDebtPayment(DebtPaymentEntity(debtId = debtId, amount = tl(500), date = today, accountId = acc))
        assertEquals(tl(6_500), balance(acc))
        repo.deleteDebt(debtId)
        assertEquals(tl(5_000), balance(acc))
        assertTrue(db.debtDao().getAllPayments().isEmpty())
    }

    @Test fun `kismi alacak tahsilati`() = runBlocking {
        val acc = newAccount(tl(1_000))
        val id = repo.saveReceivable(ReceivableEntity(debtor = "Elif", amount = tl(1_500), date = today, accountId = acc), createReminder = false)
        assertEquals(-tl(500), balance(acc)) // verilen borç hesaptan çıktı
        repo.addCollection(ReceivableCollectionEntity(receivableId = id, amount = tl(500), date = today, accountId = acc))
        val s = snapshot()
        assertEquals(tl(1_000), s.receivableSummaries.single().remaining)
        assertEquals(tl(0), balance(acc))
        assertEquals(tl(1_000), s.netWorth(today).net) // 0 + 1.000 alacak
        try { repo.addCollection(ReceivableCollectionEntity(receivableId = id, amount = tl(1_001), date = today)); fail() } catch (e: FinanceException) {}
    }

    @Test fun `hareketi olan hesap ve kart silinemez (uygulama ve SQL kisiti)`() = runBlocking {
        val acc = newAccount(tl(1_000))
        repo.saveTransaction(TransactionEntity(title = "Kahve", amount = tl(50), date = today, type = TxType.EXPENSE, categoryId = DefaultCategories.FOOD, accountId = acc))
        try { repo.deleteAccount(acc); fail() } catch (e: FinanceException) {}
        try { db.accountDao().delete(db.accountDao().getById(acc)!!); fail("FK kısıtı çalışmadı") } catch (e: SQLiteConstraintException) {}
        val card = repo.saveCard(CreditCardEntity(bankName = "B", cardName = "K", limit = tl(1_000), statementDay = 1, dueDay = 10, createdAt = today))
        repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "x", amount = 100, date = today, type = CardTxType.PURCHASE, categoryId = DefaultCategories.FOOD))
        try { repo.deleteCard(card); fail() } catch (e: FinanceException) {}
        // Boş hesap silinebilir
        val empty = newAccount(0)
        repo.deleteAccount(empty)
        assertEquals(null, db.accountDao().getById(empty))
    }

    @Test fun `tekrarlayan odeme plani odenince gider olusur ve vade ilerler`() = runBlocking {
        val acc = newAccount(tl(20_000))
        val id = repo.saveRecurring(RecurringPaymentEntity(name = "Kira", amount = tl(11_000), categoryId = DefaultCategories.RENT, accountId = acc,
            startDate = today, repeat = RepeatType.MONTHLY, nextDueDate = today))
        assertEquals(tl(20_000), balance(acc)) // plan para düşürmez
        val plan = db.recurringPaymentDao().getById(id)!!
        assertEquals(today, plan.nextDueDate)

        repo.markRecurringPaid(id, tl(11_000), today, acc)
        assertEquals(tl(9_000), balance(acc))
        val tx = db.transactionDao().getAll().single()
        assertEquals(id, tx.recurringPaymentId)
        assertEquals(TxType.EXPENSE, tx.type)
        assertEquals(today.plusMonths(1), db.recurringPaymentDao().getById(id)!!.nextDueDate)

        repo.skipRecurring(id)
        assertEquals(today.plusMonths(2), db.recurringPaymentDao().getById(id)!!.nextDueDate)
        assertEquals(1, db.transactionDao().getAll().size) // atlama işlem oluşturmaz

        repo.deleteRecurring(id) // gerçekleşmiş ödeme korunur
        assertEquals(null, db.transactionDao().getAll().single().recurringPaymentId)
    }

    @Test fun `birikim sanaldir ve fazla cekim engellenir`() = runBlocking {
        val acc = newAccount(tl(10_000))
        val netBefore = snapshot().netWorth(today).net
        val g = repo.saveGoal(SavingsGoalEntity(name = "Telefon", targetAmount = tl(30_000), createdAt = today))
        repo.addSavings(g, tl(12_000), withdraw = false, date = today, note = "")
        repo.addSavings(g, tl(2_000), withdraw = true, date = today, note = "")
        try { repo.addSavings(g, tl(10_001), withdraw = true, date = today, note = ""); fail() } catch (e: FinanceException) {}
        val s = snapshot()
        assertEquals(tl(10_000), s.goalProgress.single().saved)
        assertEquals(netBefore, s.netWorth(today).net)
        assertEquals(tl(10_000), balance(acc))
    }

    @Test fun `tekrarlayan hatirlatici tamamlaninca gecmise kopyalanir`() = runBlocking {
        val id = repo.saveReminder(ReminderEntity(title = "Market listesi", date = today.minusDays(14), timeMinutes = 600, category = ReminderCategory.SHOPPING, repeat = RepeatType.WEEKLY))
        repo.completeReminder(id, today)
        val all = db.reminderDao().getAll()
        val parent = all.first { it.id == id }
        val history = all.single { it.parentId == id }
        assertEquals(today, parent.lastCompletedDate)        // kaçırılan tekrarlar atlanıp bugüne kadarki son tekrar tamamlandı
        assertTrue(history.isCompleted)
        assertEquals(RepeatType.NONE, history.repeat)
        assertFalse(parent.isCompleted)
        assertEquals(today.plusWeeks(1), com.honeyday.app.domain.ReminderLogic.currentOccurrence(parent))

        val once = repo.saveReminder(ReminderEntity(title = "Randevu", date = today.plusDays(1), timeMinutes = 600, category = ReminderCategory.APPOINTMENT))
        repo.completeReminder(once, today)
        assertTrue(db.reminderDao().getById(once)!!.isCompleted)
        assertTrue(once in scheduler.cancelled)
    }

    @Test fun `butce kategori basina tektir`() = runBlocking {
        repo.saveBudget(DefaultCategories.MARKET, tl(5_000))
        repo.saveBudget(DefaultCategories.MARKET, tl(6_000))
        val b = db.budgetDao().getAll().single()
        assertEquals(tl(6_000), b.monthlyLimit)
    }

    @Test fun `sifreli yedek alinip geri yuklenince tum veriler ve bakiyeler ayni olur`() = runBlocking {
        DemoDataSeeder(repo).seed(today)
        val before = snapshot()
        val manager = BackupManager(ApplicationProvider.getApplicationContext(), db, scheduler)
        val text = BackupCodec.encode(manager.createPayload(), "bal-kavanozu".toCharArray())

        manager.wipeAll()
        assertTrue(snapshot().isEmpty)
        assertEquals(DefaultCategories.all.size, db.categoryDao().getAll().size)

        BackupManager.replaceAll(db, BackupCodec.decode(text, "bal-kavanozu".toCharArray()))
        val after = snapshot()
        assertEquals(before.accounts, after.accounts)
        assertEquals(before.transactions, after.transactions)
        assertEquals(before.cardTransactions, after.cardTransactions)
        assertEquals(before.reminders, after.reminders)
        assertEquals(before.accountsWithBalance.map { it.balance }, after.accountsWithBalance.map { it.balance })
        assertEquals(before.netWorth(today), after.netWorth(today))
        assertNotNull(after.goals.firstOrNull())
    }

    @Test fun `demo verisi tutarli bir net durum uretir`() = runBlocking {
        DemoDataSeeder(repo).seed(today)
        val s = snapshot()
        val nw = s.netWorth(today)
        assertEquals(nw.assets + nw.receivables - nw.debts - nw.cardDebts, nw.net)
        assertEquals(tl(7_000), nw.debts)        // 10.000 - 3.000
        assertEquals(tl(1_000), nw.receivables)  // 1.500 - 500
        assertTrue(s.cardSummaries(today).single().currentDebt > 0)
    }
}
