package com.honeyday.app.domain

import com.honeyday.app.core.Recurrence
import com.honeyday.app.data.db.RecurringPaymentEntity
import java.time.LocalDate

/**
 * Tekrarlayan ödeme PLANI ile gerçekleşen ödeme (TransactionEntity) ayrıdır.
 * Plan yalnızca "sıradaki vade"yi takip eder; para ancak kullanıcı "Ödendi" dediğinde
 * bir gider işlemi olarak hesaptan düşer.
 */
object RecurringLogic {

    fun dueDateAt(p: RecurringPaymentEntity, index: Int): LocalDate =
        Recurrence.occurrence(p.startDate, p.repeat, p.repeatInterval, index.toLong())

    /** Yeni plan: başlangıç geçmişteyse [today] veya sonrasındaki ilk vadeden başlar. */
    fun initialize(p: RecurringPaymentEntity, today: LocalDate, startFromToday: Boolean): RecurringPaymentEntity {
        val idx = if (startFromToday)
            (Recurrence.firstIndexOnOrAfter(p.startDate, p.repeat, p.repeatInterval, today) ?: 0L).toInt()
        else 0
        val next = dueDateAt(p, idx)
        val active = p.endDate == null || !next.isAfter(p.endDate)
        return p.copy(paidCount = idx, nextDueDate = next, isActive = active, lastNotifiedDue = null)
    }

    /** Ödendi / atlandı sonrası planı bir sonraki vadeye ilerletir. */
    fun advance(p: RecurringPaymentEntity): RecurringPaymentEntity {
        val idx = p.paidCount + 1
        val next = dueDateAt(p, idx)
        val active = p.endDate == null || !next.isAfter(p.endDate)
        return p.copy(paidCount = idx, nextDueDate = next, isActive = active)
    }

    /** Bildirim zamanı geldi mi? Aynı vade için yalnızca bir kez bildirim gönderilir. */
    fun shouldNotify(p: RecurringPaymentEntity, today: LocalDate): Boolean =
        p.isActive && p.notifyEnabled &&
            !today.isBefore(p.nextDueDate.minusDays(p.notifyDaysBefore.toLong())) &&
            p.lastNotifiedDue != p.nextDueDate

    /** [start, end] aralığındaki ödenmemiş planlı vadeler. */
    fun plannedBetween(p: RecurringPaymentEntity, start: LocalDate, end: LocalDate): List<LocalDate> {
        if (!p.isActive) return emptyList()
        val result = mutableListOf<LocalDate>()
        var i = p.paidCount
        while (result.size < 400) {
            val d = dueDateAt(p, i)
            if (d.isAfter(end) || (p.endDate != null && d.isAfter(p.endDate))) break
            if (!d.isBefore(start)) result += d
            i++
        }
        return result
    }
}
