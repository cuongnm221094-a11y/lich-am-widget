package vn.licham.widget

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.util.Locale

enum class WeatherSource(
    val id: String,
    val title: String,
    val badge: String,
    val desc: String,
    val requiresKey: Boolean,
    val keyHint: String
) {
    OPEN_METEO(
        "open_meteo",
        "Open-Meteo",
        "Miễn phí • Mặc định",
        "Nguồn mở ổn định, không cần API key, có kèm AQI & PM2.5.",
        false,
        ""
    ),
    MET_NORWAY(
        "met_norway",
        "MET Norway (Yr.no)",
        "Miễn phí • Chính xác",
        "Viện Khí tượng Na Uy (Yr.no), không cần API key, rất ổn định.",
        false,
        ""
    ),
    WTTR(
        "wttr",
        "wttr.in",
        "Miễn phí • Nhanh",
        "Dịch vụ thời tiết mở toàn cầu không cần API key.",
        false,
        ""
    ),
    OPENWEATHERMAP(
        "owm",
        "OpenWeatherMap",
        "Cần API key",
        "Dùng API key miễn phí tại openweathermap.org.",
        true,
        "Dán OpenWeatherMap API key (32 ký tự)…"
    ),
    WEATHER_API(
        "weatherapi",
        "WeatherAPI.com",
        "Cần API key",
        "Dùng API key miễn phí tại weatherapi.com (hỗ trợ sẵn AQI).",
        true,
        "Dán WeatherAPI.com API key…"
    );

    companion object {
        fun fromId(id: String?): WeatherSource =
            entries.firstOrNull { it.id == id } ?: OPEN_METEO
    }
}

data class WidgetPreset(
    val id: String,
    val name: String,
    val bg1: String,
    val bg2: String,
    val txt: String,
    val acc: String,
    val brd: String,
    val opacity: Int
)

object WidgetPresets {
    val ALL = listOf(
        WidgetPreset("glass_dark", "Kính mờ Tối", "#090D16", "#1E293B", "#F8FAFC", "#38BDF8", "#94A3B8", 78),
        WidgetPreset("glass_light", "Kính mờ Sáng", "#F8FAFC", "#E2E8F0", "#0F172A", "#D97706", "#94A3B8", 88),
        WidgetPreset("midnight", "Xanh Đêm", "#0F172A", "#1E3A8A", "#F8FAFC", "#FBBF24", "#60A5FA", 88),
        WidgetPreset("amber_dusk", "Hoàng Hôn", "#3B0764", "#9D174D", "#FFFBEB", "#FDE047", "#F472B6", 86),
        WidgetPreset("emerald", "Lục Bảo", "#064E3B", "#0F172A", "#ECFDF5", "#6EE7B7", "#34D399", 88),
        WidgetPreset("clear_glass", "Trong suốt", "#0F172A", "#0F172A", "#FFFFFF", "#FBBF24", "#FFFFFF", 36)
    )

    fun byId(id: String?): WidgetPreset =
        ALL.firstOrNull { it.id == id } ?: ALL.first()
}

/**
 * Quản lý SharedPreferences tập trung và kiểm tra tính hợp lệ dữ liệu đầu vào
 * (tọa độ GPS, mã màu, API key, giao diện Sáng/Tối, app mở nhanh Widget).
 */
object Prefs {

    private const val FILE_NAME = "licham_prefs"

    const val DEFAULT_PLACE = "Hà Nội"
    const val DEFAULT_LAT = 21.0285
    const val DEFAULT_LON = 105.8542

    data class CityPreset(val name: String, val lat: Double, val lon: Double)

    val VN_CITIES = listOf(
        // Thành phố lớn & du lịch phổ biến
        CityPreset("Hà Nội", 21.0285, 105.8542),
        CityPreset("TP. Hồ Chí Minh", 10.8231, 106.6297),
        CityPreset("Đà Nẵng", 16.0544, 108.2022),
        CityPreset("Hải Phòng", 20.8449, 106.6881),
        CityPreset("Cần Thơ", 10.0452, 105.7469),
        CityPreset("Huế", 16.4637, 107.5909),
        CityPreset("Nha Trang", 12.2388, 109.1967),
        CityPreset("Đà Lạt", 11.9404, 108.4583),
        // Các tỉnh/thành còn lại (đủ 63 tỉnh/thành Việt Nam)
        CityPreset("An Giang", 10.3864, 105.4352),
        CityPreset("Bà Rịa - Vũng Tàu", 10.3460, 107.0843),
        CityPreset("Bắc Giang", 21.2731, 106.1946),
        CityPreset("Bắc Kạn", 22.1470, 105.8348),
        CityPreset("Bạc Liêu", 9.2940, 105.7216),
        CityPreset("Bắc Ninh", 21.1861, 106.0763),
        CityPreset("Bến Tre", 10.2433, 106.3756),
        CityPreset("Bình Định", 13.7829, 109.2197),
        CityPreset("Bình Dương", 10.9804, 106.6519),
        CityPreset("Bình Phước", 11.5350, 106.8832),
        CityPreset("Bình Thuận", 10.9289, 108.1021),
        CityPreset("Cà Mau", 9.1768, 105.1524),
        CityPreset("Cao Bằng", 22.6667, 106.2500),
        CityPreset("Đắk Lắk", 12.6667, 108.0500),
        CityPreset("Đắk Nông", 12.0033, 107.6907),
        CityPreset("Điện Biên", 21.3860, 103.0230),
        CityPreset("Đồng Nai", 10.9574, 106.8427),
        CityPreset("Đồng Tháp", 10.4592, 105.6325),
        CityPreset("Gia Lai", 13.9833, 108.0000),
        CityPreset("Hà Giang", 22.8233, 104.9836),
        CityPreset("Hà Nam", 20.5411, 105.9139),
        CityPreset("Hà Tĩnh", 18.3428, 105.9057),
        CityPreset("Hải Dương", 20.9373, 106.3146),
        CityPreset("Hậu Giang", 9.7845, 105.4701),
        CityPreset("Hòa Bình", 20.8172, 105.3376),
        CityPreset("Hưng Yên", 20.6464, 106.0511),
        CityPreset("Kiên Giang", 10.0125, 105.0809),
        CityPreset("Kon Tum", 14.3497, 108.0005),
        CityPreset("Lai Châu", 22.3862, 103.4703),
        CityPreset("Lạng Sơn", 21.8537, 106.7615),
        CityPreset("Lào Cai", 22.4809, 103.9755),
        CityPreset("Long An", 10.5359, 106.4137),
        CityPreset("Nam Định", 20.4388, 106.1621),
        CityPreset("Nghệ An", 18.6796, 105.6813),
        CityPreset("Ninh Bình", 20.2506, 105.9745),
        CityPreset("Ninh Thuận", 11.5643, 108.9886),
        CityPreset("Phú Thọ", 21.3227, 105.4020),
        CityPreset("Phú Yên", 13.0955, 109.3209),
        CityPreset("Quảng Bình", 17.4689, 106.6223),
        CityPreset("Quảng Nam", 15.5736, 108.4740),
        CityPreset("Quảng Ngãi", 15.1214, 108.8044),
        CityPreset("Quảng Ninh", 20.9599, 107.0425),
        CityPreset("Quảng Trị", 16.8163, 107.1003),
        CityPreset("Sóc Trăng", 9.6025, 105.9739),
        CityPreset("Sơn La", 21.3256, 103.9188),
        CityPreset("Tây Ninh", 11.3100, 106.0983),
        CityPreset("Thái Bình", 20.4463, 106.3366),
        CityPreset("Thái Nguyên", 21.5942, 105.8482),
        CityPreset("Thanh Hóa", 19.8067, 105.7852),
        CityPreset("Tiền Giang", 10.3600, 106.3600),
        CityPreset("Trà Vinh", 9.9347, 106.3452),
        CityPreset("Tuyên Quang", 21.8236, 105.2142),
        CityPreset("Vĩnh Long", 10.2537, 105.9722),
        CityPreset("Vĩnh Phúc", 21.3089, 105.6049),
        CityPreset("Yên Bái", 21.7168, 104.8986)
    )

    fun get(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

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

    fun sanitizeApiKey(raw: String?): String {
        val cleaned = raw?.trim() ?: return ""
        return if (Regex("^[A-Za-z0-9_.-]{8,128}$").matches(cleaned)) cleaned else ""
    }

    fun weatherSource(ctx: Context): WeatherSource =
        WeatherSource.fromId(get(ctx).getString("weather_source", WeatherSource.OPEN_METEO.id))

    fun setWeatherSource(ctx: Context, src: WeatherSource) {
        get(ctx).edit()
            .putString("weather_source", src.id)
            .putLong("weather_ts", 0L)
            .apply()
    }

    fun apiKey(ctx: Context, src: WeatherSource): String =
        sanitizeApiKey(get(ctx).getString("api_key_${src.id}", ""))

    fun setApiKey(ctx: Context, src: WeatherSource, raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            get(ctx).edit().remove("api_key_${src.id}").apply()
            return true
        }
        val safe = sanitizeApiKey(trimmed)
        if (safe.isEmpty()) return false
        get(ctx).edit().putString("api_key_${src.id}", safe).putLong("weather_ts", 0L).apply()
        return true
    }

    // Giao diện Sáng / Tối / Theo hệ thống ("system", "dark", "light")
    fun appThemeMode(ctx: Context): String =
        get(ctx).getString("app_theme_mode", "dark") ?: "dark"

    fun setAppThemeMode(ctx: Context, mode: String) {
        val safe = if (mode in setOf("system", "dark", "light")) mode else "dark"
        get(ctx).edit().putString("app_theme_mode", safe).apply()
    }

    fun isDarkApp(ctx: Context): Boolean = when (appThemeMode(ctx)) {
        "light" -> false
        "dark" -> true
        else -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    // App mở nhanh khi chạm Widget ("clock", "calendar", "weather")
    fun tapPkg(ctx: Context, slot: String): String =
        get(ctx).getString("tap_pkg_$slot", "")?.trim() ?: ""

    fun setTapPkg(ctx: Context, slot: String, pkg: String) {
        get(ctx).edit().putString("tap_pkg_$slot", pkg.trim()).apply()
    }

    fun applyWidgetPreset(ctx: Context, preset: WidgetPreset) {
        get(ctx).edit()
            .putString("preset_id", preset.id)
            .putString("bg1", preset.bg1)
            .putString("bg2", preset.bg2)
            .putString("txt_col", preset.txt)
            .putString("acc_col", preset.acc)
            .putString("brd_col", preset.brd)
            .putInt("opacity", preset.opacity)
            .apply()
    }
}
