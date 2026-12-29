package vn.licham.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock

/**
 * Tạo PendingIntent (luôn dùng FLAG_IMMUTABLE) cho các vùng chạm trên Widget.
 * Hỗ trợ người dùng tùy chọn app mở nhanh cho từng vùng (clock, calendar, weather)
 * và tự động fallback sang app mặc định của máy.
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

    /**
     * Trả về danh sách (Tên hiển thị, packageName) các ứng dụng có biểu tượng Launcher
     * để người dùng gán mở nhanh khi chạm vào Widget.
     */
    fun launcherApps(ctx: Context): List<Pair<String, String>> {
        val pm = ctx.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val seen = HashSet<String>()
        val list = mutableListOf<Pair<String, String>>()
        val resolved = try {
            pm.queryIntentActivities(main, 0)
        } catch (_: Exception) {
            emptyList()
        }
        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (seen.add(pkg)) {
                val label = ri.loadLabel(pm)?.toString()?.trim()?.ifEmpty { pkg } ?: pkg
                list.add(label to pkg)
            }
        }
        return list.sortedBy { it.first.lowercase() }
    }

    fun appLabelForPackage(ctx: Context, pkg: String): String {
        if (pkg.isBlank()) return "Tự động (mặc định)"
        val pm = ctx.packageManager
        return try {
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    fun intentFor(ctx: Context, kind: String): Intent {
        val pm = ctx.packageManager
        val customPkg = Prefs.tapPkg(ctx, kind)
        if (customPkg.isNotEmpty()) {
            pm.getLaunchIntentForPackage(customPkg)?.let {
                return it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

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
