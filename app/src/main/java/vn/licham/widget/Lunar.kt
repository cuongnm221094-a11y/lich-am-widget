package vn.licham.widget

import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * Thuật toán Lịch Âm Việt Nam (múi giờ UTC+7) dựa trên công thức thiên văn Jean Meeus / Hồ Ngọc Đức.
 * Hoạt động hoàn toàn offline, không phụ thuộc thư viện ngoài.
 */
object Lunar {

    data class LunarDate(
        val day: Int,
        val month: Int,
        val year: Int,
        val isLeap: Boolean
    ) {
        fun shortText(): String =
            if (isLeap) "$day/$month N" else "$day/$month"

        fun fullText(): String =
            if (isLeap) "$day/$month (nhuận)/$year" else "$day/$month/$year"
    }

    data class DaySummary(
        val solar: LocalDate,
        val lunar: LunarDate,
        val canChiDay: String,
        val canChiMonth: String,
        val canChiYear: String,
        val solarTerm: String?
    )

    val CAN = arrayOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
    val CHI = arrayOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")

    val SOLAR_TERMS = arrayOf(
        "Xuân phân", "Thanh minh", "Cốc vũ", "Lập hạ", "Tiểu mãn", "Mang chủng",
        "Hạ chí", "Tiểu thử", "Đại thử", "Lập thu", "Xử thử", "Bạch lộ",
        "Thu phân", "Hàn lộ", "Sương giáng", "Lập đông", "Tiểu tuyết", "Đại tuyết",
        "Đông chí", "Tiểu hàn", "Đại hàn", "Lập xuân", "Vũ thủy", "Kinh trập"
    )

    private const val VN_TZ = 7.0

    fun jdFromDate(dd: Int, mm: Int, yy: Int): Int {
        val a = (14 - mm) / 12
        val y = yy + 4800 - a
        val m = mm + 12 * a - 3
        var jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
        if (jd < 2299161) {
            jd = dd + (153 * m + 2) / 5 + 365 * y + y / 4 - 32083
        }
        return jd
    }

    fun jdToDate(jd: Int): IntArray {
        val a: Int
        val b: Int
        val c: Int
        if (jd > 2299160) {
            a = jd + 32044
            b = (4 * a + 3) / 146097
            c = a - (b * 146097) / 4
        } else {
            b = 0
            c = jd + 32082
        }
        val d = (4 * c + 3) / 1461
        val e = c - (1461 * d) / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = b * 100 + d - 4800 + m / 10
        return intArrayOf(day, month, year)
    }

    private fun newMoon(k: Int): Double {
        val t = k / 1236.85
        val t2 = t * t
        val t3 = t2 * t
        val dr = PI / 180.0
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
        jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
        val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
        val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
        val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
        var c1 = (0.1734 - 0.000393 * t) * sin(m * dr) + 0.0021 * sin(2 * dr * m)
        c1 = c1 - 0.4068 * sin(mpr * dr) + 0.0161 * sin(dr * 2 * mpr)
        c1 -= 0.0004 * sin(dr * 3 * mpr)
        c1 = c1 + 0.0104 * sin(dr * 2 * f) - 0.0051 * sin(dr * (m + mpr))
        c1 = c1 - 0.0074 * sin(dr * (m - mpr)) + 0.0004 * sin(dr * (2 * f + m))
        c1 = c1 - 0.0004 * sin(dr * (2 * f - m)) - 0.0006 * sin(dr * (2 * f + mpr))
        c1 = c1 + 0.0010 * sin(dr * (2 * f - mpr)) + 0.0005 * sin(dr * (2 * mpr + m))
        val deltaT = if (t < -11) {
            0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
        } else {
            -0.000278 + 0.000265 * t + 0.000262 * t2
        }
        return jd1 + c1 - deltaT
    }

    private fun getNewMoonDay(k: Int, timeZone: Double = VN_TZ): Int =
        floor(newMoon(k) + 0.5 + timeZone / 24.0).toInt()

    private fun sunLongitudeRad(jdn: Double): Double {
        val t = (jdn - 2451545.0) / 36525.0
        val t2 = t * t
        val dr = PI / 180.0
        val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
        val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
        var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m)
        dl += (0.019993 - 0.000101 * t) * sin(dr * 2 * m) + 0.000290 * sin(dr * 3 * m)
        var l = (l0 + dl) * dr
        l -= PI * 2 * floor(l / (PI * 2))
        return l
    }

    private fun getSunLongitude12(dayNumber: Int, timeZone: Double = VN_TZ): Int =
        floor(sunLongitudeRad(dayNumber - 0.5 - timeZone / 24.0) / PI * 6.0).toInt()

    private fun getSunLongitude24(dayNumber: Int, timeZone: Double = VN_TZ): Int =
        floor(sunLongitudeRad(dayNumber - 0.5 - timeZone / 24.0) / PI * 12.0).toInt()

    private fun getLunarMonth11(yy: Int, timeZone: Double = VN_TZ): Int {
        val off = jdFromDate(31, 12, yy) - 2415021
        val k = floor(off / 29.530588853).toInt()
        var nm = getNewMoonDay(k, timeZone)
        val sunLong = getSunLongitude12(nm, timeZone)
        if (sunLong >= 9) {
            nm = getNewMoonDay(k - 1, timeZone)
        }
        return nm
    }

    private fun getLeapMonthOffset(a11: Int, timeZone: Double = VN_TZ): Int {
        val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toInt()
        var last: Int
        var i = 1
        var arc = getSunLongitude12(getNewMoonDay(k + i, timeZone), timeZone)
        do {
            last = arc
            i++
            arc = getSunLongitude12(getNewMoonDay(k + i, timeZone), timeZone)
        } while (arc != last && i < 14)
        return i - 1
    }

    fun solarToLunar(dd: Int, mm: Int, yy: Int): LunarDate {
        val dayNumber = jdFromDate(dd, mm, yy)
        val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt()
        var monthStart = getNewMoonDay(k + 1, VN_TZ)
        if (monthStart > dayNumber) {
            monthStart = getNewMoonDay(k, VN_TZ)
        }
        var a11 = getLunarMonth11(yy, VN_TZ)
        var b11 = a11
        val lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = yy
            a11 = getLunarMonth11(yy - 1, VN_TZ)
        } else {
            lunarYear = yy + 1
            b11 = getLunarMonth11(yy + 1, VN_TZ)
        }
        val lunarDay = dayNumber - monthStart + 1
        val diff = floor((monthStart - a11) / 29.0).toInt()
        var lunarLeap = false
        var lunarMonth = diff + 11
        if (b11 - a11 > 365) {
            val leapMonthDiff = getLeapMonthOffset(a11, VN_TZ)
            if (diff >= leapMonthDiff) {
                lunarMonth = diff + 10
                if (diff == leapMonthDiff) {
                    lunarLeap = true
                }
            }
        }
        if (lunarMonth > 12) {
            lunarMonth -= 12
        }
        if (lunarMonth >= 11 && diff < 4) {
            return LunarDate(lunarDay, lunarMonth, lunarYear - 1, lunarLeap)
        }
        return LunarDate(lunarDay, lunarMonth, lunarYear, lunarLeap)
    }

    fun solarToLunar(date: LocalDate): LunarDate =
        solarToLunar(date.dayOfMonth, date.monthValue, date.year)

    /**
     * Đổi ngày Âm lịch sang Dương lịch. Trả về null nếu ngày Âm không tồn tại
     * (ví dụ chọn tháng nhuận ở năm không nhuận tháng đó, hoặc ngày 30 ở tháng thiếu).
     */
    fun lunarToSolar(lunarDay: Int, lunarMonth: Int, lunarYear: Int, lunarLeap: Boolean): LocalDate? {
        if (lunarDay !in 1..30 || lunarMonth !in 1..12 || lunarYear !in 1800..2200) return null
        val a11: Int
        val b11: Int
        if (lunarMonth < 11) {
            a11 = getLunarMonth11(lunarYear - 1, VN_TZ)
            b11 = getLunarMonth11(lunarYear, VN_TZ)
        } else {
            a11 = getLunarMonth11(lunarYear, VN_TZ)
            b11 = getLunarMonth11(lunarYear + 1, VN_TZ)
        }
        val k = floor(0.5 + (a11 - 2415021.076998695) / 29.530588853).toInt()
        var off = lunarMonth - 11
        if (off < 0) off += 12
        if (b11 - a11 > 365) {
            val leapOff = getLeapMonthOffset(a11, VN_TZ)
            var leapMonth = leapOff - 2
            if (leapMonth < 0) leapMonth += 12
            if (lunarLeap && lunarMonth != leapMonth) return null
            if (lunarLeap || off >= leapOff) off += 1
        } else if (lunarLeap) {
            return null
        }
        val monthStart = getNewMoonDay(k + off, VN_TZ)
        val solarArr = jdToDate(monthStart + lunarDay - 1)
        val result = LocalDate.of(solarArr[2], solarArr[1], solarArr[0])
        // Kiểm tra ngược để đảm bảo ngày 30 không bị tràn sang mùng 1 tháng sau
        val verify = solarToLunar(result)
        return if (verify.day == lunarDay && verify.month == lunarMonth &&
            verify.year == lunarYear && verify.isLeap == lunarLeap
        ) result else null
    }

    fun yearCanChi(year: Int): String =
        "${CAN[(year + 6).mod(10)]} ${CHI[(year + 8).mod(12)]}"

    fun monthCanChi(lunarMonth: Int, lunarYear: Int): String =
        "${CAN[(lunarYear * 12 + lunarMonth + 3).mod(10)]} ${CHI[(lunarMonth + 1).mod(12)]}"

    fun dayCanChi(jd: Int): String =
        "${CAN[(jd + 9).mod(10)]} ${CHI[(jd + 1).mod(12)]}"

    fun solarTermOn(date: LocalDate): String? {
        val jd = jdFromDate(date.dayOfMonth, date.monthValue, date.year)
        val cur = getSunLongitude24(jd + 1, VN_TZ)
        val prev = getSunLongitude24(jd, VN_TZ)
        return if (cur != prev) SOLAR_TERMS[cur.mod(24)] else null
    }

    fun summarize(date: LocalDate): DaySummary {
        val lunar = solarToLunar(date)
        val jd = jdFromDate(date.dayOfMonth, date.monthValue, date.year)
        return DaySummary(
            solar = date,
            lunar = lunar,
            canChiDay = dayCanChi(jd),
            canChiMonth = monthCanChi(lunar.month, lunar.year),
            canChiYear = yearCanChi(lunar.year),
            solarTerm = solarTermOn(date)
        )
    }

    fun dayOfWeekVi(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "Thứ Hai"
        2 -> "Thứ Ba"
        3 -> "Thứ Tư"
        4 -> "Thứ Năm"
        5 -> "Thứ Sáu"
        6 -> "Thứ Bảy"
        else -> "Chủ Nhật"
    }

    fun dayOfWeekShort(date: LocalDate): String = when (date.dayOfWeek.value) {
        7 -> "CN"
        else -> "T${date.dayOfWeek.value + 1}"
    }
}
