package com.honeyday.app.data

import com.honeyday.app.core.RepeatType
import com.honeyday.app.data.db.AccountEntity
import com.honeyday.app.data.db.AccountType
import com.honeyday.app.data.db.CardPaymentEntity
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.data.db.CreditCardEntity
import com.honeyday.app.data.db.DebtEntity
import com.honeyday.app.data.db.DebtPaymentEntity
import com.honeyday.app.data.db.DefaultCategories as C
import com.honeyday.app.data.db.ReceivableCollectionEntity
import com.honeyday.app.data.db.ReceivableEntity
import com.honeyday.app.data.db.RecurringPaymentEntity
import com.honeyday.app.data.db.ReminderCategory
import com.honeyday.app.data.db.ReminderEntity
import com.honeyday.app.data.db.SavingsGoalEntity
import com.honeyday.app.data.db.SpecialDateEntity
import com.honeyday.app.data.db.SpecialDateType
import com.honeyday.app.data.db.TransactionEntity
import com.honeyday.app.data.db.TxType
import com.honeyday.app.data.repository.FinanceRepository
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Demo modu: örnek verileri normal iş kurallarından geçirerek ekler. Varsayılan olarak kapalıdır. */
@Singleton
class DemoDataSeeder @Inject constructor(private val repo: FinanceRepository) {

    private fun tl(v: Int) = v * 100L

    suspend fun seed(today: LocalDate = LocalDate.now()) {
        val m = today.withDayOfMonth(1)
        val ziraat = repo.saveAccount(AccountEntity(name = "Maaş Hesabı", bankName = "Ziraat Bankası", type = AccountType.CHECKING, initialBalance = tl(8_500), createdAt = m.minusMonths(2)))
        val akbank = repo.saveAccount(AccountEntity(name = "Akbank Vadesiz", bankName = "Akbank", type = AccountType.CHECKING, initialBalance = tl(12_000), createdAt = m.minusMonths(2)))
        val cash = repo.saveAccount(AccountEntity(name = "Cüzdan", bankName = "Nakit", type = AccountType.CASH, initialBalance = tl(750), createdAt = m.minusMonths(2)))

        for (back in 2 downTo 0) {
            val month = m.minusMonths(back.toLong())
            repo.saveTransaction(TransactionEntity(title = "Maaş", amount = tl(32_000), date = month.plusDays(4), type = TxType.INCOME, categoryId = C.SALARY, accountId = ziraat))
            repo.saveTransaction(TransactionEntity(title = "Kira", amount = tl(11_000), date = month.plusDays(5), type = TxType.EXPENSE, categoryId = C.RENT, accountId = ziraat))
            repo.saveTransaction(TransactionEntity(title = "Market alışverişi", amount = tl(2_150 + back * 300), date = month.plusDays(7), type = TxType.EXPENSE, categoryId = C.MARKET, accountId = akbank))
            repo.saveTransaction(TransactionEntity(title = "Elektrik faturası", amount = tl(640 + back * 40), date = month.plusDays(9), type = TxType.EXPENSE, categoryId = C.BILLS, accountId = ziraat))
            repo.saveTransaction(TransactionEntity(title = "Kahve & tatlı", amount = tl(380), date = month.plusDays(2), type = TxType.EXPENSE, categoryId = C.FOOD, accountId = cash))
        }
        repo.saveTransaction(TransactionEntity(title = "Freelance tasarım", amount = tl(4_500), date = m.plusDays(1), type = TxType.INCOME, categoryId = C.EXTRA_INCOME, accountId = akbank))
        repo.saveTransaction(TransactionEntity(title = "Birikime aktarım", amount = tl(5_000), date = m.plusDays(6), type = TxType.TRANSFER, categoryId = null, accountId = ziraat, toAccountId = akbank))

        val card = repo.saveCard(CreditCardEntity(bankName = "QNB", cardName = "Bonus Kart", limit = tl(40_000), openingDebt = tl(3_200), statementDay = 20, dueDay = 30, createdAt = m.minusMonths(2)))
        repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "Elbise", amount = tl(1_899), date = m.minusMonths(1).plusDays(10), type = CardTxType.PURCHASE, categoryId = C.CLOTHING))
        repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "Online alışveriş", amount = tl(2_450), date = m.plusDays(3), type = CardTxType.PURCHASE, categoryId = C.SHOPPING))
        repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "İade - ayakkabı", amount = tl(600), date = m.plusDays(5), type = CardTxType.REFUND, categoryId = C.SHOPPING))
        repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "Sinema", amount = tl(420), date = m.plusDays(8), type = CardTxType.PURCHASE, categoryId = C.ENTERTAINMENT))
        repo.saveCardTransaction(CardTransactionEntity(cardId = card, title = "Yeni telefon", amount = tl(18_000), date = m.minusMonths(1).plusDays(15), type = CardTxType.PURCHASE, categoryId = C.SHOPPING, installments = 6))
        repo.payCard(CardPaymentEntity(cardId = card, accountId = ziraat, amount = tl(3_200), date = m.minusMonths(1).plusDays(28)))

        val debt = repo.saveDebt(DebtEntity(creditor = "Annem", amount = tl(10_000), date = m.minusMonths(1), dueDate = today.plusDays(20), categoryId = C.DEBT_FAMILY, description = "Telefon için"), createReminder = true)
        repo.addDebtPayment(DebtPaymentEntity(debtId = debt, amount = tl(3_000), date = m.plusDays(5), accountId = ziraat))

        val rec = repo.saveReceivable(ReceivableEntity(debtor = "Elif", amount = tl(1_500), date = m.minusMonths(1).plusDays(15), expectedDate = today.plusDays(10), description = "Konser bileti"), createReminder = false)
        repo.addCollection(ReceivableCollectionEntity(receivableId = rec, amount = tl(500), date = m.plusDays(2), accountId = cash))

        repo.saveBudget(C.MARKET, tl(5_000))
        repo.saveBudget(C.SHOPPING, tl(3_000))
        repo.saveBudget(C.FOOD, tl(1_500))

        val goal = repo.saveGoal(SavingsGoalEntity(name = "Yeni telefon", targetAmount = tl(30_000), targetDate = today.plusMonths(6), createdAt = m.minusMonths(1)))
        repo.addSavings(goal, tl(12_000), false, m.plusDays(5), "İlk birikim")
        val goal2 = repo.saveGoal(SavingsGoalEntity(name = "Tatil 🏖️", targetAmount = tl(25_000), targetDate = today.plusMonths(8), createdAt = m))
        repo.addSavings(goal2, tl(4_000), false, m.plusDays(6), "")

        repo.saveRecurring(RecurringPaymentEntity(name = "İnternet", amount = tl(450), categoryId = C.BILLS, accountId = ziraat, startDate = m.plusDays(14), repeat = RepeatType.MONTHLY, nextDueDate = m.plusDays(14), notifyDaysBefore = 3))
        repo.saveRecurring(RecurringPaymentEntity(name = "Telefon faturası", amount = tl(320), categoryId = C.BILLS, accountId = ziraat, startDate = m.plusDays(21), repeat = RepeatType.MONTHLY, nextDueDate = m.plusDays(21), notifyDaysBefore = 1))
        repo.saveRecurring(RecurringPaymentEntity(name = "Müzik aboneliği", amount = tl(60), categoryId = C.ENTERTAINMENT, accountId = akbank, startDate = m.plusDays(11), repeat = RepeatType.MONTHLY, nextDueDate = m.plusDays(11), notifyDaysBefore = 0))

        repo.saveReminder(ReminderEntity(title = "Diş hekimi randevusu", date = today.plusDays(3), timeMinutes = 14 * 60 + 30, category = ReminderCategory.APPOINTMENT, notifyOffsetMinutes = 1440))
        repo.saveReminder(ReminderEntity(title = "Haftalık market listesi", date = today.plusDays(1), timeMinutes = 10 * 60, category = ReminderCategory.SHOPPING, repeat = RepeatType.WEEKLY))
        repo.saveReminder(ReminderEntity(title = "Maaş günü 💰", date = m.plusMonths(1).plusDays(4), timeMinutes = 9 * 60, category = ReminderCategory.PAYDAY, repeat = RepeatType.MONTHLY))

        repo.saveSpecialDate(SpecialDateEntity(title = "Yıl dönümümüz", type = SpecialDateType.ANNIVERSARY, month = today.plusDays(12).monthValue, day = today.plusDays(12).dayOfMonth, year = today.year - 2))
        repo.saveSpecialDate(SpecialDateEntity(title = "Annemin doğum günü", type = SpecialDateType.BIRTHDAY, month = 3, day = 14))
    }
}
