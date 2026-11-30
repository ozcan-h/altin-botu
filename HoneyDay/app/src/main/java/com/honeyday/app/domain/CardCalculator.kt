package com.honeyday.app.domain

import com.honeyday.app.core.Money
import com.honeyday.app.data.db.CardPaymentEntity
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.data.db.CreditCardEntity
import java.time.LocalDate

data class CardSummary(
    val card: CreditCardEntity,
    /** Güncel toplam borç (fazla ödemede negatif olabilir). */
    val currentDebt: Long,
    /** Kullanılan limit (>= 0). */
    val usedLimit: Long,
    /** Kullanılabilir limit = Toplam limit - Kullanılan limit (>= 0). */
    val availableLimit: Long,
    val lastStatementDate: LocalDate,
    val nextStatementDate: LocalDate,
    /** Son ekstre kesimindeki borç. */
    val statementBalance: Long,
    /** Son ekstreden kalan ödenmemiş dönem borcu. */
    val remainingStatementDebt: Long,
    /** Kalan asgari ödeme tutarı. */
    val minimumPayment: Long,
    /** Sıradaki son ödeme tarihi. */
    val dueDate: LocalDate,
    val transactions: List<CardTransactionEntity>,
    val payments: List<CardPaymentEntity>,
) {
    val utilization: Float get() = Money.ratio(usedLimit, card.limit)
}

object CardCalculator {

    private fun clampDay(year: Int, month: Int, day: Int): LocalDate {
        val ym = java.time.YearMonth.of(year, month)
        return ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))
    }

    /** [today] veya öncesindeki en son ekstre kesim tarihi. */
    fun lastStatementDate(statementDay: Int, today: LocalDate): LocalDate {
        val thisMonth = clampDay(today.year, today.monthValue, statementDay)
        return if (!thisMonth.isAfter(today)) thisMonth
        else today.minusMonths(1).let { clampDay(it.year, it.monthValue, statementDay) }
    }

    fun nextStatementDate(statementDay: Int, today: LocalDate): LocalDate {
        val last = lastStatementDate(statementDay, today)
        return last.plusMonths(1).let { clampDay(it.year, it.monthValue, statementDay) }
    }

    /** Bir ekstre tarihinden sonra gelen ilk son ödeme günü. */
    fun dueDateForStatement(statementDate: LocalDate, dueDay: Int): LocalDate {
        val sameMonth = clampDay(statementDate.year, statementDate.monthValue, dueDay)
        return if (sameMonth.isAfter(statementDate)) sameMonth
        else statementDate.plusMonths(1).let { clampDay(it.year, it.monthValue, dueDay) }
    }

    /** [asOf] tarihi sonu itibarıyla kart borcu. */
    fun debtAsOf(
        card: CreditCardEntity,
        transactions: List<CardTransactionEntity>,
        payments: List<CardPaymentEntity>,
        asOf: LocalDate?,
    ): Long {
        fun ok(d: LocalDate) = asOf == null || !d.isAfter(asOf)
        val purchases = transactions.filter { it.type == CardTxType.PURCHASE && ok(it.date) }.sumOf { it.amount }
        val refunds = transactions.filter { it.type == CardTxType.REFUND && ok(it.date) }.sumOf { it.amount }
        val paid = payments.filter { ok(it.date) }.sumOf { it.amount }
        return card.openingDebt + purchases - refunds - paid
    }

    fun summarize(
        card: CreditCardEntity,
        allTransactions: List<CardTransactionEntity>,
        allPayments: List<CardPaymentEntity>,
        today: LocalDate,
    ): CardSummary {
        val txs = allTransactions.filter { it.cardId == card.id }.sortedByDescending { it.date }
        val pays = allPayments.filter { it.cardId == card.id }.sortedByDescending { it.date }
        val current = debtAsOf(card, txs, pays, null)
        val used = current.coerceAtLeast(0)
        val available = (card.limit - used).coerceAtLeast(0)

        val lastStmt = lastStatementDate(card.statementDay, today)
        val nextStmt = nextStatementDate(card.statementDay, today)
        val stmtBalance = debtAsOf(card, txs, pays, lastStmt).coerceAtLeast(0)
        val paidAfter = pays.filter { it.date.isAfter(lastStmt) }.sumOf { it.amount }
        // Ekstre sonrası iadeler bir sonraki ekstreye yansır; ancak kalan dönem borcu
        // hiçbir zaman güncel toplam borcu aşamaz.
        val remainingStmt = (stmtBalance - paidAfter).coerceAtLeast(0).coerceAtMost(used)
        val minTotal = Money.percentOf(stmtBalance, card.minPaymentPercent)
        val minRemaining = (minTotal - paidAfter).coerceAtLeast(0).coerceAtMost(remainingStmt)

        val dueForLast = dueDateForStatement(lastStmt, card.dueDay)
        val due = if (remainingStmt > 0 || !dueForLast.isBefore(today)) dueForLast
        else dueDateForStatement(nextStmt, card.dueDay)

        return CardSummary(
            card = card,
            currentDebt = current,
            usedLimit = used,
            availableLimit = available,
            lastStatementDate = lastStmt,
            nextStatementDate = nextStmt,
            statementBalance = stmtBalance,
            remainingStatementDebt = remainingStmt,
            minimumPayment = minRemaining,
            dueDate = due,
            transactions = txs,
            payments = pays,
        )
    }

    /** Net varlıkta kullanılacak toplam kart borcu (fazla ödemeler alacak gibi düşer). */
    fun totalCardDebt(summaries: List<CardSummary>): Long = summaries.sumOf { it.currentDebt }
}
