package com.honeyday.app.domain

import com.honeyday.app.data.db.ReminderEntity

/** Hatırlatıcı alarmlarını kurar/iptal eder (Android'de AlarmManager uygulaması). */
interface ReminderScheduler {
    fun schedule(reminder: ReminderEntity)
    fun cancel(reminderId: Long)
    suspend fun rescheduleAll()
}
