package com.honeyday.app.domain

import com.honeyday.app.account
import com.honeyday.app.d
import com.honeyday.app.data.db.DebtEntity
import com.honeyday.app.data.db.ReceivableEntity
import com.honeyday.app.data.db.SavingsGoalEntity
import com.honeyday.app.data.db.SavingsTransactionEntity
import com.honeyday.app.data.db.TransactionEntity
import com.honeyday.app.data.db.TxType
import com.honeyday.app.tl
import com.honeyday.app.ui.navigation.TabOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerTest {
    private val snapshot = FinanceSnapshot(
        accounts = listOf(account(1, tl(5_000)), account(2, tl(2_500)), account(3, 0)),
        transactions = listOf(TransactionEntity(1, "Market", tl(100), d("2026-11-10"), TxType.EXPENSE, 10, 1)),
        debts = listOf(DebtEntity(1, "Annem", tl(1_000), d("2026-11-05"))),
        receivables = listOf(ReceivableEntity(1, "Elif", tl(300), d("2026-11-06"))),
        goals = listOf(SavingsGoalEntity(1, "Tatil", tl(10_000), createdAt = d("2026-11-01"))),
        savingsTransactions = listOf(SavingsTransactionEntity(1, 1, tl(500), d("2026-11-07"))),
        loaded = true,
    )

    @Test fun `iki hesabin acilis bakiyesi de islem listesinde gorunur`() {
        val all = Ledger.all(snapshot)
        val openings = all.filter { it.kind == EntryKind.OPENING_BALANCE }
        assertEquals(2, openings.size) // bakiyesi 0 olan hesap listelenmez
        assertEquals(setOf(tl(5_000), tl(2_500)), openings.map { it.amount }.toSet())
        assertTrue(openings.all { it.neutral })
    }

    @Test fun `borc alacak ve birikim kayitlari listede yer alir`() {
        val kinds = Ledger.all(snapshot).map { it.kind }
        assertTrue(EntryKind.DEBT_RECEIVED in kinds)
        assertTrue(EntryKind.LENT in kinds)
        assertTrue(EntryKind.SAVINGS in kinds)
        assertTrue(EntryKind.EXPENSE in kinds)
        assertEquals(6, kinds.size)
    }

    @Test fun `hesap detayinda acilis bakiyesi gosterilir`() {
        val entries = Ledger.forAccount(snapshot, 1)
        assertEquals(EntryKind.OPENING_BALANCE, entries.last().kind)
        assertEquals(tl(5_000) - tl(100), entries.sumOf { it.amount }) // listedeki hareketlerin toplamı = bakiye
    }

    @Test fun `alt menu sekmeleri ayristirilir`() {
        assertEquals(TabOption.DEFAULT, TabOption.parse(null))
        assertEquals(TabOption.DEFAULT, TabOption.parse("CARDS,CARDS"))
        assertEquals(listOf(TabOption.CALENDAR, TabOption.CARDS, TabOption.BUDGETS), TabOption.parse("CALENDAR,CARDS,BUDGETS"))
        val bar = TabOption.bar(TabOption.DEFAULT)
        assertEquals(TabOption.HOME, bar.first()); assertEquals(TabOption.MORE, bar.last()); assertEquals(5, bar.size)
    }
}
