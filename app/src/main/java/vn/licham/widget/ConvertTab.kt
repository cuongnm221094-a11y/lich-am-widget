package vn.licham.widget

import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Tab 2: Đổi ngày Dương ↔ Âm đầy đủ thông tin Hoàng Đạo/Can Chi/Trực/Sao
 * + Bảng 24 Tiết Khí & Lời Khuyên Theo Mùa.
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
        c1.addView(ui.tv("☀️ Đổi Dương lịch → Âm lịch", 15.5f, ui.c.text, bold = true))
        val sDay = ui.input("Ngày", number = true).apply { setText("${today.dayOfMonth}") }
        val sMon = ui.input("Tháng", number = true).apply { setText("${today.monthValue}") }
        val sYear = ui.input("Năm", number = true).apply { setText("${today.year}") }
        val r1 = ui.row()
        r1.addView(sDay, ui.lpWeight(1f, rightDp = 6))
        r1.addView(sMon, ui.lpWeight(1f, rightDp = 6))
        r1.addView(sYear, ui.lpWeight(1.3f))
        c1.addView(r1, ui.lpMatch(topDp = 10))

        val res1 = ui.tv("", 13.5f, ui.c.amber, bold = false)
        val btnRow1 = ui.row()
        btnRow1.addView(
            ui.btn("Chuyển đổi & Tra cứu", ui.c.indigo, Color.WHITE) {
                val d = sDay.text.toString().trim().toIntOrNull()
                val m = sMon.text.toString().trim().toIntOrNull()
                val y = sYear.text.toString().trim().toIntOrNull()
                val date = try {
                    if (d != null && m != null && y != null && y in 1800..2200) LocalDate.of(y, m, d) else null
                } catch (_: Exception) {
                    null
                }
                if (date == null) {
                    res1.setTextColor(ui.c.red)
                    res1.text = "Ngày Dương lịch không hợp lệ (hỗ trợ năm 1800–2200)."
                } else {
                    res1.setTextColor(ui.c.text)
                    res1.text = formatLookup(date, showSolarHeader = false)
                }
            },
            ui.lpWeight(1f, rightDp = 8)
        )
        btnRow1.addView(
            ui.btn("Hôm nay", ui.c.field, ui.c.text) {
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
        c2.addView(ui.tv("🌙 Đổi Âm lịch → Dương lịch", 15.5f, ui.c.text, bold = true))
        val lDay = ui.input("Ngày ÂL", number = true).apply { setText("${todayLunar.day}") }
        val lMon = ui.input("Tháng ÂL", number = true).apply { setText("${todayLunar.month}") }
        val lYear = ui.input("Năm ÂL", number = true).apply { setText("${todayLunar.year}") }
        val r2 = ui.row()
        r2.addView(lDay, ui.lpWeight(1f, rightDp = 6))
        r2.addView(lMon, ui.lpWeight(1f, rightDp = 6))
        r2.addView(lYear, ui.lpWeight(1.3f))
        c2.addView(r2, ui.lpMatch(topDp = 10))

        var isLeap = todayLunar.isLeap
        val leapChk = ui.check("Tháng nhuận (nếu có)", isLeap) { isLeap = it }
        c2.addView(leapChk, ui.lpMatch(topDp = 6))

        val res2 = ui.tv("", 13.5f, ui.c.green, bold = false)
        c2.addView(
            ui.btn("Chuyển sang Dương lịch", ui.c.indigo, Color.WHITE) {
                val d = lDay.text.toString().trim().toIntOrNull()
                val m = lMon.text.toString().trim().toIntOrNull()
                val y = lYear.text.toString().trim().toIntOrNull()
                val solar = if (d != null && m != null && y != null) {
                    Lunar.lunarToSolar(d, m, y, isLeap)
                } else null
                if (solar == null) {
                    res2.setTextColor(ui.c.red)
                    res2.text = "Ngày Âm lịch không tồn tại (kiểm tra lại tháng nhuận hoặc ngày 30 tháng thiếu)."
                } else {
                    res2.setTextColor(ui.c.text)
                    res2.text = formatLookup(solar, showSolarHeader = true)
                }
            },
            ui.lpMatch(topDp = 8)
        )
        c2.addView(res2, ui.lpMatch(topDp = 10))

        // 3. 24 Tiết Khí & Lời khuyên theo mùa
        val c3 = ui.card(root)
        c3.addView(ui.tv("🌿 24 Tiết Khí & Lời Khuyên Theo Mùa", 15.5f, ui.c.text, bold = true))
        val (curTerm, nextTerm) = Lunar.currentAndNextSolarTerm(today)
        val daysToNext = ChronoUnit.DAYS.between(today, nextTerm.date)

        val curBox = ui.col().apply {
            background = ui.rect(ui.c.greenSoft, 12)
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
            addView(ui.tv("Đang trong tiết: ${curTerm.name}", 14f, ui.c.green, bold = true))
            addView(
                ui.tv("Bắt đầu từ ${curTerm.date.dayOfMonth}/${curTerm.date.monthValue}/${curTerm.date.year}", 12f, ui.c.sub),
                ui.lpMatch(topDp = 2)
            )
            addView(ui.tv(curTerm.advice, 12.5f, ui.c.text), ui.lpMatch(topDp = 4))
        }
        c3.addView(curBox, ui.lpMatch(topDp = 8))

        c3.addView(
            ui.tv(
                "Tiết kế tiếp: ${nextTerm.name} (${nextTerm.date.dayOfMonth}/${nextTerm.date.monthValue}/${nextTerm.date.year} • còn $daysToNext ngày)",
                13f,
                ui.c.amber,
                bold = true
            ),
            ui.lpMatch(topDp = 8)
        )

        val listBox = ui.col().apply { visibility = View.GONE }
        var expanded = false
        lateinit var toggleBtn: android.widget.Button
        toggleBtn = ui.btn("Xem đủ 24 tiết khí năm ${today.year} ▾", ui.c.field, ui.c.accent) {
            expanded = !expanded
            if (expanded && listBox.childCount == 0) {
                val allTerms = Lunar.solarTermsOfYear(today.year)
                for (t in allTerms) {
                    val isCurrent = t.name == curTerm.name && t.date == curTerm.date
                    val row = ui.col().apply {
                        background = ui.rect(if (isCurrent) ui.c.indigoSoft else ui.c.field, 10)
                        setPadding(ui.dp(10), ui.dp(7), ui.dp(10), ui.dp(7))
                        addView(
                            ui.tv(
                                "${t.name} — ${t.date.dayOfMonth}/${t.date.monthValue}/${t.date.year}",
                                13f,
                                if (isCurrent) ui.c.accent else ui.c.text,
                                bold = true
                            )
                        )
                        addView(ui.tv(t.advice, 11.5f, ui.c.sub), ui.lpMatch(topDp = 2))
                    }
                    listBox.addView(row, ui.lpMatch(bottomDp = 6))
                }
            }
            listBox.visibility = if (expanded) View.VISIBLE else View.GONE
            toggleBtn.text = if (expanded) "Thu gọn 24 tiết khí ▴" else "Xem đủ 24 tiết khí năm ${today.year} ▾"
        }
        c3.addView(toggleBtn, ui.lpMatch(topDp = 8))
        c3.addView(listBox, ui.lpMatch(topDp = 8))

        scroll.addView(root)
        return scroll
    }

    private fun formatLookup(date: LocalDate, showSolarHeader: Boolean): String {
        val info = Lunar.summarize(date)
        val diff = ChronoUnit.DAYS.between(LocalDate.now(), date)
        val diffTxt = when {
            diff == 0L -> "Hôm nay"
            diff > 0L -> "Còn $diff ngày nữa"
            else -> "Cách đây ${-diff} ngày"
        }
        val hdTxt = if (info.isHoangDao) "✨ Ngày Hoàng Đạo (${info.hoangDaoName})" else "🌑 Ngày Hắc Đạo (${info.hoangDaoName})"
        return buildString {
            if (showSolarHeader) {
                append("☀️ Dương lịch: ${Lunar.dayOfWeekVi(date)}, ${date.dayOfMonth}/${date.monthValue}/${date.year} ($diffTxt)\n")
                append("🌙 Âm lịch: ${info.lunar.fullText()} • Năm ${info.canChiYear}\n")
            } else {
                append("🌙 Âm lịch: ${info.lunar.fullText()} • Năm ${info.canChiYear}\n")
                append("☀️ ${Lunar.dayOfWeekVi(date)} • $diffTxt\n")
            }
            append("$hdTxt\n")
            append("• Can Chi ngày: ${info.canChiDay} • Nạp âm: ${info.napAm}\n")
            append("• Trực ${info.truc} • Sao ${info.sao} • ${info.lucDieu}\n")
            append("• Hỷ Thần: ${info.hyThan} • Tài Thần: ${info.taiThan}\n")
            append("• Tuổi xung: ${info.xungKhac}")
            info.solarTerm?.let { append("\n🌿 Tiết khí: $it") }
            for (w in info.warnings) {
                append("\n⚠️ $w")
            }
        }
    }
}
