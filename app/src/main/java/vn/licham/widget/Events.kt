package vn.licham.widget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Quản lý các ngày lễ cố định Việt Nam (Âm & Dương lịch) và sự kiện / ngày giỗ cá nhân.
 */
object Events {

    data class CustomEvent(
        val id: Long,
        val title: String,
        val day: Int,
        val month: Int,
        val isLunar: Boolean
    )

    private val SOLAR_HOLIDAYS = mapOf(
        (1 to 1) to "Tết Dương lịch",
        (14 to 2) to "Lễ Tình nhân (Valentine)",
        (8 to 3) to "Quốc tế Phụ nữ",
        (30 to 4) to "Giải phóng miền Nam",
        (1 to 5) to "Quốc tế Lao động",
        (1 to 6) to "Quốc tế Thiếu nhi",
        (2 to 9) to "Quốc khánh Việt Nam",
        (20 to 10) to "Ngày Phụ nữ Việt Nam",
        (20 to 11) to "Ngày Nhà giáo Việt Nam",
        (24 to 12) to "Lễ Giáng sinh"
    )

    private val LUNAR_HOLIDAYS = mapOf(
        (1 to 1) to "Mùng 1 Tết Nguyên Đán",
        (2 to 1) to "Mùng 2 Tết Nguyên Đán",
        (3 to 1) to "Mùng 3 Tết Nguyên Đán",
        (15 to 1) to "Rằm tháng Giêng (Tết Nguyên Tiêu)",
        (3 to 3) to "Tết Hàn Thực",
        (10 to 3) to "Giỗ Tổ Hùng Vương",
        (15 to 4) to "Lễ Phật Đản",
        (5 to 5) to "Tết Đoan Ngọ",
        (15 to 7) to "Lễ Vu Lan (Rằm tháng 7)",
        (15 to 8) to "Tết Trung Thu",
        (23 to 12) to "Ông Công Ông Táo"
    )

    fun loadCustom(ctx: Context): List<CustomEvent> {
        val raw = Prefs.get(ctx).getString("custom_events", "[]") ?: "[]"
        val list = mutableListOf<CustomEvent>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title", "").trim()
                val day = o.optInt("day", 0)
                val month = o.optInt("month", 0)
                val isLunar = o.optBoolean("lunar", true)
                val id = o.optLong("id", i.toLong() + 1)
                if (title.isNotEmpty() && day in 1..31 && month in 1..12) {
                    list.add(CustomEvent(id, title, day, month, isLunar))
                }
            }
        } catch (_: Exception) {
            // Bỏ qua JSON lỗi nếu có
        }
        return list.sortedWith(compareBy({ !it.isLunar }, { it.month }, { it.day }))
    }

    private fun saveCustom(ctx: Context, list: List<CustomEvent>) {
        val arr = JSONArray()
        for (ev in list) {
            arr.put(
                JSONObject()
                    .put("id", ev.id)
                    .put("title", ev.title)
                    .put("day", ev.day)
                    .put("month", ev.month)
                    .put("lunar", ev.isLunar)
            )
        }
        Prefs.get(ctx).edit().putString("custom_events", arr.toString()).apply()
    }

    fun addCustom(ctx: Context, title: String, day: Int, month: Int, isLunar: Boolean): Boolean {
        val clean = title.trim().take(60)
        if (clean.isEmpty() || month !in 1..12) return false
        val maxDay = if (isLunar) 30 else 31
        if (day !in 1..maxDay) return false
        val current = loadCustom(ctx).toMutableList()
        if (current.size >= 100) return false
        current.add(CustomEvent(System.currentTimeMillis(), clean, day, month, isLunar))
        saveCustom(ctx, current)
        return true
    }

    fun removeCustom(ctx: Context, id: Long) {
        val next = loadCustom(ctx).filterNot { it.id == id }
        saveCustom(ctx, next)
    }

    fun noticesForDate(ctx: Context, date: LocalDate, includeCustom: Boolean = true): List<String> {
        val lunar = Lunar.solarToLunar(date)
        val out = mutableListOf<String>()

        SOLAR_HOLIDAYS[date.dayOfMonth to date.monthValue]?.let {
            out.add("🎉 $it (${date.dayOfMonth}/${date.monthValue} DL)")
        }

        if (!lunar.isLeap) {
            LUNAR_HOLIDAYS[lunar.day to lunar.month]?.let {
                out.add("🏮 $it (${lunar.day}/${lunar.month} ÂL)")
            }
        }

        if (lunar.day == 1 && (lunar.month != 1 || lunar.isLeap)) {
            out.add("🌑 Mùng 1 tháng ${lunar.month}${if (lunar.isLeap) " nhuận" else ""} Âm lịch")
        } else if (lunar.day == 15 && lunar.month !in setOf(1, 4, 7, 8)) {
            out.add("🌕 Rằm tháng ${lunar.month}${if (lunar.isLeap) " nhuận" else ""} Âm lịch")
        }

        if (includeCustom) {
            for (ev in loadCustom(ctx)) {
                val match = if (ev.isLunar) {
                    !lunar.isLeap && ev.day == lunar.day && ev.month == lunar.month
                } else {
                    ev.day == date.dayOfMonth && ev.month == date.monthValue
                }
                if (match) {
                    val tag = if (ev.isLunar) "ÂL" else "DL"
                    out.add("🕯️ ${ev.title} (${ev.day}/${ev.month} $tag)")
                }
            }
        }

        return out
    }
}
