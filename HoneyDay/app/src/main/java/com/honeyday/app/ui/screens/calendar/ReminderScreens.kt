package com.honeyday.app.ui.screens.calendar

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.RepeatType
import com.honeyday.app.data.db.ReminderCategory
import com.honeyday.app.data.db.ReminderEntity
import com.honeyday.app.domain.CalendarEvent
import com.honeyday.app.domain.EventKind
import com.honeyday.app.domain.ReminderLogic
import com.honeyday.app.notifications.NotificationHelper
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.ChipRow
import com.honeyday.app.ui.components.ConfirmDialog
import com.honeyday.app.ui.components.DateField
import com.honeyday.app.ui.components.DropdownField
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.FormScaffold
import com.honeyday.app.ui.components.HoneyChip
import com.honeyday.app.ui.components.HoneyTextField
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.InfoBanner
import com.honeyday.app.ui.components.TimeField
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.theme.HoneyColors
import java.time.LocalDate

@Composable
fun RemindersScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events)
    var history by rememberSaveable { mutableStateOf(false) }
    val today = DateUtils.today()
    val active = s.reminders.filter { !it.isCompleted }
        .mapNotNull { r -> ReminderLogic.currentOccurrence(r)?.let { r to it } }
        .sortedWith(compareBy({ it.second }, { it.first.timeMinutes }))
    val done = s.reminders.filter { it.isCompleted }.sortedByDescending { it.completedAt ?: 0 }

    Scaffold(
        topBar = { HoneyTopBar("Hatırlatıcılar", onBack = com.honeyday.app.ui.tabAwareBack(nav, Routes.REMINDERS)) },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(Routes.reminderEdit()) }, containerColor = HoneyColors.Honey,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Yeni") })
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ChipRow {
                    HoneyChip("Aktif (${active.size})", !history, { history = false })
                    HoneyChip("Geçmiş (${done.size})", history, { history = true })
                }
            }
            if (!history) {
                if (active.isEmpty()) item { EmptyState("Aktif hatırlatıcı yok", "Faturalar, randevular, doğum günleri... Hepsini burada takip et.") }
                items(active, key = { it.first.id }) { (r, occ) ->
                    val e = CalendarEvent(occ, EventKind.REMINDER, r.id, r.title,
                        listOfNotNull(
                            DateUtils.relativeDay(occ, today).let { if (it == DateUtils.formatShort(occ)) it else "$it (${DateUtils.formatShort(occ)})" },
                            r.category.label, r.repeat.takeIf { it != RepeatType.NONE }?.label,
                        ).joinToString(" • "),
                        r.category.emoji, r.timeMinutes)
                    EventCard(e, onToggle = { vm.launchSafe("Tamamlandı 🍯") { vm.repo.completeReminder(r.id, today) } }) {
                        nav.navigate(Routes.reminderEdit(r.id))
                    }
                }
            } else {
                if (done.isEmpty()) item { EmptyState("Geçmiş boş", "Tamamladığın hatırlatıcılar burada saklanır.", image = com.honeyday.app.R.drawable.art_honeycomb) }
                items(done, key = { it.id }) { r ->
                    val e = CalendarEvent(r.date, EventKind.REMINDER, r.id, r.title, "${DateUtils.formatDate(r.date)} • ${r.category.label}", r.category.emoji, r.timeMinutes, done = true)
                    EventCard(e, onToggle = if (r.parentId == null) ({ vm.launchSafe("Yeniden açıldı") { vm.repo.reopenReminder(r.id) } }) else null) {
                        nav.navigate(Routes.reminderEdit(r.id))
                    }
                }
            }
        }
    }
}

private data class OffsetOption(val minutes: Int?, val label: String)

@Composable
fun ReminderEditScreen(nav: NavController, id: Long, dateEpochDay: Long, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    val context = LocalContext.current
    EventEffect(vm.events) { nav.popBackStack() }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var dateDay by rememberSaveable { mutableStateOf(if (dateEpochDay >= 0) dateEpochDay else DateUtils.today().toEpochDay()) }
    var time by rememberSaveable { mutableStateOf(9 * 60) }
    var category by rememberSaveable { mutableStateOf(ReminderCategory.PERSONAL) }
    var offset by rememberSaveable { mutableStateOf(0) }
    var customOffset by rememberSaveable { mutableStateOf(false) }
    var customValue by rememberSaveable { mutableStateOf("2") }
    var customUnit by rememberSaveable { mutableStateOf(60) } // 1 = dakika, 60 = saat, 1440 = gün
    var repeat by rememberSaveable { mutableStateOf(RepeatType.NONE) }
    var interval by rememberSaveable { mutableStateOf("2") }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var errors by remember { mutableStateOf(mapOf<String, String>()) }
    var original by remember { mutableStateOf<ReminderEntity?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    val presets = listOf(OffsetOption(0, "Etkinlik anında"), OffsetOption(1440, "1 gün önce"), OffsetOption(4320, "3 gün önce"),
        OffsetOption(10080, "1 hafta önce"), OffsetOption(null, "Özel zaman"))

    LaunchedEffect(s.loaded) {
        val r = s.reminders.firstOrNull { it.id == id }
        original = r
        if (!loaded && r != null) {
            title = r.title; description = r.description; dateDay = r.date.toEpochDay(); time = r.timeMinutes; category = r.category
            offset = r.notifyOffsetMinutes; repeat = r.repeat; interval = r.repeatInterval.toString()
            if (presets.none { it.minutes == r.notifyOffsetMinutes }) {
                customOffset = true
                when {
                    r.notifyOffsetMinutes % 1440 == 0 -> { customUnit = 1440; customValue = (r.notifyOffsetMinutes / 1440).toString() }
                    r.notifyOffsetMinutes % 60 == 0 -> { customUnit = 60; customValue = (r.notifyOffsetMinutes / 60).toString() }
                    else -> { customUnit = 1; customValue = r.notifyOffsetMinutes.toString() }
                }
            }
            loaded = true
        }
    }
    val readOnlyHistory = original?.parentId != null || (original?.isCompleted == true)

    FormScaffold(
        title = if (id == 0L) "Yeni hatırlatıcı" else if (readOnlyHistory) "Tamamlanan hatırlatıcı" else "Hatırlatıcıyı düzenle",
        onBack = { nav.popBackStack() },
        saveLabel = if (readOnlyHistory) "Kapat" else "Kaydet",
        onSave = {
            if (readOnlyHistory) { nav.popBackStack(); return@FormScaffold }
            val e = mutableMapOf<String, String>()
            if (title.isBlank()) e["title"] = "Başlık gerekli"
            val finalOffset = if (customOffset) customValue.toIntOrNull()?.let { it * customUnit } else offset
            if (finalOffset == null || finalOffset < 0) e["offset"] = "Geçerli bir süre girin"
            val iv = if (repeat == RepeatType.CUSTOM_DAYS) interval.toIntOrNull() else 1
            if (iv == null || iv < 1) e["interval"] = "En az 1 gün"
            errors = e
            if (e.isEmpty()) {
                val base = original ?: ReminderEntity(title = "", date = LocalDate.ofEpochDay(dateDay), timeMinutes = time, category = category)
                val entity = base.copy(
                    title = title, description = description.trim(), date = LocalDate.ofEpochDay(dateDay), timeMinutes = time,
                    category = category, notifyOffsetMinutes = finalOffset!!, repeat = repeat, repeatInterval = iv!!,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.canNotify(context)) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                vm.launchSafe("Hatırlatıcı kaydedildi 🔔", closeOnSuccess = true) { vm.repo.saveReminder(entity) }
            }
        },
        actions = { if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Sil") } },
    ) {
        if (!NotificationHelper.canNotify(context)) {
            InfoBanner("Bildirim izni kapalı; hatırlatıcılar bildirim olarak gelmeyecek.", emoji = "🔕", action = "İzin ver", onAction = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            })
        }
        if (readOnlyHistory) {
            InfoBanner("Bu hatırlatıcı tamamlandı${original?.completedAt?.let { " (" + DateUtils.formatDate(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate()) + ")" } ?: ""}.", emoji = "✅")
        }
        HoneyTextField(title, { title = it }, "Başlık", error = errors["title"], placeholder = "Örn: Elektrik faturası")
        HoneyTextField(description, { description = it }, "Açıklama (opsiyonel)", singleLine = false, minLines = 2)
        DropdownField("Kategori", ReminderCategory.entries, category, { category = it }, { "${it.emoji} ${it.label}" })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField("Tarih", LocalDate.ofEpochDay(dateDay), { it?.let { d -> dateDay = d.toEpochDay() } }, Modifier.weight(1.4f))
            TimeField("Saat", time, { time = it }, Modifier.weight(1f))
        }
        DropdownField("Tekrarlama", RepeatType.entries, repeat, { repeat = it }, { it.label })
        if (repeat == RepeatType.CUSTOM_DAYS) {
            HoneyTextField(interval, { v -> if (v.all { it.isDigit() } && v.length <= 4) interval = v }, "Kaç günde bir?", error = errors["interval"],
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
        }
        DropdownField("Bildirim zamanı", presets, if (customOffset) presets.last() else presets.firstOrNull { it.minutes == offset } ?: presets.first(),
            { o -> if (o.minutes == null) customOffset = true else { customOffset = false; offset = o.minutes } }, { it.label })
        if (customOffset) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HoneyTextField(customValue, { v -> if (v.all { it.isDigit() } && v.length <= 4) customValue = v }, "Süre", Modifier.weight(1f),
                    error = errors["offset"], keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
                DropdownField("Birim", listOf(1, 60, 1440), customUnit, { customUnit = it }, { when (it) { 1 -> "dakika önce"; 60 -> "saat önce"; else -> "gün önce" } }, Modifier.weight(1.2f))
            }
        }
        Text(
            "Tekrarlayan hatırlatıcılarda her tekrar için yalnızca bir bildirim gönderilir. Tamamladığında o tekrar geçmişe kaydedilir ve sıradaki tekrar kurulur.",
            style = MaterialTheme.typography.bodySmall,
        )
        if (original != null && !readOnlyHistory) {
            OutlinedButton(onClick = { vm.launchSafe("Tamamlandı 🍯", closeOnSuccess = true) { vm.repo.completeReminder(id) } }, modifier = Modifier.padding(top = 4.dp)) {
                Text("✓ Bu tekrarı tamamlandı olarak işaretle")
            }
        }
    }
    if (confirmDelete) ConfirmDialog("Hatırlatıcı silinsin mi?", "Hatırlatıcı ve planlanmış bildirimleri silinecek.",
        onConfirm = { vm.launchSafe("Silindi", closeOnSuccess = true) { vm.repo.deleteReminder(id) } }, onDismiss = { confirmDelete = false })
}
