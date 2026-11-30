package com.honeyday.app

import com.honeyday.app.data.db.AccountEntity
import com.honeyday.app.data.db.AccountFlows
import com.honeyday.app.data.db.AccountType
import com.honeyday.app.data.db.CreditCardEntity
import java.time.LocalDate

fun tl(v: Int) = v * 100L
fun d(s: String): LocalDate = LocalDate.parse(s)

fun account(id: Long, initial: Long, type: AccountType = AccountType.CHECKING) =
    AccountEntity(id = id, name = "Hesap $id", bankName = "Banka", type = type, initialBalance = initial, createdAt = d("2026-01-01"))

fun flows(id: Long, initial: Long = 0, income: Long = 0, expense: Long = 0, transferOut: Long = 0, transferIn: Long = 0,
          debtReceived: Long = 0, debtPaid: Long = 0, lent: Long = 0, collected: Long = 0, cardPaid: Long = 0) =
    AccountFlows(id, initial, income, expense, transferOut, transferIn, debtReceived, debtPaid, lent, collected, cardPaid)

fun card(id: Long = 1, limit: Long = tl(40_000), opening: Long = 0, statementDay: Int = 20, dueDay: Int = 30, minPct: Int = 20) =
    CreditCardEntity(id = id, bankName = "QNB", cardName = "Kart", limit = limit, openingDebt = opening,
        statementDay = statementDay, dueDay = dueDay, minPaymentPercent = minPct, createdAt = d("2026-01-01"))
