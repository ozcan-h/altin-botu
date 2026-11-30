package com.honeyday.app.ui.screens.savings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.R
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.data.db.SavingsGoalEntity
import com.honeyday.app.data.db.SavingsTransactionEntity
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.AmountDialog
import com.honeyday.app.ui.components.AmountText
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DateField
import com.honeyday.app.ui.components.EmojiBadge
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.FormScaffold
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyProgressBar
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.InfoBanner
import com.honeyday.app.ui.components.LabelValue
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.components.MoneyField
import com.honeyday.app.ui.components.SectionHeader
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun SavingsScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    val goals = s.goalProgress
    Scaffold(
        topBar = { HoneyTopBar("Birikim hedefleri", onBack = com.honeyday.app.ui.tabAwareBack(nav, Routes.SAVINGS)) },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(Routes.savingsEdit()) }, containerColor = HoneyColors.Honey,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Yeni hedef") })
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                InfoBanner("Birikim hedefleri sanal kumbaralardır: banka bakiyeni değiştirmez ve net varlığa ikinci kez eklenmez.", emoji = "🍯")
            }
            if (s.loaded && goals.isEmpty()) item {
                EmptyState("Henüz hedef yok", "Telefon, tatil, acil durum fonu... Bir hedef belirle ve kavanozu bal ile doldur!", image = R.drawable.art_balloon,
                    actionLabel = "Hedef ekle", onAction = { nav.navigate(Routes.savingsEdit()) })
            }
            items(goals, key = { it.goal.id }) { g ->
                HoneyCard(onClick = { nav.navigate(Routes.savingsDetail(g.goal.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(g.goal.name, style = MaterialTheme.typography.titleMedium)
                            g.goal.targetDate?.let { Text("Hedef tarihi: ${DateUtils.formatDate(it)}", style = MaterialTheme.typography.bodySmall) }
                        }
                        Text(if (g.isReached) "🎉" else "%${g.percent}", style = MaterialTheme.typography.titleLarge, color = HoneyColors.Brown)
                    }
                    Spacer(Modifier.height(8.dp))
                    HoneyProgressBar(g.ratio, height = 14.dp)
                    Spacer(Modifier.height(6.dp))
                    Text("${Money.format(g.saved)} / ${Money.format(g.goal.targetAmount)} • Kalan ${Money.format(g.remaining)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun SavingsEditScreen(nav: NavController, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    var name by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var initial by rememberSaveable { mutableStateOf("") }
    var dateDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var description by rememberSaveable { mutableStateOf("") }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var original by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    LaunchedEffect(s.loaded) {
        val g = s.goals.firstOrNull { it.id == id }
        original = g
        if (!loaded && g != null) {
            name = g.name; target = Money.toInput(g.targetAmount); dateDay = g.targetDate?.toEpochDay(); description = g.description; loaded = true
        }
    }
    FormScaffold(
        title = if (id == 0L) "Yeni birikim hedefi" else "Hedefi düzenle",
        onBack = { nav.popBackStack() },
        onSave = {
            val e = mutableMapOf<String, String>()
            val t = Money.parse(target)
            val init = if (initial.isBlank()) 0L else Money.parse(initial)
            if (name.isBlank()) e["name"] = "Hedef adı gerekli"
            if (t == null || t <= 0) e["target"] = "Geçerli bir tutar girin"
            if (init == null) e["initial"] = "Geçerli bir tutar girin"
            errors = e
            if (e.isEmpty()) {
                val g = (original ?: SavingsGoalEntity(name = "", targetAmount = 0, createdAt = DateUtils.today())).copy(
                    name = name, targetAmount = t!!, targetDate = dateDay?.let { LocalDate.ofEpochDay(it) }, description = description.trim(),
                )
                vm.launchSafe("Hedef kaydedildi 🍯", closeOnSuccess = true) {
                    val gid = vm.repo.saveGoal(g)
                    if (id == 0L && init!! > 0) vm.repo.addSavings(gid, init, false, DateUtils.today(), "Başlangıç birikimi")
                }
            }
        },
    ) {
        HoneyTextField(name, { name = it }, "Hedef adı", error = errors["name"], placeholder = "Örn: Telefon almak")
        MoneyField(target, { target = it }, label = "Hedef tutar (₺)", error = errors["target"])
        if (id == 0L) MoneyField(initial, { initial = it }, label = "Mevcut birikim (opsiyonel)", error = errors["initial"])
        DateField("Hedef tarihi (opsiyonel)", dateDay?.let { LocalDate.ofEpochDay(it) }, { dateDay = it?.toEpochDay() }, allowClear = true)
        HoneyTextField(description, { description = it }, "Açıklama (opsiyonel)", singleLine = false, minLines = 2)
    }
}

@Composable
fun SavingsDetailScreen(nav: NavController, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    val g = s.goalProgress.firstOrNull { it.goal.id == id }
    var dialog by remember { mutableStateOf<Boolean?>(null) } // true = çıkar, false = ekle
    var confirmDelete by remember { mutableStateOf(false) }
    var deleteTx by remember { mutableStateOf<SavingsTransactionEntity?>(null) }

    Scaffold(
        topBar = {
            HoneyTopBar(g?.goal?.name ?: "Hedef", onBack = { nav.popBackStack() }) {
                IconButton(onClick = { nav.navigate(Routes.savingsEdit(id)) }) { Icon(Icons.Rounded.Edit, "Düzenle") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Sil") }
            }
        },
        containerColor = HoneyColors.Background,
    ) { padding ->
        if (g == null) return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                HoneyCard(color = HoneyColors.HoneyLight) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Biriken", style = MaterialTheme.typography.labelMedium)
                            AmountText(g.saved, style = MaterialTheme.typography.headlineMedium)
                            Text("%${g.percent} tamamlandı", style = MaterialTheme.typography.titleSmall, color = HoneyColors.Brown)
                        }
                        Image(painterResource(R.drawable.art_honey_jar), null, Modifier.size(84.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    HoneyProgressBar(g.ratio, height = 16.dp)
                    Spacer(Modifier.height(10.dp))
                    LabelValue("Hedef", Money.format(g.goal.targetAmount))
                    LabelValue("Kalan", Money.format(g.remaining))
                    g.goal.targetDate?.let { d ->
                        LabelValue("Hedef tarihi", DateUtils.formatDate(d))
                        val months = ChronoUnit.MONTHS.between(DateUtils.today().withDayOfMonth(1), d.withDayOfMonth(1))
                        if (months > 0 && g.remaining > 0) LabelValue("Aylık gereken", Money.format((g.remaining + months - 1) / months))
                    }
                    if (g.goal.description.isNotBlank()) Text(g.goal.description, style = MaterialTheme.typography.bodyMedium)
                    if (g.isReached) Text("🎉 Tebrikler! Hedefe ulaştın.", style = MaterialTheme.typography.titleSmall, color = HoneyColors.PositiveDark)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { dialog = false }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = HoneyColors.PositiveDark)) { Text("Birikime ekle") }
                    OutlinedButton(onClick = { dialog = true }, Modifier.weight(1f), enabled = g.saved > 0) { Text("Birikimden çıkar") }
                }
            }
            item { SectionHeader("Hareketler") }
            item {
                HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    if (g.transactions.isEmpty()) Text("Henüz hareket yok.", modifier = Modifier.padding(8.dp))
                    g.transactions.forEach { t ->
                        ListRow(
                            Money.format(t.amount, showPlus = true), DateUtils.formatDate(t.date) + if (t.note.isNotBlank()) " • ${t.note}" else "",
                            leading = { EmojiBadge(if (t.amount > 0) "🍯" else "🥄", if (t.amount > 0) HoneyColors.Positive else HoneyColors.Negative) },
                            trailing = { IconButton(onClick = { deleteTx = t }) { Icon(Icons.Rounded.Delete, "Sil", tint = HoneyColors.TextSoft) } },
                        )
                    }
                }
            }
        }
    }
    dialog?.let { withdraw ->
        AmountDialog(
            title = if (withdraw) "Birikimden çıkar" else "Birikime ekle", confirmLabel = "Kaydet",
            onDismiss = { dialog = null },
            onConfirm = { amount, date, note ->
                dialog = null
                vm.launchSafe("Kaydedildi") { vm.repo.addSavings(id, amount, withdraw, date, note) }
            },
        )
    }
    deleteTx?.let { t ->
        ConfirmDialog("Hareket silinsin mi?", "${Money.format(t.amount)} tutarındaki hareket silinecek.",
            onConfirm = { vm.launchSafe("Silindi") { vm.repo.deleteSavingsTransaction(t) } }, onDismiss = { deleteTx = null })
    }
    if (confirmDelete) ConfirmDialog("Hedef silinsin mi?", "Hedef ve tüm birikim hareketleri silinecek. Banka bakiyelerin etkilenmez.",
        onConfirm = { vm.launchSafe("Hedef silindi", closeOnSuccess = true) { vm.repo.deleteGoal(id) } }, onDismiss = { confirmDelete = false })
}
