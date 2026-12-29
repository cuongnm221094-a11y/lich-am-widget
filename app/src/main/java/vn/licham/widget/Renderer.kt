package vn.licham.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.BatteryManager
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Dựng RemoteViews cho 4 Widget màn hình chính (2x1, 4x1, 4x2, 4x3)
 * và Widget gọn chuyên cho Màn hình khóa (WidgetLock).
 */
object Renderer {

    data class Style(
        val bg1: Int,
        val bg2: Int,
        val text: Int,
        val accent: Int,
        val border: Int,
        val opacity: Int,
        val radiusDp: Int,
        val scalePct: Int,
        val h24: Boolean,
        val showLunar: Boolean,
        val showBatt: Boolean,
        val showForecast: Boolean,
        val showAqi: Boolean
    )

    data class Target(val cls: Class<*>, val layoutRes: Int, val kind: String)

    data class ForecastDay(
        val label: String,
        val icon: String,
        val tempRange: String,
        val rainPct: String
    )

    data class WeatherSnapshot(
        val place: String,
        val tempText: String,
        val extraText: String,
        val aqiShort: String,
        val aqiFull: String,
        val forecast: List<ForecastDay>
    )

    val TARGETS = listOf(
        Target(Widget2x1::class.java, R.layout.widget_2x1, "2x1"),
        Target(Widget4x1::class.java, R.layout.widget_4x1, "4x1"),
        Target(Widget4x2::class.java, R.layout.widget_4x2, "4x2"),
        Target(Widget4x3::class.java, R.layout.widget_4x3, "4x3")
    )

    val LOCK_TARGET = Target(WidgetLock::class.java, R.layout.widget_lock, "lock")

    val ALL_TARGETS = TARGETS + LOCK_TARGET

    fun parseColorSafe(raw: String?, fallback: Int): Int = try {
        Color.parseColor(Prefs.sanitizeHexColor(raw, "#0F172A"))
    } catch (_: Exception) {
        fallback
    }

    fun styleFrom(prefs: SharedPreferences): Style = Style(
        bg1 = parseColorSafe(prefs.getString("bg1", "#0F172A"), Color.parseColor("#0F172A")),
        bg2 = parseColorSafe(prefs.getString("bg2", "#1E293B"), Color.parseColor("#1E293B")),
        text = parseColorSafe(prefs.getString("txt_col", "#F8FAFC"), Color.parseColor("#F8FAFC")),
        accent = parseColorSafe(prefs.getString("acc_col", "#FBBF24"), Color.parseColor("#FBBF24")),
        border = parseColorSafe(prefs.getString("brd_col", "#64748B"), Color.parseColor("#64748B")),
        opacity = prefs.getInt("opacity", 86).coerceIn(15, 100),
        radiusDp = prefs.getInt("radius", 18).coerceIn(0, 32),
        scalePct = prefs.getInt("scale", 100).coerceIn(80, 125),
        h24 = prefs.getBoolean("h24", true),
        showLunar = prefs.getBoolean("show_lunar", true),
        showBatt = prefs.getBoolean("show_batt", true),
        showForecast = prefs.getBoolean("show_forecast", true),
        showAqi = prefs.getBoolean("show_aqi", true)
    )

    fun withAlpha(color: Int, pct: Int): Int {
        val a = (pct.coerceIn(0, 100) * 255) / 100
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun makeBackground(w: Int, h: Int, style: Style, density: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = style.radiusDp * density
        val rect = RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                withAlpha(style.bg1, style.opacity),
                withAlpha(style.bg2, style.opacity),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRoundRect(rect, r, r, fill)

        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = 1.4f * density
            color = withAlpha(style.border, 42)
        }
        c.drawRoundRect(rect, r, r, stroke)
        return bmp
    }

    private fun bgDimensions(kind: String): Pair<Int, Int> = when (kind) {
        "2x1" -> 320 to 150
        "4x1", "lock" -> 640 to 150
        "4x2" -> 640 to 320
        else -> 640 to 480
    }

    fun readWeatherSnapshot(ctx: Context, today: LocalDate = LocalDate.now()): WeatherSnapshot {
        val prefs = Prefs.get(ctx)
        val place = Prefs.place(ctx)
        val wjson = prefs.getString("wjson", null)
        val ajson = prefs.getString("ajson", null)

        var tempTxt = "☀️ --°"
        var extraTxt = "Chạm để cập nhật thời tiết"
        val forecastList = mutableListOf<ForecastDay>()

        if (wjson != null) {
            try {
                val wObj = JSONObject(wjson)
                val cur = wObj.getJSONObject("current")
                val code = cur.optInt("weather_code", 0)
                val temp = cur.optDouble("temperature_2m", Double.NaN)
                val hum = cur.optInt("relative_humidity_2m", -1)
                val wind = cur.optDouble("wind_speed_10m", Double.NaN)
                tempTxt = if (!temp.isNaN()) "${Weather.icon(code)} ${temp.roundToInt()}°" else "☀️ --°"
                val parts = mutableListOf(Weather.desc(code))
                if (hum >= 0) parts.add("Ẩm $hum%")
                if (!wind.isNaN()) parts.add("Gió ${wind.roundToInt()} km/h")
                extraTxt = parts.joinToString(" • ")

                val daily = wObj.optJSONObject("daily")
                val codes = daily?.optJSONArray("weather_code")
                val maxArr = daily?.optJSONArray("temperature_2m_max")
                val minArr = daily?.optJSONArray("temperature_2m_min")
                val popArr = daily?.optJSONArray("precipitation_probability_max")
                if (codes != null && maxArr != null && minArr != null) {
                    for (i in 0..2) {
                        if (i >= codes.length()) break
                        val d = today.plusDays(i.toLong())
                        val label = when (i) {
                            0 -> "H.NAY"
                            1 -> "NGÀY MAI"
                            else -> Lunar.dayOfWeekShort(d) + " ${d.dayOfMonth}/${d.monthValue}"
                        }
                        val fcCode = codes.optInt(i, 0)
                        val tMax = maxArr.optDouble(i, Double.NaN)
                        val tMin = minArr.optDouble(i, Double.NaN)
                        val pop = popArr?.optInt(i, -1) ?: -1
                        val tStr = if (!tMin.isNaN() && !tMax.isNaN()) "${tMin.roundToInt()}°/${tMax.roundToInt()}°" else "--°/--°"
                        forecastList.add(
                            ForecastDay(
                                label = label,
                                icon = Weather.icon(fcCode),
                                tempRange = tStr,
                                rainPct = if (pop >= 0) "💧 $pop%" else ""
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                extraTxt = "Lỗi dữ liệu thời tiết"
            }
        }

        return WeatherSnapshot(
            place = place,
            tempText = tempTxt,
            extraText = extraTxt,
            aqiShort = formatShortAqi(ajson),
            aqiFull = formatFullAqi(ajson),
            forecast = forecastList
        )
    }

    fun build(ctx: Context, layoutRes: Int, kind: String): RemoteViews {
        val prefs = Prefs.get(ctx)
        val style = styleFrom(prefs)
        val density = ctx.resources.displayMetrics.density
        val scale = style.scalePct / 100f
        val rv = RemoteViews(ctx.packageName, layoutRes)

        val today = LocalDate.now()
        val info = Lunar.summarize(today)
        val snap = readWeatherSnapshot(ctx, today)

        // 1. Nền động bo góc & gradient
        val (bw, bh) = bgDimensions(kind)
        rv.setImageViewBitmap(R.id.w_bg, makeBackground(bw, bh, style, density))

        // Riêng WidgetLock chuyên gọn cho màn hình khóa (không lặp đồng hồ hệ thống)
        if (kind == "lock") {
            val reqBase = kind.hashCode() and 0x0FFF
            rv.setOnClickPendingIntent(R.id.w_root, Links.pending(ctx, "app", reqBase + 1))
            rv.setOnClickPendingIntent(R.id.clock_area, Links.pending(ctx, "app", reqBase + 2))
            rv.setOnClickPendingIntent(R.id.weather_area, Links.pending(ctx, "weather", reqBase + 3))

            val hidePersonal = prefs.getBoolean("lock_hide_events", false)
            val notices = Events.noticesForDate(ctx, today, includeCustom = !hidePersonal)
            val term = info.solarTerm?.let { " • $it" } ?: ""

            rv.setTextViewText(R.id.w_lunar, "🌙 ${info.lunar.shortText()} ÂL • ${info.canChiYear}$term")
            rv.setTextColor(R.id.w_lunar, style.accent)
            rv.setTextViewText(
                R.id.w_solar,
                "${Lunar.dayOfWeekVi(today)}, ${today.dayOfMonth}/${today.monthValue}/${today.year} • ${info.canChiDay}"
            )
            rv.setTextColor(R.id.w_solar, withAlpha(style.text, 92))
            val subLine = if (notices.isNotEmpty()) notices.first() else "📍 ${snap.place} • ${snap.extraText}"
            rv.setTextViewText(R.id.w_extra, subLine)
            rv.setTextColor(R.id.w_extra, withAlpha(style.text, 78))

            rv.setTextViewText(R.id.w_temp, snap.tempText)
            rv.setTextColor(R.id.w_temp, style.text)
            rv.setTextViewText(R.id.w_aqi, snap.aqiShort)
            rv.setTextColor(R.id.w_aqi, withAlpha(style.text, 82))
            rv.setViewVisibility(R.id.w_aqi, if (style.showAqi) View.VISIBLE else View.GONE)
            return rv
        }

        // 2. Hiệu ứng thời tiết động trên ViewFlipper (cho 4 widget màn hình chính)
        val fxKind = Fx.resolveKind(prefs)
        val fxAlpha = prefs.getInt("fx_alpha", 55)
        rv.setViewVisibility(R.id.fx_rain, View.GONE)
        rv.setViewVisibility(R.id.fx_snow, View.GONE)
        rv.setViewVisibility(R.id.fx_glow, View.GONE)
        if (fxKind != "none") {
            val (fA, fB) = Fx.renderFrames(fxKind, bw / 2, bh / 2, style.radiusDp * density * 0.5f, fxAlpha)
            when (fxKind) {
                "rain" -> {
                    rv.setViewVisibility(R.id.fx_rain, View.VISIBLE)
                    rv.setImageViewBitmap(R.id.fx_rain_a, fA)
                    rv.setImageViewBitmap(R.id.fx_rain_b, fB)
                }
                "snow" -> {
                    rv.setViewVisibility(R.id.fx_snow, View.VISIBLE)
                    rv.setImageViewBitmap(R.id.fx_snow_a, fA)
                    rv.setImageViewBitmap(R.id.fx_snow_b, fB)
                }
                "glow" -> {
                    rv.setViewVisibility(R.id.fx_glow, View.VISIBLE)
                    rv.setImageViewBitmap(R.id.fx_glow_a, fA)
                    rv.setImageViewBitmap(R.id.fx_glow_b, fB)
                }
            }
        }

        // 3. Sự kiện chạm (tất cả FLAG_IMMUTABLE)
        val reqBase = kind.hashCode() and 0x0FFF
        rv.setOnClickPendingIntent(R.id.w_root, Links.pending(ctx, "app", reqBase + 1))
        rv.setOnClickPendingIntent(R.id.clock_area, Links.pending(ctx, "clock", reqBase + 2))
        if (kind != "2x1") {
            rv.setOnClickPendingIntent(R.id.weather_area, Links.pending(ctx, "weather", reqBase + 3))
        }

        // 4. Đồng hồ & Ngày Dương/Âm
        val fmt = if (style.h24) "HH:mm" else "hh:mm"
        rv.setCharSequence(R.id.w_clock, "setFormat24Hour", fmt)
        rv.setCharSequence(R.id.w_clock, "setFormat12Hour", fmt)
        rv.setTextColor(R.id.w_clock, style.text)
        val baseClockSp = when (kind) {
            "2x1" -> 22f
            "4x1" -> 26f
            else -> 32f
        }
        rv.setTextViewTextSize(R.id.w_clock, TypedValue.COMPLEX_UNIT_SP, baseClockSp * scale)

        val solarText = if (kind == "2x1") {
            "${Lunar.dayOfWeekShort(today)}, ${today.dayOfMonth}/${today.monthValue}"
        } else {
            "${Lunar.dayOfWeekVi(today)}, ${today.dayOfMonth}/${today.monthValue}/${today.year}"
        }
        val lunarText = if (kind == "2x1") {
            "${info.lunar.shortText()} ÂL"
        } else {
            val term = info.solarTerm?.let { " • $it" } ?: ""
            "${info.lunar.shortText()} ÂL • ${info.canChiYear}$term"
        }
        rv.setTextViewText(R.id.w_solar, solarText)
        rv.setTextColor(R.id.w_solar, withAlpha(style.text, 90))
        rv.setTextViewText(R.id.w_lunar, lunarText)
        rv.setTextColor(R.id.w_lunar, style.accent)
        rv.setViewVisibility(R.id.w_lunar, if (style.showLunar) View.VISIBLE else View.GONE)

        // 5. Pin & Thời tiết hiện tại
        rv.setTextViewText(R.id.w_temp, snap.tempText)
        rv.setTextColor(R.id.w_temp, style.text)
        if (kind != "2x1") {
            rv.setTextViewText(R.id.w_place, "📍 ${snap.place}")
            rv.setTextColor(R.id.w_place, withAlpha(style.text, 85))
        }

        // 6. Các thành phần riêng của 4x1
        if (kind == "4x1") {
            rv.setTextViewText(R.id.w_aqi, snap.aqiShort)
            rv.setTextColor(R.id.w_aqi, withAlpha(style.text, 80))
            rv.setViewVisibility(R.id.w_aqi, if (style.showAqi) View.VISIBLE else View.GONE)
        }

        // 7. Các thành phần của 4x2 và 4x3
        if (kind == "4x2" || kind == "4x3") {
            rv.setTextViewText(R.id.w_extra, snap.extraText)
            rv.setTextColor(R.id.w_extra, withAlpha(style.text, 75))
            rv.setViewVisibility(R.id.w_batt, if (style.showBatt) View.VISIBLE else View.GONE)
            if (style.showBatt) {
                rv.setTextViewText(R.id.w_batt, readBatteryText(ctx))
                rv.setTextColor(R.id.w_batt, withAlpha(style.text, 85))
            }
            populateWeekBar(rv, today, style)
        }

        // 8. Các thành phần riêng của 4x3 (dự báo 3 ngày + AQI chi tiết)
        if (kind == "4x3") {
            rv.setViewVisibility(R.id.forecast_area, if (style.showForecast) View.VISIBLE else View.GONE)
            if (style.showForecast) {
                populateForecast(rv, snap.forecast, style)
            }
            rv.setViewVisibility(R.id.aqi_area, if (style.showAqi) View.VISIBLE else View.GONE)
            if (style.showAqi) {
                rv.setTextViewText(R.id.w_aqi, snap.aqiFull)
                rv.setTextColor(R.id.w_aqi, withAlpha(style.text, 88))
            }
        }

        return rv
    }

    private fun readBatteryText(ctx: Context): String {
        val intent = ctx.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        if (level < 0 || scale <= 0) return "🔋 --%"
        val pct = (level * 100) / scale
        return if (tempTenths > 0) "🔋 $pct% • ${tempTenths / 10}°C" else "🔋 $pct%"
    }

    private val WEEK_BOX_IDS = intArrayOf(R.id.d0, R.id.d1, R.id.d2, R.id.d3, R.id.d4, R.id.d5, R.id.d6)
    private val WEEK_W_IDS = intArrayOf(R.id.d0_w, R.id.d1_w, R.id.d2_w, R.id.d3_w, R.id.d4_w, R.id.d5_w, R.id.d6_w)
    private val WEEK_D_IDS = intArrayOf(R.id.d0_d, R.id.d1_d, R.id.d2_d, R.id.d3_d, R.id.d4_d, R.id.d5_d, R.id.d6_d)
    private val WEEK_L_IDS = intArrayOf(R.id.d0_l, R.id.d1_l, R.id.d2_l, R.id.d3_l, R.id.d4_l, R.id.d5_l, R.id.d6_l)

    private val FC_L_IDS = intArrayOf(R.id.f0_l, R.id.f1_l, R.id.f2_l)
    private val FC_I_IDS = intArrayOf(R.id.f0_i, R.id.f1_i, R.id.f2_i)
    private val FC_T_IDS = intArrayOf(R.id.f0_t, R.id.f1_t, R.id.f2_t)
    private val FC_P_IDS = intArrayOf(R.id.f0_p, R.id.f1_p, R.id.f2_p)

    private fun populateWeekBar(rv: RemoteViews, today: LocalDate, style: Style) {
        val monday = today.with(DayOfWeek.MONDAY)
        for (i in 0..6) {
            val d = monday.plusDays(i.toLong())
            val l = Lunar.solarToLunar(d)
            val isToday = d == today
            val isSunday = d.dayOfWeek == DayOfWeek.SUNDAY

            rv.setInt(WEEK_BOX_IDS[i], "setBackgroundResource", if (isToday) R.drawable.bg_today else 0)
            rv.setTextViewText(WEEK_W_IDS[i], Lunar.dayOfWeekShort(d))
            rv.setTextColor(WEEK_W_IDS[i], if (isSunday) Color.parseColor("#F87171") else withAlpha(style.text, 65))
            rv.setTextViewText(WEEK_D_IDS[i], d.dayOfMonth.toString())
            rv.setTextColor(WEEK_D_IDS[i], if (isSunday) Color.parseColor("#F87171") else style.text)
            val lStr = if (l.day == 1) "${l.day}/${l.month}" else l.day.toString()
            rv.setTextViewText(WEEK_L_IDS[i], lStr)
            rv.setTextColor(WEEK_L_IDS[i], if (l.day == 1 || l.day == 15) style.accent else withAlpha(style.text, 75))
        }
    }

    private fun populateForecast(rv: RemoteViews, forecast: List<ForecastDay>, style: Style) {
        for (i in 0..2) {
            val item = forecast.getOrNull(i)
            val label = item?.label ?: when (i) {
                0 -> "H.NAY"
                1 -> "NGÀY MAI"
                else -> "NGÀY KIA"
            }
            rv.setTextViewText(FC_L_IDS[i], label)
            rv.setTextColor(FC_L_IDS[i], withAlpha(style.text, 72))
            if (item != null) {
                rv.setTextViewText(FC_I_IDS[i], item.icon)
                rv.setTextViewText(FC_T_IDS[i], item.tempRange)
                rv.setTextColor(FC_T_IDS[i], style.text)
                rv.setTextViewText(FC_P_IDS[i], item.rainPct)
            }
        }
    }

    private fun formatShortAqi(ajson: String?): String {
        if (ajson == null) return "AQI --"
        return try {
            val cur = JSONObject(ajson).getJSONObject("current")
            val aqi = cur.optInt("us_aqi", -1)
            if (aqi < 0) return "AQI --"
            val (dot, level, _) = Weather.aqiInfo(aqi)
            "$dot AQI $aqi • $level"
        } catch (_: Exception) {
            "AQI --"
        }
    }

    private fun formatFullAqi(ajson: String?): String {
        if (ajson == null) return "Chất lượng không khí: chưa có dữ liệu"
        return try {
            val cur = JSONObject(ajson).getJSONObject("current")
            val aqi = cur.optInt("us_aqi", -1)
            val pm25 = cur.optDouble("pm2_5", Double.NaN)
            val pm10 = cur.optDouble("pm10", Double.NaN)
            if (aqi < 0) return "Chất lượng không khí: chưa có dữ liệu"
            val (dot, level, advice) = Weather.aqiInfo(aqi)
            val pmPart = buildString {
                if (!pm25.isNaN()) append(" • PM2.5 ${pm25.roundToInt()}")
                if (!pm10.isNaN()) append(" • PM10 ${pm10.roundToInt()} µg/m³")
            }
            "$dot AQI $aqi ($level)$pmPart\n$advice"
        } catch (_: Exception) {
            "Chất lượng không khí: lỗi dữ liệu"
        }
    }

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        for (t in ALL_TARGETS) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, t.cls))
            if (ids.isNotEmpty()) {
                val rv = build(ctx, t.layoutRes, t.kind)
                for (id in ids) {
                    mgr.updateAppWidget(id, rv)
                }
            }
        }
    }
}
