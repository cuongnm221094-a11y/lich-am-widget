package vn.licham.widget

import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * Tab 1: Thẻ Hero Thời tiết/AQI + Lịch tháng Dương/Âm + Chi tiết ngày đầy đủ
 * (Hoàng Đạo/Hắc Đạo, Giờ Hoàng Đạo, Trực, 28 Sao, Lục Diệu, Nạp Âm, Tuổi Xung, Hỷ/Tài Thần, Tam Nương/Nguyệt Kỵ).
 */
class HomeTab(
    private val ui: Ui,
    private val onRefreshWeather: () -> Unit
) {

    private var ym: YearMonth = YearMonth.now()
    private var selected: LocalDate = LocalDate.now()

    private lateinit var heroContainer: LinearLayout
    private lateinit var monthTitle: TextView
    private lateinit var gridContainer: LinearLayout
    private lateinit var detailContainer: LinearLayout

    fun view(): View {
        val scroll = ScrollView(ui.ctx).apply { isFillViewport = true }
        val root = ui.col().apply {
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(18))
        }

        // 1. Thẻ Hero Thời tiết & AQI hiện tại
        heroContainer = ui.card(root)

        // 2. Thẻ Lịch tháng
        val calCard = ui.card(root)
        val nav = ui.row()
        val prevBtn = ui.btn("◀", ui.c.field, ui.c.text) {
            ym = ym.minusMonths(1)
            renderCalendar()
        }
        monthTitle = ui.tv("", 16f, ui.c.text, bold = true).apply {
            gravity = Gravity.CENTER
        }
        val nextBtn = ui.btn("▶", ui.c.field, ui.c.text) {
            ym = ym.plusMonths(1)
            renderCalendar()
        }
        val todayBtn = ui.btn("Hôm nay", ui.c.indigo, Color.WHITE) {
            selected = LocalDate.now()
            ym = YearMonth.from(selected)
            renderCalendar()
            renderDetail()
        }

        nav.addView(prevBtn, LinearLayout.LayoutParams(ui.dp(40), ui.dp(36)))
        nav.addView(monthTitle, ui.lpWeight(1f))
        nav.addView(nextBtn, LinearLayout.LayoutParams(ui.dp(40), ui.dp(36)).apply { rightMargin = ui.dp(6) })
        nav.addView(todayBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, ui.dp(36)))
        calCard.addView(nav, ui.lpMatch(bottomDp = 10))

        val dowRow = ui.row()
        val labels = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        labels.forEachIndexed { idx, s ->
            val t = ui.tv(s, 11.5f, if (idx == 6) ui.c.red else ui.c.sub, bold = true).apply {
                gravity = Gravity.CENTER
            }
            dowRow.addView(t, ui.lpWeight(1f))
        }
        calCard.addView(dowRow, ui.lpMatch(bottomDp = 6))

        gridContainer = ui.col()
        calCard.addView(gridContainer, ui.lpMatch())

        // 3. Thẻ Chi tiết ngày chọn
        detailContainer = ui.card(root)

        scroll.addView(root)
        renderHero()
        renderCalendar()
        renderDetail()
        return scroll
    }

    fun refresh() {
        renderHero()
        renderCalendar()
        renderDetail()
    }

    private fun renderHero() {
        heroContainer.removeAllViews()
        val today = LocalDate.now()
        val info = Lunar.summarize(today)
        val w = Weather.cached(ui.ctx)
        val place = w?.city?.takeIf { it.isNotBlank() } ?: Prefs.place(ui.ctx)

        val topRow = ui.row()
        val left = ui.col().apply {
            addView(
                ui.tv(
                    "🌙 ${info.lunar.shortText()} ÂL • Năm ${info.canChiYear}",
                    14.5f,
                    ui.c.amber,
                    bold = true
                )
            )
            addView(
                ui.tv(
                    "${Lunar.dayOfWeekVi(today)}, ${today.dayOfMonth}/${today.monthValue}/${today.year} • ${info.canChiDay}",
                    12.5f,
                    ui.c.sub
                ),
                ui.lpMatch(topDp = 2)
            )
            addView(
                ui.tv("📍 $place", 12.5f, ui.c.text, bold = true),
                ui.lpMatch(topDp = 4)
            )
        }
        topRow.addView(left, ui.lpWeight(1f, rightDp = 8))

        val right = ui.col().apply {
            gravity = Gravity.END
            val tempStr = if (w != null && !w.temp.isNaN()) "${Weather.icon(w.wmoCode)} ${w.temp.roundToInt()}°" else "☀️ --°"
            addView(ui.tv(tempStr, 22f, ui.c.text, bold = true))
            val refreshBtn = ui.btn("🔄 Cập nhật", ui.c.field, ui.c.accent) {
                onRefreshWeather()
            }.apply {
                textSize = 11f
                setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4))
            }
            addView(refreshBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, ui.dp(30)).apply {
                topMargin = ui.dp(4)
            })
        }
        topRow.addView(right)
        heroContainer.addView(topRow, ui.lpMatch())

        if (w != null) {
            val details = buildList {
                add(Weather.desc(w.wmoCode))
                if (w.humidity >= 0) add("Ẩm ${w.humidity}%")
                if (!w.windKmh.isNaN()) add("Gió ${w.windKmh.roundToInt()} km/h")
                if (w.aqi >= 0) {
                    val (dot, lvl, _) = Weather.aqiInfo(w.aqi)
                    add("$dot AQI ${w.aqi} ($lvl)")
                }
            }.joinToString(" • ")
            heroContainer.addView(ui.tv(details, 12f, ui.c.sub), ui.lpMatch(topDp = 6))
            val srcLine = if (w.note.isNotBlank()) "Nguồn: ${w.note}" else "Nguồn thời tiết: ${w.sourceTitle}"
            heroContainer.addView(ui.tv(srcLine, 11f, ui.c.sub), ui.lpMatch(topDp = 2))
        } else {
            heroContainer.addView(
                ui.tv("Chưa có dữ liệu thời tiết — nhấn Cập nhật để tải từ ${Prefs.weatherSource(ui.ctx).title}.", 12f, ui.c.sub),
                ui.lpMatch(topDp = 6)
            )
        }
    }

    private fun renderCalendar() {
        monthTitle.text = "Tháng ${ym.monthValue} / ${ym.year}"
        gridContainer.removeAllViews()

        val today = LocalDate.now()
        val firstDay = ym.atDay(1)
        val startOffset = firstDay.dayOfWeek.value - 1
        val daysInMonth = ym.lengthOfMonth()
        val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7
        val mutedColor = if (ui.c.isDark) Color.parseColor("#475569") else Color.parseColor("#94A3B8")
        val mutedLunar = if (ui.c.isDark) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")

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
                        isSelected -> ui.rect(ui.c.indigo, 10)
                        isToday -> ui.rect(ui.c.indigoSoft, 10, ui.c.accent, 1)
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
                    !inMonth -> mutedColor
                    isSun -> ui.c.red
                    else -> ui.c.text
                }
                val lunarLabel = if (lunar.day == 1) "${lunar.day}/${lunar.month}" else "${lunar.day}"
                val lunarColor = when {
                    isSelected -> Color.parseColor("#FDE68A")
                    !inMonth -> mutedLunar
                    lunar.day == 1 || lunar.day == 15 -> ui.c.amber
                    else -> ui.c.sub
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

        val headRow = ui.row()
        val header = "${Lunar.dayOfWeekVi(selected)}, ${selected.dayOfMonth}/${selected.monthValue}/${selected.year}"
        headRow.addView(ui.tv(header, 15.5f, ui.c.text, bold = true), ui.lpWeight(1f, rightDp = 8))

        val hdBadge = if (info.isHoangDao) {
            ui.pill("✨ Hoàng Đạo (${info.hoangDaoName})", ui.c.greenSoft, ui.c.green)
        } else {
            ui.pill("🌑 Hắc Đạo (${info.hoangDaoName})", ui.c.redSoft, ui.c.red)
        }
        headRow.addView(hdBadge)
        detailContainer.addView(headRow, ui.lpMatch())

        detailContainer.addView(
            ui.tv("🌙 Âm lịch: ${info.lunar.fullText()} • Năm ${info.canChiYear}", 14f, ui.c.amber, bold = true),
            ui.lpMatch(topDp = 4)
        )

        info.solarTerm?.let { term ->
            detailContainer.addView(
                ui.tv("🌿 Giao tiết khí: $term", 13f, ui.c.green, bold = true),
                ui.lpMatch(topDp = 4)
            )
        }

        // Cảnh báo Tam Nương / Nguyệt Kỵ
        for (warn in info.warnings) {
            val box = ui.tv("⚠️ $warn", 12.5f, ui.c.red, bold = true).apply {
                background = ui.rect(ui.c.redSoft, 10)
                setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6))
            }
            detailContainer.addView(box, ui.lpMatch(topDp = 8))
        }

        // 2 hàng x 2 ô thông tin chi tiết
        val grid1 = ui.row()
        grid1.addView(infoTile("Can Chi & Nạp Âm", "Ngày ${info.canChiDay}\nTháng ${info.canChiMonth}\n${info.napAm}"), ui.lpWeight(1f, rightDp = 6))
        grid1.addView(infoTile("Trực & Nhị Thập Bát Tú", "Trực ${info.truc}\nSao ${info.sao}\n${info.lucDieu}"), ui.lpWeight(1f))
        detailContainer.addView(grid1, ui.lpMatch(topDp = 10))

        val grid2 = ui.row()
        grid2.addView(infoTile("Hướng Xuất Hành", "Hỷ Thần: ${info.hyThan}\nTài Thần: ${info.taiThan}"), ui.lpWeight(1f, rightDp = 6))
        grid2.addView(infoTile("Tuổi Xung Khắc", info.xungKhac), ui.lpWeight(1f))
        detailContainer.addView(grid2, ui.lpMatch(topDp = 6))

        // Giờ Hoàng Đạo
        val gioBox = ui.col().apply {
            background = ui.rect(ui.c.field, 10, ui.c.border, 1)
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            addView(ui.tv("⏰ GIỜ HOÀNG ĐẠO (TỐT)", 11.5f, ui.c.accent, bold = true))
            addView(ui.tv(info.gioHoangDao, 12.5f, ui.c.text), ui.lpMatch(topDp = 3))
            addView(ui.tv("Giờ Hắc Đạo: ${info.gioHacDao}", 11.5f, ui.c.sub), ui.lpMatch(topDp = 4))
        }
        detailContainer.addView(gioBox, ui.lpMatch(topDp = 8))

        // Sự kiện / Ngày lễ
        if (notices.isNotEmpty()) {
            detailContainer.addView(ui.tv("Sự kiện & Ngày lễ:", 12.5f, ui.c.accent, bold = true), ui.lpMatch(topDp = 10))
            for (n in notices) {
                detailContainer.addView(ui.tv(n, 13f, ui.c.text), ui.lpMatch(topDp = 3))
            }
        }
    }

    private fun infoTile(label: String, value: String): LinearLayout = ui.col().apply {
        background = ui.rect(ui.c.field, 10, ui.c.border, 1)
        setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
        addView(ui.tv(label, 11f, ui.c.sub, bold = true))
        addView(ui.tv(value, 12.5f, ui.c.text), ui.lpMatch(topDp = 3))
    }
}
