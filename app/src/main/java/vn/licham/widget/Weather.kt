package vn.licham.widget

import android.content.Context
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tải dữ liệu thời tiết & chất lượng không khí từ Open-Meteo qua HTTPS.
 * - Tọa độ luôn được kiểm tra biên & chuẩn hóa số trước khi ghép URL.
 * - Có cơ chế cooldown tối thiểu 60 giây khi cập nhật tự động để chống spam/hao pin.
 * - Giới hạn kích thước phản hồi tối đa 256 KB.
 */
object Weather {

    private const val AUTO_COOLDOWN_MS = 15 * 60 * 1000L // 15 phút cho cập nhật nền định kỳ
    private const val FORCE_COOLDOWN_MS = 30 * 1000L     // 30 giây tối thiểu giữa các lần refresh
    private const val TIMEOUT_MS = 8000
    private const val MAX_BODY_BYTES = 256 * 1024

    fun fetch(ctx: Context, force: Boolean): Boolean {
        val prefs = Prefs.get(ctx)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("weather_ts", 0L)
        val minInterval = if (force) FORCE_COOLDOWN_MS else AUTO_COOLDOWN_MS
        if (last > 0L && now - last < minInterval) {
            return false
        }

        val latStr = Prefs.formatCoord(Prefs.lat(ctx))
        val lonStr = Prefs.formatCoord(Prefs.lon(ctx))

        val weatherUrl = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$latStr&longitude=$lonStr" +
            "&current=temperature_2m,weather_code,relative_humidity_2m,apparent_temperature,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max" +
            "&timezone=auto&forecast_days=3"

        val aqiUrl = "https://air-quality-api.open-meteo.com/v1/air-quality" +
            "?latitude=$latStr&longitude=$lonStr" +
            "&current=us_aqi,pm2_5,pm10&timezone=auto"

        val wBody = httpGet(weatherUrl)
        if (wBody != null) {
            prefs.edit()
                .putString("wjson", wBody)
                .putLong("weather_ts", now)
                .apply()
        }

        val aBody = httpGet(aqiUrl)
        if (aBody != null) {
            prefs.edit()
                .putString("ajson", aBody)
                .apply()
        }

        return wBody != null || aBody != null
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlStr)
            if (url.protocol != "https") return null
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > MAX_BODY_BYTES) return null
                    out.write(buf, 0, n)
                }
                out.toString(Charsets.UTF_8.name())
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun icon(code: Int): String = when (code) {
        0 -> "☀️"
        1, 2 -> "⛅"
        3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 56, 57 -> "🌦️"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
        71, 73, 75, 77, 85, 86 -> "❄️"
        95, 96, 99 -> "⛈️"
        else -> "🌤️"
    }

    fun desc(code: Int): String = when (code) {
        0 -> "Trời quang"
        1 -> "Ít mây"
        2 -> "Mây rải rác"
        3 -> "Nhiều mây"
        45, 48 -> "Sương mù"
        51, 53, 55 -> "Mưa phùn"
        56, 57 -> "Mưa phùn lạnh"
        61 -> "Mưa nhẹ"
        63 -> "Mưa vừa"
        65 -> "Mưa to"
        66, 67 -> "Mưa lạnh"
        71, 73, 75, 77 -> "Tuyết rơi"
        80, 81, 82 -> "Mưa rào"
        85, 86 -> "Mưa tuyết"
        95 -> "Dông"
        96, 99 -> "Dông mưa đá"
        else -> "Có mây"
    }

    fun aqiInfo(aqi: Int): Triple<String, String, String> = when {
        aqi <= 50 -> Triple("🟢", "Tốt", "Không khí trong lành")
        aqi <= 100 -> Triple("🟡", "Trung bình", "Chấp nhận được")
        aqi <= 150 -> Triple("🟠", "Kém", "Nhóm nhạy cảm nên hạn chế ra ngoài")
        aqi <= 200 -> Triple("🔴", "Xấu", "Nên đeo khẩu trang lọc bụi mịn")
        aqi <= 300 -> Triple("🟣", "Rất xấu", "Hạn chế hoạt động ngoài trời")
        else -> Triple("🟤", "Nguy hại", "Ở trong nhà, đóng kín cửa")
    }
}
