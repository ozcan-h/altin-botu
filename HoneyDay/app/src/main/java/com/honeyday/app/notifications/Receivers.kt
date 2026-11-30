package com.honeyday.app.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.honeyday.app.R
import com.honeyday.app.core.DateUtils
import com.honeyday.app.data.db.HoneyDayDatabase
import com.honeyday.app.data.repository.FinanceRepository
import com.honeyday.app.domain.ReminderLogic
import com.honeyday.app.domain.ReminderScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try { block() } finally { pending.finish() }
    }
}

/** Hatırlatıcı alarmı tetiklendiğinde bildirimi gösterir ve sonraki tekrarı kurar. */
@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var db: HoneyDayDatabase
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val id = intent.getLongExtra(EXTRA_ID, -1)
        if (id < 0) return
        runAsync {
            val dao = db.reminderDao()
            val r = dao.getById(id) ?: return@runAsync
            val occurrence = if (intent.hasExtra(EXTRA_OCCURRENCE)) LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_OCCURRENCE, 0))
            else ReminderLogic.currentOccurrence(r) ?: return@runAsync
            if (ReminderLogic.shouldNotify(r, occurrence)) {
                val whenText = "${DateUtils.relativeDay(occurrence)} ${DateUtils.formatTime(r.timeMinutes)}"
                val text = listOf(whenText, r.description).filter { it.isNotBlank() }.joinToString(" • ")
                val doneIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                    action = ReminderActionReceiver.ACTION_COMPLETE
                    putExtra(EXTRA_ID, id)
                }
                val donePi = PendingIntent.getBroadcast(context, id.toInt(), doneIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                NotificationHelper.show(
                    context, NotificationHelper.reminderId(id), NotificationHelper.CHANNEL_REMINDERS,
                    "${r.category.emoji} ${r.title}", text, route = "reminder_edit?id=$id",
                    actions = listOf(NotificationCompat.Action(R.drawable.ic_notification, "Tamamlandı", donePi)),
                )
                dao.markNotified(id, occurrence)
            }
            dao.getById(id)?.let { scheduler.schedule(it) }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.honeyday.app.REMINDER_FIRE"
        const val EXTRA_ID = "reminder_id"
        const val EXTRA_OCCURRENCE = "occurrence"
    }
}

/** Bildirimdeki "Tamamlandı" düğmesi. */
@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {
    @Inject lateinit var repository: FinanceRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COMPLETE) return
        val id = intent.getLongExtra(ReminderAlarmReceiver.EXTRA_ID, -1)
        if (id < 0) return
        runAsync {
            repository.completeReminder(id)
            NotificationHelper.cancel(context, NotificationHelper.reminderId(id))
        }
    }

    companion object { const val ACTION_COMPLETE = "com.honeyday.app.REMINDER_COMPLETE" }
}

/**
 * Cihaz yeniden başlatıldığında, saat/saat dilimi değiştiğinde, uygulama güncellendiğinde veya
 * exact alarm izni değiştiğinde tüm alarmları yeniden kurar.
 */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" -> WorkScheduler.rescheduleNow(context)
        }
    }
}
