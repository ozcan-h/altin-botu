package com.honeyday.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RecurrenceTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun `aylık tekrar ay sonunda kaymaz`() {
        val anchor = d("2026-01-31")
        assertEquals(d("2026-02-28"), Recurrence.occurrence(anchor, RepeatType.MONTHLY, 1, 1))
        assertEquals(d("2026-03-31"), Recurrence.occurrence(anchor, RepeatType.MONTHLY, 1, 2))
        assertEquals(d("2026-04-30"), Recurrence.occurrence(anchor, RepeatType.MONTHLY, 1, 3))
    }

    @Test fun `yıllık tekrar artık yılda 29 Şubatı korur`() {
        val anchor = d("2024-02-29")
        assertEquals(d("2025-02-28"), Recurrence.occurrence(anchor, RepeatType.YEARLY, 1, 1))
        assertEquals(d("2028-02-29"), Recurrence.occurrence(anchor, RepeatType.YEARLY, 1, 4))
    }

    @Test fun `bir tarihten sonraki ilk tekrar bulunur`() {
        val anchor = d("2026-01-15")
        assertEquals(d("2026-12-15"), Recurrence.nextOnOrAfter(anchor, RepeatType.MONTHLY, 1, d("2026-11-30")))
        assertEquals(d("2026-11-15"), Recurrence.nextOnOrAfter(anchor, RepeatType.MONTHLY, 1, d("2026-11-15")))
        assertEquals(d("2026-12-15"), Recurrence.nextAfter(anchor, RepeatType.MONTHLY, 1, d("2026-11-15")))
        assertEquals(d("2026-01-15"), Recurrence.nextOnOrAfter(anchor, RepeatType.MONTHLY, 1, d("2025-06-01")))
    }

    @Test fun `haftalık günlük ve özel aralık`() {
        val anchor = d("2026-11-02") // Pazartesi
        assertEquals(d("2026-11-30"), Recurrence.nextOnOrAfter(anchor, RepeatType.WEEKLY, 1, d("2026-11-27")))
        assertEquals(d("2026-11-27"), Recurrence.nextOnOrAfter(anchor, RepeatType.DAILY, 1, d("2026-11-27")))
        assertEquals(d("2026-11-12"), Recurrence.nextOnOrAfter(anchor, RepeatType.CUSTOM_DAYS, 10, d("2026-11-03")))
        assertEquals(d("2026-11-22"), Recurrence.nextAfter(anchor, RepeatType.CUSTOM_DAYS, 10, d("2026-11-12")))
    }

    @Test fun `tek seferlik tekrar etmez`() {
        val anchor = d("2026-11-10")
        assertEquals(anchor, Recurrence.nextOnOrAfter(anchor, RepeatType.NONE, 1, d("2026-11-01")))
        assertNull(Recurrence.nextOnOrAfter(anchor, RepeatType.NONE, 1, d("2026-11-11")))
    }

    @Test fun `aralıktaki tekrarlar listelenir ve bitiş tarihine uyulur`() {
        val list = Recurrence.occurrencesBetween(d("2026-01-10"), RepeatType.MONTHLY, 1, d("2026-03-01"), d("2026-06-30"), until = d("2026-05-10"))
        assertEquals(listOf(d("2026-03-10"), d("2026-04-10"), d("2026-05-10")), list)
    }
}
