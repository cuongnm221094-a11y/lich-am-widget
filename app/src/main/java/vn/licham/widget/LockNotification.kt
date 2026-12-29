package vn.licham.widget

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate

/**
 * Phương án 2: Thẻ Widget Lịch Âm & Thời tiết cố định ngoài màn hình khóa
 * sử dụng Notification.DecoratedCustomViewStyle + VISIBILITY_PUBLIC (tương thích mọi máy Android 12+).
 * - Kênh thông báo dùng IMPORTANCE_DEFAULT nhưng tắt hoàn toàn âm thanh/rung/đèn để hiển thị rõ trên
 *   màn hình khóa (không bị ẩn bởi tùy chọn "Ẩn thông báo im lặng") mà không gây làm phiền.
 */
object LockNotification {

    const val CHANNEL_ID = "licham_lock_card_v1"
    private const val NOTIF_ID = 7100

    fun isEnabled(ctx: Context): Boolean =
        Prefs.get(ctx).getBoolean("lock_notif_on", false)

    fun hasPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ensureChannel(ctx: Context): NotificationManager? {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return null
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Thẻ Lịch Âm màn hình khóa",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Hiển thị thẻ Lịch Âm, Can Chi, Thời tiết & AQI ngoài màn hình khóa (không chuông/rung)"
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(ch)
        return nm
    }

    fun cancel(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(NOTIF_ID)
    }

    fun sync(ctx: Context): Boolean {
        if (!isEnabled(ctx)) {
            cancel(ctx)
            return false
        }
        if (!hasPermission(ctx)) return false

        val nm = ensureChannel(ctx) ?: return false
        val prefs = Prefs.get(ctx)
        val today = LocalDate.now()
        val info = Lunar.summarize(today)
        val snap = Renderer.readWeatherSnapshot(ctx, today)
        val hidePersonal = prefs.getBoolean("lock_hide_events", false)
        val notices = Events.noticesForDate(ctx, today, includeCustom = !hidePersonal)

        val term = info.solarTerm?.let { " • $it" } ?: ""
        val lunarLine = "🌙 ${info.lunar.shortText()} ÂL • ${info.canChiYear}$term"
        val solarShort = "${Lunar.dayOfWeekShort(today)}, ${today.dayOfMonth}/${today.monthValue} • ${info.canChiDay}"
        val solarFull = "${Lunar.dayOfWeekVi(today)}, ${today.dayOfMonth}/${today.monthValue}/${today.year} • ${info.canChiDay}"
        val aqiOneLine = snap.aqiFull.substringBefore('\n')

        val compact = RemoteViews(ctx.packageName, R.layout.notif_lock_compact).apply {
            setTextViewText(R.id.n_lunar, lunarLine)
            setTextViewText(R.id.n_sub, "$solarShort • ${snap.aqiShort}")
            setTextViewText(R.id.n_temp, snap.tempText)
        }

        val expanded = RemoteViews(ctx.packageName, R.layout.notif_lock_expanded).apply {
            setTextViewText(R.id.n_lunar, lunarLine)
            setTextViewText(R.id.n_solar, solarFull)
            setTextViewText(R.id.n_temp, snap.tempText)
            setTextViewText(R.id.n_place, "📍 ${snap.place}")
            setTextViewText(R.id.n_weather, snap.extraText)
            setTextViewText(R.id.n_aqi, aqiOneLine)
            if (notices.isNotEmpty()) {
                setViewVisibility(R.id.n_event, View.VISIBLE)
                setTextViewText(R.id.n_event, notices.take(2).joinToString(" • "))
            } else {
                setViewVisibility(R.id.n_event, View.GONE)
            }
        }

        val openIntent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            ctx,
            7101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val refreshIntent = Intent(ctx, InternalRefreshReceiver::class.java)
        val refreshPi = PendingIntent.getBroadcast(
            ctx,
            7102,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val refreshAction = Notification.Action.Builder(
            Icon.createWithResource(ctx, android.R.drawable.ic_popup_sync),
            "Cập nhật",
            refreshPi
        ).build()

        val notif = Notification.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
            .setContentTitle("$lunarLine • ${snap.tempText}")
            .setContentText("$solarFull • ${snap.aqiShort}")
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(compact)
            .setCustomBigContentView(expanded)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_STATUS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(contentPi)
            .addAction(refreshAction)
            .build()

        nm.notify(NOTIF_ID, notif)
        return true
    }
}
