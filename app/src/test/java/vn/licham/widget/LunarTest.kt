package vn.licham.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LunarTest {

    @Test
    fun knownTetDatesVietnam() {
        val tet2024 = Lunar.solarToLunar(10, 2, 2024)
        assertEquals(Lunar.LunarDate(1, 1, 2024, false), tet2024)
        assertEquals("Giáp Thìn", Lunar.yearCanChi(2024))

        val tet2025 = Lunar.solarToLunar(29, 1, 2025)
        assertEquals(Lunar.LunarDate(1, 1, 2025, false), tet2025)
        assertEquals("Ất Tỵ", Lunar.yearCanChi(2025))

        val tet2026 = Lunar.solarToLunar(17, 2, 2026)
        assertEquals(Lunar.LunarDate(1, 1, 2026, false), tet2026)
        assertEquals("Bính Ngọ", Lunar.yearCanChi(2026))

        val tet2027 = Lunar.solarToLunar(6, 2, 2027)
        assertEquals(Lunar.LunarDate(1, 1, 2027, false), tet2027)
    }

    @Test
    fun leapMonth2025AndInvalidDates() {
        val leapStart = Lunar.solarToLunar(25, 7, 2025)
        assertEquals(1, leapStart.day)
        assertEquals(6, leapStart.month)
        assertEquals(2025, leapStart.year)
        assertTrue(leapStart.isLeap)

        val back = Lunar.lunarToSolar(1, 6, 2025, true)
        assertEquals(LocalDate.of(2025, 7, 25), back)
        assertNull(Lunar.lunarToSolar(1, 6, 2026, true))
    }

    @Test
    fun roundTripTenYears() {
        var cur = LocalDate.of(2020, 1, 1)
        val end = LocalDate.of(2030, 1, 1)
        while (cur.isBefore(end)) {
            val l = Lunar.solarToLunar(cur)
            val s = Lunar.lunarToSolar(l.day, l.month, l.year, l.isLeap)
            assertNotNull("Failed reverse conversion for $cur -> $l", s)
            assertEquals("Mismatch for $cur -> $l", cur, s)
            cur = cur.plusDays(1)
        }
    }

    @Test
    fun daySummaryAnd24SolarTerms() {
        val terms2026 = Lunar.solarTermsOfYear(2026)
        assertEquals(24, terms2026.size)
        val (curTerm, nextTerm) = Lunar.currentAndNextSolarTerm(LocalDate.of(2026, 12, 29))
        assertEquals("Đông chí", curTerm.name)
        assertEquals("Tiểu hàn", nextTerm.name)

        // Kiểm tra ngày mùng 5 ÂL có cảnh báo Nguyệt Kỵ
        val m5 = Lunar.lunarToSolar(5, 1, 2026, false)!!
        val summary = Lunar.summarize(m5)
        assertTrue(summary.warnings.any { it.contains("Nguyệt Kỵ") })
        assertTrue(summary.gioHoangDao.isNotBlank())
        assertTrue(summary.napAm.isNotBlank())
    }

    @Test
    fun fengShuiAndBuildHouseChecks() {
        // 1994 = Giáp Tuất = Sơn Đầu Hỏa
        val m1994 = Feng.menh(1994)
        assertEquals("Giáp Tuất", m1994.canChi)
        assertEquals("Sơn Đầu Hỏa", m1994.napAm)
        assertEquals("Hỏa", m1994.hanh)

        val cpMale = Feng.cungPhi(1994, isMale = true)
        assertEquals("Càn", cpMale.cung)
        assertEquals("Tây Tứ Trạch", cpMale.nhom)

        val house = Feng.checkBuildHouse(1994, 2026)
        assertEquals(33, house.tuoiMu) // 2026 - 1994 + 1 = 33
        assertFalse(house.kimLauOk) // 33 % 9 = 6 -> Kim Lâu Tử

        val compat = Feng.compatibility(1994, 1996)
        assertTrue(compat.score in 0..10)

        val goodDays = Feng.pickGoodDays(Feng.PURPOSES.first(), LocalDate.of(2026, 12, 29), 90, 1994)
        assertTrue(goodDays.isNotEmpty())
        assertTrue(goodDays.all { it.isHoangDao && it.warnings.isEmpty() })
    }

    @Test
    fun securitySanitizersAndAqi() {
        assertEquals(21.0285, Prefs.parseCoordinate("21.0285", -90.0, 90.0)!!, 1e-6)
        assertNull(Prefs.parseCoordinate("21.0&foo=bar", -90.0, 90.0))
        assertNull(Prefs.parseCoordinate("95.0", -90.0, 90.0))
        assertNull(Prefs.parseCoordinate("NaN", -90.0, 90.0))
        assertFalse(Prefs.sanitizeHexColor("invalid", "#0F172A") == "invalid")
        assertEquals("#1E293B", Prefs.sanitizeHexColor("1e293b", "#0F172A"))

        assertEquals("abc123_XYZ-99", Prefs.sanitizeApiKey("  abc123_XYZ-99 "))
        assertEquals("", Prefs.sanitizeApiKey("bad&key=1"))
        assertEquals("", Prefs.sanitizeApiKey("short"))

        assertEquals(50, Weather.pm25ToUsAqi(12.0))
        assertTrue(Weather.pm25ToUsAqi(45.0) in 101..150)
    }

    @Test
    fun locationAndGeocodingHelpers() {
        assertEquals(63, Prefs.VN_CITIES.size)
        assertTrue(Gps.isValidCoord(21.0285, 105.8542))
        assertFalse(Gps.isValidCoord(0.0, 0.0))
        assertFalse(Gps.isValidCoord(Double.NaN, 105.8))
        assertFalse(Gps.isValidCoord(95.0, 105.8))

        assertEquals("Quận 1, TP. Hồ Chí Minh", Gps.formatPlaceParts("Quận 1", "Thành phố Hồ Chí Minh"))
        assertEquals("Cầu Giấy, Hà Nội", Gps.formatPlaceParts("Cầu Giấy", "Thành phố Hà Nội"))
        assertEquals("Hà Nội", Gps.formatPlaceParts("Hà Nội", "Thành phố Hà Nội"))
        assertEquals("Yên Dũng, Bắc Giang", Gps.formatPlaceParts("Yên Dũng", "Tỉnh Bắc Giang"))
        assertEquals("Đà Nẵng", Gps.formatPlaceParts("2RH3+2M", "Thành phố Đà Nẵng"))
        assertNull(Gps.formatPlaceParts("Unnamed Road", "12345"))

        // Offline nearest Vietnam province lookup
        assertEquals("Hà Nội", Gps.nearestVietnamProvince(21.03, 105.85))
        assertEquals("TP. Hồ Chí Minh", Gps.nearestVietnamProvince(10.78, 106.70))
        assertEquals("Đà Nẵng", Gps.nearestVietnamProvince(16.06, 108.21))
        assertEquals("Bắc Giang", Gps.nearestVietnamProvince(21.28, 106.20))
        assertEquals("Nghệ An", Gps.nearestVietnamProvince(18.68, 105.68))
        // Ngoài lãnh thổ Việt Nam -> trả null để fallback sang tọa độ
        assertNull(Gps.nearestVietnamProvince(35.6762, 139.6503))
    }
}
