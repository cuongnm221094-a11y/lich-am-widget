package vn.licham.widget

import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * Thuật toán Lịch Âm Việt Nam (múi giờ UTC+7) dựa trên công thức thiên văn Jean Meeus / Hồ Ngọc Đức.
 * Hỗ trợ đầy đủ: Đổi Dương ↔ Âm (có tháng nhuận), Can Chi, Nạp Âm 60 Hoa Giáp,
 * Ngày/Giờ Hoàng Đạo – Hắc Đạo, 12 Trực, 28 Sao (Nhị Thập Bát Tú), Lục Diệu,
 * Hướng Hỷ Thần / Tài Thần, Tuổi Xung, Cảnh báo Tam Nương / Nguyệt Kỵ và 24 Tiết Khí.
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

    data class SolarTerm(
        val index: Int,
        val name: String,
        val date: LocalDate,
        val advice: String
    )

    data class DaySummary(
        val solar: LocalDate,
        val lunar: LunarDate,
        val canChiDay: String,
        val canChiMonth: String,
        val canChiYear: String,
        val solarTerm: String?,
        val canDayIndex: Int,
        val chiDayIndex: Int,
        val isHoangDao: Boolean,
        val hoangDaoName: String,
        val gioHoangDao: String,
        val gioHacDao: String,
        val truc: String,
        val sao: String,
        val lucDieu: String,
        val napAm: String,
        val xungKhac: String,
        val hyThan: String,
        val taiThan: String,
        val warnings: List<String>
    )

    val CAN = arrayOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
    val CHI = arrayOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")
    val CHI_HOURS = arrayOf(
        "Tý (23–1h)", "Sửu (1–3h)", "Dần (3–5h)", "Mão (5–7h)",
        "Thìn (7–9h)", "Tỵ (9–11h)", "Ngọ (11–13h)", "Mùi (13–15h)",
        "Thân (15–17h)", "Dậu (17–19h)", "Tuất (19–21h)", "Hợi (21–23h)"
    )

    val SOLAR_TERMS = arrayOf(
        "Xuân phân", "Thanh minh", "Cốc vũ", "Lập hạ", "Tiểu mãn", "Mang chủng",
        "Hạ chí", "Tiểu thử", "Đại thử", "Lập thu", "Xử thử", "Bạch lộ",
        "Thu phân", "Hàn lộ", "Sương giáng", "Lập đông", "Tiểu tuyết", "Đại tuyết",
        "Đông chí", "Tiểu hàn", "Đại hàn", "Lập xuân", "Vũ thủy", "Kinh trập"
    )

    private val TERM_ADVICE = arrayOf(
        "Ngày đêm bằng nhau, thời tiết ôn hòa; thích hợp vận động nhẹ, giữ tinh thần cân bằng.",
        "Trời trong sáng, thích hợp tảo mộ, dã ngoại và dọn dẹp nhà cửa đón khí xuân.",
        "Mưa xuân dưỡng mầm, chú ý độ ẩm cao, giữ ấm khớp và bổ sung rau xanh.",
        "Bắt đầu mùa hè, tăng cường uống nước, ngủ sớm dậy sớm, tránh ăn quá cay nóng.",
        "Nắng ấm và mưa rào xen kẽ, giữ khô thoáng, ăn thanh đạm để tránh nóng trong.",
        "Thời tiết nóng ẩm rõ rệt, bổ sung trái cây mát và nghỉ trưa hợp lý.",
        "Ngày dài nhất năm, tránh nắng gắt giữa trưa, bù nước và điện giải đầy đủ.",
        "Nắng nóng tăng cao, hạn chế vận động mạnh ngoài trời trưa, ăn đồ dễ tiêu.",
        "Đỉnh điểm nắng nóng, giữ mát cơ thể, tránh thay đổi nhiệt độ điều hòa đột ngột.",
        "Chuyển sang tiết thu, sáng tối dịu mát dần; dưỡng phổi và uống đủ nước ấm.",
        "Nắng nóng rút dần, đề phòng chênh lệch nhiệt độ ngày đêm gây cảm lạnh.",
        "Sương đêm nhiều hơn, giữ ấm cổ họng, bổ sung lê, mật ong và thực phẩm ẩm nhuận.",
        "Khí thu cân bằng, thời tiết đẹp nhất năm; thích hợp rèn luyện thể lực và xuất hành.",
        "Khí lạnh tăng rõ, giữ ấm bàn chân, ăn ấm nóng và tăng cường rau củ mùa thu.",
        "Sương lạnh buổi sáng, bảo vệ đường hô hấp, bổ sung dinh dưỡng tăng đề kháng.",
        "Chính thức sang đông, đi ngủ sớm hơn, giữ ấm lưng và cổ, ăn thực phẩm ôn ấm.",
        "Trời rét khô, dưỡng ẩm da, hạn chế tắm nước quá lạnh vào buổi tối.",
        "Gió mùa đông bắc mạnh, giữ ấm toàn thân, tập thể dục trong nhà khi trời quá lạnh.",
        "Đêm dài nhất năm, thích hợp bồi bổ cơ thể, nghỉ ngơi tĩnh dưỡng tích năng lượng.",
        "Bắt đầu đợt rét sâu, chú ý giữ ấm người già và trẻ nhỏ, ăn chín uống sôi.",
        "Rét đậm nhất năm, tránh gió lùa sáng sớm, chuẩn bị đón khí xuân đang tới gần.",
        "Khởi đầu mùa xuân mới, mở rộng kế hoạch năm mới, hít thở khí trời trong lành.",
        "Mưa phùn ẩm ướt, chú ý chống ẩm mốc, giữ ấm bụng và tăng cường vận động nhẹ.",
        "Vạn vật hồi sinh, thời tiết ấm dần; thích hợp khởi sự công việc và trồng cây."
    )

    // 30 cặp Nạp Âm cho 60 Hoa Giáp (chỉ số 0..29 ứng với (sexagenaryIndex / 2))
    val NAP_AM = arrayOf(
        "Hải Trung Kim", "Lư Trung Hỏa", "Đại Lâm Mộc", "Lộ Bàng Thổ", "Kiếm Phong Kim",
        "Sơn Đầu Hỏa", "Giản Hạ Thủy", "Thành Đầu Thổ", "Bạch Lạp Kim", "Dương Liễu Mộc",
        "Tuyền Trung Thủy", "Ốc Thượng Thổ", "Tích Lịch Hỏa", "Tùng Bách Mộc", "Trường Lưu Thủy",
        "Sa Trung Kim", "Sơn Hạ Hỏa", "Bình Địa Mộc", "Bích Thượng Thổ", "Kim Bạch Kim",
        "Phú Đăng Hỏa", "Thiên Hà Thủy", "Đại Trạch Thổ", "Thoa Xuyến Kim", "Tang Đố Mộc",
        "Đại Khê Thủy", "Sa Trung Thổ", "Thiên Thượng Hỏa", "Thạch Lựu Mộc", "Đại Hải Thủy"
    )

    private val KIEN_TRU_NAMES = arrayOf(
        "Thanh Long", "Minh Đường", "Thiên Hình", "Chu Tước",
        "Kim Quỹ", "Bảo Quang", "Bạch Hổ", "Ngọc Đường",
        "Thiên Lao", "Huyền Vũ", "Tư Mệnh", "Câu Trận"
    )

    private val HOANG_DAO_SET = setOf(0, 1, 4, 5, 7, 10)

    private val GIO_HD_TABLE = arrayOf(
        intArrayOf(0, 1, 3, 6, 8, 9),    // Tý, Ngọ
        intArrayOf(2, 3, 5, 8, 10, 11),  // Sửu, Mùi
        intArrayOf(0, 1, 4, 5, 7, 10),   // Dần, Thân
        intArrayOf(0, 2, 3, 6, 7, 9),    // Mão, Dậu
        intArrayOf(2, 4, 5, 8, 9, 11),   // Thìn, Tuất
        intArrayOf(1, 4, 6, 7, 10, 11)   // Tỵ, Hợi
    )

    val TRUC_NAMES = arrayOf(
        "Kiến", "Trừ", "Mãn", "Bình", "Định", "Chấp",
        "Phá", "Nguy", "Thành", "Thu", "Khai", "Bế"
    )

    private val SAO_28 = arrayOf(
        "Giác", "Cang", "Đê", "Phòng", "Tâm", "Vĩ", "Cơ",
        "Đẩu", "Ngưu", "Nữ", "Hư", "Nguy", "Thất", "Bích",
        "Khuê", "Lâu", "Vị", "Mão", "Tất", "Chủy", "Sâm",
        "Tỉnh", "Quỷ", "Liễu", "Tinh", "Trương", "Dực", "Chẩn"
    )

    private val LUC_DIEU = arrayOf(
        "Đại An (Tốt)", "Lưu Niên (Bình)", "Tốc Hỷ (Tốt)",
        "Xích Khẩu (Xấu)", "Tiểu Cát (Tốt)", "Không Vong (Xấu)"
    )

    private val HY_THAN_BY_CAN = arrayOf(
        "Đông Bắc", "Tây Bắc", "Tây Nam", "Chính Nam", "Đông Nam",
        "Đông Bắc", "Tây Bắc", "Tây Nam", "Chính Nam", "Đông Nam"
    )

    private val TAI_THAN_BY_CAN = arrayOf(
        "Đông Nam", "Đông Nam", "Chính Đông", "Chính Đông", "Chính Bắc",
        "Chính Nam", "Tây Nam", "Tây Nam", "Chính Tây", "Tây Bắc"
    )

    private val TAM_NUONG_DAYS = setOf(3, 7, 13, 18, 22, 27)
    private val NGUYET_KY_DAYS = setOf(5, 14, 23)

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
        val verify = solarToLunar(result)
        return if (verify.day == lunarDay && verify.month == lunarMonth &&
            verify.year == lunarYear && verify.isLeap == lunarLeap
        ) result else null
    }

    fun yearCanIndex(year: Int): Int = (year + 6).mod(10)
    fun yearChiIndex(year: Int): Int = (year + 8).mod(12)

    fun yearCanChi(year: Int): String =
        "${CAN[yearCanIndex(year)]} ${CHI[yearChiIndex(year)]}"

    fun monthCanChi(lunarMonth: Int, lunarYear: Int): String =
        "${CAN[(lunarYear * 12 + lunarMonth + 3).mod(10)]} ${CHI[(lunarMonth + 1).mod(12)]}"

    fun dayCanChi(jd: Int): String =
        "${CAN[(jd + 9).mod(10)]} ${CHI[(jd + 1).mod(12)]}"

    fun sexagenaryIndex(can: Int, chi: Int): Int {
        for (i in 0 until 60) {
            if (i % 10 == can && i % 12 == chi) return i
        }
        return 0
    }

    fun napAmOf(can: Int, chi: Int): String =
        NAP_AM[sexagenaryIndex(can, chi) / 2]

    fun solarTermOn(date: LocalDate): String? {
        val jd = jdFromDate(date.dayOfMonth, date.monthValue, date.year)
        val cur = getSunLongitude24(jd + 1, VN_TZ)
        val prev = getSunLongitude24(jd, VN_TZ)
        return if (cur != prev) SOLAR_TERMS[cur.mod(24)] else null
    }

    /**
     * Tính danh sách đủ 24 Tiết Khí trong năm Dương lịch kèm ngày giao tiết & lời khuyên theo mùa.
     */
    fun solarTermsOfYear(year: Int): List<SolarTerm> {
        val list = mutableListOf<SolarTerm>()
        var cur = LocalDate.of(year, 1, 1)
        val end = LocalDate.of(year + 1, 1, 1)
        var prevSector = getSunLongitude24(jdFromDate(cur.dayOfMonth, cur.monthValue, cur.year), VN_TZ)
        while (cur.isBefore(end)) {
            val jd = jdFromDate(cur.dayOfMonth, cur.monthValue, cur.year)
            val nextSector = getSunLongitude24(jd + 1, VN_TZ)
            if (nextSector != prevSector) {
                val idx = nextSector.mod(24)
                list.add(SolarTerm(idx, SOLAR_TERMS[idx], cur, TERM_ADVICE[idx]))
            }
            prevSector = nextSector
            cur = cur.plusDays(1)
        }
        return list
    }

    /**
     * Trả về cặp (Tiết khí hiện tại, Tiết khí kế tiếp) cho một ngày bất kỳ.
     */
    fun currentAndNextSolarTerm(date: LocalDate): Pair<SolarTerm, SolarTerm> {
        val terms = (solarTermsOfYear(date.year - 1) + solarTermsOfYear(date.year) + solarTermsOfYear(date.year + 1))
            .sortedBy { it.date }
        var current = terms.first()
        var next = terms.last()
        for (t in terms) {
            if (!t.date.isAfter(date)) {
                current = t
            } else {
                next = t
                break
            }
        }
        return current to next
    }

    fun summarize(date: LocalDate): DaySummary {
        val lunar = solarToLunar(date)
        val jd = jdFromDate(date.dayOfMonth, date.monthValue, date.year)
        val canD = (jd + 9).mod(10)
        val chiD = (jd + 1).mod(12)

        // 12 Kiến Trừ Hoàng Đạo / Hắc Đạo theo tháng Âm lịch
        val startChi = ((lunar.month - 1) % 6) * 2
        val hdIdx = (chiD - startChi).mod(12)
        val isHd = hdIdx in HOANG_DAO_SET
        val hdName = KIEN_TRU_NAMES[hdIdx]

        // Giờ Hoàng Đạo / Hắc Đạo
        val hdHours = GIO_HD_TABLE[chiD % 6].toSet()
        val gioHd = (0 until 12).filter { it in hdHours }.joinToString(", ") { CHI_HOURS[it] }
        val gioHac = (0 until 12).filter { it !in hdHours }.joinToString(", ") { CHI[it] }

        // 12 Trực
        val chiMonth = (lunar.month + 1).mod(12)
        val truc = TRUC_NAMES[(chiD - chiMonth).mod(12)]

        // Nhị Thập Bát Tú (28 Sao)
        val sao = SAO_28[(jd + 11).mod(28)]

        // Lục Diệu Khổng Minh
        val lucDieu = LUC_DIEU[(lunar.month + lunar.day - 2).mod(6)]

        // Nạp Âm & Tuổi Xung
        val napAm = napAmOf(canD, chiD)
        val xungChi = (chiD + 6).mod(12)
        val xungCan1 = (canD + 6).mod(10)
        val xungCan2 = (canD + 4).mod(10)
        val xungKhac = "${CAN[xungCan1]} ${CHI[xungChi]}, ${CAN[xungCan2]} ${CHI[xungChi]}"

        // Cảnh báo ngày xấu (Tam Nương, Nguyệt Kỵ)
        val warnings = mutableListOf<String>()
        if (lunar.day in NGUYET_KY_DAYS) {
            warnings.add("Ngày Nguyệt Kỵ (5, 14, 23 ÂL): tránh xuất hành xa, khai trương lớn.")
        }
        if (lunar.day in TAM_NUONG_DAYS) {
            warnings.add("Ngày Tam Nương (3, 7, 13, 18, 22, 27 ÂL): hạn chế cưới hỏi, động thổ.")
        }

        return DaySummary(
            solar = date,
            lunar = lunar,
            canChiDay = "${CAN[canD]} ${CHI[chiD]}",
            canChiMonth = monthCanChi(lunar.month, lunar.year),
            canChiYear = yearCanChi(lunar.year),
            solarTerm = solarTermOn(date),
            canDayIndex = canD,
            chiDayIndex = chiD,
            isHoangDao = isHd,
            hoangDaoName = hdName,
            gioHoangDao = gioHd,
            gioHacDao = gioHac,
            truc = truc,
            sao = sao,
            lucDieu = lucDieu,
            napAm = napAm,
            xungKhac = xungKhac,
            hyThan = HY_THAN_BY_CAN[canD],
            taiThan = TAI_THAN_BY_CAN[canD],
            warnings = warnings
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
