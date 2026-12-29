package vn.licham.widget

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import android.view.WindowManager
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Phương án 3: Vẽ khung Widget Lịch Âm, Thời tiết & AQI trực tiếp lên hình nền màn hình khóa
 * qua WallpaperManager.FLAG_LOCK (hoạt động trên mọi máy Android 12+, không cần quyền đọc bộ nhớ).
 */
object LockWallpaper {

    data class BgPreset(val name: String, val top: Int, val mid: Int, val bottom: Int, val glow: Int)

    val BG_PRESETS = listOf(
        BgPreset("Đêm Xanh", Color.parseColor("#020617"), Color.parseColor("#0F172A"), Color.parseColor("#1E3A8A"), Color.parseColor("#38BDF8")),
        BgPreset("Đen OLED", Color.parseColor("#000000"), Color.parseColor("#090D16"), Color.parseColor("#111827"), Color.parseColor("#6366F1")),
        BgPreset("Hoàng Hôn", Color.parseColor("#1E1B4B"), Color.parseColor("#581C87"), Color.parseColor("#9D174D"), Color.parseColor("#F472B6")),
        BgPreset("Rừng Đêm", Color.parseColor("#022C22"), Color.parseColor("#064E3B"), Color.parseColor("#0F172A"), Color.parseColor("#34D399")),
        BgPreset("Trăng Thu", Color.parseColor("#172554"), Color.parseColor("#1E293B"), Color.parseColor("#334155"), Color.parseColor("#FBBF24"))
    )

    private const val PHOTO_FILE = "lock_bg.jpg"

    fun customPhotoFile(ctx: Context): File = File(ctx.applicationContext.filesDir, PHOTO_FILE)

    fun hasCustomPhoto(ctx: Context): Boolean = customPhotoFile(ctx).exists()

    fun clearCustomPhoto(ctx: Context) {
        val f = customPhotoFile(ctx)
        if (f.exists()) f.delete()
        Prefs.get(ctx).edit().remove("lock_wp_fp").apply()
    }

    /**
     * Sao chép và thu gọn ảnh người dùng chọn qua System Picker vào bộ nhớ riêng của app.
     * Dùng ImageDecoder (Android 9+) nên tự xoay đúng EXIF và không cần quyền đọc bộ nhớ.
     */
    fun importUserPhoto(ctx: Context, uri: Uri): Boolean {
        return try {
            val source = ImageDecoder.createSource(ctx.contentResolver, uri)
            val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val sw = info.size.width.coerceAtLeast(1)
                val sh = info.size.height.coerceAtLeast(1)
                val maxSide = 1600f
                val scale = min(1f, maxSide / max(sw, sh).toFloat())
                decoder.setTargetSize(
                    (sw * scale).roundToInt().coerceAtLeast(1),
                    (sh * scale).roundToInt().coerceAtLeast(1)
                )
            }
            val dest = customPhotoFile(ctx)
            FileOutputStream(dest).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            bmp.recycle()
            Prefs.get(ctx).edit().remove("lock_wp_fp").apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isAutoEnabled(ctx: Context): Boolean =
        Prefs.get(ctx).getBoolean("lock_wp_auto", false)

    fun screenSize(ctx: Context): Pair<Int, Int> {
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val bounds = wm?.currentWindowMetrics?.bounds
        val rawW = bounds?.width()?.takeIf { it > 0 } ?: 1080
        val rawH = bounds?.height()?.takeIf { it > 0 } ?: 2400
        val maxDim = max(rawW, rawH)
        return if (maxDim > 2400) {
            val s = 2400f / maxDim.toFloat()
            (rawW * s).roundToInt() to (rawH * s).roundToInt()
        } else {
            rawW to rawH
        }
    }

    fun buildFingerprint(ctx: Context, today: LocalDate = LocalDate.now()): String {
        val p = Prefs.get(ctx)
        val hidePersonal = p.getBoolean("lock_hide_events", false)
        val notices = Events.noticesForDate(ctx, today, includeCustom = !hidePersonal)
        val photoTs = customPhotoFile(ctx).takeIf { it.exists() }?.lastModified() ?: 0L
        return listOf(
            today.toString(),
            Prefs.place(ctx),
            (p.getString("wjson", "") ?: "").hashCode(),
            (p.getString("ajson", "") ?: "").hashCode(),
            p.getInt("lock_wp_bg", 0),
            p.getInt("lock_wp_y", 62),
            p.getInt("lock_wp_alpha", 74),
            p.getBoolean("lock_wp_forecast", true),
            p.getBoolean("lock_wp_aqi", true),
            hidePersonal,
            notices.joinToString("|").hashCode(),
            photoTs
        ).joinToString(":")
    }

    fun applyNow(ctx: Context, force: Boolean): Boolean {
        val prefs = Prefs.get(ctx)
        if (!force && !isAutoEnabled(ctx)) return false

        val fp = buildFingerprint(ctx)
        if (!force && prefs.getString("lock_wp_fp", null) == fp) {
            return false
        }

        val (w, h) = screenSize(ctx)
        val bmp = renderBitmap(ctx, w, h, drawMockClock = false)
        return try {
            val wm = WallpaperManager.getInstance(ctx)
            wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_LOCK)
            prefs.edit().putString("lock_wp_fp", fp).apply()
            true
        } catch (_: Exception) {
            false
        } finally {
            bmp.recycle()
        }
    }

    fun renderBitmap(ctx: Context, width: Int, height: Int, drawMockClock: Boolean): Bitmap {
        val w = width.coerceAtLeast(240)
        val h = height.coerceAtLeast(420)
        val prefs = Prefs.get(ctx)
        val bgIdx = prefs.getInt("lock_wp_bg", 0).coerceIn(0, BG_PRESETS.lastIndex)
        val yPct = prefs.getInt("lock_wp_y", 62).coerceIn(25, 82)
        val alphaPct = prefs.getInt("lock_wp_alpha", 74).coerceIn(25, 95)
        val showForecast = prefs.getBoolean("lock_wp_forecast", true)
        val showAqi = prefs.getBoolean("lock_wp_aqi", true)
        val hidePersonal = prefs.getBoolean("lock_hide_events", false)
        val preset = BG_PRESETS[bgIdx]

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Nền: ảnh người dùng chọn (center-crop) hoặc gradient mẫu
        val photoDrawn = drawCustomPhoto(ctx, canvas, w, h)
        if (!photoDrawn) {
            paint.shader = LinearGradient(
                0f, 0f, w * 0.2f, h.toFloat(),
                intArrayOf(preset.top, preset.mid, preset.bottom),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = RadialGradient(
                w * 0.8f, h * 0.22f, w * 0.85f,
                intArrayOf(Renderer.withAlpha(preset.glow, 28), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null
        }

        val u = w / 1080f // đơn vị chuẩn theo bề rộng 1080px

        // 2. Đồng hồ mô phỏng (chỉ vẽ trong màn hình xem trước của app)
        if (drawMockClock) {
            val mockClock = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 255, 255, 255)
                textAlign = Paint.Align.CENTER
                textSize = 165f * u
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("09:41", w * 0.5f, h * 0.19f, mockClock)

            val mockHint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(150, 226, 232, 240)
                textAlign = Paint.Align.CENTER
                textSize = 32f * u
            }
            canvas.drawText("(Vị trí đồng hồ hệ thống)", w * 0.5f, h * 0.228f, mockHint)

            // Vòng vân tay mô phỏng ở đáy
            val fpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f * u
                color = Color.argb(110, 255, 255, 255)
            }
            canvas.drawCircle(w * 0.5f, h * 0.89f, 44f * u, fpPaint)
        }

        // 3. Dữ liệu Lịch Âm + Thời tiết + AQI
        val today = LocalDate.now()
        val info = Lunar.summarize(today)
        val snap = Renderer.readWeatherSnapshot(ctx, today)
        val notices = Events.noticesForDate(ctx, today, includeCustom = !hidePersonal)

        val pad = 34f * u
        val marginX = 64f * u
        val cardW = w - marginX * 2f
        val innerW = cardW - pad * 2f

        val hasNotice = notices.isNotEmpty()
        val hasForecast = showForecast && snap.forecast.isNotEmpty()
        val headerH = (if (hasNotice) 196f else 156f) * u
        val forecastH = if (hasForecast) 142f * u else 0f
        val aqiH = if (showAqi) 96f * u else 0f
        val gap = 18f * u
        var cardH = pad * 2f + headerH
        if (hasForecast) cardH += gap + forecastH
        if (showAqi) cardH += gap + aqiH

        val minTop = h * 0.10f
        val maxTop = (h - cardH - h * 0.08f).coerceAtLeast(minTop)
        val cardTop = (h * (yPct / 100f) - cardH * 0.5f).coerceIn(minTop, maxTop)
        val cardRect = RectF(marginX, cardTop, marginX + cardW, cardTop + cardH)
        val radius = 40f * u

        // 4. Vẽ nền thẻ kính mờ
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.right, cardRect.bottom,
                Renderer.withAlpha(Color.parseColor("#0F172A"), alphaPct),
                Renderer.withAlpha(Color.parseColor("#1E293B"), (alphaPct - 6).coerceAtLeast(20)),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, radius, radius, cardBg)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f * u
            color = Color.argb(95, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, radius, radius, borderPaint)

        // 5. Header: Ngày Âm + Dương + Can Chi + Nhiệt độ
        val leftX = cardRect.left + pad
        val rightX = cardRect.right - pad
        var y = cardRect.top + pad

        val lunarPaint = textPaint(44f * u, Color.parseColor("#FBBF24"), bold = true)
        val solarPaint = textPaint(33f * u, Color.parseColor("#F8FAFC"), bold = false)
        val subPaint = textPaint(28f * u, Color.parseColor("#CBD5E1"), bold = false)
        val eventPaint = textPaint(29f * u, Color.parseColor("#34D399"), bold = true)
        val tempPaint = textPaint(68f * u, Color.WHITE, bold = true).apply { textAlign = Paint.Align.RIGHT }
        val placePaint = textPaint(29f * u, Color.parseColor("#CBD5E1"), bold = false).apply { textAlign = Paint.Align.RIGHT }

        val tempWidth = tempPaint.measureText(snap.tempText).coerceAtLeast(180f * u)
        val leftMaxW = (innerW - tempWidth - 20f * u).coerceAtLeast(innerW * 0.55f)

        val term = info.solarTerm?.let { " • $it" } ?: ""
        val lunarStr = ellipsize("🌙 ${info.lunar.shortText()} ÂL • ${info.canChiYear}$term", lunarPaint, leftMaxW)
        val solarStr = ellipsize("${Lunar.dayOfWeekVi(today)}, ${today.dayOfMonth}/${today.monthValue}/${today.year}", solarPaint, leftMaxW)
        val canChiStr = ellipsize("Ngày ${info.canChiDay} • Tháng ${info.canChiMonth}", subPaint, leftMaxW)

        canvas.drawText(lunarStr, leftX, y + 42f * u, lunarPaint)
        canvas.drawText(solarStr, leftX, y + 88f * u, solarPaint)
        canvas.drawText(canChiStr, leftX, y + 128f * u, subPaint)
        if (hasNotice) {
            val evStr = ellipsize(notices.first(), eventPaint, innerW)
            canvas.drawText(evStr, leftX, y + 174f * u, eventPaint)
        }

        canvas.drawText(snap.tempText, rightX, y + 66f * u, tempPaint)
        val placeStr = ellipsize("📍 ${snap.place}", placePaint, tempWidth + 60f * u)
        canvas.drawText(placeStr, rightX, y + 112f * u, placePaint)

        y += headerH

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(62, 0, 0, 0)
        }

        // 6. Khối dự báo 3 ngày
        if (hasForecast) {
            y += gap
            val fRect = RectF(leftX, y, rightX, y + forecastH)
            canvas.drawRoundRect(fRect, 24f * u, 24f * u, pillPaint)

            val colW = fRect.width() / snap.forecast.size.coerceAtLeast(1)
            val fLabel = textPaint(24f * u, Color.parseColor("#94A3B8"), bold = true).apply { textAlign = Paint.Align.CENTER }
            val fIcon = textPaint(40f * u, Color.WHITE, bold = false).apply { textAlign = Paint.Align.CENTER }
            val fTemp = textPaint(29f * u, Color.WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
            val fRain = textPaint(23f * u, Color.parseColor("#38BDF8"), bold = false).apply { textAlign = Paint.Align.CENTER }

            snap.forecast.forEachIndexed { idx, day ->
                val cx = fRect.left + colW * (idx + 0.5f)
                canvas.drawText(day.label, cx, fRect.top + 32f * u, fLabel)
                canvas.drawText(day.icon, cx, fRect.top + 76f * u, fIcon)
                canvas.drawText(day.tempRange, cx, fRect.top + 109f * u, fTemp)
                if (day.rainPct.isNotEmpty()) {
                    canvas.drawText(day.rainPct, cx, fRect.top + 134f * u, fRain)
                }
            }
            y += forecastH
        }

        // 7. Khối AQI & Thời tiết chi tiết
        if (showAqi) {
            y += gap
            val aRect = RectF(leftX, y, rightX, y + aqiH)
            canvas.drawRoundRect(aRect, 24f * u, 24f * u, pillPaint)

            val aqiTitle = textPaint(28f * u, Color.parseColor("#F1F5F9"), bold = true)
            val aqiSub = textPaint(25f * u, Color.parseColor("#CBD5E1"), bold = false)
            val line1 = ellipsize(snap.aqiFull.substringBefore('\n'), aqiTitle, aRect.width() - 36f * u)
            val line2 = ellipsize(snap.extraText, aqiSub, aRect.width() - 36f * u)
            canvas.drawText(line1, aRect.left + 18f * u, aRect.top + 42f * u, aqiTitle)
            canvas.drawText(line2, aRect.left + 18f * u, aRect.top + 78f * u, aqiSub)
        }

        return bmp
    }

    private fun drawCustomPhoto(ctx: Context, canvas: Canvas, w: Int, h: Int): Boolean {
        val file = customPhotoFile(ctx)
        if (!file.exists()) return false
        val src = try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        } ?: return false

        return try {
            val scale = max(w.toFloat() / src.width, h.toFloat() / src.height)
            val scaledW = src.width * scale
            val scaledH = src.height * scale
            val dx = (w - scaledW) / 2f
            val dy = (h - scaledH) / 2f
            val dst = RectF(dx, dy, dx + scaledW, dy + scaledH)
            canvas.drawBitmap(src, Rect(0, 0, src.width, src.height), dst, Paint(Paint.FILTER_BITMAP_FLAG))
            // Lớp phủ nhẹ giúp chữ trên màn hình khóa luôn dễ đọc
            canvas.drawColor(Color.argb(38, 0, 0, 0))
            true
        } finally {
            src.recycle()
        }
    }

    private fun textPaint(px: Float, color: Int, bold: Boolean): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textSize = px
        this.color = color
        typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun ellipsize(text: String, paint: TextPaint, maxW: Float): String =
        TextUtils.ellipsize(text, paint, maxW, TextUtils.TruncateAt.END).toString()
}
