package com.honeyday.app.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class RepeatType(val label: String) {
    NONE("Tek seferlik"),
    DAILY("Günlük"),
    WEEKLY("Haftalık"),
    MONTHLY("Aylık"),
    YEARLY("Yıllık"),
    CUSTOM_DAYS("Özel aralık (gün)");
}

/**
 * Tekrarlama kuralları. Her tekrar her zaman başlangıç (anchor) tarihinden hesaplanır;
 * böylece 31 Ocak -> 28 Şubat -> 31 Mart şeklinde kayma olmadan ilerler.
 */
object Recurrence {

    /** n. tekrarın tarihi (n = 0 başlangıç tarihidir). */
    fun occurrence(anchor: LocalDate, type: RepeatType, interval: Int, n: Long): LocalDate {
        require(n >= 0)
        val step = interval.coerceAtLeast(1).toLong()
        return when (type) {
            RepeatType.NONE -> anchor
            RepeatType.DAILY -> anchor.plusDays(n)
            RepeatType.WEEKLY -> anchor.plusWeeks(n)
            RepeatType.MONTHLY -> anchor.plusMonths(n)
            RepeatType.YEARLY -> anchor.plusYears(n)
            RepeatType.CUSTOM_DAYS -> anchor.plusDays(n * step)
        }
    }

    /** [from] tarihine eşit veya sonraki ilk tekrarın sırası; tekrar yoksa null. */
    fun firstIndexOnOrAfter(anchor: LocalDate, type: RepeatType, interval: Int, from: LocalDate): Long? {
        if (!from.isAfter(anchor)) return 0
        if (type == RepeatType.NONE) return null
        val step = interval.coerceAtLeast(1).toLong()
        // Yaklaşık tahmin, ardından düzeltme
        var n = when (type) {
            RepeatType.DAILY -> ChronoUnit.DAYS.between(anchor, from)
            RepeatType.WEEKLY -> ChronoUnit.WEEKS.between(anchor, from)
            RepeatType.MONTHLY -> ChronoUnit.MONTHS.between(anchor, from)
            RepeatType.YEARLY -> ChronoUnit.YEARS.between(anchor, from)
            RepeatType.CUSTOM_DAYS -> ChronoUnit.DAYS.between(anchor, from) / step
            RepeatType.NONE -> 0
        }.coerceAtLeast(0)
        while (n > 0 && !occurrence(anchor, type, interval, n - 1).isBefore(from)) n--
        while (occurrence(anchor, type, interval, n).isBefore(from)) n++
        return n
    }

    /** [from] tarihine eşit veya sonraki ilk tekrar tarihi. */
    fun nextOnOrAfter(anchor: LocalDate, type: RepeatType, interval: Int, from: LocalDate): LocalDate? =
        firstIndexOnOrAfter(anchor, type, interval, from)?.let { occurrence(anchor, type, interval, it) }

    /** [from] tarihinden kesinlikle sonraki ilk tekrar tarihi. */
    fun nextAfter(anchor: LocalDate, type: RepeatType, interval: Int, from: LocalDate): LocalDate? =
        nextOnOrAfter(anchor, type, interval, from.plusDays(1))

    /** [start, end] aralığındaki tüm tekrarlar (dahil). */
    fun occurrencesBetween(
        anchor: LocalDate, type: RepeatType, interval: Int,
        start: LocalDate, end: LocalDate, until: LocalDate? = null, limit: Int = 400,
    ): List<LocalDate> {
        val result = mutableListOf<LocalDate>()
        var n = firstIndexOnOrAfter(anchor, type, interval, start) ?: return result
        while (result.size < limit) {
            val d = occurrence(anchor, type, interval, n)
            if (d.isAfter(end)) break
            if (until != null && d.isAfter(until)) break
            result += d
            if (type == RepeatType.NONE) break
            n++
        }
        return result
    }
}
