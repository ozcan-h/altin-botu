package com.honeyday.app.domain

import com.honeyday.app.core.Money
import com.honeyday.app.data.db.SpecialDateEntity
import java.time.LocalDate
import java.time.YearMonth

enum class EventKind { REMINDER, RECURRING, CARD_DUE, DEBT_DUE, RECEIVABLE_DUE, SPECIAL_DATE }

data class CalendarEvent(
    val date: LocalDate,
    val kind: EventKind,
    val refId: Long,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val timeMinutes: Int? = null,
    val amount: Long? = null,
    val done: Boolean = false,
) {
    val isFinancial: Boolean get() = kind == EventKind.RECURRING || kind == EventKind.CARD_DUE || kind == EventKind.DEBT_DUE
}

object CalendarLogic {

    fun specialDateIn(s: SpecialDateEntity, year: Int): LocalDate {
        val ym = YearMonth.of(year, s.month)
        return ym.atDay(s.day.coerceAtMost(ym.lengthOfMonth()))
    }

    fun events(snapshot: FinanceSnapshot, start: LocalDate, end: LocalDate, today: LocalDate): List<CalendarEvent> {
        val out = mutableListOf<CalendarEvent>()

        // Hatırlatıcılar
        snapshot.reminders.forEach { r ->
            if (r.isCompleted) {
                if (!r.date.isBefore(start) && !r.date.isAfter(end)) {
                    out += CalendarEvent(r.date, EventKind.REMINDER, r.id, r.title, r.category.label, r.category.emoji, r.timeMinutes, done = true)
                }
            } else {
                ReminderLogic.occurrencesBetween(r, start, end)
                    .filter { r.lastCompletedDate == null || it.isAfter(r.lastCompletedDate) }
                    .forEach { d ->
                        out += CalendarEvent(d, EventKind.REMINDER, r.id, r.title, r.category.label, r.category.emoji, r.timeMinutes)
                    }
            }
        }

        // Tekrarlayan ödemeler (ödenmemiş planlı vadeler)
        snapshot.recurring.forEach { p ->
            RecurringLogic.plannedBetween(p, start, end).forEach { d ->
                out += CalendarEvent(d, EventKind.RECURRING, p.id, p.name, "Düzenli ödeme", "🔁", amount = p.amount)
            }
        }

        // Kredi kartı son ödeme tarihleri
        snapshot.cardSummaries(today).filter { !it.card.isArchived }.forEach { s ->
            if (!s.dueDate.isBefore(start) && !s.dueDate.isAfter(end)) {
                val amount = if (s.remainingStatementDebt > 0) s.remainingStatementDebt else null
                out += CalendarEvent(
                    s.dueDate, EventKind.CARD_DUE, s.card.id, "${s.card.cardName} son ödeme",
                    if (amount != null) "Asgari: ${Money.format(s.minimumPayment)}" else "Dönem borcu yok",
                    "💳", amount = amount, done = amount == null,
                )
            }
        }

        // Borç son ödeme tarihleri
        snapshot.debtSummaries.filter { !it.isClosed && it.debt.dueDate != null }.forEach { d ->
            val due = d.debt.dueDate!!
            if (!due.isBefore(start) && !due.isAfter(end)) {
                out += CalendarEvent(due, EventKind.DEBT_DUE, d.debt.id, "${d.debt.creditor} - borç", "Kalan borç", "🤝", amount = d.remaining)
            }
        }

        // Alacak tahsilat tarihleri
        snapshot.receivableSummaries.filter { !it.isClosed && it.receivable.expectedDate != null }.forEach { r ->
            val due = r.receivable.expectedDate!!
            if (!due.isBefore(start) && !due.isAfter(end)) {
                out += CalendarEvent(due, EventKind.RECEIVABLE_DUE, r.receivable.id, "${r.receivable.debtor} - alacak", "Tahsil edilecek", "💵", amount = r.remaining)
            }
        }

        // Özel günler (her yıl)
        snapshot.specialDates.forEach { s ->
            for (year in start.year..end.year) {
                val d = specialDateIn(s, year)
                if (!d.isBefore(start) && !d.isAfter(end)) {
                    val ageText = s.year?.let { y -> if (year > y) " (${year - y}. yıl)" else "" } ?: ""
                    out += CalendarEvent(d, EventKind.SPECIAL_DATE, s.id, s.title + ageText, s.type.label, s.type.emoji)
                }
            }
        }

        return out.sortedWith(compareBy<CalendarEvent> { it.date }.thenBy { it.done }.thenBy { it.timeMinutes ?: 0 })
    }

    /** Ana sayfa: gecikmiş + önümüzdeki [days] gün içindeki ödenmemiş finansal yükümlülükler. */
    fun upcomingPayments(snapshot: FinanceSnapshot, today: LocalDate, days: Long = 30): List<CalendarEvent> {
        val overdue = mutableListOf<CalendarEvent>()
        snapshot.recurring.filter { it.isActive && it.nextDueDate.isBefore(today) }.forEach { p ->
            overdue += CalendarEvent(p.nextDueDate, EventKind.RECURRING, p.id, p.name, "Gecikmiş ödeme", "🔁", amount = p.amount)
        }
        snapshot.debtSummaries.filter { !it.isClosed && it.debt.dueDate?.isBefore(today) == true }.forEach { d ->
            overdue += CalendarEvent(d.debt.dueDate!!, EventKind.DEBT_DUE, d.debt.id, "${d.debt.creditor} - borç", "Gecikmiş borç", "🤝", amount = d.remaining)
        }
        val upcoming = events(snapshot, today, today.plusDays(days), today)
            .filter { it.isFinancial && !it.done }
        return (overdue + upcoming).distinctBy { Triple(it.kind, it.refId, it.date) }.sortedBy { it.date }
    }

    fun upcomingReminders(snapshot: FinanceSnapshot, today: LocalDate, days: Long = 14): List<CalendarEvent> {
        val list = mutableListOf<CalendarEvent>()
        snapshot.reminders.filter { !it.isCompleted }.forEach { r ->
            val current = ReminderLogic.currentOccurrence(r) ?: return@forEach
            if (!current.isAfter(today.plusDays(days))) {
                list += CalendarEvent(current, EventKind.REMINDER, r.id, r.title, r.category.label, r.category.emoji, r.timeMinutes)
            }
        }
        snapshot.specialDates.forEach { s ->
            var d = specialDateIn(s, today.year)
            if (d.isBefore(today)) d = specialDateIn(s, today.year + 1)
            if (!d.isAfter(today.plusDays(days))) {
                list += CalendarEvent(d, EventKind.SPECIAL_DATE, s.id, s.title, s.type.label, s.type.emoji)
            }
        }
        return list.sortedWith(compareBy<CalendarEvent> { it.date }.thenBy { it.timeMinutes ?: 0 })
    }
}
