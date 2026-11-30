package com.honeyday.app.domain

import com.honeyday.app.card
import com.honeyday.app.d
import com.honeyday.app.data.db.CardPaymentEntity
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.tl
import org.junit.Assert.assertEquals
import org.junit.Test

class CardCalculatorTest {
    private fun purchase(id: Long, amount: Long, date: String) = CardTransactionEntity(id, 1, "H$id", amount, d(date), CardTxType.PURCHASE, 10)
    private fun refund(id: Long, amount: Long, date: String) = CardTransactionEntity(id, 1, "İ$id", amount, d(date), CardTxType.REFUND, 10)
    private fun payment(id: Long, amount: Long, date: String) = CardPaymentEntity(id, 1, 1, amount, d(date))

    @Test fun `ekstre ve son ödeme tarihleri`() {
        assertEquals(d("2026-11-20"), CardCalculator.lastStatementDate(20, d("2026-11-30")))
        assertEquals(d("2026-10-20"), CardCalculator.lastStatementDate(20, d("2026-11-19")))
        assertEquals(d("2026-11-20"), CardCalculator.lastStatementDate(20, d("2026-11-20")))
        assertEquals(d("2026-02-28"), CardCalculator.lastStatementDate(31, d("2026-03-15")))
        assertEquals(d("2026-12-20"), CardCalculator.nextStatementDate(20, d("2026-11-30")))
        assertEquals(d("2026-11-30"), CardCalculator.dueDateForStatement(d("2026-11-20"), 30))
        assertEquals(d("2026-12-01"), CardCalculator.dueDateForStatement(d("2026-11-20"), 1))
        assertEquals(d("2026-02-28"), CardCalculator.dueDateForStatement(d("2026-02-10"), 30))
    }

    @Test fun `harcama borcu artırır, kullanılabilir limit azalır`() {
        val c = card(limit = tl(10_000))
        val s = CardCalculator.summarize(c, listOf(purchase(1, tl(2_500), "2026-11-05")), emptyList(), d("2026-11-10"))
        assertEquals(tl(2_500), s.currentDebt)
        assertEquals(tl(2_500), s.usedLimit)
        assertEquals(tl(7_500), s.availableLimit)
        assertEquals(0.25f, s.utilization, 0.0001f)
    }

    @Test fun `iade borcu azaltır, ödeme borcu kapatır`() {
        val c = card(limit = tl(10_000), opening = tl(1_000))
        val s = CardCalculator.summarize(c,
            listOf(purchase(1, tl(3_000), "2026-11-05"), refund(2, tl(500), "2026-11-06")),
            listOf(payment(1, tl(1_000), "2026-11-07")), d("2026-11-10"))
        assertEquals(tl(1_000 + 3_000 - 500 - 1_000), s.currentDebt)
        assertEquals(tl(10_000 - 2_500), s.availableLimit)
    }

    @Test fun `dönem borcu, asgari ödeme ve kalan dönem borcu`() {
        val c = card(statementDay = 20, dueDay = 30, minPct = 20)
        val txs = listOf(purchase(1, tl(4_000), "2026-11-10"), purchase(2, tl(1_000), "2026-11-25"))
        val s = CardCalculator.summarize(c, txs, emptyList(), d("2026-11-26"))
        assertEquals(d("2026-11-20"), s.lastStatementDate)
        assertEquals(tl(4_000), s.statementBalance)        // 25 Kasım harcaması sonraki ekstrede
        assertEquals(tl(4_000), s.remainingStatementDebt)
        assertEquals(tl(800), s.minimumPayment)             // %20
        assertEquals(d("2026-11-30"), s.dueDate)
        assertEquals(tl(5_000), s.currentDebt)

        val paid = CardCalculator.summarize(c, txs, listOf(payment(1, tl(1_000), "2026-11-26")), d("2026-11-26"))
        assertEquals(tl(3_000), paid.remainingStatementDebt)
        assertEquals(0L, paid.minimumPayment)               // asgari karşılandı
    }

    @Test fun `dönem borcu ödenince sıradaki son ödeme tarihine geçilir`() {
        val c = card(statementDay = 20, dueDay = 30)
        val s = CardCalculator.summarize(c, listOf(purchase(1, tl(1_000), "2026-11-10")),
            listOf(payment(1, tl(1_000), "2026-11-22")), d("2026-12-02"))
        assertEquals(0L, s.remainingStatementDebt)
        assertEquals(d("2026-12-30"), s.dueDate)
    }

    @Test fun `fazla ödeme negatif borç olarak kalır, limit taşmaz`() {
        val c = card(limit = tl(5_000))
        val s = CardCalculator.summarize(c, listOf(purchase(1, tl(1_000), "2026-11-01")), listOf(payment(1, tl(1_200), "2026-11-02")), d("2026-11-03"))
        assertEquals(-tl(200), s.currentDebt)
        assertEquals(0L, s.usedLimit)
        assertEquals(tl(5_000), s.availableLimit)
    }

    @Test fun `belirli tarihteki borç (rapor için)`() {
        val c = card(opening = tl(100))
        val txs = listOf(purchase(1, tl(1_000), "2026-10-15"), purchase(2, tl(500), "2026-11-15"))
        val pays = listOf(payment(1, tl(300), "2026-10-31"))
        assertEquals(tl(800), CardCalculator.debtAsOf(c, txs, pays, d("2026-10-31")))
        assertEquals(tl(1_300), CardCalculator.debtAsOf(c, txs, pays, d("2026-11-30")))
    }
}

class CardInstallmentTest {
    private fun inst(id: Long, total: Long, date: String, n: Int) = CardTransactionEntity(id, 1, "T$id", total, d(date), CardTxType.PURCHASE, 10, installments = n)

    @Test fun `taksit tutarlari kurus artigi ilk taksite eklenerek bolunur`() {
        assertEquals(listOf(33_334L, 33_333L, 33_333L), CardCalculator.installmentAmounts(100_000, 3))
        assertEquals(100_000L, CardCalculator.installmentAmounts(100_000, 7).sum())
        assertEquals(listOf(500L), CardCalculator.installmentAmounts(500, 1))
    }

    @Test fun `taksitler alisveristen sonraki ilk ekstreden baslar`() {
        val c = card(statementDay = 20)
        // Ekstre gününden önce: aynı ayın ekstresine
        assertEquals(listOf(d("2026-11-20"), d("2026-12-20"), d("2027-01-20")), CardCalculator.schedule(c, inst(1, tl(3_000), "2026-11-10", 3)).map { it.first })
        // Ekstre günü: o günün ekstresine
        assertEquals(d("2026-11-20"), CardCalculator.schedule(c, inst(1, tl(3_000), "2026-11-20", 3)).first().first)
        // Ekstre gününden sonra: sonraki ayın ekstresine
        assertEquals(d("2026-12-20"), CardCalculator.schedule(c, inst(1, tl(3_000), "2026-11-21", 3)).first().first)
        // Ay sonu ekstresi kısa aylarda son güne çekilir ve kaymaz
        val endOfMonth = card(statementDay = 31)
        assertEquals(listOf(d("2027-01-31"), d("2027-02-28"), d("2027-03-31")), CardCalculator.schedule(endOfMonth, inst(1, tl(300), "2027-01-15", 3)).map { it.first })
    }

    @Test fun `taksitli harcama limitten tamamen dusulur ama ekstreye yalnizca taksit gelir`() {
        val c = card(limit = tl(50_000), statementDay = 20, dueDay = 30, minPct = 20)
        val s = CardCalculator.summarize(c, listOf(inst(1, tl(12_000), "2026-11-10", 6)), emptyList(), d("2026-11-25"))
        assertEquals(tl(12_000), s.currentDebt)
        assertEquals(tl(38_000), s.availableLimit)
        assertEquals(tl(2_000), s.statementBalance)          // yalnızca 1. taksit
        assertEquals(tl(2_000), s.remainingStatementDebt)
        assertEquals(tl(400), s.minimumPayment)
        assertEquals(tl(10_000), s.futureInstallments)
        assertEquals(d("2026-11-30"), s.dueDate)
        // Ödeme sonrası; sonraki ekstrede 2. taksit gelir
        val paid = listOf(CardPaymentEntity(1, 1, 1, tl(2_000), d("2026-11-28")))
        val next = CardCalculator.summarize(c, listOf(inst(1, tl(12_000), "2026-11-10", 6)), paid, d("2026-12-21"))
        assertEquals(tl(2_000), next.remainingStatementDebt)
        assertEquals(tl(10_000), next.currentDebt)
        assertEquals(tl(8_000), next.futureInstallments)
    }

    @Test fun `gider hesabinda taksitler ekstre aylarina dagitilir ve toplam bir kez sayilir`() {
        val c = card(statementDay = 20)
        val txs = listOf(inst(1, tl(9_000), "2026-11-10", 3), CardTransactionEntity(2, 1, "Tek", tl(500), d("2026-11-12"), CardTxType.PURCHASE, 10))
        val postings = CardCalculator.expandForAccounting(listOf(c), txs)
        assertEquals(4, postings.size)
        assertEquals(tl(9_500), postings.sumOf { it.amount })
        val nov = FinanceCalculator.monthTotals(emptyList(), postings, d("2026-11-01"), d("2026-11-30"))
        val dec = FinanceCalculator.monthTotals(emptyList(), postings, d("2026-12-01"), d("2026-12-31"))
        assertEquals(tl(3_500), nov.expense)
        assertEquals(tl(3_000), dec.expense)
    }
}

class CardOpeningDebtTest {
    @Test fun `bugun eklenen kartin mevcut borcu gecmis ekstreye yazilmaz, gecikti uyarisi olusmaz`() {
        val c = card(limit = tl(60_000), opening = tl(33_000), statementDay = 10, dueDay = 20).copy(createdAt = d("2026-11-30"))
        val s = CardCalculator.summarize(c, emptyList(), emptyList(), d("2026-11-30"))
        assertEquals(tl(33_000), s.currentDebt)
        assertEquals(0L, s.remainingStatementDebt)
        assertEquals(d("2026-12-20"), s.dueDate)
        // Sonraki ekstrede (10 Aralık) borç gelir, son ödeme 20 Aralık
        val dec = CardCalculator.summarize(c, emptyList(), emptyList(), d("2026-12-11"))
        assertEquals(tl(33_000), dec.remainingStatementDebt)
        assertEquals(d("2026-12-20"), dec.dueDate)
    }

    @Test fun `kesilmis odenmemis ekstre girilirse o ekstrenin vadesi kullanilir`() {
        val c = card(opening = tl(33_000), statementDay = 10, dueDay = 20).copy(createdAt = d("2026-11-15"), openingStatementDebt = tl(20_000))
        val s = CardCalculator.summarize(c, emptyList(), emptyList(), d("2026-11-16"))
        assertEquals(tl(20_000), s.remainingStatementDebt)
        assertEquals(d("2026-11-20"), s.dueDate)
        assertEquals(tl(4_000), s.minimumPayment)
        assertEquals(tl(33_000), s.currentDebt)
        // 10 Aralık ekstresi: ödenmemiş 20.000 + kalan 13.000
        assertEquals(tl(33_000), CardCalculator.summarize(c, emptyList(), emptyList(), d("2026-12-11")).remainingStatementDebt)
    }
}
