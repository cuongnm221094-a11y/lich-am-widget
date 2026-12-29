package vn.licham.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar
import java.util.concurrent.Executors

/**
 * Điều phối đồng bộ cả 3 kênh hiển thị màn hình khóa + màn hình chính:
 * 1) 5 AppWidget (2x1, 4x1, 4x2, 4x3, WidgetLock — đều hỗ trợ home_screen|keyguard)
 * 2) Thẻ thông báo màn hình khóa (LockNotification)
 * 3) Hình nền màn hình khóa tự cập nhật (LockWallpaper)
 */
object LockSync {

    private val executor = Executors.newSingleThreadExecutor()

    fun syncAll(
        ctx: Context,
        includeWallpaper: Boolean = true,
        forceWallpaper: Boolean = false,
        onDone: ((Boolean) -> Unit)? = null
    ) {
        val appCtx = ctx.applicationContext
        executor.execute {
            Renderer.updateAll(appCtx)
            LockNotification.sync(appCtx)
            val wpUpdated = if (includeWallpaper) {
                LockWallpaper.applyNow(appCtx, force = forceWallpaper)
            } else {
                false
            }
            onDone?.invoke(wpUpdated)
        }
    }

    fun fetchWeatherAndSyncAll(ctx: Context, force: Boolean, onDone: (() -> Unit)? = null) {
        fetchWeatherAndSyncAllResult(ctx, force) { onDone?.invoke() }
    }

    fun fetchWeatherAndSyncAllResult(ctx: Context, force: Boolean, onDone: ((Boolean) -> Unit)? = null) {
        val appCtx = ctx.applicationContext
        executor.execute {
            val ok = Weather.fetch(appCtx, force)
            Renderer.updateAll(appCtx)
            LockNotification.sync(appCtx)
            LockWallpaper.applyNow(appCtx, force = false)
            onDone?.invoke(ok)
        }
    }

    private fun midnightPendingIntent(ctx: Context): PendingIntent {
        val intent = Intent(ctx, DailyTickReceiver::class.java)
        return PendingIntent.getBroadcast(
            ctx,
            7201,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Đặt lịch làm mới hằng ngày lúc 00:02 khi người dùng bật Thẻ thông báo khóa
     * hoặc Tự động cập nhật hình nền khóa.
     */
    fun scheduleMidnightTick(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = midnightPendingIntent(ctx)
        am.cancel(pi)

        if (!LockNotification.isEnabled(ctx) && !LockWallpaper.isAutoEnabled(ctx)) {
            return
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 2)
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
}

/**
 * Widget Providers (2x1, 4x1, 4x2, 4x3 và WidgetLock) dùng single-thread executor nội bộ
 * và chỉ chấp nhận system broadcast hợp lệ (có cooldown trong Weather.fetch).
 */
open class BaseWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Renderer.updateAll(context)
        asyncFetchAndRender(context, force = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                val pending = goAsync()
                LockSync.fetchWeatherAndSyncAll(context, force = false) {
                    pending.finish()
                }
            }
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pending = goAsync()
                LockSync.syncAll(context, includeWallpaper = true, forceWallpaper = false) {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        fun asyncFetchAndRender(ctx: Context, force: Boolean, onDone: (() -> Unit)? = null) {
            LockSync.fetchWeatherAndSyncAll(ctx, force, onDone)
        }
    }
}

class Widget2x1 : BaseWidget()
class Widget4x1 : BaseWidget()
class Widget4x2 : BaseWidget()
class Widget4x3 : BaseWidget()
class WidgetLock : BaseWidget()

/**
 * Receiver nội bộ (exported=false) cho nút "Cập nhật" từ app hoặc thẻ thông báo màn hình khóa.
 */
class InternalRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        LockSync.fetchWeatherAndSyncAll(context, force = true) {
            pending.finish()
        }
    }
}

/**
 * Receiver nội bộ (exported=false) chạy lúc đầu ngày (00:02) để cập nhật đồng bộ
 * Widget, Thẻ thông báo màn hình khóa và Ảnh nền màn hình khóa.
 */
class DailyTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        LockSync.fetchWeatherAndSyncAll(context, force = false) {
            pending.finish()
        }
    }
}
