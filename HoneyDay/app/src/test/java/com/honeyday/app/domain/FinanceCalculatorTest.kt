package com.honeyday.app.domain

import com.honeyday.app.account
import com.honeyday.app.d
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.data.db.DebtEntity
import com.honeyday.app.data.db.DebtPaymentEntity
import com.honeyday.app.data.db.ReceivableCollectionEntity
import com.honeyday.app.data.db.ReceivableEntity
import com.honeyday.app.data.db.TransactionEntity
import com.honeyday.app.data.db.TxType
import com.honeyday.app.flows
import com.honeyday.app.tl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceCalculatorTest {

    @Test fun `hesap bakiyesi tüm akışlardan hesaplanır`() {
        val f = flows(1, initial = tl(1000), income = tl(500), expense = tl(200), transferOut = tl(100), transferIn = tl(50),
            debtReceived = tl(300), debtPaid = tl(30), lent = tl(40), collected = tl(10), cardPaid = tl(90))
        // 1000 + 500 - 200 - 100 + 50 + 300 - 30 - 40 + 10 - 90 = 1400
        assertEquals(tl(1400), FinanceCalculator.accountBalance(f))
    }

    @Test fun `hesaplar arası transfer toplam varlığı değiştirmez`() {
        val accounts = listOf(account(1, tl(10_000)), account(2, tl(2_000)))
        val before = FinanceCalculator.accountsWithBalance(accounts, listOf(flows(1, tl(10_000)), flows(2, tl(2_000))))
        val after = FinanceCalculator.accountsWithBalance(accounts, listOf(flows(1, tl(10_000), transferOut = tl(5_000)), flows(2, tl(2_000), transferIn = tl(5_000))))
        assertEquals(tl(5_000), after[0].balance)
        assertEquals(tl(7_000), after[1].balance)
        assertEquals(before.sumOf { it.balance }, after.sumOf { it.balance })
    }

    @Test fun `kısmi borç ödemesi kalan borcu doğru hesaplar`() {
        val debt = DebtEntity(id = 1, creditor = "Ayşe", amount = tl(10_000), date = d("2026-11-01"))
        val s = FinanceCalculator.debtSummaries(listOf(debt), listOf(DebtPaymentEntity(1, 1, tl(3_000), d("2026-11-05"))))
        assertEquals(tl(3_000), s[0].paid)
        assertEquals(tl(7_000), s[0].remaining)
        assertFalse(s[0].isClosed)
        val closed = FinanceCalculator.debtSummaries(listOf(debt), listOf(DebtPaymentEntity(1, 1, tl(3_000), d("2026-11-05")), DebtPaymentEntity(2, 1, tl(7_000), d("2026-11-20"))))
        assertEquals(0L, closed[0].remaining)
        assertTrue(closed[0].isClosed)
    }

    @Test fun `toplam borç ve alacak yalnızca kalan tutarları toplar`() {
        val debts = FinanceCalculator.debtSummaries(
            listOf(DebtEntity(1, "A", tl(1000), d("2026-01-01")), DebtEntity(2, "B", tl(500), d("2026-01-01"))),
            listOf(DebtPaymentEntity(1, 1, tl(400), d("2026-02-01")), DebtPaymentEntity(2, 2, tl(500), d("2026-02-01"))),
        )
        assertEquals(tl(600), FinanceCalculator.totalDebt(debts))
        val recs = FinanceCalculator.receivableSummaries(
            listOf(ReceivableEntity(1, "Elif", tl(1500), d("2026-01-01"))),
            listOf(ReceivableCollectionEntity(1, 1, tl(500), d("2026-02-01")), ReceivableCollectionEntity(2, 1, tl(250), d("2026-02-10"))),
        )
        assertEquals(tl(750), FinanceCalculator.totalReceivable(recs))
        assertEquals(tl(750), recs[0].collected)
    }

    @Test fun `net varlık formülü`() {
        val accounts = listOf(AccountWithBalance(account(1, 0), tl(20_000)), AccountWithBalance(account(2, 0), tl(1_000)))
        val debts = FinanceCalculator.debtSummaries(listOf(DebtEntity(1, "A", tl(10_000), d("2026-01-01"))), listOf(DebtPaymentEntity(1, 1, tl(3_000), d("2026-01-02"))))
        val recs = FinanceCalculator.receivableSummaries(listOf(ReceivableEntity(1, "B", tl(2_000), d("2026-01-01"))), emptyList())
        val nw = FinanceCalculator.netWorth(accounts, debts, recs, cardDebts = tl(4_500))
        // 21.000 + 2.000 - 7.000 - 4.500 = 11.500
        assertEquals(tl(21_000), nw.assets)
        assertEquals(tl(11_500), nw.net)
        assertEquals(tl(11_500), nw.totalLiabilities)
    }

    @Test fun `borçla alınan para net durumu değiştirmez (çift sayım yok)`() {
        // Hesaba 5.000 TL borç girdi: bakiye +5.000, borç +5.000
        val acc = listOf(AccountWithBalance(account(1, 0), FinanceCalculator.accountBalance(flows(1, tl(1_000), debtReceived = tl(5_000)))))
        val debts = FinanceCalculator.debtSummaries(listOf(DebtEntity(1, "Banka", tl(5_000), d("2026-01-01"), accountId = 1)), emptyList())
        assertEquals(tl(1_000), FinanceCalculator.netWorth(acc, debts, emptyList(), 0).net)
    }

    @Test fun `aylık gider kart harcamalarını içerir, kart ödemesi ve transferi içermez`() {
        val txs = listOf(
            TransactionEntity(1, "Maaş", tl(30_000), d("2026-11-05"), TxType.INCOME, 1, 1),
            TransactionEntity(2, "Market", tl(2_000), d("2026-11-07"), TxType.EXPENSE, 10, 1),
            TransactionEntity(3, "Transfer", tl(5_000), d("2026-11-08"), TxType.TRANSFER, null, 1, 2),
            TransactionEntity(4, "Eski ay", tl(999), d("2026-10-31"), TxType.EXPENSE, 10, 1),
        )
        val card = listOf(
            CardTransactionEntity(1, 1, "Elbise", tl(1_500), d("2026-11-10"), CardTxType.PURCHASE, 18),
            CardTransactionEntity(2, 1, "İade", tl(300), d("2026-11-12"), CardTxType.REFUND, 18),
        )
        val m = FinanceCalculator.monthTotals(txs, card, d("2026-11-01"), d("2026-11-30"))
        assertEquals(tl(30_000), m.income)
        assertEquals(tl(2_000 + 1_500 - 300), m.expense)
        assertEquals(tl(30_000 - 3_200), m.net)
        val byCat = FinanceCalculator.expenseByCategory(txs, card, d("2026-11-01"), d("2026-11-30"))
        assertEquals(tl(2_000), byCat[10L])
        assertEquals(tl(1_200), byCat[18L])
    }

    @Test fun `borç ve alacak değişimi`() {
        val debts = listOf(DebtEntity(1, "A", tl(10_000), d("2026-11-03")), DebtEntity(2, "B", tl(500), d("2026-10-01")))
        val pays = listOf(DebtPaymentEntity(1, 2, tl(200), d("2026-11-10")))
        assertEquals(tl(9_800), FinanceCalculator.debtChange(debts, pays, d("2026-11-01"), d("2026-11-30")))
        val recs = listOf(ReceivableEntity(1, "C", tl(1_000), d("2026-10-01")))
        val cols = listOf(ReceivableCollectionEntity(1, 1, tl(400), d("2026-11-02")))
        assertEquals(-tl(400), FinanceCalculator.receivableChange(recs, cols, d("2026-11-01"), d("2026-11-30")))
    }
}
