package com.honeyday.app.ui.screens.accounts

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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Wallet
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.data.db.AccountEntity
import com.honeyday.app.data.db.AccountType
import com.honeyday.app.domain.Ledger
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.AmountText
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.FormScaffold
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.IconBadge
import com.honeyday.app.ui.components.LabelValue
import com.honeyday.app.ui.components.LedgerRow
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.components.MoneyField
import com.honeyday.app.ui.components.SectionHeader
import com.honeyday.app.ui.components.openLedgerEntry
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors

private fun AccountType.icon() = if (this == AccountType.CASH) Icons.Rounded.Wallet else Icons.Rounded.AccountBalance
private fun AccountType.tint() = when (this) {
    AccountType.CASH -> HoneyColors.Positive
    AccountType.DEPOSIT -> HoneyColors.Lavender
    AccountType.CHECKING -> HoneyColors.Honey
    AccountType.OTHER -> HoneyColors.Sky
}

@Composable
fun AccountsScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    val list = s.accountsWithBalance
    val active = list.filter { !it.account.isArchived }
    val archived = list.filter { it.account.isArchived }
    Scaffold(
        topBar = { HoneyTopBar("Hesaplar & Nakit", onBack = com.honeyday.app.ui.tabAwareBack(nav, Routes.ACCOUNTS)) {
            IconButton(onClick = { nav.navigate(Routes.transactionEdit("TRANSFER")) }) { Icon(Icons.Rounded.SwapHoriz, "Transfer") }
        } },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(Routes.accountEdit()) }, containerColor = HoneyColors.Honey,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Hesap ekle") })
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HoneyCard(color = HoneyColors.HoneyLight) {
                    Text("Toplam varlık (banka + nakit)", style = MaterialTheme.typography.labelMedium)
                    AmountText(list.sumOf { it.balance }, style = MaterialTheme.typography.headlineSmall)
                    Text("Bakiyeler, başlangıç bakiyesi ve tüm hareketlerden otomatik hesaplanır.", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (s.loaded && list.isEmpty()) item {
                EmptyState("Henüz hesap yok", "Ziraat, Akbank, QNB gibi banka hesaplarını veya nakit cüzdanını ekle.",
                    actionLabel = "Hesap ekle", onAction = { nav.navigate(Routes.accountEdit()) })
            }
            items(active, key = { it.account.id }) { a ->
                HoneyCard(onClick = { nav.navigate(Routes.accountDetail(a.account.id)) }, contentPadding = PaddingValues(12.dp)) {
                    ListRow(
                        a.account.name, "${a.account.bankName} • ${a.account.type.label}",
                        leading = { IconBadge(a.account.type.icon(), a.account.type.tint()) },
                        trailing = { AmountText(a.balance, positive = if (a.balance < 0) false else null) },
                    )
                }
            }
            if (archived.isNotEmpty()) {
                item { SectionHeader("Arşivlenmiş hesaplar") }
                items(archived, key = { it.account.id }) { a ->
                    HoneyCard(onClick = { nav.navigate(Routes.accountDetail(a.account.id)) }, color = HoneyColors.Beige, contentPadding = PaddingValues(12.dp)) {
                        ListRow(a.account.name, a.account.bankName, leading = { IconBadge(Icons.Rounded.Archive, HoneyColors.TextSoft) },
                            trailing = { AmountText(a.balance) })
                    }
                }
            }
        }
    }
}

@Composable
fun AccountEditScreen(nav: NavController, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    var name by rememberSaveable { mutableStateOf("") }
    var bankChoice by rememberSaveable { mutableStateOf<String?>(null) }
    var customBank by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(AccountType.CHECKING) }
    var initial by rememberSaveable { mutableStateOf("0") }
    var negative by rememberSaveable { mutableStateOf(false) }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var original by remember { mutableStateOf<AccountEntity?>(null) }

    val banks = listOf("Ziraat Bankası", "Akbank", "QNB", "Garanti BBVA", "İş Bankası", "Yapı Kredi", "Halkbank", "VakıfBank", "Enpara", "Diğer")
    LaunchedEffect(s.loaded) {
        val a = s.accounts.firstOrNull { it.id == id }
        original = a
        if (!loaded && s.loaded && a != null) {
            name = a.name; type = a.type
            if (a.bankName in banks) bankChoice = a.bankName else if (a.type != AccountType.CASH) { bankChoice = "Diğer"; customBank = a.bankName }
            initial = Money.toInput(a.initialBalance); negative = a.initialBalance < 0
            loaded = true
        }
    }

    FormScaffold(
        title = if (id == 0L) "Yeni hesap" else "Hesabı düzenle",
        onBack = { nav.popBackStack() },
        onSave = {
            val e = mutableMapOf<String, String>()
            val v = Money.parse(initial.ifBlank { "0" })
            if (name.isBlank()) e["name"] = "Hesap adı gerekli"
            val bank = when {
                type == AccountType.CASH -> "Nakit"
                bankChoice == "Diğer" -> customBank.trim().ifBlank { "Diğer" }
                else -> bankChoice ?: ""
            }
            if (type != AccountType.CASH && bankChoice == null) e["bank"] = "Banka seçin"
            if (v == null) e["initial"] = "Geçerli bir tutar girin"
            errors = e
            if (e.isEmpty()) {
                val entity = AccountEntity(
                    id = id, name = name, bankName = bank,
                    type = type, initialBalance = if (negative) -v!! else v!!,
                    isArchived = original?.isArchived ?: false, createdAt = original?.createdAt ?: DateUtils.today(),
                )
                vm.launchSafe("Hesap kaydedildi", closeOnSuccess = true) { vm.repo.saveAccount(entity) }
            }
        },
    ) {
        DropdownField("Hesap türü", AccountType.entries, type, { type = it }, { it.label })
        HoneyTextField(name, { name = it }, "Hesap adı", error = errors["name"], placeholder = if (type == AccountType.CASH) "Örn: Cüzdan" else "Örn: Maaş hesabı")
        if (type != AccountType.CASH) {
            DropdownField("Banka", banks, bankChoice, { bankChoice = it }, { it }, error = errors["bank"])
            if (bankChoice == "Diğer") HoneyTextField(customBank, { customBank = it }, "Banka adı")
        }
        MoneyField(initial, { initial = it }, label = "Başlangıç bakiyesi (₺)", error = errors["initial"])
        com.honeyday.app.ui.components.SwitchRow("Eksi bakiye (ek hesap / KMH)", "Başlangıç bakiyesi negatifse işaretleyin", negative, { negative = it })
        Text(
            "Güncel bakiye; başlangıç bakiyesine gelir, gider, transfer, borç/alacak ve kart ödemeleri eklenerek otomatik hesaplanır.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
fun AccountDetailScreen(nav: NavController, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    val item = s.accountsWithBalance.firstOrNull { it.account.id == id }
    var confirmDelete by remember { mutableStateOf(false) }
    val entries = remember(s, id) { Ledger.forAccount(s, id) }

    Scaffold(
        topBar = {
            HoneyTopBar(item?.account?.name ?: "Hesap", onBack = { nav.popBackStack() }) {
                IconButton(onClick = { nav.navigate(Routes.accountEdit(id)) }) { Icon(Icons.Rounded.Edit, "Düzenle") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Sil") }
            }
        },
        containerColor = HoneyColors.Background,
    ) { padding ->
        if (item == null) return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HoneyCard(color = HoneyColors.HoneyLight) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(item.account.type.icon(), item.account.type.tint(), size = 48.dp)
                        Spacer(Modifier.padding(6.dp))
                        Column {
                            Text(item.account.bankName, style = MaterialTheme.typography.labelMedium)
                            Text(item.account.type.label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Güncel bakiye", style = MaterialTheme.typography.labelMedium)
                    AmountText(item.balance, style = MaterialTheme.typography.headlineMedium)
                    LabelValue("Başlangıç bakiyesi", Money.format(item.account.initialBalance))
                    LabelValue("Hareket sayısı", "${entries.size}")
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { nav.navigate(Routes.transactionEdit("TRANSFER")) }, Modifier.weight(1f)) { Text("Transfer yap") }
                    OutlinedButton(
                        onClick = { vm.launchSafe(if (item.account.isArchived) "Arşivden çıkarıldı" else "Arşivlendi") { vm.repo.setAccountArchived(id, !item.account.isArchived) } },
                        Modifier.weight(1f),
                    ) {
                        Icon(if (item.account.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, null)
                        Text(if (item.account.isArchived) " Arşivden çıkar" else " Arşivle")
                    }
                }
            }
            item { SectionHeader("Hesap hareketleri") }
            if (entries.isEmpty()) item {
                EmptyState("Hareket yok", "Bu hesaba ait gelir, gider veya transfer bulunmuyor.", image = com.honeyday.app.R.drawable.art_honeycomb)
            } else item {
                HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    entries.forEach { e -> LedgerRow(e.copy(neutral = false), s, onClick = { nav.openLedgerEntry(e) }) }
                }
            }
        }
    }

    if (confirmDelete) ConfirmDialog(
        "Hesap silinsin mi?",
        "Yalnızca hiç hareketi olmayan hesaplar silinebilir. Hareketi olan hesapları finansal geçmiş korunsun diye arşivleyebilirsiniz.",
        onConfirm = { vm.launchSafe("Hesap silindi", closeOnSuccess = true) { vm.repo.deleteAccount(id) } },
        onDismiss = { confirmDelete = false },
    )
}
