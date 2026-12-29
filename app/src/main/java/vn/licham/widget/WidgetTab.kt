package vn.licham.widget

import android.Manifest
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
 * Tab 4: Thư viện ghim 4 Widget, Cấu hình vị trí thời tiết (không dùng GPS chạy nền),
 * và Studio tùy biến giao diện + hiệu ứng thời tiết Widget.
 */
class WidgetTab(
    private val ui: Ui,
    private val askPerm: (String, () -> Unit) -> Unit
) {

    private data class ThemePreset(
        val name: String,
        val bg1: String,
        val bg2: String,
        val txt: String,
        val acc: String,
        val brd: String,
        val opacity: Int
    )

    private val presets = listOf(
        ThemePreset("Đêm Xanh", "#0F172A", "#1E3A8A", "#F8FAFC", "#FBBF24", "#60A5FA", 88),
        ThemePreset("Kính Tối", "#090D16", "#1E293B", "#F1F5F9", "#38BDF8", "#94A3B8", 76),
        ThemePreset("Hoàng Hôn", "#3B0764", "#9D174D", "#FFFBEB", "#FDE047", "#F472B6", 86),
        ThemePreset("Rừng Sâu", "#064E3B", "#0F172A", "#ECFDF5", "#6EE7B7", "#34D399", 88),
        ThemePreset("Trong Suốt", "#0F172A", "#0F172A", "#FFFFFF", "#FBBF24", "#FFFFFF", 38)
    )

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

    fun view(): View {
        val scroll = ScrollView(ui.ctx).apply { isFillViewport = true }
        val root = ui.col().apply {
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(20))
        }
        val prefs = Prefs.get(ui.ctx)

        // 1. Ghim nhanh 4 Widget
        val pinCard = ui.card(root)
        pinCard.addView(ui.tv("📌 Thư viện 4 Widget màn hình chính", 15.5f, Pal.TEXT, bold = true))
        pinCard.addView(
            ui.tv("Chọn kích thước để xem trước hoặc nhấn Ghim để đặt ngay ra màn hình chính.", 12.5f, Pal.SUB),
            ui.lpMatch(topDp = 4, bottomDp = 8)
        )

        val pinRow = ui.row()
        Renderer.TARGETS.forEachIndexed { idx, t ->
            val b = ui.btn(t.kind, Pal.FIELD, Pal.TEXT) {
                previewKind = t.kind
                renderPreview()
            }
            pinRow.addView(b, ui.lpWeight(1f, rightDp = if (idx < 3) 6 else 0))
        }
        pinCard.addView(pinRow, ui.lpMatch(bottomDp = 10))

        previewFrame = FrameLayout(ui.ctx)
        pinCard.addView(previewFrame, ui.lpMatch(bottomDp = 10))

        pinCard.addView(
            ui.btn("Ghim Widget đang chọn ra màn hình chính", Pal.INDIGO, Color.WHITE) {
                val target = Renderer.TARGETS.firstOrNull { it.kind == previewKind } ?: Renderer.TARGETS.last()
                pinWidget(target.cls)
            },
            ui.lpMatch()
        )

        // 2. Vị trí & Thời tiết (không dùng GPS chạy nền)
        val locCard = ui.card(root)
        locCard.addView(ui.tv("🌤️ Vị trí Thời tiết & AQI (Open-Meteo HTTPS)", 15.5f, Pal.TEXT, bold = true))
        locCard.addView(
            ui.tv("Ứng dụng chỉ lấy vị trí khi bạn chủ động nhấn nút (không theo dõi chạy nền).", 12f, Pal.GREEN),
            ui.lpMatch(topDp = 4, bottomDp = 8)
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

        statusTv = ui.tv("", 12f, Pal.SUB)
        val locBtnRow = ui.row()
        locBtnRow.addView(
            ui.btn("📍 Lấy vị trí hiện tại", Pal.FIELD, Pal.ACCENT) { fetchCurrentLocation() },
            ui.lpWeight(1f, rightDp = 8)
        )
        locBtnRow.addView(
            ui.btn("🔄 Cập nhật thời tiết", Pal.INDIGO, Color.WHITE) { saveAndRefreshWeather() },
            ui.lpWeight(1f)
        )
        locCard.addView(locBtnRow, ui.lpMatch())
        locCard.addView(statusTv, ui.lpMatch(topDp = 6))

        // 3. Studio tùy biến Widget
        val stCard = ui.card(root)
        stCard.addView(ui.tv("🎨 Studio Tùy Biến Widget", 15.5f, Pal.TEXT, bold = true))

        // Presets
        val pRow = ui.row()
        presets.forEachIndexed { idx, p ->
            val chip = ui.btn(p.name, Color.parseColor(p.bg1), Color.parseColor(p.txt)) {
                bg1In.setText(p.bg1)
                bg2In.setText(p.bg2)
                txtIn.setText(p.txt)
                accIn.setText(p.acc)
                prefs.edit()
                    .putString("bg1", p.bg1)
                    .putString("bg2", p.bg2)
                    .putString("txt_col", p.txt)
                    .putString("acc_col", p.acc)
                    .putString("brd_col", p.brd)
                    .putInt("opacity", p.opacity)
                    .apply()
                Renderer.updateAll(ui.ctx)
                renderPreview()
                ui.toast("Đã áp dụng mẫu ${p.name}")
            }
            chip.textSize = 11f
            chip.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6))
            pRow.addView(chip, ui.lpWeight(1f, rightDp = if (idx < presets.lastIndex) 4 else 0))
        }
        stCard.addView(pRow, ui.lpMatch(topDp = 8, bottomDp = 10))

        bg1In = ui.input("#0F172A").apply { setText(prefs.getString("bg1", "#0F172A")) }
        bg2In = ui.input("#1E293B").apply { setText(prefs.getString("bg2", "#1E293B")) }
        txtIn = ui.input("#F8FAFC").apply { setText(prefs.getString("txt_col", "#F8FAFC")) }
        accIn = ui.input("#FBBF24").apply { setText(prefs.getString("acc_col", "#FBBF24")) }

        addColorPair(stCard, "Màu nền 1", bg1In, "Màu nền 2", bg2In)
        addColorPair(stCard, "Màu chữ", txtIn, "Màu nhấn ÂL", accIn)

        addSlider(stCard, "Độ đậm nền", "opacity", 15, 100, prefs.getInt("opacity", 86), "%")
        addSlider(stCard, "Bo góc Widget", "radius", 0, 32, prefs.getInt("radius", 18), "dp")
        addSlider(stCard, "Cỡ đồng hồ", "scale", 80, 125, prefs.getInt("scale", 100), "%")

        // Hiệu ứng thời tiết
        val fxRow = ui.row()
        fxRow.addView(ui.tv("Hiệu ứng Widget:", 13.5f, Pal.TEXT), ui.lpWeight(1f))
        val curFx = prefs.getString("fx_mode", "auto") ?: "auto"
        val fxSpin = ui.spinner(Fx.MODE_LABELS).apply {
            setSelection(Fx.MODES.indexOf(curFx).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                    prefs.edit().putString("fx_mode", Fx.MODES[pos]).apply()
                    Renderer.updateAll(ui.ctx)
                    renderPreview()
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
            ui.btn("💾 Lưu giao diện & Cập nhật Widget", Pal.GREEN, Color.parseColor("#064E3B")) {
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

        scroll.addView(root)
        renderPreview()
        return scroll
    }

    private fun addColorPair(parent: LinearLayout, l1: String, e1: EditText, l2: String, e2: EditText) {
        val row = ui.row()
        val left = ui.col().apply {
            addView(ui.tv(l1, 11.5f, Pal.SUB))
            addView(e1, ui.lpMatch(topDp = 3))
        }
        val right = ui.col().apply {
            addView(ui.tv(l2, 11.5f, Pal.SUB))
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
        val label = ui.tv("$title: $current$unit", 12.5f, Pal.SUB)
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
                    Renderer.updateAll(ui.ctx)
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
        statusTv.text = "Đang tải thời tiết & AQI qua HTTPS…"

        LockSync.fetchWeatherAndSyncAll(ui.ctx, force = true) {
            Handler(Looper.getMainLooper()).post {
                statusTv.text = "✅ Đã cập nhật thời tiết & AQI cho $name"
                renderPreview()
            }
        }
    }
}
