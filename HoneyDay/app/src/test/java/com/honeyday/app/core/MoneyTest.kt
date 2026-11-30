package com.honeyday.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun `TL formatı binlik nokta ve ondalık virgül kullanır`() {
        assertEquals("12.500,50 ₺", Money.format(1_250_050))
        assertEquals("0,00 ₺", Money.format(0))
        assertEquals("1.000.000,00 ₺", Money.format(100_000_000))
        assertEquals("-7,05 ₺", Money.format(-705))
        assertEquals("+3.000,00 ₺", Money.format(300_000, showPlus = true))
        assertEquals("999,99", Money.format(99_999, withSymbol = false))
    }

    @Test fun `girdi kuruşa doğru çevrilir`() {
        assertEquals(1_250_050L, Money.parse("12.500,50"))
        assertEquals(1_250_050L, Money.parse("12500,50"))
        assertEquals(1_250_050L, Money.parse("12500.50"))
        assertEquals(1_250_000L, Money.parse("12.500"))
        assertEquals(1_250L, Money.parse("12,5"))
        assertEquals(100_000_000L, Money.parse("1.000.000"))
        assertEquals(500L, Money.parse("5 ₺"))
        assertEquals(1L, Money.parse("0,01"))
    }

    @Test fun `geçersiz girdiler reddedilir`() {
        assertNull(Money.parse(""))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-50"))
        assertNull(Money.parse("1,234"))      // 3 ondalık
        assertNull(Money.parse("1,2,3"))
        assertNull(Money.parse("12.50.0"))    // hatalı gruplama
        assertNull(Money.parse("99999999999999"))
    }

    @Test fun `düzenleme girdisi ve yüzde yardımcıları`() {
        assertEquals("12500,50", Money.toInput(1_250_050))
        assertEquals("300", Money.toInput(30_000))
        assertEquals(40, Money.percent(1_200_000, 3_000_000))
        assertEquals(0, Money.percent(10, 0))
        assertEquals(2_001L, Money.percentOf(10_001, 20)) // yukarı yuvarlar
    }
}
