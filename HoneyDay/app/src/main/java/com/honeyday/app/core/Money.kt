package com.honeyday.app.core

import kotlin.math.abs

/**
 * Tüm para değerleri kuruş cinsinden [Long] olarak tutulur.
 * 12.500,50 ₺  ==  1_250_050L
 */
object Money {

    /** Kuruşu Türk Lirası biçiminde gösterir: 1250050 -> "12.500,50 ₺" */
    fun format(kurus: Long, withSymbol: Boolean = true, showPlus: Boolean = false): String {
        val negative = kurus < 0
        val absValue = abs(kurus)
        val lira = absValue / 100
        val cents = absValue % 100
        val liraStr = groupThousands(lira)
        val sign = when {
            negative -> "-"
            showPlus && kurus > 0 -> "+"
            else -> ""
        }
        val body = "$sign$liraStr,${cents.toString().padStart(2, '0')}"
        return if (withSymbol) "$body ₺" else body
    }

    /** Kısa gösterim (grafik eksenleri için): 1250050 -> "12,5B ₺" */
    fun formatCompact(kurus: Long): String {
        val lira = kurus / 100.0
        val a = abs(lira)
        return when {
            a >= 1_000_000 -> "%.1fM ₺".format(java.util.Locale("tr", "TR"), lira / 1_000_000)
            a >= 1_000 -> "%.1fB ₺".format(java.util.Locale("tr", "TR"), lira / 1_000)
            else -> "%.0f ₺".format(java.util.Locale("tr", "TR"), lira)
        }
    }

    private fun groupThousands(value: Long): String {
        val s = value.toString()
        val sb = StringBuilder()
        var count = 0
        for (i in s.length - 1 downTo 0) {
            sb.append(s[i])
            count++
            if (count % 3 == 0 && i != 0) sb.append('.')
        }
        return sb.reverse().toString()
    }

    /**
     * Kullanıcı girdisini kuruşa çevirir. Desteklenen biçimler:
     * "12500", "12500,5", "12.500,50", "12500.50", "1.250.000"
     * Geçersiz, negatif ya da 2'den fazla ondalık basamaklı girdilerde null döner.
     */
    fun parse(input: String): Long? {
        var s = input.trim().replace(" ", "").replace("₺", "").replace("TL", "", ignoreCase = true)
        if (s.isEmpty()) return null
        if (s.startsWith("-")) return null
        val hasComma = s.contains(',')
        val dotCount = s.count { it == '.' }
        if (hasComma) {
            // Türk formatı: nokta binlik ayırıcı, virgül ondalık
            if (s.count { it == ',' } > 1) return null
            val (intPart, fracPart) = s.split(',').let { it[0] to it[1] }
            if (dotCount > 0 && !isValidGrouping(intPart)) return null
            s = intPart.replace(".", "") + "." + fracPart
        } else if (dotCount == 1) {
            val idx = s.indexOf('.')
            val after = s.length - idx - 1
            // "12.500" -> binlik ayırıcı; "12.5" / "12.50" -> ondalık
            s = if (after == 3 && idx > 0) s.replace(".", "") else s
        } else if (dotCount > 1) {
            if (!isValidGrouping(s)) return null
            s = s.replace(".", "")
        }
        if (!s.matches(Regex("^\\d+(\\.\\d{0,2})?$"))) return null
        val parts = s.split('.')
        val lira = parts[0].ifEmpty { "0" }
        if (lira.length > 13) return null // aşırı büyük değerleri engelle
        val frac = if (parts.size > 1) parts[1].padEnd(2, '0') else "00"
        return lira.toLong() * 100 + frac.toLong()
    }

    private fun isValidGrouping(s: String): Boolean =
        s.matches(Regex("^\\d{1,3}(\\.\\d{3})*$"))

    /** Düzenleme formları için kuruşu girdi metnine çevirir: 1250050 -> "12500,50" */
    fun toInput(kurus: Long): String {
        val a = abs(kurus)
        val cents = a % 100
        return if (cents == 0L) "${a / 100}" else "${a / 100},${cents.toString().padStart(2, '0')}"
    }

    /** Yüzde hesapları (0..100+). Payda 0 ise 0 döner. */
    fun percent(part: Long, total: Long): Int =
        if (total <= 0L) 0 else ((part.toDouble() / total.toDouble()) * 100.0).toInt()

    fun ratio(part: Long, total: Long): Float =
        if (total <= 0L) 0f else (part.toDouble() / total.toDouble()).toFloat()

    /** Kuruş üzerinden yüzde (yukarı yuvarlar): asgari ödeme vb. */
    fun percentOf(amount: Long, percent: Int): Long {
        if (amount <= 0L || percent <= 0) return 0L
        return (amount * percent + 99) / 100
    }
}
