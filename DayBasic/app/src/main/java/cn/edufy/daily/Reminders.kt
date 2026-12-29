package cn.edufy.daily

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import cn.edufy.daily.ui.MainActivity
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

data class Reminder(val enabled: Boolean = false, val hour: Int = 20, val minute: Int = 0) {
    val time: LocalTime get() = LocalTime.of(hour, minute)
}

object Reminders {
    private const val TAG = "daily-reminder"
    private const val NOTIFICATION_ID = 17
    private const val LAST_DAY = "lastSentDay"
    private fun prefs(context: Context) = context.getSharedPreferences(TAG, Context.MODE_PRIVATE)
    private fun manager(context: Context) =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun read(context: Context): Reminder = with(prefs(context)) {
        Reminder(getBoolean("enabled", false), getInt("hour", 20), getInt("minute", 0))
    }

    @Synchronized
    fun set(context: Context, reminder: Reminder) {
        require(reminder.hour in 0..23 && reminder.minute in 0..59)
        prefs(context).edit().putBoolean("enabled", reminder.enabled)
            .putInt("hour", reminder.hour).putInt("minute", reminder.minute).apply()
        manager(context).cancel(NOTIFICATION_ID)
        reschedule(context)
    }

    @Synchronized
    internal fun reschedule(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
        ensureScheduled(context)
    }

    // WorkManager 可能受省电策略影响而延迟。每次按当地日期重新算下一次，避免延迟逐日累积。
    @Synchronized
    fun ensureScheduled(context: Context) {
        val rule = read(context)
        if (!rule.enabled) return
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        val due = today.atTime(rule.time).atZone(now.zone)
        val sent = prefs(context).getLong(LAST_DAY, Long.MIN_VALUE) == today.toEpochDay()
        val next = if (due.isAfter(now) && !sent) due
            else today.plusDays(1).atTime(rule.time).atZone(now.zone)
        val day = next.toLocalDate().toEpochDay()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInputData(workDataOf("day" to day))
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .addTag(TAG).build()
        // 同日重复打开首页，保留原任务。次日任务采用新名称，可从当前任务内安排。
        WorkManager.getInstance(context).enqueueUniqueWork("$TAG-$day", ExistingWorkPolicy.KEEP, request)
    }

    @Synchronized
    internal fun notifyIfNeeded(context: Context, day: Long, remaining: Int) {
        val rule = read(context)
        val now = ZonedDateTime.now()
        if (!rule.enabled || remaining == 0 || now.toLocalDate().toEpochDay() != day ||
            now.toLocalTime() < rule.time || prefs(context).getLong(LAST_DAY, Long.MIN_VALUE) == day) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) return

        val notifications = manager(context)
        if (!notifications.areNotificationsEnabled()) return
        val channel = NotificationChannel(TAG, "每天打卡提醒", NotificationManager.IMPORTANCE_DEFAULT)
        notifications.createNotificationChannel(channel)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val message = NotificationCompat.Builder(context, TAG)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("今天还有 ${remaining} 项习惯待打卡")
            .setContentText("点开朝夕打卡，记下今天的进度。")
            .setContentIntent(open).setAutoCancel(true).build()
        try {
            notifications.notify(NOTIFICATION_ID, message)
            prefs(context).edit().putLong(LAST_DAY, day).apply()
        } catch (_: SecurityException) {
            // 检查后权限也可能被撤回，首页仍然显示未完成数。
        }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val rule = Reminders.read(context)
        if (!rule.enabled) return Result.success()
        val now = ZonedDateTime.now()
        val today = now.toLocalDate().toEpochDay()
        if (inputData.getLong("day", -1L) == today) {
            if (now.toLocalTime() < rule.time) return Result.retry()
            val count = try {
                DailyDatabase.get(context).dao().remaining(today)
            } catch (_: SQLiteException) {
                if (runAttemptCount < 2) return Result.retry()
                0
            }
            Reminders.notifyIfNeeded(context, today, count)
        }
        // 如果系统将任务推迟到次日，跳过昨天的通知。
        Reminders.ensureScheduled(context)
        return Result.success()
    }
}

class ClockChangedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in setOf(Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_BOOT_COMPLETED)) {
            Reminders.reschedule(context)
        }
    }
}
