package vn.licham.widget

import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Tab 2: Đổi ngày Dương lịch ↔ Âm lịch hai chiều (hỗ trợ tháng nhuận).
 */
class ConvertTab(private val ui: Ui) {

    fun view(): View {
        val scroll = ScrollView(ui.ctx).apply { isFillViewport = true }
        val root = ui.col().apply {
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(18))
        }

        val today = LocalDate.now()
        val todayLunar = Lunar.solarToLunar(today)

        // 1. Dương -> Âm
        val c1 = ui.card(root)
        c1.addView(ui.tv("☀️ Đổi Dương lịch → Âm lịch", 15.5f, Pal.TEXT, bold = true))
        val sDay = ui.input("Ngày", number = true).apply { setText("${today.dayOfMonth}") }
        val sMon = ui.input("Tháng", number = true).apply { setText("${today.monthValue}") }
        val sYear = ui.input("Năm", number = true).apply { setText("${today.year}") }
        val r1 = ui.row()
        r1.addView(sDay, ui.lpWeight(1f, rightDp = 6))
        r1.addView(sMon, ui.lpWeight(1f, rightDp = 6))
        r1.addView(sYear, ui.lpWeight(1.3f))
        c1.addView(r1, ui.lpMatch(topDp = 10))

        val res1 = ui.tv("", 14f, Pal.AMBER, bold = true)
        val btnRow1 = ui.row()
        btnRow1.addView(
            ui.btn("Chuyển sang Âm lịch", Pal.INDIGO, Color.WHITE) {
                val d = sDay.text.toString().trim().toIntOrNull()
                val m = sMon.text.toString().trim().toIntOrNull()
                val y = sYear.text.toString().trim().toIntOrNull()
                val date = try {
                    if (d != null && m != null && y != null && y in 1800..2200) LocalDate.of(y, m, d) else null
                } catch (_: Exception) {
                    null
                }
                if (date == null) {
                    res1.setTextColor(Pal.RED)
                    res1.text = "Ngày Dương lịch không hợp lệ (hỗ trợ năm 1800–2200)."
                } else {
                    val info = Lunar.summarize(date)
                    val diff = ChronoUnit.DAYS.between(LocalDate.now(), date)
                    val diffTxt = when {
                        diff == 0L -> "Hôm nay"
                        diff > 0L -> "Còn $diff ngày nữa"
                        else -> "Cách đây ${-diff} ngày"
                    }
                    res1.setTextColor(Pal.AMBER)
                    res1.text = buildString {
                        append("🌙 ${info.lunar.fullText()} Âm lịch\n")
                        append("${Lunar.dayOfWeekVi(date)} • $diffTxt\n")
                        append("Ngày ${info.canChiDay}, tháng ${info.canChiMonth}, năm ${info.canChiYear}")
                        info.solarTerm?.let { append("\n🌿 Tiết khí: $it") }
                    }
                }
            },
            ui.lpWeight(1f, rightDp = 8)
        )
        btnRow1.addView(
            ui.btn("Hôm nay", Pal.FIELD, Pal.TEXT) {
                val n = LocalDate.now()
                sDay.setText("${n.dayOfMonth}")
                sMon.setText("${n.monthValue}")
                sYear.setText("${n.year}")
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        c1.addView(btnRow1, ui.lpMatch(topDp = 10))
        c1.addView(res1, ui.lpMatch(topDp = 10))

        // 2. Âm -> Dương
        val c2 = ui.card(root)
        c2.addView(ui.tv("🌙 Đổi Âm lịch → Dương lịch", 15.5f, Pal.TEXT, bold = true))
        val lDay = ui.input("Ngày ÂL", number = true).apply { setText("${todayLunar.day}") }
        val lMon = ui.input("Tháng ÂL", number = true).apply { setText("${todayLunar.month}") }
        val lYear = ui.input("Năm ÂL", number = true).apply { setText("${todayLunar.year}") }
        val r2 = ui.row()
        r2.addView(lDay, ui.lpWeight(1f, rightDp = 6))
        r2.addView(lMon, ui.lpWeight(1f, rightDp = 6))
        r2.addView(lYear, ui.lpWeight(1.3f))
        c2.addView(r2, ui.lpMatch(topDp = 10))

        var isLeap = todayLunar.isLeap
        val leapChk = ui.check("Tháng nhuận", isLeap) { isLeap = it }
        c2.addView(leapChk, ui.lpMatch(topDp = 6))

        val res2 = ui.tv("", 14f, Pal.GREEN, bold = true)
        c2.addView(
            ui.btn("Chuyển sang Dương lịch", Pal.INDIGO, Color.WHITE) {
                val d = lDay.text.toString().trim().toIntOrNull()
                val m = lMon.text.toString().trim().toIntOrNull()
                val y = lYear.text.toString().trim().toIntOrNull()
                val solar = if (d != null && m != null && y != null) {
                    Lunar.lunarToSolar(d, m, y, isLeap)
                } else null
                if (solar == null) {
                    res2.setTextColor(Pal.RED)
                    res2.text = "Ngày Âm lịch không tồn tại (kiểm tra lại tháng nhuận hoặc ngày 30 tháng thiếu)."
                } else {
                    val info = Lunar.summarize(solar)
                    res2.setTextColor(Pal.GREEN)
                    res2.text = buildString {
                        append("☀️ ${Lunar.dayOfWeekVi(solar)}, ${solar.dayOfMonth}/${solar.monthValue}/${solar.year}\n")
                        append("Ngày ${info.canChiDay}, tháng ${info.canChiMonth}, năm ${info.canChiYear}")
                    }
                }
            },
            ui.lpMatch(topDp = 8)
        )
        c2.addView(res2, ui.lpMatch(topDp = 10))

        scroll.addView(root)
        return scroll
    }
}
