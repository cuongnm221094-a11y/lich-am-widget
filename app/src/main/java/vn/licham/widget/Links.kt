package vn.licham.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock

/**
 * Tạo PendingIntent (luôn dùng FLAG_IMMUTABLE) cho các vùng chạm trên Widget.
 */
object Links {

    private val CLOCK_PKGS = listOf(
        "com.sec.android.app.clockpackage",
        "com.google.android.deskclock",
        "com.android.deskclock"
    )

    private val WEATHER_PKGS = listOf(
        "com.sec.android.daemonapp",
        "com.google.android.apps.weather",
        "com.miui.weather2",
        "com.coloros.weather2",
        "com.oplus.weather"
    )

    private fun canResolve(pm: PackageManager, intent: Intent): Boolean =
        pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null

    private fun firstInstalled(pm: PackageManager, pkgs: List<String>): Intent? {
        for (p in pkgs) {
            val i = pm.getLaunchIntentForPackage(p)
            if (i != null) return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return null
    }

    fun intentFor(ctx: Context, kind: String): Intent {
        val pm = ctx.packageManager
        return when (kind) {
            "clock" -> {
                val showAlarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (canResolve(pm, showAlarms)) showAlarms
                else firstInstalled(pm, CLOCK_PKGS)
                    ?: Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            "weather" -> {
                val catWeather = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_APP_WEATHER)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                when {
                    canResolve(pm, catWeather) -> catWeather
                    firstInstalled(pm, WEATHER_PKGS) != null -> firstInstalled(pm, WEATHER_PKGS)!!
                    else -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=th%E1%BB%9Di+ti%E1%BA%BFt"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            else -> {
                // Mở trực tiếp ứng dụng Lịch Âm
                Intent(ctx, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            }
        }
    }

    fun pending(ctx: Context, kind: String, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            ctx,
            requestCode,
            intentFor(ctx, kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
