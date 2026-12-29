package vn.licham.widget

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.LocalDate
import java.util.Calendar

/**
 * Hệ thống nhắc lịch Mùng 1, Rằm, Lễ lớn Việt Nam và Ngày giỗ/Sự kiện cá nhân.
 */
object Reminders {

    private const val CHANNEL_ID = "licham_reminder_channel"
    private const val NOTIF_ID = 7001

    private fun alarmPendingIntent(ctx: Context): PendingIntent {
        val intent = Intent(ctx, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            ctx,
            7001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(ctx: Context) {
        val prefs = Prefs.get(ctx)
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = alarmPendingIntent(ctx)
        am.cancel(pi)

        if (!prefs.getBoolean("rem_on", true)) return

        val hour = prefs.getInt("rem_hour", 7).coerceIn(0, 23)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pi
        )
    }

    fun composeLines(ctx: Context, today: LocalDate): List<String> {
        val prefs = Prefs.get(ctx)
        val lines = mutableListOf<String>()

        val todayNotices = Events.noticesForDate(ctx, today)
        for (n in todayNotices) {
            lines.add("Hôm nay: $n")
        }

        if (prefs.getBoolean("rem_before", true)) {
            val tomorrow = today.plusDays(1)
            val tmrNotices = Events.noticesForDate(ctx, tomorrow)
            for (n in tmrNotices) {
                lines.add("Ngày mai: $n")
            }
        }

        return lines
    }

    fun notifyNow(ctx: Context, isTest: Boolean) {
        val prefs = Prefs.get(ctx)
        if (!isTest && !prefs.getBoolean("rem_on", true)) return

        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val today = LocalDate.now()
        val lines = composeLines(ctx, today).ifEmpty {
            if (!isTest) return
            val lunar = Lunar.solarToLunar(today)
            listOf("✅ Thông báo hoạt động tốt! Hôm nay là ${lunar.fullText()} ÂL, chưa có mùng 1, rằm hay sự kiện.")
        }

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Nhắc lịch Âm & Sự kiện",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        nm.createNotificationChannel(channel)

        val openIntent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            ctx,
            7002,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = Notification.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle("Lịch Âm • Nhắc lịch")
            .setContentText(lines.first())
            .setStyle(Notification.BigTextStyle().bigText(lines.joinToString("\n")))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()

        nm.notify(NOTIF_ID, notif)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.notifyNow(context, isTest = false)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Reminders.schedule(context)
            LockSync.scheduleMidnightTick(context)
            val pending = goAsync()
            LockSync.syncAll(context, includeWallpaper = true, forceWallpaper = false) {
                pending.finish()
            }
        }
    }
}
