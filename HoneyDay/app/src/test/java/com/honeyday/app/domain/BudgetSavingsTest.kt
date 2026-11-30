package com.honeyday.app.domain

import com.honeyday.app.d
import com.honeyday.app.data.db.BudgetEntity
import com.honeyday.app.data.db.CategoryEntity
import com.honeyday.app.data.db.CategoryKind
import com.honeyday.app.data.db.SavingsGoalEntity
import com.honeyday.app.data.db.SavingsTransactionEntity
import com.honeyday.app.tl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetSavingsTest {
    @Test fun `bütçe seviyeleri`() {
        assertEquals(BudgetLevel.OK, BudgetCalculator.level(tl(3_999), tl(5_000)))
        assertEquals(BudgetLevel.WARNING, BudgetCalculator.level(tl(4_000), tl(5_000)))   // %80
        assertEquals(BudgetLevel.WARNING, BudgetCalculator.level(tl(5_000), tl(5_000)))   // tam sınır
        assertEquals(BudgetLevel.EXCEEDED, BudgetCalculator.level(tl(5_001), tl(5_000)))
    }

    @Test fun `bütçe durumları kategori harcamalarıyla eşleşir`() {
        val cats = listOf(CategoryEntity(10, "Market", CategoryKind.EXPENSE, "market"), CategoryEntity(12, "Ulaşım", CategoryKind.EXPENSE, "transport"))
        val budgets = listOf(BudgetEntity(1, 10, tl(5_000)), BudgetEntity(2, 12, tl(2_000)))
        val st = BudgetCalculator.statuses(budgets, cats, mapOf(10L to tl(4_500), 11L to tl(999)))
        val market = st.first { it.budget.categoryId == 10L }
        assertEquals(tl(4_500), market.spent)
        assertEquals(tl(500), market.remaining)
        assertEquals(90, market.percent)
        assertEquals(BudgetLevel.WARNING, market.level)
        val transport = st.first { it.budget.categoryId == 12L }
        assertEquals(0L, transport.spent)
        assertEquals(st.first(), market) // en yüksek oran önce
    }

    @Test fun `birikim ilerlemesi`() {
        val goal = SavingsGoalEntity(1, "Telefon", tl(30_000), createdAt = d("2026-01-01"))
        val txs = listOf(
            SavingsTransactionEntity(1, 1, tl(10_000), d("2026-02-01")),
            SavingsTransactionEntity(2, 1, tl(3_000), d("2026-03-01")),
            SavingsTransactionEntity(3, 1, -tl(1_000), d("2026-03-05")),
        )
        val p = SavingsCalculator.progress(listOf(goal), txs).single()
        assertEquals(tl(12_000), p.saved)
        assertEquals(tl(18_000), p.remaining)
        assertEquals(40, p.percent)
        assertEquals(0.4f, p.ratio, 0.0001f)
        assertFalse(p.isReached)
        assertTrue(SavingsCalculator.canWithdraw(p.saved, tl(12_000)))
        assertFalse(SavingsCalculator.canWithdraw(p.saved, tl(12_001)))
        assertFalse(SavingsCalculator.canWithdraw(p.saved, 0))
    }

    @Test fun `hedef aşılırsa yüzde 100'de sınırlanır`() {
        val goal = SavingsGoalEntity(1, "Tatil", tl(1_000), createdAt = d("2026-01-01"))
        val p = SavingsCalculator.progress(listOf(goal), listOf(SavingsTransactionEntity(1, 1, tl(1_500), d("2026-02-01")))).single()
        assertEquals(100, p.percent)
        assertEquals(0L, p.remaining)
        assertTrue(p.isReached)
    }
}
