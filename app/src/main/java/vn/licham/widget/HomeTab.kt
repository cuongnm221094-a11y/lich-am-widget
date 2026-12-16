package vn.licham.widget

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.time.YearMonth

/**
 * Tab 1: Lịch tháng Dương/Âm & Chi tiết ngày đang chọn.
 */
class HomeTab(private val ui: Ui) {

    private var ym: YearMonth = YearMonth.now()
    private var selected: LocalDate = LocalDate.now()

    private lateinit var monthTitle: TextView
    private lateinit var gridContainer: LinearLayout
    private lateinit var detailContainer: LinearLayout

    fun view(): View {
        val scroll = ScrollView(ui.ctx).apply { isFillViewport = true }
        val root = ui.col().apply {
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(18))
        }

        // Thẻ lịch tháng
        val calCard = ui.card(root)
        val nav = ui.row()
        val prevBtn = ui.btn("◀", Pal.FIELD, Pal.TEXT) {
            ym = ym.minusMonths(1)
            renderCalendar()
        }
        monthTitle = ui.tv("", 16f, Pal.TEXT, bold = true).apply {
            gravity = Gravity.CENTER
        }
        val nextBtn = ui.btn("▶", Pal.FIELD, Pal.TEXT) {
            ym = ym.plusMonths(1)
            renderCalendar()
        }
        val todayBtn = ui.btn("Hôm nay", Pal.INDIGO, Color.WHITE) {
            selected = LocalDate.now()
            ym = YearMonth.from(selected)
            renderCalendar()
            renderDetail()
        }

        nav.addView(prevBtn, LinearLayout.LayoutParams(ui.dp(42), ui.dp(38)))
        nav.addView(monthTitle, ui.lpWeight(1f))
        nav.addView(nextBtn, LinearLayout.LayoutParams(ui.dp(42), ui.dp(38)).apply { rightMargin = ui.dp(6) })
        nav.addView(todayBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, ui.dp(38)))
        calCard.addView(nav, ui.lpMatch(bottomDp = 10))

        // Tiêu đề thứ trong tuần
        val dowRow = ui.row()
        val labels = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        labels.forEachIndexed { idx, s ->
            val t = ui.tv(s, 11.5f, if (idx == 6) Pal.RED else Pal.SUB, bold = true).apply {
                gravity = Gravity.CENTER
            }
            dowRow.addView(t, ui.lpWeight(1f))
        }
        calCard.addView(dowRow, ui.lpMatch(bottomDp = 6))

        gridContainer = ui.col()
        calCard.addView(gridContainer, ui.lpMatch())

        // Thẻ chi tiết ngày chọn
        detailContainer = ui.card(root)

        scroll.addView(root)
        renderCalendar()
        renderDetail()
        return scroll
    }

    fun refresh() {
        renderCalendar()
        renderDetail()
    }

    private fun renderCalendar() {
        monthTitle.text = "Tháng ${ym.monthValue} / ${ym.year}"
        gridContainer.removeAllViews()

        val today = LocalDate.now()
        val firstDay = ym.atDay(1)
        val startOffset = firstDay.dayOfWeek.value - 1 // Monday = 0
        val daysInMonth = ym.lengthOfMonth()
        val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7

        var cursor = firstDay.minusDays(startOffset.toLong())
        var idx = 0
        while (idx < totalCells) {
            val row = ui.row()
            for (c in 0..6) {
                val cellDate = cursor
                val inMonth = cellDate.monthValue == ym.monthValue
                val isToday = cellDate == today
                val isSelected = cellDate == selected
                val lunar = Lunar.solarToLunar(cellDate)

                val cell = ui.col().apply {
                    gravity = Gravity.CENTER
                    setPadding(ui.dp(2), ui.dp(5), ui.dp(2), ui.dp(5))
                    background = when {
                        isSelected -> ui.rect(Pal.INDIGO, 10)
                        isToday -> ui.rect(Pal.FIELD, 10, Pal.ACCENT, 1)
                        else -> null
                    }
                    setOnClickListener {
                        selected = cellDate
                        if (cellDate.monthValue != ym.monthValue) {
                            ym = YearMonth.from(cellDate)
                        }
                        renderCalendar()
                        renderDetail()
                    }
                }

                val isSun = cellDate.dayOfWeek.value == 7
                val solarColor = when {
                    isSelected -> Color.WHITE
                    !inMonth -> Color.parseColor("#475569")
                    isSun -> Pal.RED
                    else -> Pal.TEXT
                }
                val lunarLabel = if (lunar.day == 1) "${lunar.day}/${lunar.month}" else "${lunar.day}"
                val lunarColor = when {
                    isSelected -> Color.parseColor("#FDE68A")
                    !inMonth -> Color.parseColor("#334155")
                    lunar.day == 1 || lunar.day == 15 -> Pal.AMBER
                    else -> Pal.SUB
                }

                cell.addView(ui.tv("${cellDate.dayOfMonth}", 14f, solarColor, bold = isToday || isSelected).apply {
                    gravity = Gravity.CENTER
                })
                cell.addView(ui.tv(lunarLabel, 10f, lunarColor, bold = lunar.day == 1 || lunar.day == 15).apply {
                    gravity = Gravity.CENTER
                })

                row.addView(cell, ui.lpWeight(1f))
                cursor = cursor.plusDays(1)
                idx++
            }
            gridContainer.addView(row, ui.lpMatch(bottomDp = 2))
        }
    }

    private fun renderDetail() {
        detailContainer.removeAllViews()
        val info = Lunar.summarize(selected)
        val notices = Events.noticesForDate(ui.ctx, selected)

        val header = "${Lunar.dayOfWeekVi(selected)}, ${selected.dayOfMonth}/${selected.monthValue}/${selected.year}"
        detailContainer.addView(ui.tv(header, 16f, Pal.TEXT, bold = true))
        detailContainer.addView(
            ui.tv("🌙 Âm lịch: ${info.lunar.fullText()} (Năm ${info.canChiYear})", 14.5f, Pal.AMBER, bold = true),
            ui.lpMatch(topDp = 4)
        )
        detailContainer.addView(
            ui.tv("• Ngày: ${info.canChiDay}   • Tháng: ${info.canChiMonth}", 13f, Pal.SUB),
            ui.lpMatch(topDp = 6)
        )
        info.solarTerm?.let { term ->
            detailContainer.addView(
                ui.tv("🌿 Tiết khí: $term", 13.5f, Pal.GREEN, bold = true),
                ui.lpMatch(topDp = 6)
            )
        }

        if (notices.isNotEmpty()) {
            detailContainer.addView(ui.tv("Sự kiện & Ngày lễ:", 13f, Pal.ACCENT, bold = true), ui.lpMatch(topDp = 10))
            for (n in notices) {
                detailContainer.addView(ui.tv(n, 13.5f, Pal.TEXT), ui.lpMatch(topDp = 4))
            }
        } else {
            detailContainer.addView(
                ui.tv("Không có ngày lễ hay sự kiện cá nhân trong ngày này.", 12.5f, Pal.SUB),
                ui.lpMatch(topDp = 8)
            )
        }
    }
}
