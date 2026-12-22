package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.dailyPlan
import com.example.data.local.AppDatabase
import com.example.data.repository.FinanceRepository
import com.example.domain.Cycle
import com.example.domain.Money
import com.example.domain.toLocalDate
import com.example.prefs.AppPrefs
import com.example.prefs.isArabic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** "Left today" on the home screen, with a button that opens straight on the keypad. */
class TodayWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                draw(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        suspend fun refresh(context: Context) = draw(context.applicationContext)

        private suspend fun draw(appContext: Context) {
            val manager = AppWidgetManager.getInstance(appContext) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(appContext, TodayWidget::class.java))
            if (ids.isEmpty()) return

            val context = AppPrefs.localized(appContext)
            val repository = FinanceRepository(AppDatabase.getInstance(appContext))
            val settings = repository.currentSettings()
            val today = LocalDate.now()
            val transactions = repository.transactions.first()
            val arabic = context.isArabic
            val views = RemoteViews(appContext.packageName, R.layout.widget_today)

            if (AppPrefs(appContext).lockEnabled) {
                // The app is locked, so its numbers do not belong on the home screen either.
                views.setTextViewText(R.id.widget_label, context.getString(R.string.app_name))
                views.setTextViewText(R.id.widget_amount, context.getString(R.string.widget_locked))
            } else if (settings.monthlyBudget > 0) {
                val plan = dailyPlan(settings, transactions, repository.recurringNow(), today)
                views.setTextViewText(R.id.widget_label, context.getString(if (plan.leftToday < 0) R.string.today_over else R.string.today_left))
                views.setTextViewText(R.id.widget_amount, Money.format(kotlin.math.abs(plan.leftToday), settings.currencyCode, arabic))
            } else {
                val cycle = Cycle.containing(today, settings.cycleStartDay)
                val spent = transactions.filter { it.type == "EXPENSE" && it.timestamp.toLocalDate() in cycle }.sumOf { it.amount }
                views.setTextViewText(R.id.widget_label, context.getString(R.string.today_spent_month))
                views.setTextViewText(R.id.widget_amount, Money.format(spent, settings.currencyCode, arabic))
            }
            views.setContentDescription(R.id.widget_add, context.getString(R.string.add_expense))
            views.setOnClickPendingIntent(R.id.widget_root, open(appContext, Intent.ACTION_MAIN, 10))
            views.setOnClickPendingIntent(R.id.widget_add, open(appContext, MainActivity.ACTION_ADD, 11))
            manager.updateAppWidget(ids, views)
        }

        private fun open(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getActivity(
            context, code,
            Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
