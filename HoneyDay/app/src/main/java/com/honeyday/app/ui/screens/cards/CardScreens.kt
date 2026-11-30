package com.honeyday.app.ui.screens.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Unarchive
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.data.db.CardPaymentEntity
import com.honeyday.app.data.db.CardTransactionEntity
import com.honeyday.app.data.db.CardTxType
import com.honeyday.app.data.db.CategoryKind
import com.honeyday.app.data.db.CreditCardEntity
import com.honeyday.app.domain.CardSummary
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.AmountDialog
import com.honeyday.app.ui.components.AmountText
import com.honeyday.app.ui.components.ChipRow
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DateField
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.FormScaffold
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyChip
import com.honeyday.app.ui.components.HoneyProgressBar
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.InfoBanner
import com.honeyday.app.ui.components.LabelValue
import com.honeyday.app.ui.components.LedgerRow
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.components.MoneyField
import com.honeyday.app.ui.components.SectionHeader
import com.honeyday.app.ui.components.EmojiBadge
import com.honeyday.app.domain.EntryKind
import com.honeyday.app.domain.LedgerEntry
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors
import java.time.LocalDate

@Composable
fun CardVisual(summary: CardSummary, modifier: Modifier = Modifier) {
    val c = summary.card
    val colors = HoneyColors.cards[c.colorIndex.coerceIn(0, HoneyColors.cards.lastIndex)]
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(colors)).padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.bankName, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
                Text(c.cardName, style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            Text("🐝", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(18.dp))
        Text("Güncel borç", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
        Text(Money.format(summary.currentDebt), style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        HoneyProgressBar(summary.utilization, color = Color.White, track = Color.White.copy(alpha = 0.3f), height = 10.dp)
        Spacer(Modifier.height(6.dp))
        Row {
            Text("Kullanılabilir: ${Money.format(summary.availableLimit)}", style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.weight(1f))
            Text("Limit: ${Money.format(c.limit)}", style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}

@Composable
fun CardsScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    val today = DateUtils.today()
    val summaries = remember(s) { s.cardSummaries(today) }
    val active = summaries.filter { !it.card.isArchived }
    val archived = summaries.filter { it.card.isArchived }
    Scaffold(
        topBar = { HoneyTopBar("Kredi kartları", onBack = com.honeyday.app.ui.tabAwareBack(nav, Routes.CARDS)) },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(Routes.cardEdit()) }, containerColor = HoneyColors.Honey,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Kart ekle") })
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (summaries.isNotEmpty()) item {
                val totalLimit = active.sumOf { it.card.limit }
                val used = active.sumOf { it.usedLimit }
                HoneyCard(color = HoneyColors.HoneyLight) {
                    Row {
                        Column(Modifier.weight(1f)) { Text("Toplam kart borcu", style = MaterialTheme.typography.labelMedium); AmountText(active.sumOf { it.currentDebt }, positive = false) }
                        Column(Modifier.weight(1f)) { Text("Kullanım oranı", style = MaterialTheme.typography.labelMedium); Text("%${Money.percent(used, totalLimit)}", style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
            if (s.loaded && summaries.isEmpty()) item {
                EmptyState("Kart eklenmemiş", "Kredi kartlarını ekleyerek limit, dönem borcu ve son ödeme tarihlerini takip et.",
                    actionLabel = "Kart ekle", onAction = { nav.navigate(Routes.cardEdit()) })
            }
            items(active, key = { it.card.id }) { sm ->
                Column(Modifier.clip(RoundedCornerShape(24.dp))) {
                    Box(Modifier.fillMaxWidth()) {
                        androidx.compose.material3.Surface(onClick = { nav.navigate(Routes.cardDetail(sm.card.id)) }, color = Color.Transparent) { CardVisual(sm) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (sm.remainingStatementDebt > 0) "Son ödeme ${DateUtils.formatShort(sm.dueDate)} • Dönem borcu ${Money.format(sm.remainingStatementDebt)} • Asgari ${Money.format(sm.minimumPayment)}"
                        else "Ödenmemiş dönem borcu yok • Sonraki ekstre ${DateUtils.formatShort(sm.nextStatementDate)}",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
            if (archived.isNotEmpty()) {
                item { SectionHeader("Arşivlenmiş kartlar") }
                items(archived, key = { it.card.id }) { sm ->
                    HoneyCard(onClick = { nav.navigate(Routes.cardDetail(sm.card.id)) }, color = HoneyColors.Beige) {
                        ListRow(sm.card.cardName, sm.card.bankName, trailing = { AmountText(sm.currentDebt) })
                    }
                }
            }
        }
    }
}

@Composable
fun CardEditScreen(nav: NavController, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    var bank by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableStateOf("") }
    var opening by rememberSaveable { mutableStateOf("0") }
    var openingStatement by rememberSaveable { mutableStateOf("") }
    var statementDay by rememberSaveable { mutableStateOf(1) }
    var dueDay by rememberSaveable { mutableStateOf(10) }
    var minPct by rememberSaveable { mutableStateOf("20") }
    var color by rememberSaveable { mutableStateOf(0) }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var original by remember { mutableStateOf<CreditCardEntity?>(null) }
    LaunchedEffect(s.loaded) {
        val c = s.cards.firstOrNull { it.id == id }
        original = c
        if (!loaded && c != null) {
            bank = c.bankName; name = c.cardName; limit = Money.toInput(c.limit); opening = Money.toInput(c.openingDebt); openingStatement = if (c.openingStatementDebt > 0) Money.toInput(c.openingStatementDebt) else ""
            statementDay = c.statementDay; dueDay = c.dueDay; minPct = c.minPaymentPercent.toString(); color = c.colorIndex
            loaded = true
        }
    }
    val days = (1..31).toList()
    FormScaffold(
        title = if (id == 0L) "Yeni kredi kartı" else "Kartı düzenle",
        onBack = { nav.popBackStack() },
        onSave = {
            val e = mutableMapOf<String, String>()
            val l = Money.parse(limit)
            val o = Money.parse(opening.ifBlank { "0" })
            val p = minPct.toIntOrNull()
            if (bank.isBlank()) e["bank"] = "Banka adı gerekli"
            if (name.isBlank()) e["name"] = "Kart adı gerekli"
            if (l == null || l <= 0) e["limit"] = "Geçerli bir limit girin"
            if (o == null) e["opening"] = "Geçerli bir tutar girin"
            val os = if (openingStatement.isBlank()) 0L else Money.parse(openingStatement)
            if (os == null) e["openingStatement"] = "Geçerli bir tutar girin"
            else if (o != null && os > o) e["openingStatement"] = "Mevcut borçtan büyük olamaz"
            if (p == null || p !in 0..100) e["pct"] = "0-100 arasında olmalı"
            errors = e
            if (e.isEmpty()) {
                val entity = CreditCardEntity(
                    id = id, bankName = bank, cardName = name, limit = l!!, openingDebt = o!!, openingStatementDebt = os ?: 0, statementDay = statementDay, dueDay = dueDay,
                    minPaymentPercent = p!!, colorIndex = color, isArchived = original?.isArchived ?: false,
                    createdAt = original?.createdAt ?: DateUtils.today(),
                )
                vm.launchSafe("Kart kaydedildi 💳", closeOnSuccess = true) { vm.repo.saveCard(entity) }
            }
        },
    ) {
        HoneyTextField(bank, { bank = it }, "Banka adı", error = errors["bank"], placeholder = "Örn: QNB")
        HoneyTextField(name, { name = it }, "Kart adı", error = errors["name"], placeholder = "Örn: Bonus Kart")
        MoneyField(limit, { limit = it }, label = "Toplam limit (₺)", error = errors["limit"])
        MoneyField(opening, { opening = it }, label = "Karttaki mevcut borç (₺)", error = errors["opening"])
        MoneyField(openingStatement, { openingStatement = it }, label = "Bunun kesilmiş, ödenmemiş ekstreye ait kısmı (opsiyonel)", error = errors["openingStatement"])
        Text(
            "Mevcut borç gider sayılmaz. Ekstreye ait kısmı boş bırakırsan borcun tamamı kartı eklediğin günden sonraki ilk ekstreye yansır. " +
                "Son ekstren kesilmiş ama henüz ödemediysen o dönem borcunu buraya yaz; son ödeme tarihi ona göre hesaplanır.",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DropdownField("Ekstre kesim günü", days, statementDay, { statementDay = it }, { "Her ayın $it'i" }, Modifier.weight(1f))
            DropdownField("Son ödeme günü", days, dueDay, { dueDay = it }, { "Her ayın $it'i" }, Modifier.weight(1f))
        }
        HoneyTextField(minPct, { v -> if (v.all { it.isDigit() } && v.length <= 3) minPct = v }, "Asgari ödeme oranı (%)",
            error = errors["pct"], keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
        Text("Türkiye'de asgari ödeme oranı kart limitine göre genellikle %20 veya %40'tır.", style = MaterialTheme.typography.bodySmall)
        Text("Kart rengi", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HoneyColors.cards.forEachIndexed { i, cs ->
                Box(
                    Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(cs))
                        .then(if (i == color) Modifier.background(Color.Black.copy(alpha = 0.15f)) else Modifier)
                        .let { m -> m },
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.TextButton(onClick = { color = i }) { Text(if (i == color) "✓" else "", color = Color.White) }
                }
            }
        }
    }
}

@Composable
fun CardDetailScreen(nav: NavController, id: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    val today = DateUtils.today()
    val sm = remember(s) { s.cardSummaries(today).firstOrNull { it.card.id == id } }
    var confirmDelete by remember { mutableStateOf(false) }
    var payDialog by remember { mutableStateOf(false) }
    var deletePayment by remember { mutableStateOf<CardPaymentEntity?>(null) }

    Scaffold(
        topBar = {
            HoneyTopBar(sm?.card?.cardName ?: "Kart", onBack = { nav.popBackStack() }) {
                IconButton(onClick = { nav.navigate(Routes.cardEdit(id)) }) { Icon(Icons.Rounded.Edit, "Düzenle") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Sil") }
            }
        },
        containerColor = HoneyColors.Background,
    ) { padding ->
        if (sm == null) return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { CardVisual(sm) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { nav.navigate(Routes.cardTxEdit(id, type = "PURCHASE")) }, Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = HoneyColors.Brown)) { Text("Harcama") }
                    OutlinedButton(onClick = { nav.navigate(Routes.cardTxEdit(id, type = "REFUND")) }, Modifier.weight(1f)) { Text("İade") }
                    Button(onClick = { payDialog = true }, Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = HoneyColors.PositiveDark)) { Text("Ödeme") }
                }
            }
            item {
                HoneyCard {
                    Text("Ekstre bilgileri", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LabelValue("Son ekstre tarihi", DateUtils.formatDate(sm.lastStatementDate))
                    LabelValue("Ekstre borcu", Money.format(sm.statementBalance))
                    LabelValue("Kalan dönem borcu", Money.format(sm.remainingStatementDebt), if (sm.remainingStatementDebt > 0) HoneyColors.NegativeDark else HoneyColors.PositiveDark)
                    LabelValue("Kalan asgari ödeme (%${sm.card.minPaymentPercent})",
                        if (sm.minimumPayment == 0L && sm.remainingStatementDebt > 0) "Ödendi ✓" else Money.format(sm.minimumPayment))
                    LabelValue("Son ödeme tarihi", DateUtils.formatDate(sm.dueDate) + DateUtils.relativeDay(sm.dueDate).let { r -> if (r == DateUtils.formatShort(sm.dueDate)) "" else " ($r)" })
                    LabelValue("Sonraki ekstre", DateUtils.formatDate(sm.nextStatementDate))
                    LabelValue("Kullanılan limit", Money.format(sm.usedLimit))
                    if (sm.futureInstallments > 0) LabelValue("Gelecek ekstrelere kalan taksitler", Money.format(sm.futureInstallments))
                    LabelValue("Kullanılabilir limit", Money.format(sm.availableLimit))
                    if (sm.currentDebt < 0) Text("Karta fazla ödeme yapılmış: ${Money.format(-sm.currentDebt)} alacak bakiyesi.", style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                OutlinedButton(onClick = { vm.launchSafe(if (sm.card.isArchived) "Arşivden çıkarıldı" else "Kart arşivlendi") { vm.repo.setCardArchived(id, !sm.card.isArchived) } },
                    modifier = Modifier.fillMaxWidth()) {
                    Icon(if (sm.card.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, null)
                    Text(if (sm.card.isArchived) " Arşivden çıkar" else " Kartı arşivle")
                }
            }
            item { SectionHeader("Harcamalar ve iadeler") }
            item {
                HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    if (sm.transactions.isEmpty()) Text("Henüz harcama yok.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
                    sm.transactions.forEach { t ->
                        val purchase = t.type == CardTxType.PURCHASE
                        val info = if (purchase && t.installments > 1) {
                            val plan = com.honeyday.app.domain.CardCalculator.schedule(sm.card, t)
                            val posted = plan.count { !it.first.isAfter(today) }
                            " • ${t.installments} taksit × ${Money.format(plan.last().second)} • $posted/${t.installments} ekstreye geldi"
                        } else if (purchase) "" else " • İade"
                        LedgerRow(
                            LedgerEntry("c${t.id}", if (purchase) EntryKind.CARD_PURCHASE else EntryKind.CARD_REFUND, t.id, id, t.title,
                                s.categoryName(t.categoryId) + info, if (purchase) -t.amount else t.amount, t.date, t.categoryId, false, t.createdAt),
                            s, onClick = { nav.navigate(Routes.cardTxEdit(id, t.id)) },
                        )
                    }
                }
            }
            item { SectionHeader("Ödeme geçmişi") }
            item {
                HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    if (sm.payments.isEmpty()) Text("Henüz ödeme yok.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
                    sm.payments.forEach { p ->
                        ListRow(
                            Money.format(p.amount), "${DateUtils.formatDate(p.date)} • ${s.accountById[p.accountId]?.name ?: "Hesap"}" + if (p.note.isNotBlank()) " • ${p.note}" else "",
                            leading = { EmojiBadge("✅", HoneyColors.Positive) },
                            trailing = { IconButton(onClick = { deletePayment = p }) { Icon(Icons.Rounded.Delete, "Ödemeyi sil", tint = HoneyColors.TextSoft) } },
                        )
                    }
                }
            }
        }
    }

    if (payDialog && sm != null) {
        CardPaymentDialog(
            summary = sm,
            accounts = s.accounts.filter { !it.isArchived },
            onDismiss = { payDialog = false },
            onPay = { accountId, amount, date, note ->
                payDialog = false
                vm.launchSafe("Ödeme kaydedildi. Kart borcu ve hesap bakiyesi güncellendi.") {
                    vm.repo.payCard(CardPaymentEntity(cardId = id, accountId = accountId, amount = amount, date = date, note = note))
                }
            },
        )
    }
    deletePayment?.let { p ->
        ConfirmDialog("Ödeme silinsin mi?", "${Money.format(p.amount)} tutarındaki ödeme silinecek; kart borcu ve hesap bakiyesi geri alınacak.",
            onConfirm = { vm.launchSafe("Ödeme silindi") { vm.repo.deleteCardPayment(p) } }, onDismiss = { deletePayment = null })
    }
    if (confirmDelete) ConfirmDialog(
        "Kart silinsin mi?", "Yalnızca hiç harcama/ödeme kaydı olmayan kartlar silinebilir. Diğerlerini arşivleyebilirsiniz.",
        onConfirm = { vm.launchSafe("Kart silindi", closeOnSuccess = true) { vm.repo.deleteCard(id) } },
        onDismiss = { confirmDelete = false },
    )
}

@Composable
fun CardTransactionEditScreen(nav: NavController, cardId: Long, id: Long, initialType: String, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events) { nav.popBackStack() }
    var type by rememberSaveable { mutableStateOf(runCatching { CardTxType.valueOf(initialType) }.getOrDefault(CardTxType.PURCHASE)) }
    var title by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var dateDay by rememberSaveable { mutableStateOf(DateUtils.today().toEpochDay()) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedCard by rememberSaveable { mutableStateOf(cardId) }
    var description by rememberSaveable { mutableStateOf("") }
    var installments by rememberSaveable { mutableStateOf(1) }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var original by remember { mutableStateOf<CardTransactionEntity?>(null) }
    LaunchedEffect(s.loaded) {
        val t = s.cardTransactions.firstOrNull { it.id == id }
        original = t
        if (!loaded && t != null) {
            type = t.type; title = t.title; amount = Money.toInput(t.amount); dateDay = t.date.toEpochDay()
            categoryId = t.categoryId; selectedCard = t.cardId; description = t.description; installments = t.installments; loaded = true
        }
    }
    val categories = s.categories.filter { it.kind == CategoryKind.EXPENSE }
    val cards = s.cards.filter { !it.isArchived || it.id == selectedCard }

    FormScaffold(
        title = when { id != 0L -> "Kart işlemini düzenle"; type == CardTxType.PURCHASE -> "Kart harcaması"; else -> "İade / iptal" },
        onBack = { nav.popBackStack() },
        onSave = {
            val e = mutableMapOf<String, String>()
            val v = Money.parse(amount)
            if (title.isBlank()) e["title"] = "Açıklama gerekli"
            if (v == null || v <= 0) e["amount"] = "Geçerli bir tutar girin"
            if (categoryId == null) e["category"] = "Kategori seçin"
            if (cards.none { it.id == selectedCard }) e["card"] = "Kart seçin"
            errors = e
            if (e.isEmpty()) {
                val entity = CardTransactionEntity(id = id, cardId = selectedCard, title = title, amount = v!!, date = LocalDate.ofEpochDay(dateDay),
                    type = type, categoryId = categoryId, description = description.trim(), createdAt = original?.createdAt ?: System.currentTimeMillis(),
                    installments = if (type == CardTxType.PURCHASE) installments else 1)
                vm.launchSafe("Kaydedildi", closeOnSuccess = true) { vm.repo.saveCardTransaction(entity) }
            }
        },
        actions = { if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Sil") } },
    ) {
        ChipRow {
            HoneyChip("Harcama", type == CardTxType.PURCHASE, { type = CardTxType.PURCHASE }, "🛍️")
            HoneyChip("İade / İptal", type == CardTxType.REFUND, { type = CardTxType.REFUND; installments = 1 }, "↩️")
        }
        DropdownField("Kart", cards, cards.firstOrNull { it.id == selectedCard }, { selectedCard = it.id }, { "${it.cardName} • ${it.bankName}" }, error = errors["card"])
        HoneyTextField(title, { title = it }, if (type == CardTxType.PURCHASE) "Harcama adı" else "İade açıklaması", error = errors["title"])
        if (type == CardTxType.PURCHASE) {
            ChipRow {
                HoneyChip("Tek çekim", installments <= 1, { installments = 1 }, "💳")
                HoneyChip("Taksitli", installments > 1, { if (installments <= 1) installments = 3 }, "🗓️")
            }
            if (installments > 1) {
                DropdownField("Taksit sayısı", (2..com.honeyday.app.data.repository.FinanceRepository.MAX_INSTALLMENTS).toList(), installments,
                    { installments = it }, { "$it taksit" })
            }
        }
        MoneyField(amount, { amount = it }, label = if (type == CardTxType.PURCHASE && installments > 1) "Toplam ödenecek tutar (₺)" else "Tutar (₺)", error = errors["amount"])
        DateField(if (installments > 1 && type == CardTxType.PURCHASE) "Alışveriş tarihi" else "Tarih", LocalDate.ofEpochDay(dateDay), { it?.let { d -> dateDay = d.toEpochDay() } })
        val card = s.cards.firstOrNull { it.id == selectedCard }
        val total = Money.parse(amount)
        if (type == CardTxType.PURCHASE && installments > 1 && card != null && total != null && total > 0) {
            val plan = com.honeyday.app.domain.CardCalculator.schedule(card,
                CardTransactionEntity(cardId = card.id, title = "", amount = total, date = LocalDate.ofEpochDay(dateDay), type = CardTxType.PURCHASE, categoryId = null, installments = installments))
            HoneyCard(color = HoneyColors.HoneyLight) {
                Text("Taksit planı", style = MaterialTheme.typography.titleSmall)
                LabelValue("Aylık taksit", Money.format(plan.last().second) + if (plan.first().second != plan.last().second) " (ilk taksit ${Money.format(plan.first().second)})" else "")
                LabelValue("İlk taksit ekstresi", DateUtils.formatDate(plan.first().first))
                LabelValue("Son taksit ekstresi", DateUtils.formatDate(plan.last().first))
                Text("Toplam tutar kullanılabilir limitten hemen düşer; her ay yalnızca o ayın taksiti ekstreye ve gidere yansır.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        DropdownField("Kategori", categories, categories.firstOrNull { it.id == categoryId }, { categoryId = it.id }, { it.name }, error = errors["category"])
        HoneyTextField(description, { description = it }, "Açıklama (opsiyonel)", singleLine = false, minLines = 2)
        InfoBanner(
            if (type == CardTxType.PURCHASE && installments > 1) "Taksitler ekstre kesim tarihlerinde borca ve o ayın giderine eklenir. Kart borcunu ödediğinde tekrar gider yazılmaz."
            else if (type == CardTxType.PURCHASE) "Kart harcaması bu ayın giderine yazılır ve kart borcunu artırır. Kart borcunu ödediğinde tekrar gider yazılmaz."
            else "İade, kart borcunu ve ilgili kategorideki gideri azaltır.",
            emoji = "💡",
        )
    }
    if (confirmDelete) ConfirmDialog("Kayıt silinsin mi?", "Kart borcu ve gider toplamları otomatik güncellenecek.",
        onConfirm = { vm.launchSafe("Silindi", closeOnSuccess = true) { vm.repo.deleteCardTransaction(id) } }, onDismiss = { confirmDelete = false })
}


/**
 * Kart ödemesi: istenen herhangi bir tutar yazılabilir; "Dönem borcu", "Asgari" ve "Tüm borç"
 * yalnızca tutar alanını dolduran kısayollardır.
 */
/** Kart ödeme formunun durumu (diyalog ve önizleme aynı içeriği paylaşır). */
internal class CardPaymentState(accounts: List<com.honeyday.app.data.db.AccountEntity>) {
    var amount by mutableStateOf("")
    var dateDay by mutableStateOf(DateUtils.today().toEpochDay())
    var accountId by mutableStateOf(accounts.firstOrNull()?.id)
    var error by mutableStateOf<String?>(null)
    var pickDate by mutableStateOf(false)
    val parsed get() = Money.parse(amount)
}

@Composable
internal fun CardPaymentContent(
    summary: CardSummary,
    accounts: List<com.honeyday.app.data.db.AccountEntity>,
    state: CardPaymentState = remember { CardPaymentState(accounts) },
) {
    val presets = listOf(
        "Dönem" to summary.remainingStatementDebt,
        "Asgari" to summary.minimumPayment,
        "Tümü" to summary.usedLimit,
    ).filter { it.second > 0 }.distinctBy { it.second }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MoneyField(state.amount, { state.amount = it; state.error = null }, label = "Ödenecek tutar", error = state.error)
        if (presets.isNotEmpty()) {
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { (label, value) ->
                    HoneyChip("$label ${Money.format(value)}", state.parsed == value, { state.amount = Money.toInput(value); state.error = null })
                }
            }
        }
        DropdownField("Hesap", accounts, accounts.firstOrNull { it.id == state.accountId }, { state.accountId = it.id }, { "${it.name} • ${it.bankName}" })
        androidx.compose.material3.TextButton(onClick = { state.pickDate = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("📅 ${DateUtils.formatDate(LocalDate.ofEpochDay(state.dateDay))} (değiştir)", color = HoneyColors.BrownDark)
        }
        val p = state.parsed
        if (p != null && p > summary.usedLimit && summary.usedLimit >= 0) {
            Text("Fazla kısım karta alacak olarak kalır.", style = MaterialTheme.typography.bodySmall, color = HoneyColors.NegativeDark)
        }
    }
}

@Composable
internal fun CardPaymentDialog(
    summary: CardSummary,
    accounts: List<com.honeyday.app.data.db.AccountEntity>,
    onDismiss: () -> Unit,
    onPay: (accountId: Long, amount: Long, date: LocalDate, note: String) -> Unit,
) {
    val state = remember { CardPaymentState(accounts) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HoneyColors.Background,
        title = { Text("${summary.card.cardName} ödemesi", style = MaterialTheme.typography.titleMedium) },
        text = { CardPaymentContent(summary, accounts, state) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                val acc = state.accountId
                val parsed = state.parsed
                when {
                    parsed == null || parsed <= 0 -> state.error = "Geçerli bir tutar girin"
                    acc == null -> state.error = "Önce bir hesap ekleyin / seçin"
                    else -> onPay(acc, parsed, LocalDate.ofEpochDay(state.dateDay), "")
                }
            }) { Text("Öde", fontWeight = FontWeight.Bold, color = HoneyColors.Brown) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
    if (state.pickDate) {
        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        run {
            val picker = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = DateUtils.toUtcMillis(LocalDate.ofEpochDay(state.dateDay)))
            androidx.compose.material3.DatePickerDialog(
                onDismissRequest = { state.pickDate = false },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        picker.selectedDateMillis?.let { state.dateDay = DateUtils.fromUtcMillis(it).toEpochDay() }
                        state.pickDate = false
                    }) { Text("Tamam") }
                },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { state.pickDate = false }) { Text("Vazgeç") } },
            ) { androidx.compose.material3.DatePicker(state = picker) }
        }
    }
}
