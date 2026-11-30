package com.honeyday.app.ui.screens.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.data.db.CategoryEntity
import com.honeyday.app.domain.EntryKind
import com.honeyday.app.domain.FinanceCalculator
import com.honeyday.app.domain.Ledger
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.AmountText
import com.honeyday.app.ui.components.ChipRow
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyChip
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.LedgerRow
import com.honeyday.app.ui.components.MonthSelector
import com.honeyday.app.ui.components.openLedgerEntry
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors
import java.time.YearMonth

private enum class TxFilter(val label: String, val kinds: Set<EntryKind>) {
    ALL("Tümü", EntryKind.entries.toSet()),
    INCOME("Gelir", setOf(EntryKind.INCOME)),
    EXPENSE("Gider", setOf(EntryKind.EXPENSE, EntryKind.CARD_PURCHASE)),
    TRANSFER("Transfer", setOf(EntryKind.TRANSFER)),
    ACCOUNT("Hesap/Bakiye", setOf(EntryKind.OPENING_BALANCE, EntryKind.TRANSFER)),
    CARD("Kart", setOf(EntryKind.CARD_PURCHASE, EntryKind.CARD_REFUND, EntryKind.CARD_PAYMENT)),
    DEBT("Borç/Alacak", setOf(EntryKind.DEBT_PAYMENT, EntryKind.COLLECTION, EntryKind.DEBT_RECEIVED, EntryKind.LENT)),
    SAVINGS("Birikim", setOf(EntryKind.SAVINGS)),
}

@Composable
fun TransactionsScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    var monthStr by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthStr)
    var filter by rememberSaveable { mutableStateOf(TxFilter.ALL) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }

    val start = month.atDay(1)
    val end = month.atEndOfMonth()
    val all = remember(s) { Ledger.all(s) }
    val entries = all.filter { e ->
        !e.date.isBefore(start) && !e.date.isAfter(end) && e.kind in filter.kinds &&
            (categoryId == null || e.categoryId == categoryId) &&
            (query.isBlank() || e.title.contains(query, true) || e.subtitle.contains(query, true))
    }
    val totals = remember(s, monthStr) { FinanceCalculator.monthTotals(s.transactions, s.cardTransactions, start, end) }
    val categories: List<CategoryEntity?> = listOf(null) + s.categories.filter { it.kind != com.honeyday.app.data.db.CategoryKind.DEBT }

    Scaffold(
        topBar = { HoneyTopBar("İşlem geçmişi", onBack = com.honeyday.app.ui.tabAwareBack(nav, Routes.TRANSACTIONS)) },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            Box {
                ExtendedFloatingActionButton(
                    onClick = { menu = true }, containerColor = HoneyColors.Honey,
                    icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Yeni işlem") },
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("➕ Gelir") }, onClick = { menu = false; nav.navigate(Routes.transactionEdit("INCOME")) })
                    DropdownMenuItem(text = { Text("➖ Gider") }, onClick = { menu = false; nav.navigate(Routes.transactionEdit("EXPENSE")) })
                    DropdownMenuItem(text = { Text("🔄 Hesaplar arası transfer") }, onClick = { menu = false; nav.navigate(Routes.transactionEdit("TRANSFER")) })
                    DropdownMenuItem(text = { Text("💳 Kart harcaması") }, onClick = { menu = false; nav.navigate(Routes.CARDS) })
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { MonthSelector(month, { monthStr = it.toString() }) }
            item {
                HoneyCard {
                    Row {
                        Column(Modifier.weight(1f)) { Text("Gelir", style = MaterialTheme.typography.labelMedium); AmountText(totals.income, positive = true) }
                        Column(Modifier.weight(1f)) { Text("Gider", style = MaterialTheme.typography.labelMedium); AmountText(totals.expense, positive = false) }
                        Column(Modifier.weight(1f)) { Text("Net", style = MaterialTheme.typography.labelMedium); AmountText(totals.net, positive = totals.net >= 0) }
                    }
                }
            }
            item {
                ChipRow { TxFilter.entries.forEach { f -> HoneyChip(f.label, filter == f, { filter = f }) } }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownField(
                        "Kategori", categories, categories.firstOrNull { it?.id == categoryId },
                        { categoryId = it?.id }, { it?.let { c -> "${c.name} (${if (c.kind.name == "INCOME") "gelir" else "gider"})" } ?: "Tüm kategoriler" },
                        Modifier.weight(1f), placeholder = "Tüm kategoriler",
                    )
                }
            }
            item { HoneyTextField(query, { query = it }, "Ara (işlem adı, hesap...)") }

            if (entries.isEmpty()) item {
                EmptyState("Bu dönemde işlem yok", "Filtreleri değiştirebilir veya yeni bir işlem ekleyebilirsin.",
                    image = com.honeyday.app.R.drawable.art_tree)
            } else {
                val grouped = entries.groupBy { it.date }
                grouped.forEach { (date, list) ->
                    item(key = "h$date") {
                        Text(DateUtils.formatDayWithName(date), style = MaterialTheme.typography.labelLarge, color = HoneyColors.TextSoft,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                    item(key = "g$date") {
                        HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            list.forEach { e -> LedgerRow(e, s, onClick = { nav.openLedgerEntry(e) }, showDate = false) }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("${entries.size} hareket • Açılış bakiyeleri, transferler, kart/borç ödemeleri ve birikimler gelir/gider toplamına dahil edilmez.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
