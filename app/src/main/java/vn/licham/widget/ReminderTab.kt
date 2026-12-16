package vn.licham.widget

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.view.View
import android.widget.AdapterView
import android.widget.LinearLayout
import android.widget.ScrollView

/**
 * Tab 3: Cài đặt nhắc lịch Mùng 1, Rằm, ngày lễ và danh sách ngày giỗ / sự kiện cá nhân.
 */
class ReminderTab(
    private val ui: Ui,
    private val askPerm: (String, () -> Unit) -> Unit,
    private val onEventsChanged: () -> Unit
) {

    private lateinit var listBox: LinearLayout

    fun view(): View {
        val scroll = ScrollView(ui.ctx).apply { isFillViewport = true }
        val root = ui.col().apply {
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(18))
        }
        val prefs = Prefs.get(ui.ctx)

        // 1. Cấu hình nhắc lịch
        val c1 = ui.card(root)
        c1.addView(ui.tv("🔔 Nhắc lịch Mùng 1, Rằm & Ngày lễ", 15.5f, Pal.TEXT, bold = true))
        c1.addView(
            ui.tv("Tự động thông báo mỗi ngày vào khung giờ bạn chọn nếu trùng mùng 1, rằm, lễ lớn hoặc ngày giỗ cá nhân.", 12.5f, Pal.SUB),
            ui.lpMatch(topDp = 4, bottomDp = 8)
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

        val remBefore = ui.check("Nhắc trước 1 ngày (ví dụ báo trước tối/sáng hôm trước)", prefs.getBoolean("rem_before", true)) { on ->
            prefs.edit().putBoolean("rem_before", on).apply()
        }
        c1.addView(remBefore, ui.lpMatch(topDp = 2))

        val hourRow = ui.row()
        hourRow.addView(ui.tv("Giờ nhắc mỗi ngày:", 13.5f, Pal.TEXT), ui.lpWeight(1f))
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
            ui.btn("Gửi thông báo thử ngay", Pal.FIELD, Pal.ACCENT) {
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

        // 2. Thêm sự kiện / ngày giỗ cá nhân
        val c2 = ui.card(root)
        c2.addView(ui.tv("🕯️ Ngày giỗ & Sự kiện cá nhân", 15.5f, Pal.TEXT, bold = true))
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
            ui.btn("Thêm sự kiện", Pal.INDIGO, Color.WHITE) {
                val title = titleIn.text.toString()
                val d = dayIn.text.toString().trim().toIntOrNull() ?: 0
                val m = monIn.text.toString().trim().toIntOrNull() ?: 0
                if (Events.addCustom(ui.ctx, title, d, m, isLunar)) {
                    titleIn.setText("")
                    dayIn.setText("")
                    monIn.setText("")
                    renderList()
                    onEventsChanged()
                    ui.toast("Đã thêm sự kiện")
                } else {
                    ui.toast("Vui lòng nhập tên và ngày/tháng hợp lệ")
                }
            },
            ui.lpMatch(topDp = 8)
        )

        listBox = ui.col()
        c2.addView(listBox, ui.lpMatch(topDp = 10))
        renderList()

        scroll.addView(root)
        return scroll
    }

    private fun renderList() {
        listBox.removeAllViews()
        val items = Events.loadCustom(ui.ctx)
        if (items.isEmpty()) {
            listBox.addView(ui.tv("Chưa có sự kiện cá nhân nào.", 12.5f, Pal.SUB))
            return
        }
        for (ev in items) {
            val row = ui.row().apply {
                background = ui.rect(Pal.FIELD, 10)
                setPadding(ui.dp(10), ui.dp(8), ui.dp(8), ui.dp(8))
            }
            val tag = if (ev.isLunar) "ÂL" else "DL"
            val label = ui.tv("${ev.title}\n${ev.day}/${ev.month} $tag", 13.5f, Pal.TEXT)
            val del = ui.btn("Xóa", Color.parseColor("#7F1D1D"), Color.WHITE) {
                Events.removeCustom(ui.ctx, ev.id)
                renderList()
                onEventsChanged()
            }
            row.addView(label, ui.lpWeight(1f, rightDp = 8))
            row.addView(del, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, ui.dp(34)))
            listBox.addView(row, ui.lpMatch(bottomDp = 6))
        }
    }
}
