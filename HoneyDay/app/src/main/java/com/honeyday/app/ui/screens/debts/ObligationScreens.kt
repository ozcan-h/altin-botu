package com.honeyday.app.ui.screens.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.honeyday.app.R
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.data.db.CategoryKind
import com.honeyday.app.data.db.DebtEntity
import com.honeyday.app.data.db.DebtPaymentEntity
import com.honeyday.app.data.db.ReceivableCollectionEntity
import com.honeyday.app.data.db.ReceivableEntity
import com.honeyday.app.domain.FinanceSnapshot
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.AmountDialog
import com.honeyday.app.ui.components.AmountText
import com.honeyday.app.ui.components.ChipRow
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DateField
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.EmojiBadge
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.FormScaffold
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyChip
import com.honeyday.app.ui.components.HoneyProgressBar
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.LabelValue
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.components.MoneyField
import com.honeyday.app.ui.components.SectionHeader
import com.honeyday.app.ui.components.SwitchRow
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors
import java.time.LocalDate

enum class ObligationMode(
    val title: String, val partyLabel: String, val newTitle: String, val paidLabel: String, val remainingLabel: String,
    val payAction: String, val dueLabel: String, val emoji: String,
) {
    DEBT("Borçlarım", "Borçlu olunan kişi / kurum", "Yeni borç", "Ödenen", "Kalan borç", "Ödeme yap", "Son ödeme tarihi", "🤝"),
    RECEIVABLE("Alacaklarım", "Alacaklı olunan kişi", "Yeni alacak", "Tahsil edilen", "Kalan alacak", "Tahsilat ekle", "Tahsilat tarihi", "💵"),
}

/** Borç ve alacak için ortak gösterim modeli. */
data class ObligationUi(
    val id: Long, val party: String, val amount: Long, val paid: Long, val remaining: Long,
    val date: LocalDate, val due: LocalDate?, val description: String, val category: String?,
    val accountName: String?, val events: List<Triple<Long, LocalDate, Pair<Long, String>>>,
) {
    val closed get() = remaining <= 0
    val ratio get() = Money.ratio(paid, amount)
}

private fun obligations(s: FinanceSnapshot, mode: ObligationMode): List<ObligationUi> = when (mode) {
    ObligationMode.DEBT -> s.debtSummaries.map { d ->
        ObligationUi(d.debt.id, d.debt.creditor, d.debt.amount, d.paid, d.remaining, d.debt.date, d.debt.dueDate, d.debt.description,
            d.debt.categoryId?.let { s.categoryById[it]?.name }, d.debt.accountId?.let { s.accountById[it]?.name },
            d.payments.map { p -> Triple(p.id, p.date, p.amount to listOfNotNull(p.accountId?.let { s.accountById[it]?.name }, p.note.ifBlank { null }).joinToString(" • ")) })
    }
    ObligationMode.RECEIVABLE -> s.receivableSummaries.map { r ->
        ObligationUi(r.receivable.id, r.receivable.debtor, r.receivable.amount, r.collected, r.remaining, r.receivable.date, r.receivable.expectedDate,
            r.receivable.description, null, r.receivable.accountId?.let { s.accountById[it]?.name },
            r.collections.map { c -> Triple(c.id, c.date, c.amount to listOfNotNull(c.accountId?.let { s.accountById[it]?.name }, c.note.ifBlank { null }).joinToString(" • ")) })
    }
}

@Composable
fun ObligationListScreen(nav: NavController, mode: ObligationMode, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    var showClosed by rememberSaveable { mutableStateOf(false) }
    val all = remember(s, mode) { obligations(s, mode) }
    val list = all.filter { it.closed == showClosed }.sortedBy { it.due ?: LocalDate.MAX }
    val detail: (Long) -> String = { if (mode == ObligationMode.DEBT) Routes.debtDetail(it) else Routes.receivableDetail(it) }
    val edit = if (mode == ObligationMode.DEBT) Routes.debtEdit() else Routes.receivableEdit()

    Scaffold(
        topBar = { HoneyTopBar(mode.title, onBack = com.honeyday.app.ui.tabAwareBack(nav, if (mode == ObligationMode.DEBT) Routes.DEBTS else Routes.RECEIVABLES)) },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(edit) }, containerColor = HoneyColors.Honey,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text(mode.newTitle) })
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HoneyCard(color = if (mode == ObligationMode.DEBT) HoneyColors.Negative.copy(alpha = 0.35f) else HoneyColors.Positive.copy(alpha = 0.4f)) {
                    Text("Toplam ${mode.remainingLabel.lowercase(com.honeyday.app.core.DateUtils.TR)}", style = MaterialTheme.typography.labelMedium)
                    AmountText(all.sumOf { it.remaining }, style = MaterialTheme.typography.headlineSmall)
                    Text("${all.count { !it.closed }} aktif kayıt • ${all.count { it.closed }} kapanmış", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                ChipRow {
                    HoneyChip("Aktif", !showClosed, { showClosed = false })
                    HoneyChip(if (mode == ObligationMode.DEBT) "Ödenmiş" else "Tahsil edilmiş", showClosed, { showClosed = true })
                }
            }
            if (s.loaded && list.isEmpty()) item {
                EmptyState(
                    if (showClosed) "Geçmiş kayıt yok" else if (mode == ObligationMode.DEBT) "Borç yok, ne güzel! 🎉" else "Alacak kaydı yok",
                    if (showClosed) "Tamamen kapanan kayıtlar burada görünür." else "Yeni kayıt eklemek için aşağıdaki düğmeyi kullan.",
                    image = if (mode == ObligationMode.DEBT) R.drawable.art_bear else R.drawable.art_bee,
                )
            }
            items(list, key = { it.id }) { o ->
                HoneyCard(onClick = { nav.navigate(detail(o.id)) }) {
                    ListRow(
                        o.party,
                        buildString {
                            append(DateUtils.formatShort(o.date))
                            o.due?.let { append(" • ${mode.dueLabel}: ${DateUtils.formatShort(it)}") }
                            o.category?.let { append(" • $it") }
                        },
                        leading = { EmojiBadge(mode.emoji, if (o.due != null && o.due.isBefore(DateUtils.today()) && !o.closed) HoneyColors.Negative else HoneyColors.Honey) },
                        trailing = { AmountText(o.remaining, positive = if (o.closed) null else mode == ObligationMode.RECEIVABLE) },
                    )
                    Spacer(Modifier.height(6.dp))
                    HoneyProgressBar(o.ratio, color = if (mode == ObligationMode.DEBT) HoneyColors.HoneyDeep else HoneyColors.PositiveDark, height = 8.dp)
                    Spacer(Modifier.height(4.dp))
                    Text("${mode.paidLabel}: ${Money.format(o.paid)} / ${Money.format(o.amount)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun ObligationEditScreen(nav: NavController, mode: ObligationMode, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    var party by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var dateDay by rememberSaveable { mutableStateOf(DateUtils.today().toEpochDay()) }
    var dueDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var description by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var reminder by rememberSaveable { mutableStateOf(true) }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var createdAt by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(s.loaded) {
        if (!loaded && s.loaded) {
            if (mode == ObligationMode.DEBT) s.debts.firstOrNull { it.id == id }?.let { d ->
                party = d.creditor; amount = Money.toInput(d.amount); dateDay = d.date.toEpochDay(); dueDay = d.dueDate?.toEpochDay()
                description = d.description; categoryId = d.categoryId; accountId = d.accountId; createdAt = d.createdAt
            } else s.receivables.firstOrNull { it.id == id }?.let { r ->
                party = r.debtor; amount = Money.toInput(r.amount); dateDay = r.date.toEpochDay(); dueDay = r.expectedDate?.toEpochDay()
                description = r.description; accountId = r.accountId; createdAt = r.createdAt
            }
            reminder = false
            loaded = true
        }
    }
    val categories = s.categories.filter { it.kind == CategoryKind.DEBT }
    val accounts: List<com.honeyday.app.data.db.AccountEntity?> = listOf(null) + s.accounts.filter { !it.isArchived || it.id == accountId }

    FormScaffold(
        title = if (id == 0L) mode.newTitle else "Kaydı düzenle",
        onBack = { nav.popBackStack() },
        onSave = {
            val e = mutableMapOf<String, String>()
            val v = Money.parse(amount)
            val date = LocalDate.ofEpochDay(dateDay)
            val due = dueDay?.let { LocalDate.ofEpochDay(it) }
            if (party.isBlank()) e["party"] = "Bu alan gerekli"
            if (v == null || v <= 0) e["amount"] = "Geçerli bir tutar girin"
            if (due != null && due.isBefore(date)) e["due"] = "Bu tarih kayıt tarihinden önce olamaz"
            errors = e
            if (e.isEmpty()) {
                if (mode == ObligationMode.DEBT) {
                    val d = DebtEntity(id = id, creditor = party, amount = v!!, date = date, dueDate = due, description = description.trim(),
                        categoryId = categoryId, accountId = accountId, createdAt = createdAt)
                    vm.launchSafe("Borç kaydedildi", closeOnSuccess = true) { vm.repo.saveDebt(d, reminder && id == 0L) }
                } else {
                    val r = ReceivableEntity(id = id, debtor = party, amount = v!!, date = date, expectedDate = due, description = description.trim(),
                        accountId = accountId, createdAt = createdAt)
                    vm.launchSafe("Alacak kaydedildi", closeOnSuccess = true) { vm.repo.saveReceivable(r, reminder && id == 0L) }
                }
            }
        },
    ) {
        HoneyTextField(party, { party = it }, mode.partyLabel, error = errors["party"])
        MoneyField(amount, { amount = it }, label = if (mode == ObligationMode.DEBT) "Borç tutarı (₺)" else "Alacak tutarı (₺)", error = errors["amount"])
        DateField(if (mode == ObligationMode.DEBT) "Borç tarihi" else "Alacak tarihi", LocalDate.ofEpochDay(dateDay), { it?.let { d -> dateDay = d.toEpochDay() } })
        DateField("${mode.dueLabel} (opsiyonel)", dueDay?.let { LocalDate.ofEpochDay(it) }, { dueDay = it?.toEpochDay() }, allowClear = true, error = errors["due"])
        if (mode == ObligationMode.DEBT) {
            DropdownField("Kategori", categories, categories.firstOrNull { it.id == categoryId }, { categoryId = it.id }, { it.name })
        }
        DropdownField(
            if (mode == ObligationMode.DEBT) "Para hangi hesaba girdi? (opsiyonel)" else "Para hangi hesaptan çıktı? (opsiyonel)",
            accounts, accounts.firstOrNull { it?.id == accountId }, { accountId = it?.id },
            { it?.let { a -> "${a.name} • ${a.bankName}" } ?: "Hesabı etkilemesin" },
        )
        Text(
            if (mode == ObligationMode.DEBT) "Borç olarak nakit aldıysan hesabı seç: hesap bakiyesi artar, borç da kaydedilir (net durum değişmez). Gelir olarak sayılmaz."
            else "Birine nakit borç verdiysen hesabı seç: hesap bakiyesi azalır, alacak kaydedilir (net durum değişmez). Gider olarak sayılmaz.",
            style = MaterialTheme.typography.bodySmall,
        )
        HoneyTextField(description, { description = it }, "Açıklama (opsiyonel)", singleLine = false, minLines = 2)
        if (id == 0L && dueDay != null) SwitchRow("Hatırlatıcı oluştur", "${mode.dueLabel} için 1 gün önce bildirim", reminder, { reminder = it })
    }
}

@Composable
fun ObligationDetailScreen(nav: NavController, mode: ObligationMode, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    val o = remember(s, mode, id) { obligations(s, mode).firstOrNull { it.id == id } }
    var payDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleteEvent by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            HoneyTopBar(o?.party ?: mode.title, onBack = { nav.popBackStack() }) {
                IconButton(onClick = { nav.navigate(if (mode == ObligationMode.DEBT) Routes.debtEdit(id) else Routes.receivableEdit(id)) }) { Icon(Icons.Rounded.Edit, "Düzenle") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Sil") }
            }
        },
        containerColor = HoneyColors.Background,
    ) { padding ->
        if (o == null) return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                HoneyCard(color = HoneyColors.HoneyLight) {
                    Text(mode.remainingLabel, style = MaterialTheme.typography.labelMedium)
                    AmountText(o.remaining, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    HoneyProgressBar(o.ratio)
                    Spacer(Modifier.height(8.dp))
                    LabelValue("Başlangıç tutarı", Money.format(o.amount))
                    LabelValue(mode.paidLabel, Money.format(o.paid))
                    LabelValue("Kayıt tarihi", DateUtils.formatDate(o.date))
                    o.due?.let { LabelValue(mode.dueLabel, "${DateUtils.formatDate(it)} (${DateUtils.relativeDay(it)})") }
                    o.category?.let { LabelValue("Kategori", it) }
                    o.accountName?.let { LabelValue("İlgili hesap", it) }
                    if (o.description.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(o.description, style = MaterialTheme.typography.bodyMedium) }
                    if (o.closed) { Spacer(Modifier.height(6.dp)); Text("✅ Bu kayıt tamamen kapandı.", style = MaterialTheme.typography.titleSmall, color = HoneyColors.PositiveDark) }
                }
            }
            if (!o.closed) item {
                Button(onClick = { payDialog = true }, Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HoneyColors.Brown)) { Text(mode.payAction) }
            }
            item {
                Row {
                    Column(Modifier.weight(1f)) { SectionHeader(if (mode == ObligationMode.DEBT) "Ödeme geçmişi" else "Tahsilat geçmişi") }
                }
            }
            item {
                HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    if (o.events.isEmpty()) Text("Henüz kayıt yok. Kısmi ödemeler burada listelenir.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
                    o.events.forEach { (eid, date, info) ->
                        ListRow(
                            Money.format(info.first), DateUtils.formatDate(date) + if (info.second.isNotBlank()) " • ${info.second}" else "",
                            leading = { EmojiBadge("✅", HoneyColors.Positive) },
                            trailing = { IconButton(onClick = { deleteEvent = eid }) { Icon(Icons.Rounded.Delete, "Sil", tint = HoneyColors.TextSoft) } },
                        )
                    }
                }
            }
        }
    }

    if (payDialog && o != null) {
        var accountId by remember { mutableStateOf<Long?>(s.accounts.firstOrNull { !it.isArchived }?.id) }
        val accounts: List<com.honeyday.app.data.db.AccountEntity?> = listOf(null) + s.accounts.filter { !it.isArchived }
        AmountDialog(
            title = mode.payAction, confirmLabel = "Kaydet", initialAmount = o.remaining,
            onDismiss = { payDialog = false },
            onConfirm = { amount, date, note ->
                if (amount > o.remaining) {
                    vm.launchSafe { throw com.honeyday.app.data.repository.FinanceException("Tutar kalan miktardan (${Money.format(o.remaining)}) fazla olamaz") }
                } else {
                    payDialog = false
                    if (mode == ObligationMode.DEBT) vm.launchSafe("Ödeme kaydedildi") {
                        vm.repo.addDebtPayment(DebtPaymentEntity(debtId = id, amount = amount, date = date, accountId = accountId, note = note))
                    } else vm.launchSafe("Tahsilat kaydedildi") {
                        vm.repo.addCollection(ReceivableCollectionEntity(receivableId = id, amount = amount, date = date, accountId = accountId, note = note))
                    }
                }
            },
        ) {
            DropdownField(
                if (mode == ObligationMode.DEBT) "Ödenen hesap" else "Paranın girdiği hesap", accounts, accounts.firstOrNull { it?.id == accountId },
                { accountId = it?.id }, { it?.let { a -> "${a.name} • ${a.bankName}" } ?: "Hesabı etkilemesin" },
            )
            Text("Kısmi ${if (mode == ObligationMode.DEBT) "ödeme" else "tahsilat"} yapılabilir. Kalan: ${Money.format(o.remaining)}", style = MaterialTheme.typography.bodySmall)
        }
    }
    deleteEvent?.let { eid ->
        ConfirmDialog("Kayıt silinsin mi?", "Bu ${if (mode == ObligationMode.DEBT) "ödeme" else "tahsilat"} silinecek ve kalan tutar güncellenecek.",
            onConfirm = {
                vm.launchSafe("Silindi") {
                    if (mode == ObligationMode.DEBT) s.debtPayments.firstOrNull { it.id == eid }?.let { vm.repo.deleteDebtPayment(it) }
                    else s.collections.firstOrNull { it.id == eid }?.let { vm.repo.deleteCollection(it) }
                }
            },
            onDismiss = { deleteEvent = null })
    }
    if (confirmDelete) ConfirmDialog(
        "Kayıt silinsin mi?", "Bu kayıt ve tüm ${if (mode == ObligationMode.DEBT) "ödemeleri" else "tahsilatları"} kalıcı olarak silinecek; ilgili hesap bakiyeleri geri alınacak.",
        onConfirm = {
            vm.launchSafe("Silindi", closeOnSuccess = true) {
                if (mode == ObligationMode.DEBT) vm.repo.deleteDebt(id) else vm.repo.deleteReceivable(id)
            }
        },
        onDismiss = { confirmDelete = false },
    )
}
