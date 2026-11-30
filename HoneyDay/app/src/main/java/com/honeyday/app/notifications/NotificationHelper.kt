package com.honeyday.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.honeyday.app.MainActivity
import com.honeyday.app.R

object NotificationHelper {
    const val CHANNEL_REMINDERS = "reminders"
    const val CHANNEL_PAYMENTS = "payments"
    const val EXTRA_ROUTE = "route"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Hatırlatıcılar", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Takvim hatırlatıcıları ve özel günler"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PAYMENTS, "Ödemeler", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Kredi kartı, borç ve düzenli ödeme bildirimleri"
            }
        )
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun contentIntent(context: Context, route: String?, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            route?.let { putExtra(EXTRA_ROUTE, it) }
        }
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun show(
        context: Context,
        id: Int,
        channel: String,
        title: String,
        text: String,
        route: String? = null,
        actions: List<NotificationCompat.Action> = emptyList(),
    ) {
        if (!canNotify(context)) return
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFB88A5A.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context, route, id))
        actions.forEach { builder.addAction(it) }
        NotificationManagerCompat.from(context).notify(id, builder.build())
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)

    /** Bildirim kimlikleri: tür bazında ayrık aralıklar. */
    fun reminderId(reminderId: Long) = 100_000 + (reminderId % 100_000).toInt()
    fun recurringId(id: Long) = 200_000 + (id % 100_000).toInt()
    fun cardId(id: Long) = 300_000 + (id % 100_000).toInt()
    fun debtId(id: Long) = 400_000 + (id % 100_000).toInt()
    fun receivableId(id: Long) = 500_000 + (id % 100_000).toInt()
    fun specialId(id: Long) = 600_000 + (id % 100_000).toInt()
    fun budgetId(id: Long) = 700_000 + (id % 100_000).toInt()
}
