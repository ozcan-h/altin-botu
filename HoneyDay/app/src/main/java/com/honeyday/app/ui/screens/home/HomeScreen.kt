package com.honeyday.app.ui.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.R
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.domain.BudgetLevel
import com.honeyday.app.domain.CalendarEvent
import com.honeyday.app.domain.EventKind
import com.honeyday.app.ui.components.AmountText
import com.honeyday.app.ui.components.EmojiBadge
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyProgressBar
import com.honeyday.app.ui.components.InfoBanner
import com.honeyday.app.ui.components.LedgerRow
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.components.SectionHeader
import com.honeyday.app.ui.components.StatTile
import com.honeyday.app.ui.components.openLedgerEntry
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors

@Composable
fun HomeScreen(nav: NavController, vm: HomeViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.snapshot

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Greeting(state) }
        item { QuickActions(nav) }

        state.cardAlerts.forEach { c ->
            item(key = "card_alert_${c.card.id}") { CardStatementAlert(c) { nav.navigate(Routes.cardDetail(c.card.id)) } }
        }

        if (state.showBackupWarning) item {
            InfoBanner(
                "Verilerin yalnızca bu cihazda. Uygulama silinirse kaybolur; son 30 günde yedek almadın.",
                emoji = "💾", action = "Yedekle", onAction = { nav.navigate(Routes.SETTINGS) }, onDismiss = vm::dismissBackupWarning,
            )
        }

        if (state.loaded && s.isEmpty) item {
            HoneyCard {
                EmptyState(
                    "Kovan henüz boş 🐝",
                    "Başlamak için banka hesabını veya nakit cüzdanını ekle. Ayarlardan demo verilerini de yükleyebilirsin.",
                    image = R.drawable.art_pooh_bear, actionLabel = "Hesap ekle", onAction = { nav.navigate(Routes.accountEdit()) },
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Toplam varlık", state.netWorth.assets, Modifier.weight(1f), icon = Icons.Rounded.AccountBalance, tint = HoneyColors.Honey,
                    subtitle = "Banka + nakit")
                StatTile("Toplam alacak", state.netWorth.receivables, Modifier.weight(1f), positive = true, icon = Icons.Rounded.Payments, tint = HoneyColors.Positive)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Toplam borç", state.netWorth.totalLiabilities, Modifier.weight(1f), positive = false, icon = Icons.Rounded.Handshake, tint = HoneyColors.Negative,
                    subtitle = "Borç ${Money.format(state.netWorth.debts)}\nKart ${Money.format(state.netWorth.cardDebts)}")
                StatTile("Net durum", state.netWorth.net, Modifier.weight(1f), positive = state.netWorth.net >= 0, icon = Icons.Rounded.CreditCard, tint = HoneyColors.Brown,
                    subtitle = "Varlık + alacak − borçlar")
            }
        }

        item { MonthCard(state) }

        if (state.budgetAlerts.isNotEmpty()) item {
            HoneyCard(onClick = { nav.navigate(Routes.BUDGETS) }, color = HoneyColors.HoneyLight) {
                Text("🍯 Bütçe uyarıları", style = MaterialTheme.typography.titleSmall)
                state.budgetAlerts.take(3).forEach { b ->
                    Spacer(Modifier.height(6.dp))
                    val exceeded = b.level == BudgetLevel.EXCEEDED
                    Text(
                        "${b.category?.name ?: "Kategori"}: ${if (exceeded) "bütçe aşıldı" else "%${b.percent} kullanıldı"} " +
                            "(${Money.format(b.spent)} / ${Money.format(b.limit)})",
                        style = MaterialTheme.typography.bodySmall, color = if (exceeded) HoneyColors.NegativeDark else HoneyColors.Text,
                    )
                }
            }
        }

        item { SectionHeader("Yaklaşan ödemeler", action = "Takvim", onAction = { nav.navigate(Routes.CALENDAR) }) }
        item {
            HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                if (state.upcomingPayments.isEmpty()) {
                    Text("Önümüzdeki 30 günde ödeme görünmüyor ✨", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
                } else state.upcomingPayments.forEach { e -> EventRow(e) { openEvent(nav, e) } }
            }
        }

        item { SectionHeader("Yaklaşan hatırlatmalar", action = "Tümü", onAction = { nav.navigate(Routes.REMINDERS) }) }
        item {
            HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                if (state.upcomingReminders.isEmpty()) {
                    Text("Yakında hatırlatma yok. Eklemek için 🔔 düğmesine dokun.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
                } else state.upcomingReminders.forEach { e -> EventRow(e) { openEvent(nav, e) } }
            }
        }

        if (state.goals.isNotEmpty()) {
            item { SectionHeader("Birikim hedefleri", action = "Tümü", onAction = { nav.navigate(Routes.SAVINGS) }) }
            item {
                HoneyCard {
                    state.goals.forEachIndexed { i, g ->
                        if (i > 0) Spacer(Modifier.height(12.dp))
                        Row(Modifier.clickable { nav.navigate(Routes.savingsDetail(g.goal.id)) }, verticalAlignment = Alignment.CenterVertically) {
                            Text(g.goal.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text("%${g.percent}", style = MaterialTheme.typography.labelLarge, color = HoneyColors.Brown)
                        }
                        Spacer(Modifier.height(6.dp))
                        HoneyProgressBar(g.ratio)
                        Spacer(Modifier.height(4.dp))
                        Text("${Money.format(g.saved)} / ${Money.format(g.goal.targetAmount)} • Kalan ${Money.format(g.remaining)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item { SectionHeader("Son işlemler", action = "Tümü", onAction = { nav.navigate(Routes.TRANSACTIONS) }) }
        item {
            HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                if (state.recent.isEmpty()) Text("Henüz işlem yok.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(8.dp))
                else state.recent.forEach { e -> LedgerRow(e, s, onClick = { nav.openLedgerEntry(e) }) }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun Greeting(state: HomeState) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(HoneyColors.Honey, Color(0xFFF7E3AE), HoneyColors.HoneyLight))),
    ) {
        com.honeyday.app.ui.components.HoneyDrip(color = HoneyColors.HoneyDeep.copy(alpha = 0.85f))
        Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, bottom = 20.dp)) {
            Image(
                painterResource(R.drawable.art_honeycomb), null,
                Modifier.size(80.dp).align(Alignment.BottomEnd).offset(x = 20.dp, y = 24.dp),
                alpha = 0.3f,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Hello ${state.userName}! 🍯", style = MaterialTheme.typography.headlineSmall)
                    Text("Bugün finansal durumun nasıl?", style = MaterialTheme.typography.bodyMedium, color = HoneyColors.BrownDark)
                    Spacer(Modifier.height(12.dp))
                    Text("Net finansal durum", style = MaterialTheme.typography.labelMedium, color = HoneyColors.BrownDark)
                    AmountText(state.netWorth.net, style = MaterialTheme.typography.headlineMedium)
                    Text(DateUtils.formatDayWithName(DateUtils.today()), style = MaterialTheme.typography.labelSmall, color = HoneyColors.BrownDark)
                    Spacer(Modifier.height(6.dp))
                    Text(com.honeyday.app.ui.components.PoohMessages.forDay(), style = MaterialTheme.typography.bodySmall, color = HoneyColors.BrownDark)
                }
                Spacer(Modifier.width(8.dp))
                com.honeyday.app.ui.components.PoohPicture(state.headerImageVersion, 112.dp)
            }
        }
    }
}

@Composable
private fun QuickActions(nav: NavController) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        QuickAction("Gelir", Icons.Rounded.Add, HoneyColors.Positive) { nav.navigate(Routes.transactionEdit("INCOME")) }
        QuickAction("Gider", Icons.Rounded.Remove, HoneyColors.Negative) { nav.navigate(Routes.transactionEdit("EXPENSE")) }
        QuickAction("Borç", Icons.Rounded.Handshake, HoneyColors.HoneyDeep) { nav.navigate(Routes.debtEdit()) }
        QuickAction("Alacak", Icons.Rounded.Payments, HoneyColors.Sky) { nav.navigate(Routes.receivableEdit()) }
        QuickAction("Hatırlatıcı", Icons.Rounded.NotificationsActive, HoneyColors.Lavender) { nav.navigate(Routes.reminderEdit()) }
    }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Column(
        Modifier.width(66.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(tint.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = HoneyColors.Text)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun MonthCard(state: HomeState) {
    HoneyCard {
        Text("Bu ay • ${DateUtils.formatMonth(java.time.YearMonth.now())}", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(12.dp))
        Row {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.TrendingUp, null, tint = HoneyColors.PositiveDark, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text("Gelir", style = MaterialTheme.typography.labelMedium)
                }
                AmountText(state.month.income, positive = true)
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Rounded.TrendingDown, null, tint = HoneyColors.NegativeDark, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text("Gider", style = MaterialTheme.typography.labelMedium)
                }
                AmountText(state.month.expense, positive = false)
            }
        }
        Spacer(Modifier.height(10.dp))
        val total = state.month.income + state.month.expense
        HoneyProgressBar(if (total > 0) state.month.income.toFloat() / total else 0f, color = HoneyColors.Positive, track = HoneyColors.Negative.copy(alpha = 0.6f))
        Spacer(Modifier.height(6.dp))
        Text(
            "Net nakit akışı: ${Money.format(state.month.net, showPlus = true)} (kart harcamaları dahil, kart ödemeleri hariç)",
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun EventRow(e: CalendarEvent, onClick: () -> Unit) {
    val today = DateUtils.today()
    val overdue = e.date.isBefore(today) && !e.done
    ListRow(
        title = e.title,
        subtitle = buildString {
            append(DateUtils.relativeDay(e.date))
            if (e.date != today && !overdue && DateUtils.relativeDay(e.date) != DateUtils.formatShort(e.date)) append(" • ${DateUtils.formatShort(e.date)}")
            e.timeMinutes?.let { append(" • ${DateUtils.formatTime(it)}") }
            append(" • ${e.subtitle}")
        },
        leading = { EmojiBadge(e.emoji, if (overdue) HoneyColors.Negative else HoneyColors.Honey) },
        trailing = e.amount?.let { a -> { Text(Money.format(a), style = MaterialTheme.typography.titleSmall, color = if (overdue) HoneyColors.NegativeDark else HoneyColors.Text) } },
        onClick = onClick,
    )
}

fun openEvent(nav: NavController, e: CalendarEvent) {
    when (e.kind) {
        EventKind.REMINDER -> nav.navigate(Routes.reminderEdit(e.refId))
        EventKind.RECURRING -> nav.navigate(Routes.RECURRING)
        EventKind.CARD_DUE -> nav.navigate(Routes.cardDetail(e.refId))
        EventKind.DEBT_DUE -> nav.navigate(Routes.debtDetail(e.refId))
        EventKind.RECEIVABLE_DUE -> nav.navigate(Routes.receivableDetail(e.refId))
        EventKind.SPECIAL_DATE -> nav.navigate(Routes.SPECIAL_DATES)
    }
}


/** Ekstresi kesilen kart için, dönem borcu ödenene kadar kapatılamayan uyarı kartı. */
@Composable
private fun CardStatementAlert(c: com.honeyday.app.domain.CardSummary, onPay: () -> Unit) {
    val today = DateUtils.today()
    val overdue = c.dueDate.isBefore(today)
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, c.dueDate)
    HoneyCard(onClick = onPay, color = if (overdue || days <= 2) Color(0xFFF7D9D2) else HoneyColors.HoneyLight, contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EmojiBadge(if (overdue) "⚠️" else "💳", if (overdue) HoneyColors.Negative else HoneyColors.Honey)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (overdue) "${c.card.cardName}: son ödeme tarihi geçti!" else "${c.card.cardName} ekstresi kesildi",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (overdue) HoneyColors.NegativeDark else HoneyColors.Text,
                )
                Text(
                    "Dönem borcu ${Money.format(c.remainingStatementDebt)} • " +
                        (if (c.minimumPayment > 0) "Asgari ${Money.format(c.minimumPayment)}" else "Asgari ödendi ✓") + "\n" +
                        "Son ödeme: ${DateUtils.formatDate(c.dueDate)} (" + when {
                            overdue -> "${-days} gün gecikti"
                            days == 0L -> "bugün"
                            else -> "$days gün kaldı"
                        } + ")",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            androidx.compose.material3.TextButton(onClick = onPay) {
                Text("Öde", color = HoneyColors.BrownDark, fontWeight = FontWeight.Bold)
            }
        }
    }
}
