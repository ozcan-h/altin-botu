package com.honeyday.app.domain

import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Recurrence
import com.honeyday.app.core.RepeatType
import com.honeyday.app.data.db.ReminderEntity
import java.time.LocalDate
import java.time.ZoneId

data class AlarmPlan(val occurrenceDate: LocalDate, val triggerAtMillis: Long)

object ReminderLogic {

    fun occurrenceMillis(r: ReminderEntity, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        DateUtils.toEpochMillis(date, r.timeMinutes, zone)

    /**
     * Kullanıcının henüz tamamlamadığı sıradaki tekrar (gecikmiş olabilir).
     * Tamamlanmış tek seferlik hatırlatıcılar için null.
     */
    fun currentOccurrence(r: ReminderEntity): LocalDate? {
        if (r.isCompleted) return null
        val done = r.lastCompletedDate ?: return r.date
        if (r.repeat == RepeatType.NONE) return null
        return Recurrence.nextAfter(r.date, r.repeat, r.repeatInterval, done)
    }

    /** Takvimde [start, end] aralığında gösterilecek tekrarlar. */
    fun occurrencesBetween(r: ReminderEntity, start: LocalDate, end: LocalDate): List<LocalDate> =
        if (r.isCompleted) emptyList()
        else Recurrence.occurrencesBetween(r.date, r.repeat, r.repeatInterval, start, end)

    fun isOccurrenceDone(r: ReminderEntity, date: LocalDate): Boolean =
        r.isCompleted || (r.lastCompletedDate != null && !date.isAfter(r.lastCompletedDate))

    /**
     * Kurulacak bir sonraki alarm. Kurallar:
     *  - Etkinlik zamanı geçmemiş olmalı,
     *  - O tekrar için daha önce bildirim gönderilmemiş olmalı (çift bildirim engeli),
     *  - O tekrar tamamlanmamış olmalı.
     * Bildirim zamanı geçmiş ama etkinlik henüz gerçekleşmemişse alarm hemen tetiklenir.
     */
    fun nextAlarm(r: ReminderEntity, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): AlarmPlan? {
        if (r.isCompleted) return null
        val today = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        var from = today.minusDays(1)
        r.lastNotifiedDate?.let { if (!it.isBefore(from)) from = it.plusDays(1) }
        r.lastCompletedDate?.let { if (!it.isBefore(from)) from = it.plusDays(1) }
        var n = Recurrence.firstIndexOnOrAfter(r.date, r.repeat, r.repeatInterval, from) ?: return null
        repeat(800) {
            val d = Recurrence.occurrence(r.date, r.repeat, r.repeatInterval, n)
            if (r.repeat == RepeatType.NONE && n > 0) return null
            val occ = occurrenceMillis(r, d, zone)
            if (occ > nowMillis) {
                val trigger = (occ - r.notifyOffsetMinutes * 60_000L).coerceAtLeast(nowMillis)
                return AlarmPlan(d, trigger)
            }
            if (r.repeat == RepeatType.NONE) return null
            n++
        }
        return null
    }

    /** Bildirim alındığında: bu tekrar için zaten bildirim gönderildiyse tekrar gönderme. */
    fun shouldNotify(r: ReminderEntity, occurrence: LocalDate): Boolean =
        !r.isCompleted &&
            (r.lastNotifiedDate == null || occurrence.isAfter(r.lastNotifiedDate)) &&
            !isOccurrenceDone(r, occurrence)

    fun offsetLabel(minutes: Int): String = when (minutes) {
        0 -> "Etkinlik anında"
        1440 -> "1 gün önce"
        4320 -> "3 gün önce"
        10080 -> "1 hafta önce"
        else -> when {
            minutes % 1440 == 0 -> "${minutes / 1440} gün önce"
            minutes % 60 == 0 -> "${minutes / 60} saat önce"
            else -> "$minutes dakika önce"
        }
    }
}
