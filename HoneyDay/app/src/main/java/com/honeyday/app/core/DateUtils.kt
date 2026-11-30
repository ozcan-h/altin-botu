package com.honeyday.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object DateUtils {
    val TR: Locale = Locale("tr", "TR")
    private val dayFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", TR)
    private val shortFmt = DateTimeFormatter.ofPattern("d MMM", TR)
    private val shortYearFmt = DateTimeFormatter.ofPattern("d MMM yyyy", TR)
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", TR)
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", TR)
    private val dayNameFmt = DateTimeFormatter.ofPattern("d MMMM, EEEE", TR)

    fun today(): LocalDate = LocalDate.now()

    fun formatDate(d: LocalDate): String = dayFmt.format(d)
    fun formatShort(d: LocalDate): String =
        if (d.year == today().year) shortFmt.format(d) else shortYearFmt.format(d)
    fun formatMonth(ym: YearMonth): String = monthFmt.format(ym).replaceFirstChar { it.titlecase(TR) }
    fun formatDayWithName(d: LocalDate): String = dayNameFmt.format(d)
    fun formatTime(minutes: Int): String = timeFmt.format(LocalTime.of(minutes / 60, minutes % 60))
    fun monthName(month: Int): String =
        java.time.Month.of(month).getDisplayName(TextStyle.FULL, TR).replaceFirstChar { it.titlecase(TR) }
    fun shortMonthName(month: Int): String =
        java.time.Month.of(month).getDisplayName(TextStyle.SHORT, TR).replaceFirstChar { it.titlecase(TR) }
    fun dayOfWeekShort(d: java.time.DayOfWeek): String =
        d.getDisplayName(TextStyle.SHORT, TR).replaceFirstChar { it.titlecase(TR) }

    fun relativeDay(d: LocalDate, ref: LocalDate = today()): String {
        val diff = java.time.temporal.ChronoUnit.DAYS.between(ref, d)
        return when {
            diff == 0L -> "Bugün"
            diff == 1L -> "Yarın"
            diff == -1L -> "Dün"
            diff in 2..6 -> "$diff gün sonra"
            diff < -1 -> "${-diff} gün gecikti"
            else -> formatShort(d)
        }
    }

    /** Material3 DatePicker UTC milisaniye kullanır. */
    fun toUtcMillis(d: LocalDate): Long = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun fromUtcMillis(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()

    fun toEpochMillis(date: LocalDate, minutesOfDay: Int, zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDateTime.of(date, LocalTime.of(minutesOfDay / 60, minutesOfDay % 60)).atZone(zone).toInstant().toEpochMilli()
}
