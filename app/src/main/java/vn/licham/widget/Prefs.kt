package vn.licham.widget

import android.content.Context
import android.content.SharedPreferences
import java.util.Locale

/**
 * Quản lý SharedPreferences tập trung và kiểm tra tính hợp lệ dữ liệu đầu vào
 * (tọa độ GPS, mã màu, tần suất làm mới thời tiết).
 */
object Prefs {

    private const val FILE_NAME = "licham_prefs"

    const val DEFAULT_PLACE = "Hà Nội"
    const val DEFAULT_LAT = 21.0285
    const val DEFAULT_LON = 105.8542

    data class CityPreset(val name: String, val lat: Double, val lon: Double)

    val VN_CITIES = listOf(
        CityPreset("Hà Nội", 21.0285, 105.8542),
        CityPreset("TP. Hồ Chí Minh", 10.8231, 106.6297),
        CityPreset("Đà Nẵng", 16.0544, 108.2022),
        CityPreset("Hải Phòng", 20.8449, 106.6881),
        CityPreset("Cần Thơ", 10.0452, 105.7469),
        CityPreset("Huế", 16.4637, 107.5909),
        CityPreset("Nha Trang", 12.2388, 109.1967),
        CityPreset("Đà Lạt", 11.9404, 108.4583),
        CityPreset("Bắc Giang", 21.2731, 106.1946)
    )

    fun get(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /**
     * Kiểm tra và chuẩn hóa tọa độ trong biên hợp lệ để tránh nối chuỗi URL không an toàn.
     */
    fun parseCoordinate(raw: String?, min: Double, max: Double): Double? {
        val cleaned = raw?.trim()?.replace(',', '.') ?: return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value < min || value > max) return null
        return value
    }

    fun formatCoord(value: Double): String =
        String.format(Locale.US, "%.4f", value)

    fun saveLocation(ctx: Context, name: String, lat: Double, lon: Double): Boolean {
        if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            return false
        }
        val safeName = name.trim().take(48).ifEmpty { DEFAULT_PLACE }
        get(ctx).edit()
            .putString("place", safeName)
            .putString("lat", formatCoord(lat))
            .putString("lon", formatCoord(lon))
            .putLong("weather_ts", 0L)
            .apply()
        return true
    }

    fun lat(ctx: Context): Double =
        parseCoordinate(get(ctx).getString("lat", null), -90.0, 90.0) ?: DEFAULT_LAT

    fun lon(ctx: Context): Double =
        parseCoordinate(get(ctx).getString("lon", null), -180.0, 180.0) ?: DEFAULT_LON

    fun place(ctx: Context): String =
        get(ctx).getString("place", DEFAULT_PLACE)?.takeIf { it.isNotBlank() } ?: DEFAULT_PLACE

    fun sanitizeHexColor(raw: String?, fallback: String): String {
        val s = raw?.trim()?.uppercase(Locale.US) ?: return fallback
        val normalized = if (s.startsWith("#")) s else "#$s"
        return if (Regex("^#[0-9A-F]{6}$").matches(normalized)) normalized else fallback
    }
}
