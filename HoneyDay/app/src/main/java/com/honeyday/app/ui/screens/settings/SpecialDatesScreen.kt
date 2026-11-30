package com.honeyday.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.core.DateUtils
import com.honeyday.app.data.db.SpecialDateEntity
import com.honeyday.app.data.db.SpecialDateType
import com.honeyday.app.domain.CalendarLogic
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.EmojiBadge
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.theme.HoneyColors

@Composable
fun SpecialDatesScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events)
    var editing by remember { mutableStateOf<SpecialDateEntity?>(null) }
    var deleting by remember { mutableStateOf<SpecialDateEntity?>(null) }
    val today = DateUtils.today()
    val sorted = s.specialDates.sortedBy { sd ->
        var d = CalendarLogic.specialDateIn(sd, today.year); if (d.isBefore(today)) d = CalendarLogic.specialDateIn(sd, today.year + 1); d
    }
    Scaffold(
        topBar = { HoneyTopBar("Özel günler", onBack = { nav.popBackStack() }) },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { editing = SpecialDateEntity(title = "", type = SpecialDateType.BIRTHDAY, month = today.monthValue, day = today.dayOfMonth) },
                containerColor = HoneyColors.Honey, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Özel gün ekle") })
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (s.loaded && sorted.isEmpty()) item {
                EmptyState("Özel gün yok", "Doğum günleri ve yıl dönümleri her yıl takvimde görünür ve bildirim gönderilir.", image = com.honeyday.app.R.drawable.art_bee)
            }
            items(sorted, key = { it.id }) { sd ->
                var next = CalendarLogic.specialDateIn(sd, today.year); if (next.isBefore(today)) next = CalendarLogic.specialDateIn(sd, today.year + 1)
                HoneyCard(onClick = { editing = sd }) {
                    ListRow(sd.title, "${sd.day} ${DateUtils.monthName(sd.month)} • ${DateUtils.relativeDay(next)}" + (sd.year?.let { y -> " • ${next.year - y}. yıl" } ?: ""),
                        leading = { EmojiBadge(sd.type.emoji) })
                }
            }
        }
    }
    editing?.let { e ->
        var title by remember(e) { mutableStateOf(e.title) }
        var type by remember(e) { mutableStateOf(e.type) }
        var month by remember(e) { mutableStateOf(e.month) }
        var day by remember(e) { mutableStateOf(e.day) }
        var year by remember(e) { mutableStateOf(e.year?.toString() ?: "") }
        var notify by remember(e) { mutableStateOf(e.notifyDaysBefore) }
        val maxDay = java.time.Month.of(month).maxLength()
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = HoneyColors.Background,
            title = { Text(if (e.id == 0L) "Özel gün ekle" else "Özel günü düzenle") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoneyTextField(title, { title = it }, "Başlık", placeholder = "Örn: Annemin doğum günü")
                    DropdownField("Tür", SpecialDateType.entries, type, { type = it }, { "${it.emoji} ${it.label}" })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DropdownField("Gün", (1..maxDay).toList(), day.coerceAtMost(maxDay), { day = it }, { "$it" }, Modifier.weight(1f))
                        DropdownField("Ay", (1..12).toList(), month, { month = it }, { DateUtils.monthName(it) }, Modifier.weight(1.4f))
                    }
                    HoneyTextField(year, { v -> if (v.all { it.isDigit() } && v.length <= 4) year = v }, "Yıl (opsiyonel, yaş/yıl hesabı için)",
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                    DropdownField("Bildirim", listOf(0, 1, 3, 7), notify, { notify = it }, { if (it == 0) "Sadece o gün" else "$it gün önce ve o gün" })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val entity = e.copy(title = title, type = type, month = month, day = day.coerceAtMost(maxDay), year = year.toIntOrNull(), notifyDaysBefore = notify)
                    vm.launchSafe("Kaydedildi") { vm.repo.saveSpecialDate(entity) }
                    editing = null
                }) { Text("Kaydet", fontWeight = FontWeight.Bold, color = HoneyColors.Brown) }
            },
            dismissButton = {
                Row {
                    if (e.id != 0L) TextButton(onClick = { deleting = e; editing = null }) { Text("Sil", color = HoneyColors.NegativeDark) }
                    TextButton(onClick = { editing = null }) { Text("Vazgeç") }
                }
            },
        )
    }
    deleting?.let { d ->
        ConfirmDialog("Özel gün silinsin mi?", "\"${d.title}\" silinecek.", onConfirm = { vm.launchSafe("Silindi") { vm.repo.deleteSpecialDate(d) } }, onDismiss = { deleting = null })
    }
}
