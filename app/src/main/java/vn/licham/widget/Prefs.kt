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
