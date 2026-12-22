package com.example.work

import android.Manifest
import android.annotation.SuppressLint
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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.dailyPlan
import com.example.data.local.AppDatabase
import com.example.data.repository.FinanceRepository
import com.example.domain.Money
import com.example.domain.toLocalDate
import com.example.prefs.AppPrefs
import com.example.prefs.isArabic
import com.example.widget.TodayWidget
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Runs once a day: logs bills that came due, warns about tomorrow's, and gives the evening reminder. */
class DailyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = AppPrefs.localized(applicationContext)
        val repository = FinanceRepository(AppDatabase.getInstance(applicationContext))
        val today = LocalDate.now()
        val settings = repository.currentSettings()
        if (!settings.isSetupCompleted) return Result.success()

        repository.postDue(today)
        val transactions = repository.transactions.first()
        val bills = repository.recurringNow()

        if (AppPrefs(applicationContext).reminderEnabled) {
            fun money(amount: Double) = Money.format(amount, settings.currencyCode, context.isArabic)
            val tomorrow = bills.filter { it.isActive && !it.isIncome && it.nextDueDay == today.plusDays(1).toEpochDay() }
            if (tomorrow.isNotEmpty()) {
                notify(
                    context, BILLS_ID,
                    context.getString(R.string.notify_bills_title, money(tomorrow.sumOf { it.amount })),
                    tomorrow.joinToString("\n") { "${it.title}  ${money(it.amount)}" }
                )
            }
            val loggedToday = transactions.any { it.recurringId == null && it.timestamp.toLocalDate() == today }
            if (!loggedToday) {
                val body = if (settings.monthlyBudget > 0) {
                    context.getString(R.string.notify_reminder_left, money(dailyPlan(settings, transactions, bills, today).leftToday.coerceAtLeast(0.0)))
                } else context.getString(R.string.notify_reminder_body)
                notify(context, REMINDER_ID, context.getString(R.string.notify_reminder_title), body, MainActivity.ACTION_ADD)
            }
        }
        TodayWidget.refresh(applicationContext)
        return Result.success()
    }

    @SuppressLint("MissingPermission")
    private fun notify(context: Context, id: Int, title: String, body: String, action: String = Intent.ACTION_MAIN) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.notify_channel), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            applicationContext, id,
            Intent(applicationContext, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        NotificationManagerCompat.from(applicationContext).notify(
            id,
            NotificationCompat.Builder(applicationContext, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title).setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(open).setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .build()
        )
    }

    companion object {
        private const val CHANNEL = "daily"
        private const val WORK = "daily"
        private const val REMINDER_ID = 1
        private const val BILLS_ID = 2

        fun schedule(context: Context, replace: Boolean = false) {
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(AppPrefs(context).reminderHour, 0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val request = PeriodicWorkRequestBuilder<DailyWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK, if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP, request
            )
        }
    }
}
