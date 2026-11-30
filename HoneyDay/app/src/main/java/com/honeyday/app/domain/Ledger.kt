package com.honeyday.app.domain

import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.data.db.TxType
import java.time.LocalDate

enum class EntryKind(val label: String) {
    INCOME("Gelir"),
    EXPENSE("Gider"),
    TRANSFER("Transfer"),
    CARD_PURCHASE("Kart harcaması"),
    CARD_REFUND("Kart iadesi"),
    CARD_PAYMENT("Kart ödemesi"),
    DEBT_RECEIVED("Alınan borç"),
    DEBT_PAYMENT("Borç ödemesi"),
    LENT("Verilen borç"),
    COLLECTION("Tahsilat"),
    OPENING_BALANCE("Açılış bakiyesi"),
    SAVINGS("Birikim"),
}

/**
 * Ekranlarda gösterilen birleşik hareket. [amount] yönlü tutardır:
 * genel listede gelir/iade +, gider/harcama -, nötr hareketler (transfer, kart/borç ödemesi) pozitif
 * gösterilir ve [neutral] = true olur. Hesap bazlı listede ise hesabın bakiyesine etkisidir.
 */
data class LedgerEntry(
    val key: String,
    val kind: EntryKind,
    val refId: Long,
    val parentId: Long?,
    val title: String,
    val subtitle: String,
    val amount: Long,
    val date: LocalDate,
    val categoryId: Long?,
    val neutral: Boolean,
    val createdAt: Long,
)

object Ledger {

    fun all(s: FinanceSnapshot): List<LedgerEntry> {
        val out = ArrayList<LedgerEntry>()
        s.transactions.forEach { t ->
            val acc = s.accountById[t.accountId]?.name ?: "Hesap"
            when (t.type) {
                TxType.INCOME -> out += LedgerEntry("t${t.id}", EntryKind.INCOME, t.id, null, t.title, "${s.categoryName(t.categoryId)} • $acc", t.amount, t.date, t.categoryId, false, t.createdAt)
                TxType.EXPENSE -> out += LedgerEntry("t${t.id}", EntryKind.EXPENSE, t.id, null, t.title, "${s.categoryName(t.categoryId)} • $acc", -t.amount, t.date, t.categoryId, false, t.createdAt)
                TxType.TRANSFER -> {
                    val to = t.toAccountId?.let { s.accountById[it]?.name } ?: "Hesap"
                    out += LedgerEntry("t${t.id}", EntryKind.TRANSFER, t.id, null, t.title, "$acc → $to", t.amount, t.date, null, true, t.createdAt)
                }
            }
        }
        s.cardTransactions.forEach { c ->
            val cardEntity = s.cardById[c.cardId]
            val card = cardEntity?.cardName ?: "Kart"
            val purchase = c.type == CardTxType.PURCHASE
            if (purchase && c.installments > 1 && cardEntity != null) {
                // Taksitli alışveriş: alışveriş gününde bilgi satırı, her ekstrede bir taksit (gider)
                val plan = CardCalculator.schedule(cardEntity, c)
                out += LedgerEntry("c${c.id}", EntryKind.CARD_PURCHASE, c.id, c.cardId, "${c.title} - taksitli alışveriş",
                    "${c.installments} taksit × ${com.honeyday.app.core.Money.format(plan.last().second)} • 💳 $card", c.amount, c.date, c.categoryId, true, c.createdAt)
                plan.forEachIndexed { k, (d, a) ->
                    out += LedgerEntry("c${c.id}_$k", EntryKind.CARD_PURCHASE, c.id, c.cardId, "${c.title} (${k + 1}/${c.installments}. taksit)",
                        "${s.categoryName(c.categoryId)} • 💳 $card ekstresi", -a, d, c.categoryId, false, c.createdAt + k + 1)
                }
            } else {
                out += LedgerEntry(
                    "c${c.id}", if (purchase) EntryKind.CARD_PURCHASE else EntryKind.CARD_REFUND, c.id, c.cardId, c.title,
                    "${s.categoryName(c.categoryId)} • 💳 $card", if (purchase) -c.amount else c.amount, c.date, c.categoryId, false, c.createdAt,
                )
            }
        }
        s.cardPayments.forEach { p ->
            val card = s.cardById[p.cardId]?.cardName ?: "Kart"
            val acc = s.accountById[p.accountId]?.name ?: "Hesap"
            out += LedgerEntry("cp${p.id}", EntryKind.CARD_PAYMENT, p.id, p.cardId, "$card ödemesi", "$acc → 💳 $card", p.amount, p.date, null, true, p.date.toEpochDay())
        }
        val debtById = s.debts.associateBy { it.id }
        s.debtPayments.forEach { p ->
            val d = debtById[p.debtId]
            out += LedgerEntry("dp${p.id}", EntryKind.DEBT_PAYMENT, p.id, p.debtId, "${d?.creditor ?: "Borç"} - borç ödemesi",
                p.accountId?.let { s.accountById[it]?.name } ?: "Hesapsız ödeme", p.amount, p.date, null, true, p.date.toEpochDay())
        }
        val recById = s.receivables.associateBy { it.id }
        s.collections.forEach { c ->
            val r = recById[c.receivableId]
            out += LedgerEntry("rc${c.id}", EntryKind.COLLECTION, c.id, c.receivableId, "${r?.debtor ?: "Alacak"} - tahsilat",
                c.accountId?.let { s.accountById[it]?.name } ?: "Hesapsız tahsilat", c.amount, c.date, null, true, c.date.toEpochDay())
        }
        // Hesap açılış bakiyeleri (bakiye yükleme)
        s.accounts.filter { it.initialBalance != 0L }.forEach { a ->
            out += LedgerEntry("ob${a.id}", EntryKind.OPENING_BALANCE, a.id, a.id, "${a.name} - açılış bakiyesi",
                "${a.bankName} • Başlangıç bakiyesi", a.initialBalance, a.createdAt, null, true, 0)
        }
        // Yeni borç ve alacak kayıtları
        s.debts.forEach { d ->
            out += LedgerEntry("d${d.id}", EntryKind.DEBT_RECEIVED, d.id, d.id, "${d.creditor} - yeni borç",
                d.accountId?.let { "→ ${s.accountById[it]?.name}" } ?: "Borç kaydı", d.amount, d.date, null, true, d.createdAt)
        }
        s.receivables.forEach { r ->
            out += LedgerEntry("r${r.id}", EntryKind.LENT, r.id, r.id, "${r.debtor} - yeni alacak",
                r.accountId?.let { "${s.accountById[it]?.name} →" } ?: "Alacak kaydı", r.amount, r.date, null, true, r.createdAt)
        }
        // Birikim hareketleri (sanal; bakiyeyi etkilemez)
        val goalById = s.goals.associateBy { it.id }
        s.savingsTransactions.forEach { t ->
            out += LedgerEntry("s${t.id}", EntryKind.SAVINGS, t.id, t.goalId,
                "${goalById[t.goalId]?.name ?: "Birikim"} - ${if (t.amount > 0) "birikime ekleme" else "birikimden çekme"}",
                "Birikim hedefi" + if (t.note.isNotBlank()) " • ${t.note}" else "", t.amount, t.date, null, true, t.date.toEpochDay())
        }
        return out.sortedWith(compareByDescending<LedgerEntry> { it.date }.thenByDescending { it.createdAt })
    }

    /** Bir hesabın bakiyesini etkileyen tüm hareketler (tutar = bakiyeye etkisi). */
    fun forAccount(s: FinanceSnapshot, accountId: Long): List<LedgerEntry> {
        val out = ArrayList<LedgerEntry>()
        s.accountById[accountId]?.takeIf { it.initialBalance != 0L }?.let { a ->
            out += LedgerEntry("ob${a.id}", EntryKind.OPENING_BALANCE, a.id, a.id, "Açılış bakiyesi", "Başlangıç bakiyesi", a.initialBalance, a.createdAt, null, true, 0)
        }
        s.transactions.forEach { t ->
            when {
                t.type == TxType.INCOME && t.accountId == accountId ->
                    out += LedgerEntry("t${t.id}", EntryKind.INCOME, t.id, null, t.title, s.categoryName(t.categoryId), t.amount, t.date, t.categoryId, false, t.createdAt)
                t.type == TxType.EXPENSE && t.accountId == accountId ->
                    out += LedgerEntry("t${t.id}", EntryKind.EXPENSE, t.id, null, t.title, s.categoryName(t.categoryId), -t.amount, t.date, t.categoryId, false, t.createdAt)
                t.type == TxType.TRANSFER && t.accountId == accountId ->
                    out += LedgerEntry("t${t.id}", EntryKind.TRANSFER, t.id, null, t.title, "→ ${t.toAccountId?.let { s.accountById[it]?.name }}", -t.amount, t.date, null, true, t.createdAt)
                t.type == TxType.TRANSFER && t.toAccountId == accountId ->
                    out += LedgerEntry("t${t.id}", EntryKind.TRANSFER, t.id, null, t.title, "← ${s.accountById[t.accountId]?.name}", t.amount, t.date, null, true, t.createdAt)
            }
        }
        s.debts.filter { it.accountId == accountId }.forEach { d ->
            out += LedgerEntry("d${d.id}", EntryKind.DEBT_RECEIVED, d.id, d.id, "${d.creditor} - alınan borç", "Borç", d.amount, d.date, null, true, d.createdAt)
        }
        val debtById = s.debts.associateBy { it.id }
        s.debtPayments.filter { it.accountId == accountId }.forEach { p ->
            out += LedgerEntry("dp${p.id}", EntryKind.DEBT_PAYMENT, p.id, p.debtId, "${debtById[p.debtId]?.creditor} - borç ödemesi", "Borç ödemesi", -p.amount, p.date, null, true, p.date.toEpochDay())
        }
        s.receivables.filter { it.accountId == accountId }.forEach { r ->
            out += LedgerEntry("r${r.id}", EntryKind.LENT, r.id, r.id, "${r.debtor} - verilen borç", "Alacak", -r.amount, r.date, null, true, r.createdAt)
        }
        val recById = s.receivables.associateBy { it.id }
        s.collections.filter { it.accountId == accountId }.forEach { c ->
            out += LedgerEntry("rc${c.id}", EntryKind.COLLECTION, c.id, c.receivableId, "${recById[c.receivableId]?.debtor} - tahsilat", "Tahsilat", c.amount, c.date, null, true, c.date.toEpochDay())
        }
        s.cardPayments.filter { it.accountId == accountId }.forEach { p ->
            out += LedgerEntry("cp${p.id}", EntryKind.CARD_PAYMENT, p.id, p.cardId, "${s.cardById[p.cardId]?.cardName} ödemesi", "Kredi kartı ödemesi", -p.amount, p.date, null, true, p.date.toEpochDay())
        }
        return out.sortedWith(compareByDescending<LedgerEntry> { it.date }.thenByDescending { it.createdAt })
    }
}
