package com.honeyday.app.ui.screens.transactions

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.data.db.CategoryKind
import com.honeyday.app.data.db.TransactionEntity
import com.honeyday.app.data.db.TxType
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.ChipRow
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DateField
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.FormScaffold
import com.honeyday.app.ui.components.HoneyChip
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.InfoBanner
import com.honeyday.app.ui.components.MoneyField
import com.honeyday.app.ui.navigation.Routes
import java.time.LocalDate

@Composable
fun TransactionEditScreen(nav: NavController, initialType: String, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }

    var type by rememberSaveable { mutableStateOf(runCatching { TxType.valueOf(initialType) }.getOrDefault(TxType.EXPENSE)) }
    var title by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var dateDay by rememberSaveable { mutableStateOf(DateUtils.today().toEpochDay()) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var toAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var description by rememberSaveable { mutableStateOf("") }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var original by remember { mutableStateOf<TransactionEntity?>(null) }

    LaunchedEffect(s.loaded) {
        if (!loaded && s.loaded) {
            s.transactions.firstOrNull { it.id == id }?.let { t ->
                original = t
                type = t.type; title = t.title; amount = Money.toInput(t.amount); dateDay = t.date.toEpochDay()
                categoryId = t.categoryId; accountId = t.accountId; toAccountId = t.toAccountId; description = t.description
            }
            loaded = true
        }
        if (id != 0L && original == null) original = s.transactions.firstOrNull { it.id == id }
        if (accountId == null && id == 0L) accountId = s.accounts.firstOrNull { !it.isArchived }?.id
    }

    val accounts = s.accounts.filter { !it.isArchived || it.id == accountId || it.id == toAccountId }
    val catKind = if (type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
    val categories = s.categories.filter { it.kind == catKind }

    val screenTitle = when {
        id != 0L -> "İşlemi düzenle"
        type == TxType.INCOME -> "Gelir ekle"
        type == TxType.EXPENSE -> "Gider ekle"
        else -> "Transfer"
    }

    FormScaffold(
        title = screenTitle,
        onBack = { nav.popBackStack() },
        onSave = {
            val e = mutableMapOf<String, String>()
            val value = Money.parse(amount)
            if (value == null || value <= 0) e["amount"] = "Geçerli bir tutar girin"
            if (title.isBlank() && type != TxType.TRANSFER) e["title"] = "İşlem adı gerekli"
            if (accountId == null) e["account"] = "Hesap seçin"
            if (type == TxType.TRANSFER) {
                if (toAccountId == null) e["to"] = "Hedef hesap seçin"
                else if (toAccountId == accountId) e["to"] = "Kaynak ve hedef aynı olamaz"
            }
            if (type != TxType.TRANSFER && categoryId == null) e["category"] = "Kategori seçin"
            errors = e
            if (e.isEmpty()) {
                val finalTitle = title.ifBlank { "Hesaplar arası transfer" }
                val entity = TransactionEntity(
                    id = id, title = finalTitle, amount = value!!, date = LocalDate.ofEpochDay(dateDay), type = type,
                    categoryId = if (type == TxType.TRANSFER) null else categoryId, accountId = accountId!!,
                    toAccountId = if (type == TxType.TRANSFER) toAccountId else null, description = description.trim(),
                    recurringPaymentId = original?.recurringPaymentId, createdAt = original?.createdAt ?: System.currentTimeMillis(),
                )
                vm.launchSafe(if (id == 0L) "Kaydedildi 🍯" else "Güncellendi", closeOnSuccess = true) { vm.repo.saveTransaction(entity) }
            }
        },
        actions = {
            if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Sil") }
        },
    ) {
        if (s.loaded && s.accounts.isEmpty()) {
            InfoBanner("İşlem eklemek için önce bir hesap (banka veya nakit) eklemelisin.", emoji = "🏦", action = "Hesap ekle",
                onAction = { nav.navigate(Routes.accountEdit()) })
        }
        if (id == 0L) {
            ChipRow {
                HoneyChip("Gelir", type == TxType.INCOME, { type = TxType.INCOME; categoryId = null }, "➕")
                HoneyChip("Gider", type == TxType.EXPENSE, { type = TxType.EXPENSE; categoryId = null }, "➖")
                HoneyChip("Transfer", type == TxType.TRANSFER, { type = TxType.TRANSFER; categoryId = null }, "🔄")
            }
        }
        HoneyTextField(title, { title = it }, if (type == TxType.TRANSFER) "Açıklama başlığı (opsiyonel)" else "İşlem adı", error = errors["title"],
            placeholder = if (type == TxType.INCOME) "Örn: Maaş" else if (type == TxType.EXPENSE) "Örn: Market alışverişi" else "Örn: Birikime aktarım")
        MoneyField(amount, { amount = it }, error = errors["amount"])
        DateField("Tarih", LocalDate.ofEpochDay(dateDay), { it?.let { d -> dateDay = d.toEpochDay() } })
        if (type != TxType.TRANSFER) {
            DropdownField("Kategori", categories, categories.firstOrNull { it.id == categoryId }, { categoryId = it.id }, { it.name }, error = errors["category"])
        }
        DropdownField(
            if (type == TxType.TRANSFER) "Kaynak hesap" else "Hesap", accounts, accounts.firstOrNull { it.id == accountId },
            { accountId = it.id }, { "${it.name} • ${it.bankName}" }, error = errors["account"],
        )
        if (type == TxType.TRANSFER) {
            DropdownField("Hedef hesap", accounts, accounts.firstOrNull { it.id == toAccountId }, { toAccountId = it.id }, { "${it.name} • ${it.bankName}" }, error = errors["to"])
            Text("Transferler toplam varlığı değiştirmez; yalnızca hesaplar arasında para taşır.", style = MaterialTheme.typography.bodySmall)
        }
        HoneyTextField(description, { description = it }, "Açıklama (opsiyonel)", singleLine = false, minLines = 2)
        if (original?.recurringPaymentId != null) {
            Text("Bu işlem bir düzenli ödeme planından oluşturuldu.", style = MaterialTheme.typography.bodySmall)
        }
    }

    if (confirmDelete) ConfirmDialog(
        "İşlem silinsin mi?", "Bu işlem kalıcı olarak silinecek ve ilgili hesap bakiyesi otomatik güncellenecek.",
        onConfirm = { vm.launchSafe("Silindi", closeOnSuccess = true) { vm.repo.deleteTransaction(id) } },
        onDismiss = { confirmDelete = false },
    )
}
