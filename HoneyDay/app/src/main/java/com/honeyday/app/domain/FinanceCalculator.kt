package com.honeyday.app.domain

import com.honeyday.app.data.db.AccountEntity
import com.honeyday.app.data.db.AccountFlows
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.data.db.DebtEntity
import com.honeyday.app.data.db.DebtPaymentEntity
import com.honeyday.app.data.db.ReceivableCollectionEntity
import com.honeyday.app.data.db.ReceivableEntity
import com.honeyday.app.data.db.TransactionEntity
import com.honeyday.app.data.db.TxType
import java.time.LocalDate

data class AccountWithBalance(val account: AccountEntity, val balance: Long)

data class DebtSummary(
    val debt: DebtEntity,
    val paid: Long,
    val remaining: Long,
    val payments: List<DebtPaymentEntity>,
) {
    val isClosed: Boolean get() = remaining <= 0L
}

data class ReceivableSummary(
    val receivable: ReceivableEntity,
    val collected: Long,
    val remaining: Long,
    val collections: List<ReceivableCollectionEntity>,
) {
    val isClosed: Boolean get() = remaining <= 0L
}

data class NetWorth(
    /** Banka hesapları + nakit */
    val assets: Long,
    val receivables: Long,
    val debts: Long,
    val cardDebts: Long,
) {
    /** Net Durum = Banka Hesapları + Nakit + Alacaklar - Borçlar - Kredi Kartı Borçları */
    val net: Long get() = assets + receivables - debts - cardDebts
    val totalLiabilities: Long get() = debts + cardDebts
}

data class MonthTotals(val income: Long, val expense: Long) {
    val net: Long get() = income - expense
}

object FinanceCalculator {

    /**
     * Hesap bakiyesi = başlangıç + gelir - gider - giden transfer + gelen transfer
     *   + hesaba alınan borç - hesaptan yapılan borç ödemesi
     *   - hesaptan verilen borç (alacak) + hesaba yapılan tahsilat
     *   - hesaptan yapılan kredi kartı ödemeleri
     */
    fun accountBalance(f: AccountFlows): Long =
        f.initial + f.income - f.expense - f.transferOut + f.transferIn +
            f.debtReceived - f.debtPaid - f.lent + f.collected - f.cardPaid

    fun accountsWithBalance(accounts: List<AccountEntity>, flows: List<AccountFlows>): List<AccountWithBalance> {
        val byId = flows.associateBy { it.accountId }
        return accounts.map { a -> AccountWithBalance(a, byId[a.id]?.let(::accountBalance) ?: a.initialBalance) }
    }

    fun debtSummaries(debts: List<DebtEntity>, payments: List<DebtPaymentEntity>): List<DebtSummary> {
        val grouped = payments.groupBy { it.debtId }
        return debts.map { d ->
            val ps = grouped[d.id].orEmpty().sortedByDescending { it.date }
            val paid = ps.sumOf { it.amount }
            DebtSummary(d, paid, (d.amount - paid).coerceAtLeast(0), ps)
        }
    }

    fun receivableSummaries(items: List<ReceivableEntity>, collections: List<ReceivableCollectionEntity>): List<ReceivableSummary> {
        val grouped = collections.groupBy { it.receivableId }
        return items.map { r ->
            val cs = grouped[r.id].orEmpty().sortedByDescending { it.date }
            val got = cs.sumOf { it.amount }
            ReceivableSummary(r, got, (r.amount - got).coerceAtLeast(0), cs)
        }
    }

    fun totalDebt(summaries: List<DebtSummary>): Long = summaries.sumOf { it.remaining }
    fun totalReceivable(summaries: List<ReceivableSummary>): Long = summaries.sumOf { it.remaining }

    fun netWorth(
        accounts: List<AccountWithBalance>,
        debts: List<DebtSummary>,
        receivables: List<ReceivableSummary>,
        cardDebts: Long,
    ): NetWorth = NetWorth(
        assets = accounts.sumOf { it.balance },
        receivables = totalReceivable(receivables),
        debts = totalDebt(debts),
        cardDebts = cardDebts,
    )

    /**
     * Aylık gelir/gider. Gider = nakit/banka giderleri + kart harcamaları - kart iadeleri.
     * Transferler, kart ödemeleri, borç ödemeleri ve tahsilatlar gelir/gider DEĞİLDİR
     * (aksi halde kart harcaması iki kez gider yazılırdı).
     */
    fun monthTotals(
        transactions: List<TransactionEntity>,
        cardTransactions: List<CardTransactionEntity>,
        start: LocalDate,
        end: LocalDate,
    ): MonthTotals {
        fun inRange(d: LocalDate) = !d.isBefore(start) && !d.isAfter(end)
        val tx = transactions.filter { inRange(it.date) }
        val income = tx.filter { it.type == TxType.INCOME }.sumOf { it.amount }
        val cashExpense = tx.filter { it.type == TxType.EXPENSE }.sumOf { it.amount }
        val card = cardTransactions.filter { inRange(it.date) }
        val cardExpense = card.sumOf { if (it.type == CardTxType.PURCHASE) it.amount else -it.amount }
        return MonthTotals(income, cashExpense + cardExpense)
    }

    /** Kategori bazlı net harcama (kart iadeleri düşülür). Anahtar null ise kategorisiz. */
    fun expenseByCategory(
        transactions: List<TransactionEntity>,
        cardTransactions: List<CardTransactionEntity>,
        start: LocalDate,
        end: LocalDate,
    ): Map<Long?, Long> {
        fun inRange(d: LocalDate) = !d.isBefore(start) && !d.isAfter(end)
        val result = mutableMapOf<Long?, Long>()
        transactions.filter { it.type == TxType.EXPENSE && inRange(it.date) }.forEach {
            result[it.categoryId] = (result[it.categoryId] ?: 0L) + it.amount
        }
        cardTransactions.filter { inRange(it.date) }.forEach {
            val signed = if (it.type == CardTxType.PURCHASE) it.amount else -it.amount
            result[it.categoryId] = (result[it.categoryId] ?: 0L) + signed
        }
        return result.filterValues { it != 0L }
    }

    /** Ay içindeki borç değişimi: yeni borçlar - yapılan ödemeler (pozitif = borç arttı). */
    fun debtChange(debts: List<DebtEntity>, payments: List<DebtPaymentEntity>, start: LocalDate, end: LocalDate): Long {
        fun inRange(d: LocalDate) = !d.isBefore(start) && !d.isAfter(end)
        return debts.filter { inRange(it.date) }.sumOf { it.amount } - payments.filter { inRange(it.date) }.sumOf { it.amount }
    }

    fun receivableChange(items: List<ReceivableEntity>, collections: List<ReceivableCollectionEntity>, start: LocalDate, end: LocalDate): Long {
        fun inRange(d: LocalDate) = !d.isBefore(start) && !d.isAfter(end)
        return items.filter { inRange(it.date) }.sumOf { it.amount } - collections.filter { inRange(it.date) }.sumOf { it.amount }
    }
}
