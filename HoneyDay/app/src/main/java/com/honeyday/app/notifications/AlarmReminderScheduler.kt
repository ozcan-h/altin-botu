package com.honeyday.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.honeyday.app.data.db.HoneyDayDatabase
import com.honeyday.app.data.db.ReminderEntity
import com.honeyday.app.domain.ReminderLogic
import com.honeyday.app.domain.ReminderScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Her hatırlatıcı için tek bir alarm kurar (requestCode = hatırlatıcı kimliği), böylece aynı
 * hatırlatıcı için birden fazla alarm birikmez. Exact alarm izni yoksa (Android 12+) sistem
 * tarafından hafifçe geciktirilebilen setAndAllowWhileIdle kullanılır.
 */
@Singleton
class AlarmReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dbProvider: Provider<HoneyDayDatabase>,
) : ReminderScheduler {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun pendingIntent(reminderId: Long, occurrenceEpochDay: Long?, create: Boolean): PendingIntent? {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_FIRE
            putExtra(ReminderAlarmReceiver.EXTRA_ID, reminderId)
            occurrenceEpochDay?.let { putExtra(ReminderAlarmReceiver.EXTRA_OCCURRENCE, it) }
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE
        return PendingIntent.getBroadcast(context, reminderId.toInt(), intent, flags)
    }

    override fun schedule(reminder: ReminderEntity) {
        val plan = ReminderLogic.nextAlarm(reminder, System.currentTimeMillis())
        if (plan == null) { cancel(reminder.id); return }
        val pi = pendingIntent(reminder.id, plan.occurrenceDate.toEpochDay(), true) ?: return
        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, plan.triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, plan.triggerAtMillis, pi)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, plan.triggerAtMillis, pi)
        }
    }

    override fun cancel(reminderId: Long) {
        pendingIntent(reminderId, null, false)?.let { alarmManager.cancel(it); it.cancel() }
    }

    override suspend fun rescheduleAll() {
        dbProvider.get().reminderDao().getActive().forEach { schedule(it) }
    }
}
