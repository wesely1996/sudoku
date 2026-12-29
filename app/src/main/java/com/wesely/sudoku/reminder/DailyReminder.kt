package com.wesely.sudoku.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.wesely.sudoku.MainActivity
import com.wesely.sudoku.R
import com.wesely.sudoku.SudokuApp
import com.wesely.sudoku.core.Reminder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The daily challenge reminder: a local notification at the chosen time when today's daily
 * isn't solved yet. Scheduled with an inexact AlarmManager alarm (no exact-alarm permission),
 * one day at a time; nothing goes online.
 */
object DailyReminder {
    const val CHANNEL_ID = "daily_challenge"
    /** Intent extra: open the daily challenge (set by the notification). */
    const val EXTRA_OPEN_DAILY = "open_daily"
    private const val NOTIFICATION_ID = 1

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Daily challenge", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "A reminder when today's daily challenge isn't solved yet"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** True when the app may post notifications (always below Android 13). */
    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, DailyReminderReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** (Re)schedules the next reminder from the settings, or cancels it when it's turned off. */
    fun schedule(context: Context) {
        val app = context.applicationContext as SudokuApp
        val settings = app.store.settings.value
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = alarmIntent(context)
        alarms.cancel(pending)
        if (!settings.dailyReminder) return
        val at = Reminder.next(LocalDateTime.now(), settings.reminderMinute)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    /** Posts today's reminder unless the daily is already solved or reminders are off. */
    fun show(context: Context) {
        val app = context.applicationContext as SudokuApp
        val store = app.store
        if (!store.settings.value.dailyReminder || !canNotify(context)) return
        val today = LocalDate.now()
        val text = Reminder.message(today, store.dailyPick(today), store.dailySolved(today), store.dailyStreak(today)) ?: return
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_DAILY, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_daily)
            .setContentTitle("Your daily challenge is ready")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the post.
        }
    }
}

/** The reminder alarm: shows today's reminder and schedules tomorrow's. Not exported. */
class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        DailyReminder.show(context)
        DailyReminder.schedule(context)
    }
}

/** Alarms don't survive a reboot, an app update or a clock change: schedule again. */
class ReminderRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> DailyReminder.schedule(context)
        }
    }
}
