package com.honeyday.app.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.honeyday.app.core.DateUtils
import com.honeyday.app.core.Money
import com.honeyday.app.data.db.HoneyDayDatabase
import com.honeyday.app.domain.BudgetCalculator
import com.honeyday.app.domain.BudgetLevel
import com.honeyday.app.domain.CalendarLogic
import com.honeyday.app.domain.CardCalculator
import com.honeyday.app.domain.FinanceCalculator
import com.honeyday.app.domain.RecurringLogic
import com.honeyday.app.domain.ReminderScheduler
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

object WorkScheduler {
    private const val DAILY = "daily_check"
    private const val RESCHEDULE = "reschedule_alarms"

    fun scheduleDaily(context: Context) {
        val req = PeriodicWorkRequestBuilder<DailyCheckWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun rescheduleNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            RESCHEDULE, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<RescheduleWorker>().build(),
        )
        WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<DailyCheckWorker>().build())
    }
}

@HiltWorker
class RescheduleWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val scheduler: ReminderScheduler,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        scheduler.rescheduleAll()
        return Result.success()
    }
}

/**
 * Periyodik kontrol: düzenli ödeme vadeleri, kredi kartı son ödeme tarihleri, borç/alacak
 * vadeleri, özel günler ve bütçe uyarıları için bildirim gönderir. Her bildirim bir anahtarla
 * kaydedilir; aynı olay için ikinci kez bildirim gönderilmez.
 */
@HiltWorker
class DailyCheckWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val db: HoneyDayDatabase,
    private val scheduler: ReminderScheduler,
) : CoroutineWorker(context, params) {

    private val prefs = context.getSharedPreferences("notification_log", Context.MODE_PRIVATE)

    private fun once(key: String, block: () -> Unit) {
        val set = prefs.getStringSet("keys", emptySet()).orEmpty()
        if (key in set) return
        block()
        // Liste büyümesin: en fazla 500 anahtar sakla
        val updated = (set + key).toList().takeLast(500).toSet()
        prefs.edit().putStringSet("keys", updated).apply()
    }

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val today = DateUtils.today()

        // 1) Düzenli ödemeler
        val recurringDao = db.recurringPaymentDao()
        recurringDao.getActive().forEach { p ->
            if (RecurringLogic.shouldNotify(p, today)) {
                val days = ChronoUnit.DAYS.between(today, p.nextDueDate)
                val whenText = when {
                    days < 0 -> "Vadesi ${-days} gün geçti"
                    days == 0L -> "Bugün ödenmeli"
                    else -> "$days gün sonra (${DateUtils.formatShort(p.nextDueDate)})"
                }
                NotificationHelper.show(
                    ctx, NotificationHelper.recurringId(p.id), NotificationHelper.CHANNEL_PAYMENTS,
                    "🔁 ${p.name} ödemesi", "$whenText • ${Money.format(p.amount)}. Ödediğinizde \"Ödendi\" olarak işaretleyin.",
                    route = "recurring",
                )
                recurringDao.update(p.copy(lastNotifiedDue = p.nextDueDate))
            }
        }

        // 2) Kredi kartı son ödeme tarihleri (3 gün önce ve son gün)
        val cardDao = db.cardDao()
        val txs = cardDao.getAllTransactions()
        val pays = cardDao.getAllPayments()
        cardDao.getAll().filter { !it.isArchived }.forEach { card ->
            val s = CardCalculator.summarize(card, txs, pays, today)
            // Ekstre kesim günü bildirimi
            if (s.remainingStatementDebt > 0 && s.lastStatementDate == today) once("card_stmt_${card.id}_${s.lastStatementDate}") {
                NotificationHelper.show(
                    ctx, NotificationHelper.cardId(card.id) + 50_000, NotificationHelper.CHANNEL_PAYMENTS,
                    "💳 ${card.cardName} ekstresi kesildi",
                    "Dönem borcu: ${Money.format(s.remainingStatementDebt)} • Asgari: ${Money.format(s.minimumPayment)} • Son ödeme: ${DateUtils.formatShort(s.dueDate)}",
                    route = "card_detail/${card.id}",
                )
            }
            // Son ödeme tarihi geçtiyse bir kez uyar
            if (s.remainingStatementDebt > 0 && s.dueDate.isBefore(today)) once("card_overdue_${card.id}_${s.dueDate}") {
                NotificationHelper.show(
                    ctx, NotificationHelper.cardId(card.id), NotificationHelper.CHANNEL_PAYMENTS,
                    "⚠️ ${card.cardName} son ödeme tarihi geçti",
                    "Ödenmemiş dönem borcu: ${Money.format(s.remainingStatementDebt)}. Gecikme faizi oluşmaması için ödemeyi kaydet.",
                    route = "card_detail/${card.id}",
                )
            }
            if (s.remainingStatementDebt > 0) {
                val days = ChronoUnit.DAYS.between(today, s.dueDate)
                val stage = when { days == 0L -> "d0"; days in 1..3 -> "d3"; else -> null }
                if (stage != null) once("card_${card.id}_${s.dueDate}_$stage") {
                    NotificationHelper.show(
                        ctx, NotificationHelper.cardId(card.id), NotificationHelper.CHANNEL_PAYMENTS,
                        "💳 ${card.cardName} son ödeme ${DateUtils.relativeDay(s.dueDate).lowercase(DateUtils.TR)}",
                        "Dönem borcu: ${Money.format(s.remainingStatementDebt)} • Asgari: ${Money.format(s.minimumPayment)}",
                        route = "card_detail/${card.id}",
                    )
                }
            }
        }

        // 3) Borç vadeleri
        val debts = FinanceCalculator.debtSummaries(db.debtDao().getAll(), db.debtDao().getAllPayments())
        debts.filter { !it.isClosed && it.debt.dueDate != null }.forEach { d ->
            val days = ChronoUnit.DAYS.between(today, d.debt.dueDate)
            if (days in 0..1) once("debt_${d.debt.id}_${d.debt.dueDate}_$days") {
                NotificationHelper.show(
                    ctx, NotificationHelper.debtId(d.debt.id), NotificationHelper.CHANNEL_PAYMENTS,
                    "🤝 ${d.debt.creditor} borcu ${DateUtils.relativeDay(d.debt.dueDate!!).lowercase(DateUtils.TR)}",
                    "Kalan borç: ${Money.format(d.remaining)}", route = "debt_detail/${d.debt.id}",
                )
            }
        }

        // 4) Alacak tahsilat tarihleri
        val recs = FinanceCalculator.receivableSummaries(db.receivableDao().getAll(), db.receivableDao().getAllCollections())
        recs.filter { !it.isClosed && it.receivable.expectedDate != null }.forEach { r ->
            if (r.receivable.expectedDate == today) once("rec_${r.receivable.id}_$today") {
                NotificationHelper.show(
                    ctx, NotificationHelper.receivableId(r.receivable.id), NotificationHelper.CHANNEL_PAYMENTS,
                    "💵 ${r.receivable.debtor} alacağı bugün", "Kalan alacak: ${Money.format(r.remaining)}",
                    route = "receivable_detail/${r.receivable.id}",
                )
            }
        }

        // 5) Özel günler
        db.specialDateDao().getAll().forEach { s ->
            var d = CalendarLogic.specialDateIn(s, today.year)
            if (d.isBefore(today)) d = CalendarLogic.specialDateIn(s, today.year + 1)
            val days = ChronoUnit.DAYS.between(today, d)
            if (days == 0L || days == s.notifyDaysBefore.toLong()) once("special_${s.id}_${d}_$days") {
                NotificationHelper.show(
                    ctx, NotificationHelper.specialId(s.id), NotificationHelper.CHANNEL_REMINDERS,
                    "${s.type.emoji} ${s.title}", "${DateUtils.relativeDay(d)} • ${s.type.label}", route = "special_dates",
                )
            }
        }

        // 6) Bütçe uyarıları (bu ay)
        val ym = YearMonth.from(today)
        val spending = FinanceCalculator.expenseByCategory(
            db.transactionDao().getBetween(ym.atDay(1), ym.atEndOfMonth()), CardCalculator.expandForAccounting(cardDao.getAll(), txs), ym.atDay(1), ym.atEndOfMonth(),
        )
        BudgetCalculator.statuses(db.budgetDao().getAll(), db.categoryDao().getAll(), spending).forEach { b ->
            if (b.level != BudgetLevel.OK) once("budget_${b.budget.categoryId}_${ym}_${b.level}") {
                val name = b.category?.name ?: "Kategori"
                val text = if (b.level == BudgetLevel.EXCEEDED) "$name bütçesi aşıldı: ${Money.format(b.spent)} / ${Money.format(b.limit)}"
                else "$name bütçesinin %${b.percent}'i kullanıldı (${Money.format(b.spent)} / ${Money.format(b.limit)})"
                NotificationHelper.show(ctx, NotificationHelper.budgetId(b.budget.categoryId), NotificationHelper.CHANNEL_PAYMENTS,
                    "🍯 Bütçe uyarısı", text, route = "budgets")
            }
        }

        // Güvenlik ağı: alarmlar her ihtimale karşı yeniden kurulur (idempotent)
        scheduler.rescheduleAll()
        return Result.success()
    }
}
