package com.honeyday.app.ui.screens.more

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.R
import com.honeyday.app.core.Money
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.navigateTab
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.BarChart
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.IconBadge
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors

private data class MenuItem(val title: String, val subtitle: String, val icon: ImageVector, val tint: Color, val route: String)

@Composable
fun MoreScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    val today = com.honeyday.app.core.DateUtils.today()
    val tabRoutes = com.honeyday.app.ui.LocalTabRoutes.current
    val items = listOf(
        MenuItem("İşlem geçmişi", "${s.transactions.size + s.cardTransactions.size} kayıt", Icons.AutoMirrored.Rounded.ReceiptLong, HoneyColors.Honey, Routes.TRANSACTIONS),
        MenuItem("Takvim", "Aylık, haftalık, günlük", Icons.Rounded.CalendarMonth, HoneyColors.Lavender, Routes.CALENDAR),
        MenuItem("Raporlar", "Grafikler ve karşılaştırma", Icons.Rounded.BarChart, HoneyColors.Positive, Routes.REPORTS),
        MenuItem("Hesaplar", "${s.accounts.count { !it.isArchived }} hesap • ${Money.format(s.accountsWithBalance.sumOf { it.balance })}", Icons.Rounded.AccountBalance, HoneyColors.Honey, Routes.ACCOUNTS),
        MenuItem("Kredi kartları", "${s.cards.count { !it.isArchived }} kart • ${Money.format(s.cardSummaries(today).sumOf { it.currentDebt })}", Icons.Rounded.CreditCard, HoneyColors.Lavender, Routes.CARDS),
        MenuItem("Borçlar", Money.format(s.debtSummaries.sumOf { it.remaining }), Icons.Rounded.Handshake, HoneyColors.Negative, Routes.DEBTS),
        MenuItem("Alacaklar", Money.format(s.receivableSummaries.sumOf { it.remaining }), Icons.Rounded.Payments, HoneyColors.Positive, Routes.RECEIVABLES),
        MenuItem("Düzenli ödemeler", "${s.recurring.count { it.isActive }} aktif plan", Icons.Rounded.Repeat, HoneyColors.Brown, Routes.RECURRING),
        MenuItem("Bütçe", "${s.budgets.size} kategori bütçesi", Icons.Rounded.PieChart, HoneyColors.HoneyDeep, Routes.BUDGETS),
        MenuItem("Birikim hedefleri", "${s.goals.size} hedef", Icons.Rounded.Savings, HoneyColors.Sky, Routes.SAVINGS),
        MenuItem("Hatırlatıcılar", "${s.reminders.count { !it.isCompleted }} aktif", Icons.Rounded.NotificationsActive, HoneyColors.HoneyDeep, Routes.REMINDERS),
        MenuItem("Özel günler", "${s.specialDates.size} kayıt", Icons.Rounded.Cake, HoneyColors.Negative, Routes.SPECIAL_DATES),
        MenuItem("Ayarlar", "Güvenlik, yedekleme", Icons.Rounded.Settings, HoneyColors.TextSoft, Routes.SETTINGS),
    )
    Scaffold(topBar = { HoneyTopBar("Menü") }, containerColor = HoneyColors.Background) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(2) }) {
                HoneyCard(color = HoneyColors.HoneyLight) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.art_tree), null, Modifier.size(64.dp))
                        Spacer(Modifier.size(12.dp))
                        Text("Yüz Dönümlük Orman 🌳\nTüm modüller burada. Alt menüdeki sekmeleri Ayarlar > Alt menü bölümünden değiştirebilirsin.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            items(items) { m ->
                HoneyCard(onClick = { if (m.route in tabRoutes) nav.navigateTab(m.route) else nav.navigate(m.route) }) {
                    IconBadge(m.icon, m.tint)
                    Spacer(Modifier.height(10.dp))
                    Text(m.title, style = MaterialTheme.typography.titleSmall)
                    Text(m.subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
            }
        }
    }
}
