package com.honeyday.app.domain

import com.honeyday.app.core.RepeatType
import com.honeyday.app.d
import com.honeyday.app.data.db.RecurringPaymentEntity
import com.honeyday.app.data.db.ReminderCategory
import com.honeyday.app.data.db.ReminderEntity
import com.honeyday.app.tl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class ReminderAndRecurringTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private fun reminder(date: String, time: Int = 9 * 60, repeat: RepeatType = RepeatType.NONE, offset: Int = 0, interval: Int = 1) =
        ReminderEntity(id = 1, title = "Fatura", date = d(date), timeMinutes = time, category = ReminderCategory.BILL,
            notifyOffsetMinutes = offset, repeat = repeat, repeatInterval = interval)

    @Test fun `tek seferlik hatırlatıcı bildirim zamanı`() {
        val r = reminder("2026-12-05", offset = 1440)
        val plan = ReminderLogic.nextAlarm(r, at("2026-11-30T12:00"), zone)!!
        assertEquals(d("2026-12-05"), plan.occurrenceDate)
        assertEquals(at("2026-12-04T09:00"), plan.triggerAtMillis)
    }

    @Test fun `bildirim zamanı geçmiş ama etkinlik gelmemişse hemen tetiklenir`() {
        val r = reminder("2026-12-01", offset = 4320)
        val now = at("2026-11-30T12:00")
        assertEquals(now, ReminderLogic.nextAlarm(r, now, zone)!!.triggerAtMillis)
    }

    @Test fun `geçmiş tek seferlik hatırlatıcıya alarm kurulmaz`() {
        assertNull(ReminderLogic.nextAlarm(reminder("2026-11-29"), at("2026-11-30T12:00"), zone))
        assertNull(ReminderLogic.nextAlarm(reminder("2026-12-29").copy(isCompleted = true), at("2026-11-30T12:00"), zone))
    }

    @Test fun `tekrarlayan hatırlatıcı bir sonraki tekrara kurulur`() {
        val r = reminder("2026-01-15", repeat = RepeatType.MONTHLY)
        val plan = ReminderLogic.nextAlarm(r, at("2026-11-30T12:00"), zone)!!
        assertEquals(d("2026-12-15"), plan.occurrenceDate)
        // Bugünün saati henüz geçmediyse bugünkü tekrar seçilir
        val daily = reminder("2026-11-01", time = 18 * 60, repeat = RepeatType.DAILY)
        assertEquals(d("2026-11-30"), ReminderLogic.nextAlarm(daily, at("2026-11-30T12:00"), zone)!!.occurrenceDate)
        assertEquals(d("2026-12-01"), ReminderLogic.nextAlarm(daily, at("2026-11-30T19:00"), zone)!!.occurrenceDate)
    }

    @Test fun `aynı tekrar için ikinci bildirim gönderilmez`() {
        val r = reminder("2026-11-01", time = 18 * 60, repeat = RepeatType.DAILY).copy(lastNotifiedDate = d("2026-11-30"))
        assertFalse(ReminderLogic.shouldNotify(r, d("2026-11-30")))
        assertTrue(ReminderLogic.shouldNotify(r, d("2026-12-01")))
        // Alarm, bildirimi gönderilmiş bugünkü tekrarı atlayıp yarına kurulur
        assertEquals(d("2026-12-01"), ReminderLogic.nextAlarm(r, at("2026-11-30T17:00"), zone)!!.occurrenceDate)
    }

    @Test fun `tamamlanan tekrar atlanır ve sıradaki tekrar güncel olur`() {
        val r = reminder("2026-11-02", repeat = RepeatType.WEEKLY).copy(lastCompletedDate = d("2026-11-30"))
        assertEquals(d("2026-12-07"), ReminderLogic.currentOccurrence(r))
        assertTrue(ReminderLogic.isOccurrenceDone(r, d("2026-11-23")))
        assertFalse(ReminderLogic.shouldNotify(r, d("2026-11-30")))
        assertEquals(d("2026-12-07"), ReminderLogic.nextAlarm(r, at("2026-11-30T08:00"), zone)!!.occurrenceDate)
    }

    @Test fun `özel aralıklı tekrarlar`() {
        val r = reminder("2026-11-01", repeat = RepeatType.CUSTOM_DAYS, interval = 10)
        assertEquals(d("2026-12-01"), ReminderLogic.nextAlarm(r, at("2026-11-21T10:00"), zone)!!.occurrenceDate)
        assertEquals(listOf(d("2026-11-01"), d("2026-11-11"), d("2026-11-21")), ReminderLogic.occurrencesBetween(r, d("2026-11-01"), d("2026-11-30")))
    }

    @Test fun `bildirim zamanı etiketleri`() {
        assertEquals("1 gün önce", ReminderLogic.offsetLabel(1440))
        assertEquals("2 saat önce", ReminderLogic.offsetLabel(120))
        assertEquals("Etkinlik anında", ReminderLogic.offsetLabel(0))
    }

    private fun plan(start: String, repeat: RepeatType = RepeatType.MONTHLY, end: String? = null) = RecurringPaymentEntity(
        id = 1, name = "Kira", amount = tl(11_000), categoryId = 14, accountId = 1, startDate = d(start), repeat = repeat,
        endDate = end?.let { d(it) }, nextDueDate = d(start),
    )

    @Test fun `tekrarlayan ödeme tarihleri ilerletilir`() {
        val p = RecurringLogic.initialize(plan("2026-01-31"), d("2026-11-30"), startFromToday = true)
        assertEquals(d("2026-11-30"), p.nextDueDate)
        assertEquals(10, p.paidCount)
        val next = RecurringLogic.advance(p)
        assertEquals(d("2026-12-31"), next.nextDueDate)
        assertEquals(d("2027-01-31"), RecurringLogic.advance(next).nextDueDate)
        assertEquals(d("2027-02-28"), RecurringLogic.advance(RecurringLogic.advance(next)).nextDueDate)
    }

    @Test fun `bitiş tarihi geçince plan pasifleşir`() {
        var p = RecurringLogic.initialize(plan("2026-10-15", end = "2026-12-15"), d("2026-10-01"), startFromToday = true)
        assertTrue(p.isActive)
        p = RecurringLogic.advance(p); assertEquals(d("2026-11-15"), p.nextDueDate); assertTrue(p.isActive)
        p = RecurringLogic.advance(p); assertEquals(d("2026-12-15"), p.nextDueDate); assertTrue(p.isActive)
        p = RecurringLogic.advance(p); assertFalse(p.isActive)
    }

    @Test fun `ödeme bildirimi vade başına bir kez`() {
        val p = plan("2026-12-05").copy(notifyDaysBefore = 3)
        assertFalse(RecurringLogic.shouldNotify(p, d("2026-12-01")))
        assertTrue(RecurringLogic.shouldNotify(p, d("2026-12-02")))
        assertFalse(RecurringLogic.shouldNotify(p.copy(lastNotifiedDue = d("2026-12-05")), d("2026-12-03")))
        assertFalse(RecurringLogic.shouldNotify(p.copy(notifyEnabled = false), d("2026-12-05")))
    }

    @Test fun `planlanan vadeler takvim aralığında listelenir`() {
        val p = plan("2026-01-10").copy(paidCount = 10, nextDueDate = d("2026-11-10"))
        assertEquals(listOf(d("2026-11-10"), d("2026-12-10")), RecurringLogic.plannedBetween(p, d("2026-11-01"), d("2026-12-31")))
    }
}
