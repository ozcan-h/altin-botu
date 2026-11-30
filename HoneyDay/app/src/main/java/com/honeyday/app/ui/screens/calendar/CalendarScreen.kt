package com.honeyday.app.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.domain.CalendarEvent
import com.honeyday.app.domain.CalendarLogic
import com.honeyday.app.domain.EventKind
import com.honeyday.app.ui.EventEffect
import com.honeyday.app.ui.FinanceViewModel
import com.honeyday.app.ui.components.ChipRow
import com.honeyday.app.ui.components.EmojiBadge
import com.honeyday.app.ui.components.EmptyState
import com.honeyday.app.ui.components.HoneyCard
import com.honeyday.app.ui.components.HoneyChip
import com.honeyday.app.ui.components.HoneyTopBar
import com.honeyday.app.ui.components.ListRow
import com.honeyday.app.ui.navigation.Routes
import com.honeyday.app.ui.screens.home.openEvent
import com.honeyday.app.ui.theme.HoneyColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

fun EventKind.color(): Color = when (this) {
    EventKind.REMINDER -> HoneyColors.HoneyDeep
    EventKind.RECURRING -> HoneyColors.Brown
    EventKind.CARD_DUE -> HoneyColors.Lavender
    EventKind.DEBT_DUE -> HoneyColors.NegativeDark
    EventKind.RECEIVABLE_DUE -> HoneyColors.PositiveDark
    EventKind.SPECIAL_DATE -> HoneyColors.Negative
}

@Composable
fun CalendarScreen(nav: NavController, vm: FinanceViewModel = hiltViewModel()) {
    val s by vm.snapshot.collectAsStateWithLifecycle()
    EventEffect(vm.events)
    val today = DateUtils.today()
    var selectedDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var weekly by rememberSaveable { mutableStateOf(false) }
    val selected = LocalDate.ofEpochDay(selectedDay)
    val month = YearMonth.from(selected)

    val gridStart = if (weekly) selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    else month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val gridDays = if (weekly) 7 else 42
    val gridEnd = gridStart.plusDays(gridDays - 1L)
    val events = remember(s, gridStart, gridEnd) { CalendarLogic.events(s, gridStart, gridEnd, today) }
    val byDay = remember(events) { events.groupBy { it.date } }
    val dayEvents = byDay[selected].orEmpty()

    Scaffold(
        topBar = {
            HoneyTopBar("Takvim", onBack = com.honeyday.app.ui.tabAwareBack(nav, Routes.CALENDAR)) {
                IconButton(onClick = { selectedDay = today.toEpochDay() }) { Icon(Icons.Rounded.Today, "Bugün") }
                IconButton(onClick = { nav.navigate(Routes.REMINDERS) }) { Icon(Icons.AutoMirrored.Rounded.List, "Hatırlatıcılar") }
            }
        },
        containerColor = HoneyColors.Background,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(Routes.reminderEdit(date = selectedDay)) }, containerColor = HoneyColors.Honey,
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Hatırlatıcı") })
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ChipRow {
                    HoneyChip("Aylık", !weekly, { weekly = false }, "🗓️")
                    HoneyChip("Haftalık", weekly, { weekly = true }, "📆")
                }
            }
            item {
                HoneyCard(contentPadding = PaddingValues(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedDay = (if (weekly) selected.minusWeeks(1) else selected.minusMonths(1)).toEpochDay() }) {
                            Icon(Icons.Rounded.ChevronLeft, "Önceki")
                        }
                        Text(
                            if (weekly) "${DateUtils.formatShort(gridStart)} – ${DateUtils.formatShort(gridEnd)}" else DateUtils.formatMonth(month),
                            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { selectedDay = (if (weekly) selected.plusWeeks(1) else selected.plusMonths(1)).toEpochDay() }) {
                            Icon(Icons.Rounded.ChevronRight, "Sonraki")
                        }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        DayOfWeek.entries.forEach { d ->
                            Text(DateUtils.dayOfWeekShort(d), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    for (week in 0 until gridDays / 7) {
                        Row(Modifier.fillMaxWidth()) {
                            for (dow in 0 until 7) {
                                val date = gridStart.plusDays((week * 7 + dow).toLong())
                                DayCell(
                                    date = date, inMonth = weekly || date.month == month.month, isToday = date == today,
                                    isSelected = date == selected, events = byDay[date].orEmpty(), tall = weekly,
                                    modifier = Modifier.weight(1f),
                                ) { selectedDay = date.toEpochDay() }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Legend()
                }
            }
            item {
                Text(DateUtils.formatDayWithName(selected), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
            }
            if (dayEvents.isEmpty()) item {
                EmptyState("Bu gün boş 🌼", "Bu güne hatırlatıcı eklemek için aşağıdaki düğmeye dokun.", image = com.honeyday.app.R.drawable.art_bee)
            } else items(dayEvents, key = { "${it.kind}${it.refId}${it.date}${it.done}" }) { e ->
                EventCard(e, onToggle = if (e.kind == EventKind.REMINDER) {
                    {
                        if (e.done) vm.launchSafe("Yeniden açıldı") { vm.repo.reopenReminder(e.refId) }
                        else vm.launchSafe("Tamamlandı 🍯") { vm.repo.completeReminder(e.refId, today) }
                    }
                } else null) { openEvent(nav, e) }
            }
            if (weekly) {
                item { Text("Bu hafta", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                item {
                    HoneyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        if (events.isEmpty()) Text("Bu hafta etkinlik yok.", modifier = Modifier.padding(8.dp))
                        events.forEach { e ->
                            ListRow(e.title, "${DateUtils.formatShort(e.date)} • ${e.subtitle}", leading = { EmojiBadge(e.emoji, e.kind.color().copy(alpha = 0.6f)) },
                                onClick = { selectedDay = e.date.toEpochDay() })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate, inMonth: Boolean, isToday: Boolean, isSelected: Boolean, events: List<CalendarEvent>, tall: Boolean,
    modifier: Modifier, onClick: () -> Unit,
) {
    val bg = when {
        isSelected -> HoneyColors.Honey
        isToday -> HoneyColors.HoneyLight
        else -> Color.Transparent
    }
    Column(
        modifier.padding(2.dp).clip(RoundedCornerShape(12.dp)).background(bg)
            .then(if (isToday && !isSelected) Modifier.border(1.5.dp, HoneyColors.HoneyDeep, RoundedCornerShape(12.dp)) else Modifier)
            .clickable(onClick = onClick).then(if (tall) Modifier.height(72.dp) else Modifier.aspectRatio(0.9f)).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "${date.dayOfMonth}", style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (inMonth) HoneyColors.Text else HoneyColors.TextSoft.copy(alpha = 0.5f),
        )
        Spacer(Modifier.height(3.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            events.distinctBy { it.kind }.take(4).forEach { e ->
                Box(Modifier.size(6.dp).clip(CircleShape).background(if (e.done) HoneyColors.TextSoft.copy(alpha = 0.4f) else e.kind.color()))
            }
        }
        if (tall && events.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("${events.size}", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Legend() {
    val items = listOf(
        EventKind.REMINDER to "Hatırlatıcı", EventKind.RECURRING to "Düzenli ödeme", EventKind.CARD_DUE to "Kart",
        EventKind.DEBT_DUE to "Borç", EventKind.RECEIVABLE_DUE to "Alacak", EventKind.SPECIAL_DATE to "Özel gün",
    )
    Column {
        items.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (k, label) ->
                    Row(Modifier.weight(1f).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(k.color()))
                        Spacer(Modifier.width(4.dp))
                        Text(label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun EventCard(e: CalendarEvent, onToggle: (() -> Unit)?, onClick: () -> Unit) {
    HoneyCard(onClick = onClick, contentPadding = PaddingValues(12.dp), color = if (e.done) HoneyColors.Beige else HoneyColors.Card) {
        ListRow(
            e.title,
            listOfNotNull(e.timeMinutes?.let { DateUtils.formatTime(it) }, e.subtitle, e.amount?.let { Money.format(it) }).joinToString(" • "),
            leading = { EmojiBadge(e.emoji, e.kind.color().copy(alpha = 0.6f)) },
            trailing = onToggle?.let { t ->
                {
                    IconButton(onClick = t) {
                        Icon(if (e.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (e.done) "Tamamlandı" else "Tamamla",
                            tint = if (e.done) HoneyColors.PositiveDark else HoneyColors.Brown)
                    }
                }
            },
        )
    }
}
