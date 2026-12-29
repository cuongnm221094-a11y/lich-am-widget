package vn.licham.widget

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate

/**
 * Tab 3: Phong Thủy & Nhắc Lịch (gồm 4 mục con dạng pill để giao diện gọn gàng):
 * 1) Gia chủ & Hợp tuổi (Mệnh, Cung Phi Bát Trạch, Kim Lâu/Hoang Ốc/Tam Tai, Hợp tuổi)
 * 2) Chọn ngày tốt theo mục đích
 * 3) Văn khấn cổ truyền (chạm sao chép nhanh)
 * 4) Nhắc lịch Mùng 1/Rằm & Ngày giỗ / Sự kiện cá nhân
 */
class FengTab(
    private val ui: Ui,
    private val askPerm: (String, () -> Unit) -> Unit,
    private val onEventsChanged: () -> Unit,
    private val onApplyPreset: (WidgetPreset) -> Unit
) {

    private var subIdx = 0
    private lateinit var pillViews: List<TextView>
    private lateinit var subHost: LinearLayout
    private lateinit var subViews: List<View>
    private lateinit var eventListBox: LinearLayout

    fun view(): View {
        val scroll = ScrollView(ui.ctx).apply { isFillViewport = true }
        val root = ui.col().apply {
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(20))
        }

        // Thanh 4 pill chuyển mục con
        val pillRow = ui.row()
        val titles = listOf("Gia chủ", "Ngày tốt", "Văn khấn", "Nhắc lịch")
        pillViews = titles.mapIndexed { idx, label ->
            ui.tv(label, 12f, ui.c.sub, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8))
                setOnClickListener { selectSub(idx) }
            }.also { pillRow.addView(it, ui.lpWeight(1f, rightDp = if (idx < titles.lastIndex) 5 else 0)) }
        }
        root.addView(pillRow, ui.lpMatch(bottomDp = 10))

        subHost = ui.col()
        subViews = listOf(
            buildOwnerAndCompat(),
            buildPickGoodDays(),
            buildPrayers(),
            buildEventsAndReminder()
        )
        subViews.forEach { subHost.addView(it, ui.lpMatch()) }
        root.addView(subHost, ui.lpMatch())

        selectSub(0)
        scroll.addView(root)
        return scroll
    }

    private fun selectSub(index: Int) {
        subIdx = index
        subViews.forEachIndexed { i, v -> v.visibility = if (i == index) View.VISIBLE else View.GONE }
        pillViews.forEachIndexed { i, tv ->
            val active = i == index
            tv.setTextColor(if (active) Color.WHITE else ui.c.text)
            tv.background = ui.rect(if (active) ui.c.indigo else ui.c.card, 10, ui.c.border, if (active) 0 else 1)
        }
    }

    // ------------------------------------------------------------
    // Sub-tab 1: Gia chủ, Bát Trạch, Tuổi làm nhà & Hợp tuổi
    // ------------------------------------------------------------
    private fun buildOwnerAndCompat(): View {
        val container = ui.col()
        val curYear = LocalDate.now().year
        val prefs = Prefs.get(ui.ctx)

        val c1 = ui.card(container)
        c1.addView(ui.tv("🧭 Phong Thủy Gia Chủ & Xem Tuổi Làm Nhà", 15f, ui.c.text, bold = true))
        c1.addView(
            ui.tv("Xem Mệnh Nạp Âm, Bát Trạch (4 hướng tốt/xấu) và tuổi làm nhà (Kim Lâu, Hoang Ốc, Tam Tai).", 12f, ui.c.sub),
            ui.lpMatch(topDp = 3, bottomDp = 8)
        )

        val birthIn = ui.input("Năm sinh (VD: 1994)", number = true).apply {
            setText(prefs.getString("owner_year", "1994"))
        }
        val buildIn = ui.input("Năm làm nhà", number = true).apply {
            setText(curYear.toString())
        }
        val r1 = ui.row()
        r1.addView(birthIn, ui.lpWeight(1f, rightDp = 8))
        r1.addView(buildIn, ui.lpWeight(1f))
        c1.addView(r1, ui.lpMatch(bottomDp = 8))

        val genderSpin = ui.spinner(listOf("Nam", "Nữ")).apply {
            setSelection(if (prefs.getBoolean("owner_male", true)) 0 else 1)
        }
        c1.addView(genderSpin, ui.lpMatch(bottomDp = 8))

        val ownerResultBox = ui.col()
        c1.addView(
            ui.btn("Tra cứu Mệnh, Bát Trạch & Tuổi làm nhà", ui.c.indigo, Color.WHITE) {
                val by = birthIn.text.toString().trim().toIntOrNull()
                val ty = buildIn.text.toString().trim().toIntOrNull() ?: curYear
                val isMale = genderSpin.selectedItemPosition == 0
                if (by == null || by !in 1900..2100 || ty !in 1900..2100) {
                    ui.toast("Vui lòng nhập năm hợp lệ (1900–2100)")
                    return@btn
                }
                prefs.edit()
                    .putString("owner_year", by.toString())
                    .putBoolean("owner_male", isMale)
                    .apply()
                renderOwnerResult(ownerResultBox, by, isMale, ty)
            },
            ui.lpMatch()
        )
        c1.addView(ownerResultBox, ui.lpMatch(topDp = 10))

        // Hiển thị sẵn kết quả cho năm mặc định
        val defBy = prefs.getString("owner_year", "1994")?.toIntOrNull() ?: 1994
        renderOwnerResult(ownerResultBox, defBy, prefs.getBoolean("owner_male", true), curYear)

        // Xem hợp tuổi
        val c2 = ui.card(container)
        c2.addView(ui.tv("🤝 Xem Hợp Tuổi (2 Năm Sinh)", 15f, ui.c.text, bold = true))
        val y1In = ui.input("Năm sinh người 1", number = true).apply { setText(defBy.toString()) }
        val y2In = ui.input("Năm sinh người 2", number = true).apply { setText("1996") }
        val r2 = ui.row()
        r2.addView(y1In, ui.lpWeight(1f, rightDp = 8))
        r2.addView(y2In, ui.lpWeight(1f))
        c2.addView(r2, ui.lpMatch(topDp = 8, bottomDp = 8))

        val compatTv = ui.tv("", 13f, ui.c.text)
        c2.addView(
            ui.btn("Kiểm tra độ hòa hợp", ui.c.field, ui.c.accent) {
                val a = y1In.text.toString().trim().toIntOrNull()
                val b = y2In.text.toString().trim().toIntOrNull()
                if (a == null || b == null || a !in 1900..2100 || b !in 1900..2100) {
                    ui.toast("Nhập 2 năm sinh hợp lệ (1900–2100)")
                    return@btn
                }
                val res = Feng.compatibility(a, b)
                compatTv.text = "⭐ Đánh giá: ${res.verdict}\n${res.detail}"
            },
            ui.lpMatch()
        )
        c2.addView(compatTv, ui.lpMatch(topDp = 8))

        return container
    }

    private fun renderOwnerResult(box: LinearLayout, birthYear: Int, isMale: Boolean, buildYear: Int) {
        box.removeAllViews()
        val m = Feng.menh(birthYear)
        val cp = Feng.cungPhi(birthYear, isMale)
        val bh = Feng.checkBuildHouse(birthYear, buildYear)
        val preset = WidgetPresets.byId(m.suggestedPresetId)

        box.addView(
            ui.tv("• Năm ${m.year} (${m.canChi}) — Mệnh ${m.hanh}: ${m.napAm}", 13.5f, ui.c.amber, bold = true)
        )
        box.addView(
            ui.tv("• Màu bản mệnh: ${m.mauHop}\n• Màu tương sinh: ${m.mauSinh}\n• Màu nên tránh: ${m.mauKhac}\n• Con số may mắn: ${m.soHop}", 12.5f, ui.c.text),
            ui.lpMatch(topDp = 4)
        )

        val cpBox = ui.col().apply {
            background = ui.rect(ui.c.field, 10, ui.c.border, 1)
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            addView(ui.tv("Cung Phi: ${cp.cung} (${cp.hanh}) • ${cp.nhom}", 13f, ui.c.accent, bold = true))
            addView(ui.tv("✅ 4 hướng tốt: ${cp.huongTot}", 12f, ui.c.green), ui.lpMatch(topDp = 3))
            addView(ui.tv("⚠️ 4 hướng xấu: ${cp.huongXau}", 12f, ui.c.red), ui.lpMatch(topDp = 3))
        }
        box.addView(cpBox, ui.lpMatch(topDp = 8))

        val houseBox = ui.col().apply {
            background = ui.rect(if (bh.isGoodYear) ui.c.greenSoft else ui.c.amberSoft, 10)
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            val title = if (bh.isGoodYear) {
                "🏠 Năm $buildYear (${bh.tuoiMu} tuổi mụ): ĐẸP ĐỂ LÀM NHÀ"
            } else {
                "🏠 Năm $buildYear (${bh.tuoiMu} tuổi mụ): CẦN CÂN NHẮC / MƯỢN TUỔI"
            }
            addView(ui.tv(title, 13f, if (bh.isGoodYear) ui.c.green else ui.c.amber, bold = true))
            addView(ui.tv("• Kim Lâu: ${bh.kimLauText}\n• Hoang Ốc: ${bh.hoangOcText}\n• Tam Tai: ${bh.tamTaiText}", 12f, ui.c.text), ui.lpMatch(topDp = 3))
        }
        box.addView(houseBox, ui.lpMatch(topDp = 8))

        box.addView(
            ui.btn("🎨 Áp dụng mẫu Widget hợp mệnh ${m.hanh} (${preset.name})", ui.c.field, ui.c.accent) {
                onApplyPreset(preset)
            },
            ui.lpMatch(topDp = 8)
        )
    }

    // ------------------------------------------------------------
    // Sub-tab 2: Chọn ngày tốt theo mục đích
    // ------------------------------------------------------------
    private fun buildPickGoodDays(): View {
        val container = ui.col()
        val card = ui.card(container)
        card.addView(ui.tv("✨ Chọn Ngày Đẹp Theo Mục Đích", 15f, ui.c.text, bold = true))
        card.addView(
            ui.tv("Lọc ngày Hoàng đạo, hợp Trực, tránh Nguyệt Kỵ – Tam Nương và xung tuổi gia chủ trong 90 ngày tới.", 12f, ui.c.sub),
            ui.lpMatch(topDp = 3, bottomDp = 8)
        )

        val purposeSpin = ui.spinner(Feng.PURPOSES.map { it.name })
        card.addView(purposeSpin, ui.lpMatch(bottomDp = 8))

        val ownerIn = ui.input("Năm sinh gia chủ (để trống nếu không lọc tuổi)", number = true).apply {
            setText(Prefs.get(ui.ctx).getString("owner_year", ""))
        }
        card.addView(ownerIn, ui.lpMatch(bottomDp = 8))

        val resultsBox = ui.col()
        card.addView(
            ui.btn("Tìm ngày tốt trong 90 ngày tới", ui.c.indigo, Color.WHITE) {
                val purpose = Feng.PURPOSES[purposeSpin.selectedItemPosition]
                val by = ownerIn.text.toString().trim().toIntOrNull()?.takeIf { it in 1900..2100 }
                val days = Feng.pickGoodDays(purpose, LocalDate.now(), 90, by)
                resultsBox.removeAllViews()
                if (days.isEmpty()) {
                    resultsBox.addView(ui.tv("Không tìm thấy ngày phù hợp trong 90 ngày tới.", 13f, ui.c.sub))
                } else {
                    for (d in days) {
                        val item = ui.col().apply {
                            background = ui.rect(ui.c.field, 10, ui.c.border, 1)
                            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
                            addView(
                                ui.tv(
                                    "✨ ${Lunar.dayOfWeekVi(d.solar)}, ${d.solar.dayOfMonth}/${d.solar.monthValue}/${d.solar.year}  (${d.lunar.shortText()} ÂL)",
                                    13.5f,
                                    ui.c.green,
                                    bold = true
                                )
                            )
                            addView(
                                ui.tv(
                                    "Ngày ${d.canChiDay} • Hoàng Đạo ${d.hoangDaoName} • Trực ${d.truc} • Sao ${d.sao}",
                                    12f,
                                    ui.c.text
                                ),
                                ui.lpMatch(topDp = 2)
                            )
                            addView(
                                ui.tv("Giờ tốt: ${d.gioHoangDao}", 11.5f, ui.c.sub),
                                ui.lpMatch(topDp = 2)
                            )
                        }
                        resultsBox.addView(item, ui.lpMatch(bottomDp = 6))
                    }
                }
            },
            ui.lpMatch()
        )
        card.addView(resultsBox, ui.lpMatch(topDp = 10))
        return container
    }

    // ------------------------------------------------------------
    // Sub-tab 3: Văn khấn cổ truyền
    // ------------------------------------------------------------
    private fun buildPrayers(): View {
        val container = ui.col()
        val card = ui.card(container)
        card.addView(ui.tv("🙏 Văn Khấn Cổ Truyền", 15f, ui.c.text, bold = true))
        card.addView(
            ui.tv("Văn khấn mang tính tham khảo, có thể tùy chỉnh theo phong tục gia đình.", 12f, ui.c.sub),
            ui.lpMatch(topDp = 3, bottomDp = 8)
        )

        val bodyTv = ui.tv(Feng.PRAYERS.first().body, 13.5f, ui.c.text).apply {
            background = ui.rect(ui.c.field, 12, ui.c.border, 1)
            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
            setLineSpacing(ui.dp(3).toFloat(), 1.15f)
        }

        val spin = ui.spinner(Feng.PRAYERS.map { it.title }).apply {
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                    bodyTv.text = Feng.PRAYERS[pos].body
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
        card.addView(spin, ui.lpMatch(bottomDp = 8))
        card.addView(
            ui.btn("📋 Sao chép bài văn khấn này", ui.c.field, ui.c.accent) {
                val p = Feng.PRAYERS[spin.selectedItemPosition]
                val cm = ui.ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(p.title, p.body))
                ui.toast("Đã sao chép: ${p.title}")
            },
            ui.lpMatch(bottomDp = 10)
        )
        card.addView(bodyTv, ui.lpMatch())
        return container
    }

    // ------------------------------------------------------------
    // Sub-tab 4: Nhắc lịch Mùng 1/Rằm & Ngày giỗ cá nhân
    // ------------------------------------------------------------
    private fun buildEventsAndReminder(): View {
        val container = ui.col()
        val prefs = Prefs.get(ui.ctx)

        val c1 = ui.card(container)
        c1.addView(ui.tv("🔔 Nhắc lịch Mùng 1, Rằm & Ngày lễ", 15f, ui.c.text, bold = true))
        c1.addView(
            ui.tv("Tự động thông báo mỗi ngày vào khung giờ bạn chọn nếu trùng mùng 1, rằm, lễ lớn hoặc ngày giỗ cá nhân.", 12f, ui.c.sub),
            ui.lpMatch(topDp = 3, bottomDp = 8)
        )

        val remOn = ui.check("Bật nhắc lịch hằng ngày", prefs.getBoolean("rem_on", true)) { on ->
            if (on && Build.VERSION.SDK_INT >= 33) {
                askPerm(Manifest.permission.POST_NOTIFICATIONS) {
                    prefs.edit().putBoolean("rem_on", true).apply()
                    Reminders.schedule(ui.ctx)
                    ui.toast("Đã bật nhắc lịch")
                }
            } else {
                prefs.edit().putBoolean("rem_on", on).apply()
                Reminders.schedule(ui.ctx)
            }
        }
        c1.addView(remOn, ui.lpMatch())

        c1.addView(
            ui.check("Nhắc trước 1 ngày", prefs.getBoolean("rem_before", true)) { on ->
                prefs.edit().putBoolean("rem_before", on).apply()
            },
            ui.lpMatch(topDp = 2)
        )

        val hourRow = ui.row()
        hourRow.addView(ui.tv("Giờ nhắc mỗi ngày:", 13.5f, ui.c.text), ui.lpWeight(1f))
        val hours = (0..23).map { String.format("%02d:00", it) }
        val hourSpin = ui.spinner(hours).apply {
            setSelection(prefs.getInt("rem_hour", 7).coerceIn(0, 23))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                    prefs.edit().putInt("rem_hour", pos).apply()
                    Reminders.schedule(ui.ctx)
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
        hourRow.addView(hourSpin, LinearLayout.LayoutParams(ui.dp(120), LinearLayout.LayoutParams.WRAP_CONTENT))
        c1.addView(hourRow, ui.lpMatch(topDp = 8))

        c1.addView(
            ui.btn("Gửi thông báo thử ngay", ui.c.field, ui.c.accent) {
                if (Build.VERSION.SDK_INT >= 33) {
                    askPerm(Manifest.permission.POST_NOTIFICATIONS) {
                        Reminders.notifyNow(ui.ctx, isTest = true)
                    }
                } else {
                    Reminders.notifyNow(ui.ctx, isTest = true)
                }
            },
            ui.lpMatch(topDp = 10)
        )

        val c2 = ui.card(container)
        c2.addView(ui.tv("🕯️ Ngày giỗ & Sự kiện cá nhân", 15f, ui.c.text, bold = true))
        val titleIn = ui.input("Tên sự kiện (VD: Giỗ ông nội, Sinh nhật…)")
        c2.addView(titleIn, ui.lpMatch(topDp = 8))

        val dayIn = ui.input("Ngày (1–31)", number = true)
        val monIn = ui.input("Tháng (1–12)", number = true)
        val r = ui.row()
        r.addView(dayIn, ui.lpWeight(1f, rightDp = 8))
        r.addView(monIn, ui.lpWeight(1f))
        c2.addView(r, ui.lpMatch(topDp = 8))

        var isLunar = true
        c2.addView(ui.check("Tính theo Âm lịch", true) { isLunar = it }, ui.lpMatch(topDp = 6))

        c2.addView(
            ui.btn("Thêm sự kiện", ui.c.indigo, Color.WHITE) {
                val title = titleIn.text.toString()
                val d = dayIn.text.toString().trim().toIntOrNull() ?: 0
                val m = monIn.text.toString().trim().toIntOrNull() ?: 0
                if (Events.addCustom(ui.ctx, title, d, m, isLunar)) {
                    titleIn.setText("")
                    dayIn.setText("")
                    monIn.setText("")
                    renderEventList()
                    onEventsChanged()
                    ui.toast("Đã thêm sự kiện")
                } else {
                    ui.toast("Vui lòng nhập tên và ngày/tháng hợp lệ")
                }
            },
            ui.lpMatch(topDp = 8)
        )

        eventListBox = ui.col()
        c2.addView(eventListBox, ui.lpMatch(topDp = 10))
        renderEventList()

        return container
    }

    private fun renderEventList() {
        eventListBox.removeAllViews()
        val items = Events.loadCustom(ui.ctx)
        if (items.isEmpty()) {
            eventListBox.addView(ui.tv("Chưa có sự kiện cá nhân nào.", 12.5f, ui.c.sub))
            return
        }
        for (ev in items) {
            val row = ui.row().apply {
                background = ui.rect(ui.c.field, 10)
                setPadding(ui.dp(10), ui.dp(8), ui.dp(8), ui.dp(8))
            }
            val tag = if (ev.isLunar) "ÂL" else "DL"
            val label = ui.tv("${ev.title}\n${ev.day}/${ev.month} $tag", 13.5f, ui.c.text)
            val del = ui.btn("Xóa", ui.c.red, Color.WHITE) {
                Events.removeCustom(ui.ctx, ev.id)
                renderEventList()
                onEventsChanged()
            }
            row.addView(label, ui.lpWeight(1f, rightDp = 8))
            row.addView(del, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, ui.dp(34)))
            eventListBox.addView(row, ui.lpMatch(bottomDp = 6))
        }
    }
}
