package com.honeyday.app.ui.screens.recurring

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.honeyday.app.core.RepeatType
import com.honeyday.app.data.db.CategoryKind
import com.honeyday.app.data.db.RecurringPaymentEntity
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.AmountDialog
import com.honeyday.app.ui.components.AmountText
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DateField
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.EmojiBadge
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.FormScaffold
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.components.MoneyField
import com.honeyday.app.ui.components.SectionHeader
import com.honeyday.app.ui.components.SwitchRow
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors
import java.time.LocalDate

private fun RecurringPaymentEntity.repeatText() = when (repeat) {
    RepeatType.CUSTOM_DAYS -> "$repeatInterval günde bir"
    else -> repeat.label
}

@Composable
fun RecurringScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events)
    val today = DateUtils.today()
    val active = s.recurring.filter { it.isActive }.sortedBy { it.nextDueDate }
    val finished = s.recurring.filter { !it.isActive }
    var paying by remember { mutableStateOf<RecurringPaymentEntity?>(null) }
    var skipping by remember { mutableStateOf<RecurringPaymentEntity?>(null) }
    val monthlyTotal = active.filter { it.repeat == RepeatType.MONTHLY }.sumOf { it.amount }

    Scaffold(
        topBar = { HoneyTopBar("Düzenli ödemeler", onBack = com.honeyday.app.ui.tabAwareBack(nav, Routes.RECURRING)) },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(Routes.recurringEdit()) }, containerColor = HoneyColors.Honey,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Yeni plan") })
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HoneyCard(color = HoneyColors.HoneyLight) {
                    Text("Aylık düzenli ödemeler toplamı", style = MaterialTheme.typography.labelMedium)
                    AmountText(monthlyTotal, style = MaterialTheme.typography.headlineSmall)
                    Text("Plan, ödeme yapılana kadar hesabından para düşmez. Ödediğinde \"Ödendi\" de; gider işlemi otomatik oluşur.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            if (s.loaded && s.recurring.isEmpty()) item {
                EmptyState("Düzenli ödeme yok", "Kira, fatura, abonelik ve taksitlerini ekle; vadesi gelince hatırlatalım.")
            }
            items(active, key = { it.id }) { p ->
                val overdue = p.nextDueDate.isBefore(today)
                HoneyCard(onClick = { nav.navigate(Routes.recurringEdit(p.id)) }) {
                    ListRow(
                        p.name,
                        "${p.repeatText()} • ${s.categoryName(p.categoryId)}" + (p.accountId?.let { " • ${s.accountById[it]?.name}" } ?: ""),
                        leading = { EmojiBadge("🔁", if (overdue) HoneyColors.Negative else HoneyColors.Honey) },
                        trailing = { AmountText(p.amount) },
                    )
                    Text(
                        "Sıradaki vade: ${DateUtils.formatDate(p.nextDueDate)}" + DateUtils.relativeDay(p.nextDueDate).let { r -> if (r == DateUtils.formatShort(p.nextDueDate)) "" else " ($r)" } + (p.endDate?.let { " • Bitiş: ${DateUtils.formatShort(it)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = if (overdue) HoneyColors.NegativeDark else HoneyColors.TextSoft,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { paying = p }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = HoneyColors.PositiveDark)) { Text("Ödendi") }
                        OutlinedButton(onClick = { skipping = p }, Modifier.weight(1f)) { Text("Bu vadeyi atla") }
                    }
                }
            }
            if (finished.isNotEmpty()) {
                item { SectionHeader("Tamamlanan planlar") }
                items(finished, key = { it.id }) { p ->
                    HoneyCard(onClick = { nav.navigate(Routes.recurringEdit(p.id)) }, color = HoneyColors.Beige) {
                        ListRow(p.name, "${p.repeatText()} • ${p.paidCount} vade işlendi", leading = { EmojiBadge("✅", HoneyColors.Positive) }, trailing = { AmountText(p.amount) })
                    }
                }
            }
        }
    }

    paying?.let { p ->
        var accountId by remember { mutableStateOf(p.accountId ?: s.accounts.firstOrNull { !it.isArchived }?.id) }
        val accounts = s.accounts.filter { !it.isArchived }
        AmountDialog(
            title = "${p.name} ödendi", confirmLabel = "Kaydet", initialAmount = p.amount, showNote = false,
            onDismiss = { paying = null },
            onConfirm = { amount, date, _ ->
                val acc = accountId
                if (acc == null) vm.launchSafe { throw com.honeyday.app.data.repository.FinanceException("Ödemenin yapıldığı hesabı seçin") }
                else { paying = null; vm.launchSafe("Ödeme kaydedildi; sıradaki vade planlandı") { vm.repo.markRecurringPaid(p.id, amount, date, acc) } }
            },
        ) {
            DropdownField("Ödenen hesap", accounts, accounts.firstOrNull { it.id == accountId }, { accountId = it.id }, { "${it.name} • ${it.bankName}" })
            Text("Vade: ${DateUtils.formatDate(p.nextDueDate)}. Bu ödeme gider olarak kaydedilir ve hesap bakiyesinden düşer.", style = MaterialTheme.typography.bodySmall)
        }
    }
    skipping?.let { p ->
        ConfirmDialog("Vade atlansın mı?", "${DateUtils.formatDate(p.nextDueDate)} vadesi ödeme kaydı oluşturulmadan atlanacak.", confirmLabel = "Atla", destructive = false,
            onConfirm = { vm.launchSafe("Vade atlandı") { vm.repo.skipRecurring(p.id) } }, onDismiss = { skipping = null })
    }
}

@Composable
fun RecurringEditScreen(nav: NavController, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var startDay by rememberSaveable { mutableStateOf(DateUtils.today().toEpochDay()) }
    var endDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var repeat by rememberSaveable { mutableStateOf(RepeatType.MONTHLY) }
    var interval by rememberSaveable { mutableStateOf("30") }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(com.honeyday.app.data.db.DefaultCategories.BILLS) }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var notifyDays by rememberSaveable { mutableStateOf(1) }
    var notify by rememberSaveable { mutableStateOf(true) }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var original by remember { mutableStateOf<RecurringPaymentEntity?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(s.loaded) {
        val p = s.recurring.firstOrNull { it.id == id }
        original = p
        if (!loaded && p != null) {
            name = p.name; amount = Money.toInput(p.amount); startDay = p.startDate.toEpochDay(); endDay = p.endDate?.toEpochDay()
            repeat = p.repeat; interval = p.repeatInterval.toString(); categoryId = p.categoryId; accountId = p.accountId
            notifyDays = p.notifyDaysBefore; notify = p.notifyEnabled; loaded = true
        }
    }
    val categories = s.categories.filter { it.kind == CategoryKind.EXPENSE }
    val accounts: List<com.honeyday.app.data.db.AccountEntity?> = listOf(null) + s.accounts.filter { !it.isArchived || it.id == accountId }
    val payments = s.transactions.filter { it.recurringPaymentId == id && id != 0L }.sortedByDescending { it.date }

    FormScaffold(
        title = if (id == 0L) "Yeni düzenli ödeme" else "Planı düzenle",
        onBack = { nav.popBackStack() },
        onSave = {
            val e = mutableMapOf<String, String>()
            val v = Money.parse(amount)
            val iv = if (repeat == RepeatType.CUSTOM_DAYS) interval.toIntOrNull() else 1
            if (name.isBlank()) e["name"] = "Ödeme adı gerekli"
            if (v == null || v <= 0) e["amount"] = "Geçerli bir tutar girin"
            if (iv == null || iv < 1) e["interval"] = "En az 1 gün"
            if (endDay != null && endDay!! < startDay) e["end"] = "Bitiş başlangıçtan önce olamaz"
            errors = e
            if (e.isEmpty()) {
                val start = LocalDate.ofEpochDay(startDay)
                val entity = (original ?: RecurringPaymentEntity(name = "", amount = 0, categoryId = null, accountId = null, startDate = start, repeat = repeat, nextDueDate = start)).copy(
                    name = name, amount = v!!, categoryId = categoryId, accountId = accountId, startDate = start, repeat = repeat, repeatInterval = iv!!,
                    endDate = endDay?.let { LocalDate.ofEpochDay(it) }, notifyDaysBefore = notifyDays, notifyEnabled = notify,
                )
                vm.launchSafe("Plan kaydedildi", closeOnSuccess = true) { vm.repo.saveRecurring(entity) }
            }
        },
        actions = { if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Sil") } },
    ) {
        HoneyTextField(name, { name = it }, "Ödeme adı", error = errors["name"], placeholder = "Örn: Kira, İnternet, Kredi taksiti")
        MoneyField(amount, { amount = it }, error = errors["amount"])
        DropdownField("Tekrarlama aralığı", RepeatType.entries.filter { it != RepeatType.NONE }, repeat, { repeat = it }, { it.label })
        if (repeat == RepeatType.CUSTOM_DAYS) HoneyTextField(interval, { v -> if (v.all { it.isDigit() } && v.length <= 4) interval = v }, "Kaç günde bir?",
            error = errors["interval"], keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
        DateField("Başlangıç (ilk vade) tarihi", LocalDate.ofEpochDay(startDay), { it?.let { d -> startDay = d.toEpochDay() } })
        DateField("Son ödeme / bitiş tarihi (opsiyonel)", endDay?.let { LocalDate.ofEpochDay(it) }, { endDay = it?.toEpochDay() }, allowClear = true, error = errors["end"])
        DropdownField("Kategori", categories, categories.firstOrNull { it.id == categoryId }, { categoryId = it.id }, { it.name })
        DropdownField("Varsayılan hesap", accounts, accounts.firstOrNull { it?.id == accountId }, { accountId = it?.id }, { it?.let { a -> "${a.name} • ${a.bankName}" } ?: "Ödeme sırasında seç" })
        SwitchRow("Bildirim gönder", "Vade yaklaşınca hatırlat", notify, { notify = it })
        if (notify) DropdownField("Ne zaman?", listOf(0, 1, 3, 7), notifyDays, { notifyDays = it }, { if (it == 0) "Vade günü" else "$it gün önce" })
        original?.let { p ->
            Text("Sıradaki vade: ${DateUtils.formatDate(p.nextDueDate)} • ${p.paidCount} vade işlendi", style = MaterialTheme.typography.bodySmall)
            Text("Başlangıç tarihi veya aralık değişirse sıradaki vade bugünden itibaren yeniden hesaplanır.", style = MaterialTheme.typography.bodySmall)
        }
        if (payments.isNotEmpty()) {
            SectionHeader("Gerçekleşen ödemeler")
            HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                payments.forEach { t ->
                    ListRow(Money.format(t.amount), "${DateUtils.formatDate(t.date)} • ${s.accountById[t.accountId]?.name}", leading = { EmojiBadge("✅", HoneyColors.Positive) },
                        onClick = { nav.navigate(Routes.transactionEdit("EXPENSE", t.id)) })
                }
            }
        }
        Column { Spacer(Modifier.height(8.dp)) }
    }
    if (confirmDelete) ConfirmDialog("Plan silinsin mi?", "Plan silinir; daha önce gerçekleşmiş ödemeler (gider işlemleri) korunur.",
        onConfirm = { vm.launchSafe("Plan silindi", closeOnSuccess = true) { vm.repo.deleteRecurring(id) } }, onDismiss = { confirmDelete = false })
}
