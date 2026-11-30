package com.honeyday.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import com.honeyday.app.core.DateUtils
import com.honeyday.app.domain.EntryKind
import com.honeyday.app.domain.FinanceSnapshot
import com.honeyday.app.domain.LedgerEntry
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors

@Composable
fun LedgerRow(entry: LedgerEntry, snapshot: FinanceSnapshot, onClick: (() -> Unit)?, showDate: Boolean = true) {
    val cat = entry.categoryId?.let { snapshot.categoryById[it] }
    val (icon, tint) = when (entry.kind) {
        EntryKind.TRANSFER -> Icons.Rounded.SwapHoriz to HoneyColors.Sky
        EntryKind.CARD_PAYMENT -> Icons.Rounded.CreditCard to HoneyColors.Lavender
        EntryKind.DEBT_PAYMENT, EntryKind.DEBT_RECEIVED -> Icons.Rounded.Handshake to HoneyColors.Negative
        EntryKind.COLLECTION, EntryKind.LENT -> Icons.Rounded.Payments to HoneyColors.Positive
        EntryKind.OPENING_BALANCE -> Icons.Rounded.AccountBalance to HoneyColors.Honey
        EntryKind.SAVINGS -> Icons.Rounded.Savings to HoneyColors.HoneyDeep
        else -> (cat?.let { CategoryVisuals.icon(it.iconKey) } ?: Icons.Rounded.AccountBalance) to
            CategoryVisuals.color(cat?.iconKey, cat?.id ?: 0)
    }
    ListRow(
        title = entry.title,
        subtitle = if (showDate) "${DateUtils.formatShort(entry.date)} • ${entry.subtitle}" else entry.subtitle,
        leading = { IconBadge(icon, tint) },
        trailing = {
            AmountText(
                entry.amount,
                positive = if (entry.neutral) null else entry.amount > 0,
                showPlus = !entry.neutral,
                style = MaterialTheme.typography.titleSmall,
            )
        },
        onClick = onClick,
    )
}

fun NavController.openLedgerEntry(e: LedgerEntry) {
    when (e.kind) {
        EntryKind.INCOME -> navigate(Routes.transactionEdit("INCOME", e.refId))
        EntryKind.EXPENSE -> navigate(Routes.transactionEdit("EXPENSE", e.refId))
        EntryKind.TRANSFER -> navigate(Routes.transactionEdit("TRANSFER", e.refId))
        EntryKind.CARD_PURCHASE, EntryKind.CARD_REFUND -> navigate(Routes.cardTxEdit(e.parentId ?: 0, e.refId))
        EntryKind.CARD_PAYMENT -> navigate(Routes.cardDetail(e.parentId ?: 0))
        EntryKind.DEBT_PAYMENT, EntryKind.DEBT_RECEIVED -> navigate(Routes.debtDetail(e.parentId ?: 0))
        EntryKind.COLLECTION, EntryKind.LENT -> navigate(Routes.receivableDetail(e.parentId ?: 0))
        EntryKind.OPENING_BALANCE -> navigate(Routes.accountDetail(e.refId))
        EntryKind.SAVINGS -> navigate(Routes.savingsDetail(e.parentId ?: 0))
    }
}
