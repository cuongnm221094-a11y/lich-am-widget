package vn.licham.widget

import android.Manifest
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.AdapterView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Tab 4 (Cài đặt & Studio Widget):
 * - Chế độ giao diện ứng dụng: Tối / Sáng / Theo hệ thống
 * - Đa nguồn Thời tiết (5 nguồn HTTPS có tự động dự phòng) + Vị trí GPS/thủ công
 * - Thư viện 4 Widget màn hình chính + 6 Preset Glass (Kính mờ Sáng/Tối, Lục Bảo...)
 * - Chọn ứng dụng mở nhanh khi chạm vào Widget (Đồng hồ / Lịch / Thời tiết)
 */
class WidgetTab(
    private val ui: Ui,
    private val askPerm: (String, () -> Unit) -> Unit,
    private val onThemeChanged: () -> Unit,
    private val onWeatherUpdated: () -> Unit
) {

    private lateinit var previewFrame: FrameLayout
    private var previewKind = "4x2"
    private lateinit var placeIn: EditText
    private lateinit var latIn: EditText
    private lateinit var lonIn: EditText
    private lateinit var bg1In: EditText
    private lateinit var bg2In: EditText
    private lateinit var txtIn: EditText
    private lateinit var accIn: EditText
    private lateinit var statusTv: TextView
    private lateinit var srcBox: LinearLayout

    fun view(): View {
        val scroll = ScrollView(ui.ctx).apply { isFillViewport = true }
        val root = ui.col().apply {
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(20))
        }
        val prefs = Prefs.get(ui.ctx)

        // ============================================================
        // 1. Chế độ giao diện Sáng / Tối / Hệ thống
        // ============================================================
        val themeCard = ui.card(root)
        themeCard.addView(ui.tv("🌗 Giao diện ứng dụng", 15f, ui.c.text, bold = true))
        val curMode = Prefs.appThemeMode(ui.ctx)
        val themeRow = ui.row()
        val modes = listOf("dark" to "🌙 Tối", "light" to "☀️ Sáng", "system" to "📱 Hệ thống")
        modes.forEachIndexed { idx, (code, label) ->
            val active = curMode == code
            val b = ui.btn(
                label,
                if (active) ui.c.indigo else ui.c.field,
                if (active) Color.WHITE else ui.c.text
            ) {
                if (Prefs.appThemeMode(ui.ctx) != code) {
                    Prefs.setAppThemeMode(ui.ctx, code)
                    onThemeChanged()
                }
            }
            themeRow.addView(b, ui.lpWeight(1f, rightDp = if (idx < modes.lastIndex) 6 else 0))
        }
        themeCard.addView(themeRow, ui.lpMatch(topDp = 8))

        // ============================================================
        // 2. Đa nguồn Thời tiết & AQI (5 nguồn HTTPS)
        // ============================================================
        val srcCard = ui.card(root)
        srcCard.addView(ui.tv("🌐 Nguồn Thời tiết & AQI (5 nguồn HTTPS)", 15f, ui.c.text, bold = true))
        srcCard.addView(
            ui.tv("Nếu nguồn đang chọn gặp lỗi hoặc thiếu API key, app sẽ tự động dự phòng về Open-Meteo.", 12f, ui.c.sub),
            ui.lpMatch(topDp = 3, bottomDp = 8)
        )
        srcBox = ui.col()
        srcCard.addView(srcBox, ui.lpMatch())
        renderWeatherSources()

        // ============================================================
        // 3. Vị trí Thời tiết (không dùng GPS chạy nền)
        // ============================================================
        val locCard = ui.card(root)
        locCard.addView(ui.tv("📍 Vị trí Thời tiết & AQI", 15f, ui.c.text, bold = true))
        locCard.addView(
            ui.tv("Chỉ lấy vị trí thô khi bạn nhấn nút (không theo dõi chạy nền).", 12f, ui.c.green),
            ui.lpMatch(topDp = 3, bottomDp = 8)
        )

        val cityNames = listOf("— Chọn nhanh tỉnh/thành —") + Prefs.VN_CITIES.map { it.name }
        val citySpin = ui.spinner(cityNames).apply {
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                    if (pos > 0) {
                        val c = Prefs.VN_CITIES[pos - 1]
                        placeIn.setText(c.name)
                        latIn.setText(Prefs.formatCoord(c.lat))
                        lonIn.setText(Prefs.formatCoord(c.lon))
                    }
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
        locCard.addView(citySpin, ui.lpMatch(bottomDp = 8))

        placeIn = ui.input("Tên địa điểm").apply { setText(Prefs.place(ui.ctx)) }
        latIn = ui.input("Vĩ độ (-90..90)", decimal = true).apply { setText(Prefs.formatCoord(Prefs.lat(ui.ctx))) }
        lonIn = ui.input("Kinh độ (-180..180)", decimal = true).apply { setText(Prefs.formatCoord(Prefs.lon(ui.ctx))) }
        locCard.addView(placeIn, ui.lpMatch(bottomDp = 6))
        val coordRow = ui.row()
        coordRow.addView(latIn, ui.lpWeight(1f, rightDp = 8))
        coordRow.addView(lonIn, ui.lpWeight(1f))
        locCard.addView(coordRow, ui.lpMatch(bottomDp = 8))

        statusTv = ui.tv("", 12f, ui.c.sub)
        val locBtnRow = ui.row()
        locBtnRow.addView(
            ui.btn("📍 Lấy vị trí hiện tại", ui.c.field, ui.c.accent) { fetchCurrentLocation() },
            ui.lpWeight(1f, rightDp = 8)
        )
        locBtnRow.addView(
            ui.btn("🔄 Cập nhật thời tiết", ui.c.indigo, Color.WHITE) { saveAndRefreshWeather() },
            ui.lpWeight(1f)
        )
        locCard.addView(locBtnRow, ui.lpMatch())
        locCard.addView(statusTv, ui.lpMatch(topDp = 6))

        // ============================================================
        // 4. Thư viện 4 Widget màn hình chính
        // ============================================================
        val pinCard = ui.card(root)
        pinCard.addView(ui.tv("📌 Thư viện 4 Widget màn hình chính", 15f, ui.c.text, bold = true))
        pinCard.addView(
            ui.tv("Chọn kích thước để xem trước hoặc nhấn Ghim để đặt ngay ra màn hình chính.", 12f, ui.c.sub),
            ui.lpMatch(topDp = 3, bottomDp = 8)
        )

        val pinRow = ui.row()
        Renderer.TARGETS.forEachIndexed { idx, t ->
            val b = ui.btn(t.kind, ui.c.field, ui.c.text) {
                previewKind = t.kind
                renderPreview()
            }
            pinRow.addView(b, ui.lpWeight(1f, rightDp = if (idx < 3) 6 else 0))
        }
        pinCard.addView(pinRow, ui.lpMatch(bottomDp = 10))

        previewFrame = FrameLayout(ui.ctx)
        pinCard.addView(previewFrame, ui.lpMatch(bottomDp = 10))

        pinCard.addView(
            ui.btn("Ghim Widget đang chọn ra màn hình chính", ui.c.indigo, Color.WHITE) {
                val target = Renderer.TARGETS.firstOrNull { it.kind == previewKind } ?: Renderer.TARGETS.last()
                pinWidget(target.cls)
            },
            ui.lpMatch()
        )

        // ============================================================
        // 5. Studio Tùy Biến Widget (6 Preset Glass)
        // ============================================================
        val stCard = ui.card(root)
        stCard.addView(ui.tv("🎨 Studio Tùy Biến Widget (Glass Presets)", 15f, ui.c.text, bold = true))

        // 2 hàng x 3 preset
        WidgetPresets.ALL.chunked(3).forEach { chunk ->
            val pRow = ui.row()
            chunk.forEachIndexed { idx, p ->
                val chip = ui.btn(p.name, Color.parseColor(p.bg1), Color.parseColor(p.txt)) {
                    applyPreset(p)
                }
                chip.textSize = 11.5f
                chip.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6))
                pRow.addView(chip, ui.lpWeight(1f, rightDp = if (idx < chunk.lastIndex) 5 else 0))
            }
            stCard.addView(pRow, ui.lpMatch(topDp = 6))
        }

        bg1In = ui.input("#0F172A").apply { setText(prefs.getString("bg1", "#0F172A")) }
        bg2In = ui.input("#1E293B").apply { setText(prefs.getString("bg2", "#1E293B")) }
        txtIn = ui.input("#F8FAFC").apply { setText(prefs.getString("txt_col", "#F8FAFC")) }
        accIn = ui.input("#FBBF24").apply { setText(prefs.getString("acc_col", "#FBBF24")) }

        stCard.addView(View(ui.ctx), LinearLayout.LayoutParams(1, ui.dp(8)))
        addColorPair(stCard, "Màu nền 1", bg1In, "Màu nền 2", bg2In)
        addColorPair(stCard, "Màu chữ", txtIn, "Màu nhấn ÂL", accIn)

        addSlider(stCard, "Độ đậm nền", "opacity", 15, 100, prefs.getInt("opacity", 86), "%")
        addSlider(stCard, "Bo góc Widget", "radius", 0, 32, prefs.getInt("radius", 18), "dp")
        addSlider(stCard, "Cỡ đồng hồ", "scale", 80, 125, prefs.getInt("scale", 100), "%")

        val fxRow = ui.row()
        fxRow.addView(ui.tv("Hiệu ứng Widget:", 13.5f, ui.c.text), ui.lpWeight(1f))
        val curFx = prefs.getString("fx_mode", "auto") ?: "auto"
        val fxSpin = ui.spinner(Fx.MODE_LABELS).apply {
            setSelection(Fx.MODES.indexOf(curFx).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                    prefs.edit().putString("fx_mode", Fx.MODES[pos]).apply()
                    applyWidgetNow()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
        fxRow.addView(fxSpin, LinearLayout.LayoutParams(ui.dp(175), LinearLayout.LayoutParams.WRAP_CONTENT))
        stCard.addView(fxRow, ui.lpMatch(topDp = 8, bottomDp = 6))

        stCard.addView(ui.check("Đồng hồ 24 giờ", prefs.getBoolean("h24", true)) {
            prefs.edit().putBoolean("h24", it).apply(); applyWidgetNow()
        })
        stCard.addView(ui.check("Hiển thị ngày Âm lịch", prefs.getBoolean("show_lunar", true)) {
            prefs.edit().putBoolean("show_lunar", it).apply(); applyWidgetNow()
        })
        stCard.addView(ui.check("Hiển thị Pin & nhiệt độ pin (4x2, 4x3)", prefs.getBoolean("show_batt", true)) {
            prefs.edit().putBoolean("show_batt", it).apply(); applyWidgetNow()
        })
        stCard.addView(ui.check("Hiển thị Dự báo 3 ngày (4x3)", prefs.getBoolean("show_forecast", true)) {
            prefs.edit().putBoolean("show_forecast", it).apply(); applyWidgetNow()
        })
        stCard.addView(ui.check("Hiển thị Chất lượng không khí AQI", prefs.getBoolean("show_aqi", true)) {
            prefs.edit().putBoolean("show_aqi", it).apply(); applyWidgetNow()
        })

        stCard.addView(
            ui.btn("💾 Lưu giao diện & Cập nhật Widget", ui.c.green, Color.WHITE) {
                val cBg1 = Prefs.sanitizeHexColor(bg1In.text.toString(), "#0F172A")
                val cBg2 = Prefs.sanitizeHexColor(bg2In.text.toString(), "#1E293B")
                val cTxt = Prefs.sanitizeHexColor(txtIn.text.toString(), "#F8FAFC")
                val cAcc = Prefs.sanitizeHexColor(accIn.text.toString(), "#FBBF24")
                bg1In.setText(cBg1)
                bg2In.setText(cBg2)
                txtIn.setText(cTxt)
                accIn.setText(cAcc)
                prefs.edit()
                    .putString("bg1", cBg1)
                    .putString("bg2", cBg2)
                    .putString("txt_col", cTxt)
                    .putString("acc_col", cAcc)
                    .apply()
                applyWidgetNow()
                ui.toast("Đã lưu giao diện & cập nhật Widget!")
            },
            ui.lpMatch(topDp = 10)
        )

        // ============================================================
        // 6. Tùy chọn app mở nhanh khi chạm vào Widget
        // ============================================================
        val tapCard = ui.card(root)
        tapCard.addView(ui.tv("👆 App mở nhanh khi chạm Widget", 15f, ui.c.text, bold = true))
        tapCard.addView(
            ui.tv("Gán ứng dụng yêu thích khi bấm vào từng vùng trên Widget (chạm để chọn lại).", 12f, ui.c.sub),
            ui.lpMatch(topDp = 3, bottomDp = 8)
        )
        addTapRow(tapCard, "⏰ Chạm vùng Đồng hồ", "clock")
        addTapRow(tapCard, "📅 Chạm vùng Lịch / Nền", "calendar")
        addTapRow(tapCard, "☀️ Chạm vùng Thời tiết", "weather")

        scroll.addView(root)
        renderPreview()
        return scroll
    }

    fun applyPreset(p: WidgetPreset) {
        Prefs.applyWidgetPreset(ui.ctx, p)
        if (::bg1In.isInitialized) {
            bg1In.setText(p.bg1)
            bg2In.setText(p.bg2)
            txtIn.setText(p.txt)
            accIn.setText(p.acc)
        }
        applyWidgetNow()
        ui.toast("Đã áp dụng mẫu ${p.name}")
    }

    private fun renderWeatherSources() {
        srcBox.removeAllViews()
        val current = Prefs.weatherSource(ui.ctx)

        for (src in WeatherSource.entries) {
            val active = src == current
            val item = ui.col().apply {
                background = ui.rect(
                    if (active) ui.c.indigoSoft else ui.c.field,
                    12,
                    if (active) ui.c.indigo else ui.c.border,
                    if (active) 2 else 1
                )
                setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
                setOnClickListener {
                    Prefs.setWeatherSource(ui.ctx, src)
                    renderWeatherSources()
                    if (!src.requiresKey || Prefs.apiKey(ui.ctx, src).isNotEmpty()) {
                        refreshWeatherNow("Đang kiểm tra nguồn ${src.title}…")
                    }
                }
            }

            val topRow = ui.row()
            val prefix = if (active) "● " else "○ "
            topRow.addView(ui.tv(prefix + src.title, 13.5f, ui.c.text, bold = true), ui.lpWeight(1f, rightDp = 6))
            topRow.addView(
                ui.pill(
                    src.badge,
                    if (src.requiresKey) ui.c.amberSoft else ui.c.greenSoft,
                    if (src.requiresKey) ui.c.amber else ui.c.green,
                    10.5f
                )
            )
            item.addView(topRow, ui.lpMatch())
            item.addView(ui.tv(src.desc, 11.5f, ui.c.sub), ui.lpMatch(topDp = 3))

            if (active && src.requiresKey) {
                val keyIn = ui.input(src.keyHint).apply {
                    setText(Prefs.apiKey(ui.ctx, src))
                }
                item.addView(keyIn, ui.lpMatch(topDp = 6))
                item.addView(
                    ui.btn("Lưu API key & Kiểm tra nguồn", ui.c.indigo, Color.WHITE) {
                        val ok = Prefs.setApiKey(ui.ctx, src, keyIn.text.toString())
                        if (!ok) {
                            ui.toast("API key không hợp lệ (chỉ gồm chữ, số, -, _, dài 8–128 ký tự)")
                        } else {
                            refreshWeatherNow("Đang thử tải thời tiết từ ${src.title}…")
                        }
                    },
                    ui.lpMatch(topDp = 6)
                )
            }

            srcBox.addView(item, ui.lpMatch(bottomDp = 6))
        }
    }

    private fun refreshWeatherNow(msg: String) {
        if (::statusTv.isInitialized) statusTv.text = msg
        LockSync.fetchWeatherAndSyncAll(ui.ctx, force = true) {
            Handler(Looper.getMainLooper()).post {
                val w = Weather.cached(ui.ctx)
                val info = if (w != null) {
                    if (w.note.isNotBlank()) "⚠️ ${w.note}" else "✅ Đã tải xong từ ${w.sourceTitle}"
                } else {
                    "⚠️ Không thể tải thời tiết lúc này"
                }
                if (::statusTv.isInitialized) statusTv.text = info
                renderPreview()
                onWeatherUpdated()
            }
        }
    }

    private fun addTapRow(parent: LinearLayout, title: String, slot: String) {
        val currentLabel = Links.appLabelForPackage(ui.ctx, Prefs.tapPkg(ui.ctx, slot))
        val subTv = ui.tv(currentLabel, 12f, ui.c.accent)
        val row = ui.row().apply {
            background = ui.rect(ui.c.field, 10, ui.c.border, 1)
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            setOnClickListener { showAppPickerDialog(title, slot, subTv) }
        }
        val col = ui.col().apply {
            addView(ui.tv(title, 13f, ui.c.text, bold = true))
            addView(subTv, ui.lpMatch(topDp = 2))
        }
        row.addView(col, ui.lpWeight(1f))
        row.addView(ui.tv("Chọn ▸", 12f, ui.c.sub, bold = true))
        parent.addView(row, ui.lpMatch(bottomDp = 6))
    }

    private fun showAppPickerDialog(title: String, slot: String, targetTv: TextView) {
        val apps = Links.launcherApps(ui.ctx)
        val labels = arrayOf("Tự động (mặc định)") + apps.map { it.first }.toTypedArray()
        AlertDialog.Builder(ui.ctx)
            .setTitle(title)
            .setItems(labels) { _, which ->
                val pkg = if (which == 0) "" else apps[which - 1].second
                Prefs.setTapPkg(ui.ctx, slot, pkg)
                targetTv.text = labels[which]
                applyWidgetNow()
                ui.toast("Đã cập nhật app mở nhanh: ${labels[which]}")
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun addColorPair(parent: LinearLayout, l1: String, e1: EditText, l2: String, e2: EditText) {
        val row = ui.row()
        val left = ui.col().apply {
            addView(ui.tv(l1, 11.5f, ui.c.sub))
            addView(e1, ui.lpMatch(topDp = 3))
        }
        val right = ui.col().apply {
            addView(ui.tv(l2, 11.5f, ui.c.sub))
            addView(e2, ui.lpMatch(topDp = 3))
        }
        row.addView(left, ui.lpWeight(1f, rightDp = 8))
        row.addView(right, ui.lpWeight(1f))
        parent.addView(row, ui.lpMatch(bottomDp = 8))
    }

    private fun addSlider(
        parent: LinearLayout,
        title: String,
        key: String,
        min: Int,
        max: Int,
        current: Int,
        unit: String
    ) {
        val label = ui.tv("$title: $current$unit", 12.5f, ui.c.sub)
        val sb = SeekBar(ui.ctx).apply {
            this.max = max - min
            progress = (current - min).coerceIn(0, max - min)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val v = min + progress
                    label.text = "$title: $v$unit"
                    if (fromUser) {
                        Prefs.get(ui.ctx).edit().putInt(key, v).apply()
                        renderPreview()
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    applyWidgetNow()
                }
            })
        }
        parent.addView(label, ui.lpMatch(topDp = 4))
        parent.addView(sb, ui.lpMatch(bottomDp = 4))
    }

    private fun applyWidgetNow() {
        LockSync.syncAll(ui.ctx, includeWallpaper = true, forceWallpaper = false)
        renderPreview()
    }

    fun renderPreview() {
        if (!::previewFrame.isInitialized) return
        val target = Renderer.TARGETS.firstOrNull { it.kind == previewKind } ?: Renderer.TARGETS[2]
        val rv = Renderer.build(ui.ctx, target.layoutRes, target.kind)
        val view = rv.apply(ui.ctx, previewFrame)
        val hDp = when (target.kind) {
            "2x1", "4x1" -> 92
            "4x2" -> 182
            else -> 276
        }
        previewFrame.removeAllViews()
        previewFrame.addView(
            view,
            FrameLayout.LayoutParams(
                if (target.kind == "2x1") ui.dp(175) else FrameLayout.LayoutParams.MATCH_PARENT,
                ui.dp(hDp)
            )
        )
    }

    private fun pinWidget(cls: Class<*>) {
        val mgr = AppWidgetManager.getInstance(ui.ctx)
        if (!mgr.isRequestPinAppWidgetSupported) {
            ui.toast("Launcher không hỗ trợ ghim nhanh. Hãy nhấn giữ màn hình chính → Tiện ích → Lịch Âm.")
            return
        }
        val ok = mgr.requestPinAppWidget(ComponentName(ui.ctx, cls), null, null)
        if (!ok) {
            ui.toast("Không thể ghim trực tiếp. Hãy thêm Widget từ màn hình chính.")
        }
    }

    private fun fetchCurrentLocation() {
        askPerm(Manifest.permission.ACCESS_COARSE_LOCATION) {
            statusTv.text = "Đang lấy vị trí hiện tại…"
            Gps.requestOnce(ui.ctx) { loc ->
                if (loc == null) {
                    statusTv.text = "Không lấy được vị trí. Hãy bật Dịch vụ vị trí hoặc chọn tỉnh/thành."
                    return@requestOnce
                }
                Thread {
                    val name = Gps.resolvePlaceName(ui.ctx, loc.latitude, loc.longitude)
                    Prefs.saveLocation(ui.ctx, name, loc.latitude, loc.longitude)
                    LockSync.fetchWeatherAndSyncAll(ui.ctx, force = true) {
                        Handler(Looper.getMainLooper()).post {
                            placeIn.setText(name)
                            latIn.setText(Prefs.formatCoord(loc.latitude))
                            lonIn.setText(Prefs.formatCoord(loc.longitude))
                            statusTv.text = "✅ Đã cập nhật vị trí: $name"
                            renderPreview()
                            onWeatherUpdated()
                        }
                    }
                }.start()
            }
        }
    }

    private fun saveAndRefreshWeather() {
        val lat = Prefs.parseCoordinate(latIn.text.toString(), -90.0, 90.0)
        val lon = Prefs.parseCoordinate(lonIn.text.toString(), -180.0, 180.0)
        if (lat == null || lon == null) {
            statusTv.text = "⚠️ Tọa độ không hợp lệ (Vĩ độ -90..90, Kinh độ -180..180)."
            return
        }
        val name = placeIn.text.toString().trim().ifEmpty { Prefs.DEFAULT_PLACE }
        Prefs.saveLocation(ui.ctx, name, lat, lon)
        latIn.setText(Prefs.formatCoord(lat))
        lonIn.setText(Prefs.formatCoord(lon))
        refreshWeatherNow("Đang tải thời tiết & AQI từ ${Prefs.weatherSource(ui.ctx).title}…")
    }
}
