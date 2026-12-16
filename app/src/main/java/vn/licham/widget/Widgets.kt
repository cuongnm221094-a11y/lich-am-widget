package vn.licham.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.concurrent.Executors

/**
 * Widget Providers (2x1, 4x1, 4x2, 4x3) sử dụng single-thread executor nội bộ
 * và chỉ chấp nhận các system broadcast hợp lệ (có cooldown trong Weather.fetch).
 */
open class BaseWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Renderer.updateAll(context)
        asyncFetchAndRender(context, force = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_UPDATE,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                Renderer.updateAll(context)
                if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
                    val pending = goAsync()
                    executor.execute {
                        try {
                            Weather.fetch(context.applicationContext, force = false)
                            Renderer.updateAll(context.applicationContext)
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }
        }
    }

    companion object {
        private val executor = Executors.newSingleThreadExecutor()

        fun asyncFetchAndRender(ctx: Context, force: Boolean, onDone: (() -> Unit)? = null) {
            val appCtx = ctx.applicationContext
            executor.execute {
                Weather.fetch(appCtx, force)
                Renderer.updateAll(appCtx)
                onDone?.invoke()
            }
        }
    }
}

class Widget2x1 : BaseWidget()
class Widget4x1 : BaseWidget()
class Widget4x2 : BaseWidget()
class Widget4x3 : BaseWidget()

/**
 * Receiver nội bộ (exported=false) cho phép app tự kích hoạt cập nhật thời tiết an toàn
 * mà không phơi bày custom broadcast cho ứng dụng bên ngoài.
 */
class InternalRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        BaseWidget.asyncFetchAndRender(context, force = true) {
            pending.finish()
        }
    }
}
