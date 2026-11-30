package com.honeyday.app.ui.screens.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.core.Money
import com.honeyday.app.data.db.BudgetEntity
import com.honeyday.app.data.db.CategoryEntity
import com.honeyday.app.data.db.CategoryKind
import com.honeyday.app.domain.BudgetCalculator
import com.honeyday.app.domain.BudgetLevel
import com.honeyday.app.domain.FinanceCalculator
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.AmountText
import com.honeyday.app.ui.components.CategoryVisuals
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyProgressBar
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.IconBadge
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.components.MoneyField
import com.honeyday.app.ui.components.MonthSelector
import com.honeyday.app.ui.theme.HoneyColors
import java.time.YearMonth

@Composable
fun BudgetScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events)
    var monthStr by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthStr)
    var editing by remember { mutableStateOf<Pair<CategoryEntity?, BudgetEntity?>?>(null) }
    var deleting by remember { mutableStateOf<BudgetEntity?>(null) }
    val spending = remember(s, monthStr) { FinanceCalculator.expenseByCategory(s.transactions, s.cardTransactions, month.atDay(1), month.atEndOfMonth()) }
    val statuses = remember(s, spending) { BudgetCalculator.statuses(s.budgets, s.categories, spending) }
    val totalLimit = statuses.sumOf { it.limit }
    val totalSpent = statuses.sumOf { it.spent }

    Scaffold(
        topBar = { HoneyTopBar("Aylık bütçe", onBack = com.honeyday.app.ui.tabAwareBack(nav, com.honeyday.app.ui.navigation.Routes.BUDGETS)) },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { editing = null to null }, containerColor = HoneyColors.Honey,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Bütçe ekle") })
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { MonthSelector(month, { monthStr = it.toString() }) }
            if (statuses.isNotEmpty()) item {
                HoneyCard(color = HoneyColors.HoneyLight) {
                    Text("Toplam bütçe kullanımı", style = MaterialTheme.typography.labelMedium)
                    Row {
                        AmountText(totalSpent, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        Text("/ ${Money.format(totalLimit)}", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    HoneyProgressBar(Money.ratio(totalSpent, totalLimit), color = if (totalSpent > totalLimit) HoneyColors.NegativeDark else HoneyColors.HoneyDeep)
                    Spacer(Modifier.height(4.dp))
                    Text("Harcamalara kart harcamaları dahildir, iadeler düşülür. %${BudgetCalculator.WARNING_PERCENT} üzerinde uyarı verilir.", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (s.loaded && statuses.isEmpty()) item {
                EmptyState("Bütçe belirlenmemiş", "Market, ulaşım, alışveriş gibi kategoriler için aylık limit koy; aşılmaya yaklaşınca uyaralım.")
            }
            items(statuses, key = { it.budget.id }) { b ->
                val color = when (b.level) {
                    BudgetLevel.OK -> HoneyColors.PositiveDark
                    BudgetLevel.WARNING -> HoneyColors.HoneyDeep
                    BudgetLevel.EXCEEDED -> HoneyColors.NegativeDark
                }
                HoneyCard(onClick = { editing = b.category to b.budget }) {
                    ListRow(
                        b.category?.name ?: "Kategori", null,
                        leading = { IconBadge(CategoryVisuals.icon(b.category?.iconKey), CategoryVisuals.color(b.category?.iconKey, b.category?.id ?: 0)) },
                        trailing = { Text("%${b.percent}", style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold) },
                    )
                    HoneyProgressBar(b.ratio, color = color)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${Money.format(b.spent)} / ${Money.format(b.limit)} • " +
                            when (b.level) {
                                BudgetLevel.EXCEEDED -> "Bütçe ${Money.format(-b.remaining)} aşıldı!"
                                BudgetLevel.WARNING -> "Dikkat: sınıra yaklaşıldı, kalan ${Money.format(b.remaining)}"
                                BudgetLevel.OK -> "Kalan ${Money.format(b.remaining)}"
                            },
                        style = MaterialTheme.typography.bodySmall, color = if (b.level == BudgetLevel.OK) HoneyColors.TextSoft else color,
                    )
                }
            }
        }
    }

    editing?.let { (cat, budget) ->
        val used = s.budgets.map { it.categoryId }.toSet()
        val options = s.categories.filter { it.kind == CategoryKind.EXPENSE && (it.id !in used || it.id == cat?.id) }
        var selected by remember { mutableStateOf(cat) }
        var amount by remember { mutableStateOf(budget?.monthlyLimit?.let { Money.toInput(it) } ?: "") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = HoneyColors.Background,
            title = { Text(if (budget == null) "Bütçe ekle" else "Bütçeyi düzenle") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (budget == null) DropdownField("Kategori", options, selected, { selected = it }, { it.name })
                    else Text(cat?.name ?: "", style = MaterialTheme.typography.titleMedium)
                    MoneyField(amount, { amount = it; error = null }, label = "Aylık limit (₺)", error = error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = Money.parse(amount)
                    val c = selected
                    when {
                        c == null -> error = "Kategori seçin"
                        v == null || v <= 0 -> error = "Geçerli bir tutar girin"
                        else -> { vm.launchSafe("Bütçe kaydedildi") { vm.repo.saveBudget(c.id, v) }; editing = null }
                    }
                }) { Text("Kaydet", fontWeight = FontWeight.Bold, color = HoneyColors.Brown) }
            },
            dismissButton = {
                Row {
                    if (budget != null) TextButton(onClick = { deleting = budget; editing = null }) { Text("Sil", color = HoneyColors.NegativeDark) }
                    TextButton(onClick = { editing = null }) { Text("Vazgeç") }
                }
            },
        )
    }
    deleting?.let { b ->
        ConfirmDialog("Bütçe silinsin mi?", "Bu kategori için aylık limit kaldırılacak. Harcamalar etkilenmez.",
            onConfirm = { vm.launchSafe("Bütçe silindi") { vm.repo.deleteBudget(b) } }, onDismiss = { deleting = null })
    }
}
