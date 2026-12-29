package vn.licham.widget

import java.time.LocalDate

/**
 * Engine Phong Thủy & Văn Khấn cổ truyền (offline 100%):
 * - Mệnh Ngũ Hành / Nạp Âm + màu sắc / con số / preset Widget hợp mệnh
 * - Cung Phi Bát Trạch (4 hướng tốt / 4 hướng xấu theo năm sinh & giới tính)
 * - Kiểm tra tuổi làm nhà (Kim Lâu, Hoang Ốc, Tam Tai)
 * - Xem Hợp tuổi giữa 2 năm sinh
 * - Lọc chọn ngày tốt theo mục đích
 * - Bộ bài văn khấn tham khảo chuẩn Việt Nam
 */
object Feng {

    data class MenhInfo(
        val year: Int,
        val canChi: String,
        val napAm: String,
        val hanh: String,
        val mauHop: String,
        val mauSinh: String,
        val mauKhac: String,
        val soHop: String,
        val suggestedPresetId: String
    )

    data class CungPhiInfo(
        val cung: String,
        val hanh: String,
        val nhom: String,
        val huongTot: String,
        val huongXau: String
    )

    data class BuildHouseCheck(
        val birthYear: Int,
        val buildYear: Int,
        val tuoiMu: Int,
        val kimLauOk: Boolean,
        val kimLauText: String,
        val hoangOcOk: Boolean,
        val hoangOcText: String,
        val tamTaiOk: Boolean,
        val tamTaiText: String
    ) {
        val isGoodYear: Boolean get() = kimLauOk && hoangOcOk && tamTaiOk
    }

    data class CompatResult(
        val score: Int,
        val verdict: String,
        val detail: String
    )

    data class Purpose(
        val name: String,
        val goodTruc: Set<String>,
        val badTruc: Set<String>
    )

    data class Prayer(
        val title: String,
        val body: String
    )

    val PURPOSES = listOf(
        Purpose("Cưới hỏi / Ăn hỏi", setOf("Thành", "Khai", "Mãn", "Định"), setOf("Phá", "Nguy", "Bế", "Chấp")),
        Purpose("Khai trương / Mở hàng", setOf("Khai", "Thành", "Mãn", "Định"), setOf("Phá", "Bế", "Nguy")),
        Purpose("Động thổ / Xây nhà", setOf("Khai", "Thành", "Kiến", "Định", "Bình"), setOf("Phá", "Nguy", "Bế")),
        Purpose("Nhập trạch / Về nhà mới", setOf("Thành", "Khai", "Mãn", "Định", "Bình"), setOf("Phá", "Nguy", "Bế")),
        Purpose("Xuất hành / Du lịch", setOf("Khai", "Thành", "Mãn", "Trừ", "Định"), setOf("Phá", "Bế", "Nguy")),
        Purpose("Ký kết / Giao dịch lớn", setOf("Thành", "Khai", "Định", "Mãn", "Thu"), setOf("Phá", "Nguy", "Bế"))
    )

    fun menh(year: Int): MenhInfo {
        val can = Lunar.yearCanIndex(year)
        val chi = Lunar.yearChiIndex(year)
        val canChi = Lunar.yearCanChi(year)
        val napAm = Lunar.napAmOf(can, chi)
        val hanh = when {
            napAm.endsWith("Kim") -> "Kim"
            napAm.endsWith("Mộc") -> "Mộc"
            napAm.endsWith("Thủy") -> "Thủy"
            napAm.endsWith("Hỏa") -> "Hỏa"
            else -> "Thổ"
        }
        return when (hanh) {
            "Kim" -> MenhInfo(year, canChi, napAm, "Kim", "Trắng, Bạc, Ghi xám", "Vàng, Nâu đất (Thổ sinh Kim)", "Đỏ, Cam, Hồng (Hỏa khắc Kim)", "6, 7, 2, 5, 8", "glass_light")
            "Mộc" -> MenhInfo(year, canChi, napAm, "Mộc", "Xanh lá, Xanh lục bảo", "Đen, Xanh dương (Thủy sinh Mộc)", "Trắng, Ánh kim (Kim khắc Mộc)", "3, 4, 1", "emerald")
            "Thủy" -> MenhInfo(year, canChi, napAm, "Thủy", "Đen, Xanh dương, Xanh đêm", "Trắng, Bạc (Kim sinh Thủy)", "Vàng, Nâu đất (Thổ khắc Thủy)", "1, 6, 7", "midnight")
            "Hỏa" -> MenhInfo(year, canChi, napAm, "Hỏa", "Đỏ, Cam, Hồng, Tím", "Xanh lá (Mộc sinh Hỏa)", "Đen, Xanh biển (Thủy khắc Hỏa)", "9, 3, 4", "amber_dusk")
            else -> MenhInfo(year, canChi, napAm, "Thổ", "Vàng, Nâu đất, Cam nhạt", "Đỏ, Hồng, Tím (Hỏa sinh Thổ)", "Xanh lá (Mộc khắc Thổ)", "2, 5, 8, 9", "glass_dark")
        }
    }

    private fun digitRoot(n: Int): Int {
        var s = n
        while (s > 9) {
            var tmp = 0
            while (s > 0) {
                tmp += s % 10
                s /= 10
            }
            s = tmp
        }
        return if (s == 0) 9 else s
    }

    fun cungPhi(year: Int, isMale: Boolean): CungPhiInfo {
        val lastTwo = digitRoot(year % 100)
        var kua = if (year < 2000) {
            if (isMale) digitRoot(10 - lastTwo) else digitRoot(5 + lastTwo)
        } else {
            if (isMale) digitRoot(9 - lastTwo) else digitRoot(6 + lastTwo)
        }
        if (kua == 0) kua = 9
        if (kua == 5) kua = if (isMale) 2 else 8

        return when (kua) {
            1 -> CungPhiInfo("Khảm", "Thủy", "Đông Tứ Trạch", "Đông Nam (Sinh Khí), Đông (Thiên Y), Nam (Diên Niên), Bắc (Phục Vị)", "Tây Nam (Tuyệt Mệnh), Đông Bắc (Ngũ Quỷ), Tây Bắc (Lục Sát), Tây (Họa Hại)")
            2 -> CungPhiInfo("Khôn", "Thổ", "Tây Tứ Trạch", "Đông Bắc (Sinh Khí), Tây (Thiên Y), Tây Bắc (Diên Niên), Tây Nam (Phục Vị)", "Bắc (Tuyệt Mệnh), Đông Nam (Ngũ Quỷ), Nam (Lục Sát), Đông (Họa Hại)")
            3 -> CungPhiInfo("Chấn", "Mộc", "Đông Tứ Trạch", "Nam (Sinh Khí), Bắc (Thiên Y), Đông Nam (Diên Niên), Đông (Phục Vị)", "Tây (Tuyệt Mệnh), Tây Bắc (Ngũ Quỷ), Đông Bắc (Lục Sát), Tây Nam (Họa Hại)")
            4 -> CungPhiInfo("Tốn", "Mộc", "Đông Tứ Trạch", "Bắc (Sinh Khí), Nam (Thiên Y), Đông (Diên Niên), Đông Nam (Phục Vị)", "Đông Bắc (Tuyệt Mệnh), Tây Nam (Ngũ Quỷ), Tây (Lục Sát), Tây Bắc (Họa Hại)")
            6 -> CungPhiInfo("Càn", "Kim", "Tây Tứ Trạch", "Tây (Sinh Khí), Đông Bắc (Thiên Y), Tây Nam (Diên Niên), Tây Bắc (Phục Vị)", "Nam (Tuyệt Mệnh), Đông (Ngũ Quỷ), Bắc (Lục Sát), Đông Nam (Họa Hại)")
            7 -> CungPhiInfo("Đoài", "Kim", "Tây Tứ Trạch", "Tây Bắc (Sinh Khí), Tây Nam (Thiên Y), Đông Bắc (Diên Niên), Tây (Phục Vị)", "Đông (Tuyệt Mệnh), Nam (Ngũ Quỷ), Đông Nam (Lục Sát), Bắc (Họa Hại)")
            8 -> CungPhiInfo("Cấn", "Thổ", "Tây Tứ Trạch", "Tây Nam (Sinh Khí), Tây Bắc (Thiên Y), Tây (Diên Niên), Đông Bắc (Phục Vị)", "Đông Nam (Tuyệt Mệnh), Bắc (Ngũ Quỷ), Đông (Lục Sát), Nam (Họa Hại)")
            else -> CungPhiInfo("Ly", "Hỏa", "Đông Tứ Trạch", "Đông (Sinh Khí), Đông Nam (Thiên Y), Bắc (Diên Niên), Nam (Phục Vị)", "Tây Bắc (Tuyệt Mệnh), Tây (Ngũ Quỷ), Tây Nam (Lục Sát), Đông Bắc (Họa Hại)")
        }
    }

    fun checkBuildHouse(birthYear: Int, buildYear: Int): BuildHouseCheck {
        val tuoiMu = (buildYear - birthYear + 1).coerceAtLeast(1)

        // 1. Kim Lâu
        val klRem = tuoiMu % 9
        val (klOk, klText) = when (klRem) {
            1 -> false to "Phạm Kim Lâu Thân (ảnh hưởng bản thân)"
            3 -> false to "Phạm Kim Lâu Thê (ảnh hưởng vợ/chồng)"
            6 -> false to "Phạm Kim Lâu Tử (ảnh hưởng con cái)"
            8 -> false to "Phạm Kim Lâu Súc (ảnh hưởng vật nuôi/kinh tế)"
            else -> true to "Không phạm Kim Lâu (Tốt)"
        }

        // 2. Hoang Ốc (6 cung: Nhất Cát, Nhì Nghi, Tam Địa Sát, Tứ Tấn Tài, Ngũ Thọ Tử, Lục Hoang Ốc)
        val chuc = (tuoiMu / 10).coerceAtLeast(1)
        val donVi = tuoiMu % 10
        val startCung = (chuc - 1).mod(6) // 10->0, 20->1, 30->2, 40->3, 50->4, 60->5, 70->0
        val hoIdx = (startCung + donVi).mod(6)
        val (hoOk, hoText) = when (hoIdx) {
            0 -> true to "Nhất Cát (Tốt – an cư lạc nghiệp)"
            1 -> true to "Nhì Nghi (Tốt – hưng vượng)"
            2 -> false to "Tam Địa Sát (Xấu – dễ bệnh tật)"
            3 -> true to "Tứ Tấn Tài (Tốt – phúc lộc)"
            4 -> false to "Ngũ Thọ Tử (Xấu – chia rẽ, bất an)"
            else -> false to "Lục Hoang Ốc (Xấu – khó thành đạt)"
        }

        // 3. Tam Tai theo Địa Chi
        val birthChi = Lunar.yearChiIndex(birthYear)
        val buildChi = Lunar.yearChiIndex(buildYear)
        val tamTaiChis = when (birthChi) {
            8, 0, 4 -> listOf(2, 3, 4)   // Thân-Tý-Thìn -> Dần, Mão, Thìn
            2, 6, 10 -> listOf(8, 9, 10) // Dần-Ngọ-Tuất -> Thân, Dậu, Tuất
            5, 9, 1 -> listOf(11, 0, 1)  // Tỵ-Dậu-Sửu -> Hợi, Tý, Sửu
            else -> listOf(5, 6, 7)      // Hợi-Mão-Mùi -> Tỵ, Ngọ, Mùi
        }
        val ttPos = tamTaiChis.indexOf(buildChi)
        val (ttOk, ttText) = if (ttPos >= 0) {
            false to "Phạm Tam Tai (năm thứ ${ttPos + 1}/3 – năm ${Lunar.CHI[buildChi]})"
        } else {
            true to "Không phạm Tam Tai (Tốt)"
        }

        return BuildHouseCheck(birthYear, buildYear, tuoiMu, klOk, klText, hoOk, hoText, ttOk, ttText)
    }

    private fun elementRelation(h1: String, h2: String): Pair<Int, String> {
        if (h1 == h2) return 2 to "Bình hòa ($h1 – $h2)"
        val sinh = mapOf("Kim" to "Thủy", "Thủy" to "Mộc", "Mộc" to "Hỏa", "Hỏa" to "Thổ", "Thổ" to "Kim")
        if (sinh[h1] == h2 || sinh[h2] == h1) return 3 to "Tương sinh ($h1 – $h2)"
        return 0 to "Tương khắc ($h1 – $h2)"
    }

    fun compatibility(year1: Int, year2: Int): CompatResult {
        val m1 = menh(year1)
        val m2 = menh(year2)
        val can1 = Lunar.yearCanIndex(year1)
        val can2 = Lunar.yearCanIndex(year2)
        val chi1 = Lunar.yearChiIndex(year1)
        val chi2 = Lunar.yearChiIndex(year2)

        val (elPts, elText) = elementRelation(m1.hanh, m2.hanh)

        val (canPts, canText) = when {
            (can1 + 5) % 10 == can2 -> 3 to "Thiên Can tương hợp (${Lunar.CAN[can1]} – ${Lunar.CAN[can2]})"
            (can1 + 4) % 10 == can2 || (can1 + 6) % 10 == can2 -> 0 to "Thiên Can tương phá (${Lunar.CAN[can1]} – ${Lunar.CAN[can2]})"
            else -> 2 to "Thiên Can bình hòa (${Lunar.CAN[can1]} – ${Lunar.CAN[can2]})"
        }

        val lucHop = mapOf(0 to 1, 1 to 0, 2 to 11, 11 to 2, 3 to 10, 10 to 3, 4 to 9, 9 to 4, 5 to 8, 8 to 5, 6 to 7, 7 to 6)
        val (chiPts, chiText) = when {
            chi1 != chi2 && (chi1 % 4 == chi2 % 4) -> 4 to "Địa Chi Tam Hợp (${Lunar.CHI[chi1]} – ${Lunar.CHI[chi2]})"
            lucHop[chi1] == chi2 -> 3 to "Địa Chi Lục Hợp (${Lunar.CHI[chi1]} – ${Lunar.CHI[chi2]})"
            (chi1 + 6) % 12 == chi2 -> 0 to "Địa Chi Lục Xung (${Lunar.CHI[chi1]} – ${Lunar.CHI[chi2]})"
            chi1 != chi2 && (chi1 % 3 == chi2 % 3) -> 1 to "Địa Chi Tứ Hành Xung (${Lunar.CHI[chi1]} – ${Lunar.CHI[chi2]})"
            else -> 2 to "Địa Chi bình hòa (${Lunar.CHI[chi1]} – ${Lunar.CHI[chi2]})"
        }

        val total = elPts + canPts + chiPts // tối đa 10
        val verdict = when {
            total >= 8 -> "Rất hợp ($total/10)"
            total >= 6 -> "Khá hợp ($total/10)"
            total >= 4 -> "Trung bình ($total/10)"
            else -> "Cần cân nhắc ($total/10)"
        }
        val detail = "${m1.canChi} (${m1.napAm}) & ${m2.canChi} (${m2.napAm})\n• Ngũ hành: $elText\n• $canText\n• $chiText"
        return CompatResult(total, verdict, detail)
    }

    fun pickGoodDays(purpose: Purpose, startDate: LocalDate, daysAhead: Int, ownerBirthYear: Int?): List<Lunar.DaySummary> {
        val ownerChi = ownerBirthYear?.let { Lunar.yearChiIndex(it) }
        val result = mutableListOf<Lunar.DaySummary>()
        for (offset in 0 until daysAhead.coerceIn(7, 120)) {
            val d = startDate.plusDays(offset.toLong())
            val info = Lunar.summarize(d)
            if (!info.isHoangDao) continue
            if (info.warnings.isNotEmpty()) continue
            if (info.truc in purpose.badTruc) continue
            if (info.truc !in purpose.goodTruc) continue
            if (ownerChi != null && (info.chiDayIndex + 6) % 12 == ownerChi) continue
            result.add(info)
            if (result.size >= 15) break
        }
        return result
    }

    val PRAYERS = listOf(
        Prayer(
            "Văn khấn Mùng 1 & Ngày Rằm",
            """Nam mô A Di Đà Phật! (3 lần)

Con lạy chín phương Trời, mười phương Chư Phật, Chư Phật mười phương.
Con kính lạy Hoàng Thiên Hậu Thổ chư vị Tôn thần.
Con kính lạy ngài Đông Trù Tư mệnh Táo phủ Thần quân.
Con kính lạy ngài Bản gia Thổ địa Long Mạch Tôn thần.
Con kính lạy các ngài Ngũ phương, Ngũ thổ, Phúc đức Tôn thần.
Con kính lạy Tổ tiên nội ngoại họ …

Hôm nay là ngày … tháng … năm … (Âm lịch).
Tín chủ (chúng) con là: …
Ngụ tại: …

Thành tâm sửa biện hương hoa lễ vật, trà quả thắp nén tâm hương dâng lên trước án.
Chúng con kính mời các vị Tôn thần và Gia tiên tiền tổ giáng lâm trước án, chứng giám lòng thành, thụ hưởng lễ vật.
Cúi xin phù hộ độ trì cho gia đình chúng con luôn mạnh khỏe, bình an, công việc hanh thông, gia đạo hòa thuận, vạn sự cát tường.

Chúng con lễ bạc tâm thành, cúi xin được phù hộ độ trì.
Nam mô A Di Đà Phật! (3 lần)"""
        ),
        Prayer(
            "Văn khấn Thần Tài – Thổ Địa",
            """Nam mô A Di Đà Phật! (3 lần)

Con lạy chín phương Trời, mười phương Chư Phật, Chư Phật mười phương.
Kính lạy ngài Hoàng Thiên Hậu Thổ chư vị Tôn thần.
Con kính lạy ngài Đông Trù Tư mệnh Táo phủ Thần quân.
Con kính lạy Thần Tài vị tiền.
Con kính lạy các ngài Thần linh, Thổ địa cai quản trong xứ này.

Tín chủ con là: …
Ngụ tại: …
Hôm nay là ngày … tháng … năm … (Âm lịch).

Tín chủ thành tâm sửa biện hương hoa, lễ vật, kim ngân trà quả, thắp nén nhang thơm dâng lên trước án.
Kính mời ngài Thần Tài và Chư vị Thổ Địa thương xót tín chủ, giáng lâm trước án, chứng giám lòng thành, thụ hưởng lễ vật.
Cúi xin phù hộ độ trì cho tín chủ an khang thịnh vượng, buôn may bán đắt, tài lộc hanh thông, sở cầu tất ứng, sở nguyện tòng tâm.

Nam mô A Di Đà Phật! (3 lần)"""
        ),
        Prayer(
            "Văn khấn Ngày Giỗ / Cúng Gia Tiên",
            """Nam mô A Di Đà Phật! (3 lần)

Con lạy chín phương Trời, mười phương Chư Phật, Chư Phật mười phương.
Con kính lạy Hoàng Thiên Hậu Thổ chư vị Tôn thần.
Con kính lạy ngài Bản cảnh Thành Hoàng, ngài Bản xứ Thổ địa, ngài Bản gia Táo quân cùng chư vị Tôn thần.
Con kính lạy Cao Tằng Tổ Khảo, Cao Tằng Tổ Tỷ, thúc bá đệ huynh và các hương linh nội ngoại.

Hôm nay là ngày … tháng … năm … (Âm lịch), chính ngày húy nhật của: …
Tín chủ con là: … cùng toàn thể gia quyến, ngụ tại: …

Nhân ngày giỗ tưởng nhớ công ơn sinh thành dưỡng dục, chúng con thành tâm sắm sửa lễ vật, cơm canh hương hoa, thắp nén tâm hương dâng lên trước án.
Kính mời hương linh … cùng liệt vị Gia tiên nội ngoại về chứng giám lòng thành, thụ hưởng lễ vật.
Cúi xin gia tiên phù hộ độ trì cho con cháu trong nhà mạnh khỏe, bình an, hiếu thuận, học hành và công danh tiến tới.

Nam mô A Di Đà Phật! (3 lần)"""
        ),
        Prayer(
            "Văn khấn Động Thổ / Xây Nhà",
            """Nam mô A Di Đà Phật! (3 lần)

Con lạy chín phương Trời, mười phương Chư Phật, Chư Phật mười phương.
Con kính lạy Hoàng Thiên Hậu Thổ chư vị Tôn thần.
Con kính lạy Quan Đương niên hành khiển, ngài Bản cảnh Thành Hoàng, các ngài Thổ địa, Long Mạch, Táo quân và chư vị Thần linh cai quản trong khu vực này.

Tín chủ con là: …
Ngụ tại: …
Hôm nay là ngày … tháng … năm … (Âm lịch), chọn được ngày lành tháng tốt.

Tín chủ thành tâm sắm lễ, quả cau lá trầu, hương hoa trà quả, thắp nén tâm hương dâng lên trước án, kính cáo chư vị Tôn thần cho phép tín chủ được động thổ khởi công xây dựng tại địa chỉ: …
Cúi xin chư vị Tôn thần chứng giám lòng thành, phù hộ cho công trình khởi công thuận lợi, thi công an toàn, thợ thuyền bình an, sớm ngày hoàn thành viên mãn.

Nam mô A Di Đà Phật! (3 lần)"""
        ),
        Prayer(
            "Văn khấn Nhập Trạch / Về Nhà Mới",
            """Nam mô A Di Đà Phật! (3 lần)

Con lạy chín phương Trời, mười phương Chư Phật, Chư Phật mười phương.
Con kính lạy Hoàng Thiên Hậu Thổ chư vị Tôn thần.
Con kính lạy các ngài Thần linh Thổ địa, Long Mạch, Táo quân cai quản tại ngôi nhà mới này.
Con kính lạy Gia tiên nội ngoại họ …

Hôm nay là ngày … tháng … năm … (Âm lịch).
Tín chủ con là: … cùng toàn thể gia đình chuyển về cư ngụ tại địa chỉ mới: …

Chúng con thành tâm sắm sửa hương hoa lễ vật, trà quả dâng lên trước án, kính báo chư vị Tôn thần và rước Gia tiên về an vị tại gia đường mới.
Cúi xin các ngài chứng giám lòng thành, phù hộ độ trì cho gia đình chúng con từ nay an cư lạc nghiệp, sức khỏe dồi dào, tài lộc vượng tiến, gia đạo bình an.

Nam mô A Di Đà Phật! (3 lần)"""
        ),
        Prayer(
            "Văn khấn Khai Trương Đầu Năm / Mở Hàng",
            """Nam mô A Di Đà Phật! (3 lần)

Con lạy chín phương Trời, mười phương Chư Phật, Chư Phật mười phương.
Con kính lạy Quan Đương niên hành khiển, ngài Bản cảnh Thành Hoàng, ngài Bản xứ Thổ địa, ngài Định phúc Táo quân và các ngài Thần Tài cai quản nơi đây.

Tín chủ con là: …
Địa chỉ kinh doanh: …
Hôm nay là ngày … tháng … năm … (Âm lịch), tín chủ chọn ngày lành tháng tốt làm lễ khai trương.

Tín chủ thành tâm sắm sửa hương hoa lễ vật dâng lên trước án, kính mời chư vị Tôn thần giáng lâm chứng giám và thụ hưởng lễ vật.
Cúi xin các ngài phù hộ độ trì cho công việc kinh doanh thuận buồm xuôi gió, khách hàng đông đảo, buôn may bán đắt, tài lộc hanh thông, mọi sự hanh thông tốt đẹp.

Nam mô A Di Đà Phật! (3 lần)"""
        )
    )
}
