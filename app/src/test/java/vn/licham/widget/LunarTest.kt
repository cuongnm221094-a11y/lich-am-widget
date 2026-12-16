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
        // Tết Giáp Thìn 2024: 10/02/2024 -> 01/01/2024 ÂL
        val tet2024 = Lunar.solarToLunar(10, 2, 2024)
        assertEquals(Lunar.LunarDate(1, 1, 2024, false), tet2024)
        assertEquals("Giáp Thìn", Lunar.yearCanChi(2024))

        // Tết Ất Tỵ 2025: 29/01/2025 -> 01/01/2025 ÂL
        val tet2025 = Lunar.solarToLunar(29, 1, 2025)
        assertEquals(Lunar.LunarDate(1, 1, 2025, false), tet2025)
        assertEquals("Ất Tỵ", Lunar.yearCanChi(2025))

        // Tết Bính Ngọ 2026: 17/02/2026 -> 01/01/2026 ÂL
        val tet2026 = Lunar.solarToLunar(17, 2, 2026)
        assertEquals(Lunar.LunarDate(1, 1, 2026, false), tet2026)
        assertEquals("Bính Ngọ", Lunar.yearCanChi(2026))

        // Tết Đinh Mùi 2027: 06/02/2027 -> 01/01/2027 ÂL
        val tet2027 = Lunar.solarToLunar(6, 2, 2027)
        assertEquals(Lunar.LunarDate(1, 1, 2027, false), tet2027)
    }

    @Test
    fun leapMonth2025AndInvalidDates() {
        // Năm 2025 có tháng 6 nhuận: 25/07/2025 là mùng 1 tháng 6 nhuận
        val leapStart = Lunar.solarToLunar(25, 7, 2025)
        assertEquals(1, leapStart.day)
        assertEquals(6, leapStart.month)
        assertEquals(2025, leapStart.year)
        assertTrue(leapStart.isLeap)

        val back = Lunar.lunarToSolar(1, 6, 2025, true)
        assertEquals(LocalDate.of(2025, 7, 25), back)

        // Năm 2026 không có tháng 6 nhuận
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
    fun coordinateValidation() {
        assertEquals(21.0285, Prefs.parseCoordinate("21.0285", -90.0, 90.0)!!, 1e-6)
        assertNull(Prefs.parseCoordinate("21.0&foo=bar", -90.0, 90.0))
        assertNull(Prefs.parseCoordinate("95.0", -90.0, 90.0))
        assertNull(Prefs.parseCoordinate("NaN", -90.0, 90.0))
        assertFalse(Prefs.sanitizeHexColor("invalid", "#0F172A") == "invalid")
        assertEquals("#1E293B", Prefs.sanitizeHexColor("1e293b", "#0F172A"))
    }
}
