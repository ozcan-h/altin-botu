package com.honeyday.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val HOME = "home"
    const val TRANSACTIONS = "transactions"
    const val CALENDAR = "calendar"
    const val REPORTS = "reports"
    const val MORE = "more"

    const val TRANSACTION_EDIT = "transaction_edit?type={type}&id={id}"
    fun transactionEdit(type: String = "EXPENSE", id: Long = 0) = "transaction_edit?type=$type&id=$id"

    const val ACCOUNTS = "accounts"
    const val ACCOUNT_EDIT = "account_edit?id={id}"
    fun accountEdit(id: Long = 0) = "account_edit?id=$id"
    const val ACCOUNT_DETAIL = "account_detail/{id}"
    fun accountDetail(id: Long) = "account_detail/$id"

    const val CARDS = "cards"
    const val CARD_EDIT = "card_edit?id={id}"
    fun cardEdit(id: Long = 0) = "card_edit?id=$id"
    const val CARD_DETAIL = "card_detail/{id}"
    fun cardDetail(id: Long) = "card_detail/$id"
    const val CARD_TX_EDIT = "card_tx_edit?cardId={cardId}&id={id}&type={type}"
    fun cardTxEdit(cardId: Long, id: Long = 0, type: String = "PURCHASE") = "card_tx_edit?cardId=$cardId&id=$id&type=$type"

    const val DEBTS = "debts"
    const val DEBT_EDIT = "debt_edit?id={id}"
    fun debtEdit(id: Long = 0) = "debt_edit?id=$id"
    const val DEBT_DETAIL = "debt_detail/{id}"
    fun debtDetail(id: Long) = "debt_detail/$id"

    const val RECEIVABLES = "receivables"
    const val RECEIVABLE_EDIT = "receivable_edit?id={id}"
    fun receivableEdit(id: Long = 0) = "receivable_edit?id=$id"
    const val RECEIVABLE_DETAIL = "receivable_detail/{id}"
    fun receivableDetail(id: Long) = "receivable_detail/$id"

    const val REMINDERS = "reminders"
    const val REMINDER_EDIT = "reminder_edit?id={id}&date={date}"
    fun reminderEdit(id: Long = 0, date: Long = -1) = "reminder_edit?id=$id&date=$date"

    const val RECURRING = "recurring"
    const val RECURRING_EDIT = "recurring_edit?id={id}"
    fun recurringEdit(id: Long = 0) = "recurring_edit?id=$id"

    const val BUDGETS = "budgets"

    const val SAVINGS = "savings"
    const val SAVINGS_EDIT = "savings_edit?id={id}"
    fun savingsEdit(id: Long = 0) = "savings_edit?id=$id"
    const val SAVINGS_DETAIL = "savings_detail/{id}"
    fun savingsDetail(id: Long) = "savings_detail/$id"

    const val SPECIAL_DATES = "special_dates"
    const val SETTINGS = "settings"
    const val PIN_SETUP = "pin_setup"
    const val CATEGORIES = "categories"
}

enum class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    HOME(Routes.HOME, "Ana Sayfa", Icons.Rounded.Home),
    TRANSACTIONS(Routes.TRANSACTIONS, "İşlemler", Icons.AutoMirrored.Rounded.ReceiptLong),
    CALENDAR(Routes.CALENDAR, "Takvim", Icons.Rounded.CalendarMonth),
    REPORTS(Routes.REPORTS, "Raporlar", Icons.Rounded.BarChart),
    MORE(Routes.MORE, "Menü", Icons.Rounded.GridView),
}
