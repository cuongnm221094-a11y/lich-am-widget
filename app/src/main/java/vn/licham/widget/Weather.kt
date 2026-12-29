package vn.licham.widget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Tải dữ liệu thời tiết & chất lượng không khí từ 5 nguồn HTTPS (có tự động dự phòng về Open-Meteo):
 * 1) Open-Meteo (miễn phí, mặc định)
 * 2) MET Norway / Yr.no (miễn phí)
 * 3) wttr.in (miễn phí)
 * 4) OpenWeatherMap (API key tùy chọn)
 * 5) WeatherAPI.com (API key tùy chọn)
 *
 * Bảo mật: chỉ gọi HTTPS, giới hạn 256 KB/phản hồi, timeout 8 giây, chặn redirect sang HTTP,
 * kiểm tra biên tọa độ & định dạng API key trước khi ghép URL, cooldown chống spam request.
 */
object Weather {

    data class ForecastDay(
        val label: String,
        val wmoCode: Int,
        val tempMin: Double,
        val tempMax: Double,
        val rainProb: Int
    )

    data class WeatherData(
        val city: String,
        val temp: Double,
        val feelsLike: Double,
        val wmoCode: Int,
        val humidity: Int,
        val windKmh: Double,
        val uvMax: Double,
        val aqi: Int,
        val pm25: Double,
        val pm10: Double,
        val sourceId: String,
        val sourceTitle: String,
        val note: String,
        val updatedAt: Long,
        val forecast: List<ForecastDay>
    )

    private const val AUTO_COOLDOWN_MS = 15 * 60 * 1000L
    private const val FORCE_COOLDOWN_MS = 20 * 1000L
    private const val TIMEOUT_MS = 8000
    private const val MAX_BODY_BYTES = 256 * 1024
    private const val USER_AGENT = "LichAmWidget/1.2.1 (vn.licham.widget)"

    fun fetch(ctx: Context, force: Boolean): Boolean {
        val prefs = Prefs.get(ctx)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("weather_ts", 0L)
        val minInterval = if (force) FORCE_COOLDOWN_MS else AUTO_COOLDOWN_MS
        if (last > 0L && now - last < minInterval) {
            return false
        }

        val lat = Prefs.lat(ctx)
        val lon = Prefs.lon(ctx)
        val city = Prefs.place(ctx)
        val selected = Prefs.weatherSource(ctx)

        var data: WeatherData? = null
        var fallbackReason: String? = null

        when (selected) {
            WeatherSource.OPEN_METEO -> data = fetchOpenMeteo(lat, lon, city)
            WeatherSource.MET_NORWAY -> {
                data = fetchMetNorway(lat, lon, city)
                if (data == null) fallbackReason = "MET Norway không phản hồi"
            }
            WeatherSource.WTTR -> {
                data = fetchWttr(lat, lon, city)
                if (data == null) fallbackReason = "wttr.in không phản hồi"
            }
            WeatherSource.OPENWEATHERMAP -> {
                val key = Prefs.apiKey(ctx, selected)
                if (key.isEmpty()) {
                    fallbackReason = "Chưa nhập API key OpenWeatherMap"
                } else {
                    data = fetchOpenWeatherMap(lat, lon, city, key)
                    if (data == null) fallbackReason = "OpenWeatherMap lỗi/sai key"
                }
            }
            WeatherSource.WEATHER_API -> {
                val key = Prefs.apiKey(ctx, selected)
                if (key.isEmpty()) {
                    fallbackReason = "Chưa nhập API key WeatherAPI.com"
                } else {
                    data = fetchWeatherApi(lat, lon, city, key)
                    if (data == null) fallbackReason = "WeatherAPI.com lỗi/sai key"
                }
            }
        }

        // Tự động dự phòng về Open-Meteo nếu nguồn đã chọn gặp sự cố
        if (data == null && selected != WeatherSource.OPEN_METEO) {
            data = fetchOpenMeteo(lat, lon, city)?.copy(
                note = "Dự phòng Open-Meteo (${fallbackReason ?: "lỗi nguồn"})"
            )
        }

        if (data == null) return false

        // Bổ sung AQI từ Open-Meteo nếu nguồn chính chưa có AQI
        val finalData = if (data.aqi < 0) {
            val air = fetchOpenMeteoAqi(lat, lon)
            if (air != null) {
                data.copy(aqi = air.first, pm25 = air.second, pm10 = air.third)
            } else data
        } else data

        saveCache(ctx, finalData)
        return true
    }

    fun cached(ctx: Context): WeatherData? {
        val raw = Prefs.get(ctx).getString("wdata_v2", null)
        if (raw != null) {
            fromJson(raw)?.let { return it }
        }
        // Tương thích ngược với cache wjson/ajson từ v1.0–v1.1
        return parseLegacyCache(ctx)
    }

    private fun saveCache(ctx: Context, d: WeatherData) {
        Prefs.get(ctx).edit()
            .putString("wdata_v2", toJson(d))
            .putLong("weather_ts", d.updatedAt)
            .apply()
    }

    private fun parseLegacyCache(ctx: Context): WeatherData? {
        val prefs = Prefs.get(ctx)
        val wjson = prefs.getString("wjson", null) ?: return null
        val ajson = prefs.getString("ajson", null)
        val base = parseOpenMeteoBody(wjson, Prefs.place(ctx)) ?: return null
        val air = ajson?.let { parseOpenMeteoAqiBody(it) }
        return if (air != null) base.copy(aqi = air.first, pm25 = air.second, pm10 = air.third) else base
    }

    private fun fetchOpenMeteo(lat: Double, lon: Double, city: String): WeatherData? {
        val latS = Prefs.formatCoord(lat)
        val lonS = Prefs.formatCoord(lon)
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$latS&longitude=$lonS" +
            "&current=temperature_2m,weather_code,relative_humidity_2m,apparent_temperature,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max" +
            "&timezone=auto&forecast_days=3"
        val body = httpGet(url) ?: return null
        return parseOpenMeteoBody(body, city)
    }

    private fun parseOpenMeteoBody(body: String, city: String): WeatherData? = try {
        val root = JSONObject(body)
        val cur = root.getJSONObject("current")
        val daily = root.optJSONObject("daily")
        val codes = daily?.optJSONArray("weather_code")
        val maxArr = daily?.optJSONArray("temperature_2m_max")
        val minArr = daily?.optJSONArray("temperature_2m_min")
        val popArr = daily?.optJSONArray("precipitation_probability_max")
        val uvArr = daily?.optJSONArray("uv_index_max")

        val today = LocalDate.now()
        val fc = mutableListOf<ForecastDay>()
        if (codes != null && maxArr != null && minArr != null) {
            for (i in 0 until minOf(3, codes.length())) {
                fc.add(
                    ForecastDay(
                        label = dayLabel(today, i),
                        wmoCode = codes.optInt(i, 0),
                        tempMin = minArr.optDouble(i, Double.NaN),
                        tempMax = maxArr.optDouble(i, Double.NaN),
                        rainProb = popArr?.optInt(i, -1) ?: -1
                    )
                )
            }
        }
        WeatherData(
            city = city,
            temp = cur.optDouble("temperature_2m", Double.NaN),
            feelsLike = cur.optDouble("apparent_temperature", Double.NaN),
            wmoCode = cur.optInt("weather_code", 0),
            humidity = cur.optInt("relative_humidity_2m", -1),
            windKmh = cur.optDouble("wind_speed_10m", Double.NaN),
            uvMax = uvArr?.optDouble(0, Double.NaN) ?: Double.NaN,
            aqi = -1,
            pm25 = Double.NaN,
            pm10 = Double.NaN,
            sourceId = WeatherSource.OPEN_METEO.id,
            sourceTitle = WeatherSource.OPEN_METEO.title,
            note = "",
            updatedAt = System.currentTimeMillis(),
            forecast = fc
        )
    } catch (_: Exception) {
        null
    }

    private fun fetchOpenMeteoAqi(lat: Double, lon: Double): Triple<Int, Double, Double>? {
        val url = "https://air-quality-api.open-meteo.com/v1/air-quality" +
            "?latitude=${Prefs.formatCoord(lat)}&longitude=${Prefs.formatCoord(lon)}" +
            "&current=us_aqi,pm2_5,pm10&timezone=auto"
        val body = httpGet(url) ?: return null
        return parseOpenMeteoAqiBody(body)
    }

    private fun parseOpenMeteoAqiBody(body: String): Triple<Int, Double, Double>? = try {
        val cur = JSONObject(body).getJSONObject("current")
        val aqi = cur.optInt("us_aqi", -1)
        val pm25 = cur.optDouble("pm2_5", Double.NaN)
        val pm10 = cur.optDouble("pm10", Double.NaN)
        if (aqi >= 0) Triple(aqi, pm25, pm10) else null
    } catch (_: Exception) {
        null
    }

    private fun fetchMetNorway(lat: Double, lon: Double, city: String): WeatherData? {
        val url = "https://api.met.no/weatherapi/locationforecast/2.0/compact" +
            "?lat=${Prefs.formatCoord(lat)}&lon=${Prefs.formatCoord(lon)}"
        val body = httpGet(url) ?: return null
        return try {
            val series = JSONObject(body).getJSONObject("properties").getJSONArray("timeseries")
            if (series.length() == 0) return null
            val first = series.getJSONObject(0).getJSONObject("data")
            val inst = first.getJSONObject("instant").getJSONObject("details")
            val sym = first.optJSONObject("next_1_hours")?.optJSONObject("summary")?.optString("symbol_code")
                ?: first.optJSONObject("next_6_hours")?.optJSONObject("summary")?.optString("symbol_code")
                ?: "cloudy"

            val today = LocalDate.now()
            val minByDate = linkedMapOf<String, Double>()
            val maxByDate = linkedMapOf<String, Double>()
            val codeByDate = linkedMapOf<String, Int>()
            val rainByDate = linkedMapOf<String, Int>()

            for (i in 0 until minOf(series.length(), 72)) {
                val item = series.getJSONObject(i)
                val dateKey = item.optString("time", "").take(10)
                if (dateKey.length != 10) continue
                val dObj = item.getJSONObject("data")
                val t = dObj.getJSONObject("instant").getJSONObject("details").optDouble("air_temperature", Double.NaN)
                if (!t.isNaN()) {
                    minByDate[dateKey] = minOf(minByDate[dateKey] ?: t, t)
                    maxByDate[dateKey] = maxOf(maxByDate[dateKey] ?: t, t)
                }
                val nextSym = dObj.optJSONObject("next_6_hours")?.optJSONObject("summary")?.optString("symbol_code")
                    ?: dObj.optJSONObject("next_1_hours")?.optJSONObject("summary")?.optString("symbol_code")
                if (nextSym != null && !codeByDate.containsKey(dateKey)) {
                    codeByDate[dateKey] = metSymbolToWmo(nextSym)
                }
                val precip = dObj.optJSONObject("next_6_hours")?.optJSONObject("details")?.optDouble("precipitation_amount", 0.0) ?: 0.0
                val estProb = when {
                    precip >= 3.0 -> 85
                    precip >= 0.8 -> 60
                    precip > 0.0 -> 35
                    else -> 10
                }
                rainByDate[dateKey] = maxOf(rainByDate[dateKey] ?: 0, estProb)
            }

            val fc = mutableListOf<ForecastDay>()
            for (i in 0..2) {
                val key = today.plusDays(i.toLong()).toString()
                if (minByDate.containsKey(key)) {
                    fc.add(
                        ForecastDay(
                            label = dayLabel(today, i),
                            wmoCode = codeByDate[key] ?: 2,
                            tempMin = minByDate[key] ?: Double.NaN,
                            tempMax = maxByDate[key] ?: Double.NaN,
                            rainProb = rainByDate[key] ?: -1
                        )
                    )
                }
            }

            val windMs = inst.optDouble("wind_speed", Double.NaN)
            WeatherData(
                city = city,
                temp = inst.optDouble("air_temperature", Double.NaN),
                feelsLike = inst.optDouble("air_temperature", Double.NaN),
                wmoCode = metSymbolToWmo(sym),
                humidity = inst.optDouble("relative_humidity", -1.0).roundToInt(),
                windKmh = if (!windMs.isNaN()) windMs * 3.6 else Double.NaN,
                uvMax = Double.NaN,
                aqi = -1,
                pm25 = Double.NaN,
                pm10 = Double.NaN,
                sourceId = WeatherSource.MET_NORWAY.id,
                sourceTitle = WeatherSource.MET_NORWAY.title,
                note = "",
                updatedAt = System.currentTimeMillis(),
                forecast = fc
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchWttr(lat: Double, lon: Double, city: String): WeatherData? {
        val url = "https://wttr.in/${Prefs.formatCoord(lat)},${Prefs.formatCoord(lon)}?format=j1"
        val body = httpGet(url) ?: return null
        return try {
            val root = JSONObject(body)
            val cur = root.getJSONArray("current_condition").getJSONObject(0)
            val days = root.optJSONArray("weather")
            val today = LocalDate.now()
            val fc = mutableListOf<ForecastDay>()
            if (days != null) {
                for (i in 0 until minOf(3, days.length())) {
                    val d = days.getJSONObject(i)
                    val hourly = d.optJSONArray("hourly")
                    var bestCode = 0
                    var maxRain = -1
                    if (hourly != null && hourly.length() > 0) {
                        val mid = hourly.getJSONObject(hourly.length() / 2)
                        bestCode = wwoToWmo(mid.optString("weatherCode", "113").toIntOrNull() ?: 113)
                        for (h in 0 until hourly.length()) {
                            val r = hourly.getJSONObject(h).optString("chanceofrain", "-1").toIntOrNull() ?: -1
                            if (r > maxRain) maxRain = r
                        }
                    }
                    fc.add(
                        ForecastDay(
                            label = dayLabel(today, i),
                            wmoCode = bestCode,
                            tempMin = d.optString("mintempC", "").toDoubleOrNull() ?: Double.NaN,
                            tempMax = d.optString("maxtempC", "").toDoubleOrNull() ?: Double.NaN,
                            rainProb = maxRain
                        )
                    )
                }
            }
            WeatherData(
                city = city,
                temp = cur.optString("temp_C", "").toDoubleOrNull() ?: Double.NaN,
                feelsLike = cur.optString("FeelsLikeC", "").toDoubleOrNull() ?: Double.NaN,
                wmoCode = wwoToWmo(cur.optString("weatherCode", "113").toIntOrNull() ?: 113),
                humidity = cur.optString("humidity", "-1").toIntOrNull() ?: -1,
                windKmh = cur.optString("windspeedKmph", "").toDoubleOrNull() ?: Double.NaN,
                uvMax = cur.optString("uvIndex", "").toDoubleOrNull() ?: Double.NaN,
                aqi = -1,
                pm25 = Double.NaN,
                pm10 = Double.NaN,
                sourceId = WeatherSource.WTTR.id,
                sourceTitle = WeatherSource.WTTR.title,
                note = "",
                updatedAt = System.currentTimeMillis(),
                forecast = fc
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchOpenWeatherMap(lat: Double, lon: Double, city: String, apiKey: String): WeatherData? {
        val latS = Prefs.formatCoord(lat)
        val lonS = Prefs.formatCoord(lon)
        val curBody = httpGet("https://api.openweathermap.org/data/2.5/weather?lat=$latS&lon=$lonS&appid=$apiKey&units=metric&lang=vi")
            ?: return null
        val fcBody = httpGet("https://api.openweathermap.org/data/2.5/forecast?lat=$latS&lon=$lonS&appid=$apiKey&units=metric&cnt=24")

        return try {
            val cur = JSONObject(curBody)
            val main = cur.getJSONObject("main")
            val wId = cur.getJSONArray("weather").getJSONObject(0).optInt("id", 800)
            val windMs = cur.optJSONObject("wind")?.optDouble("speed", Double.NaN) ?: Double.NaN

            val today = LocalDate.now()
            val fc = mutableListOf<ForecastDay>()
            if (fcBody != null) {
                val list = JSONObject(fcBody).optJSONArray("list")
                val mins = linkedMapOf<String, Double>()
                val maxs = linkedMapOf<String, Double>()
                val codes = linkedMapOf<String, Int>()
                val pops = linkedMapOf<String, Int>()
                if (list != null) {
                    for (i in 0 until list.length()) {
                        val item = list.getJSONObject(i)
                        val key = item.optString("dt_txt", "").take(10)
                        if (key.length != 10) continue
                        val im = item.getJSONObject("main")
                        val tMin = im.optDouble("temp_min", Double.NaN)
                        val tMax = im.optDouble("temp_max", Double.NaN)
                        if (!tMin.isNaN()) mins[key] = minOf(mins[key] ?: tMin, tMin)
                        if (!tMax.isNaN()) maxs[key] = maxOf(maxs[key] ?: tMax, tMax)
                        val cid = item.optJSONArray("weather")?.optJSONObject(0)?.optInt("id", 800) ?: 800
                        if (!codes.containsKey(key)) codes[key] = owmToWmo(cid)
                        val p = (item.optDouble("pop", 0.0) * 100.0).roundToInt()
                        pops[key] = maxOf(pops[key] ?: 0, p)
                    }
                }
                for (i in 0..2) {
                    val key = today.plusDays(i.toLong()).toString()
                    if (mins.containsKey(key)) {
                        fc.add(ForecastDay(dayLabel(today, i), codes[key] ?: 0, mins[key]!!, maxs[key]!!, pops[key] ?: -1))
                    }
                }
            }

            WeatherData(
                city = city,
                temp = main.optDouble("temp", Double.NaN),
                feelsLike = main.optDouble("feels_like", Double.NaN),
                wmoCode = owmToWmo(wId),
                humidity = main.optInt("humidity", -1),
                windKmh = if (!windMs.isNaN()) windMs * 3.6 else Double.NaN,
                uvMax = Double.NaN,
                aqi = -1,
                pm25 = Double.NaN,
                pm10 = Double.NaN,
                sourceId = WeatherSource.OPENWEATHERMAP.id,
                sourceTitle = WeatherSource.OPENWEATHERMAP.title,
                note = "",
                updatedAt = System.currentTimeMillis(),
                forecast = fc
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchWeatherApi(lat: Double, lon: Double, city: String, apiKey: String): WeatherData? {
        val url = "https://api.weatherapi.com/v1/forecast.json?key=$apiKey&q=${Prefs.formatCoord(lat)},${Prefs.formatCoord(lon)}&days=3&aqi=yes&alerts=no"
        val body = httpGet(url) ?: return null
        return try {
            val root = JSONObject(body)
            val cur = root.getJSONObject("current")
            val condCode = cur.getJSONObject("condition").optInt("code", 1000)
            val aq = cur.optJSONObject("air_quality")
            val pm25 = aq?.optDouble("pm2_5", Double.NaN) ?: Double.NaN
            val pm10 = aq?.optDouble("pm10", Double.NaN) ?: Double.NaN
            val aqi = if (!pm25.isNaN()) pm25ToUsAqi(pm25) else -1

            val today = LocalDate.now()
            val fc = mutableListOf<ForecastDay>()
            val days = root.optJSONObject("forecast")?.optJSONArray("forecastday")
            if (days != null) {
                for (i in 0 until minOf(3, days.length())) {
                    val d = days.getJSONObject(i).getJSONObject("day")
                    fc.add(
                        ForecastDay(
                            label = dayLabel(today, i),
                            wmoCode = weatherApiCodeToWmo(d.getJSONObject("condition").optInt("code", 1000)),
                            tempMin = d.optDouble("mintemp_c", Double.NaN),
                            tempMax = d.optDouble("maxtemp_c", Double.NaN),
                            rainProb = d.optInt("daily_chance_of_rain", -1)
                        )
                    )
                }
            }

            WeatherData(
                city = city,
                temp = cur.optDouble("temp_c", Double.NaN),
                feelsLike = cur.optDouble("feelslike_c", Double.NaN),
                wmoCode = weatherApiCodeToWmo(condCode),
                humidity = cur.optInt("humidity", -1),
                windKmh = cur.optDouble("wind_kph", Double.NaN),
                uvMax = cur.optDouble("uv", Double.NaN),
                aqi = aqi,
                pm25 = pm25,
                pm10 = pm10,
                sourceId = WeatherSource.WEATHER_API.id,
                sourceTitle = WeatherSource.WEATHER_API.title,
                note = "",
                updatedAt = System.currentTimeMillis(),
                forecast = fc
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun dayLabel(today: LocalDate, offset: Int): String = when (offset) {
        0 -> "H.NAY"
        1 -> "NGÀY MAI"
        else -> {
            val d = today.plusDays(offset.toLong())
            "${Lunar.dayOfWeekShort(d)} ${d.dayOfMonth}/${d.monthValue}"
        }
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
                setRequestProperty("User-Agent", USER_AGENT)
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

    fun pm25ToUsAqi(pm25: Double): Int {
        val c = pm25.coerceAtLeast(0.0)
        return when {
            c <= 12.0 -> ((50.0 / 12.0) * c).roundToInt()
            c <= 35.4 -> (51 + ((100 - 51) / (35.4 - 12.1)) * (c - 12.1)).roundToInt()
            c <= 55.4 -> (101 + ((150 - 101) / (55.4 - 35.5)) * (c - 35.5)).roundToInt()
            c <= 150.4 -> (151 + ((200 - 151) / (150.4 - 55.5)) * (c - 55.5)).roundToInt()
            c <= 250.4 -> (201 + ((300 - 201) / (250.4 - 150.5)) * (c - 150.5)).roundToInt()
            else -> (301 + ((500 - 301) / 250.0) * (c - 250.5)).roundToInt().coerceAtMost(500)
        }
    }

    private fun metSymbolToWmo(sym: String): Int = when {
        sym.contains("thunder") -> 95
        sym.contains("snow") || sym.contains("sleet") -> 73
        sym.contains("heavyrain") -> 65
        sym.contains("rainshowers") -> 80
        sym.contains("lightrain") -> 61
        sym.contains("rain") -> 63
        sym.contains("fog") -> 45
        sym.contains("clearsky") -> 0
        sym.contains("fair") -> 1
        sym.contains("partlycloudy") -> 2
        else -> 3
    }

    private fun wwoToWmo(code: Int): Int = when (code) {
        113 -> 0
        116 -> 2
        119, 122 -> 3
        143, 248, 260 -> 45
        176, 263, 266, 293, 296 -> 53
        299, 302, 353 -> 63
        305, 308, 356, 359 -> 65
        179, 227, 230, 323, 326, 329, 332, 335, 338, 368, 371 -> 73
        200, 386, 389, 392, 395 -> 95
        else -> 2
    }

    private fun owmToWmo(id: Int): Int = when (id) {
        in 200..232 -> 95
        in 300..321 -> 53
        500 -> 61
        501 -> 63
        in 502..531 -> 65
        in 600..622 -> 73
        in 701..781 -> 45
        800 -> 0
        801 -> 1
        802 -> 2
        else -> 3
    }

    private fun weatherApiCodeToWmo(code: Int): Int = when (code) {
        1000 -> 0
        1003 -> 2
        1006, 1009 -> 3
        1030, 1135, 1147 -> 45
        1063, 1150, 1153, 1180, 1183 -> 53
        1186, 1189, 1240 -> 63
        1192, 1195, 1243, 1246 -> 65
        1066, 1114, 1117, 1210, 1213, 1216, 1219, 1222, 1225 -> 73
        1087, 1273, 1276, 1279, 1282 -> 95
        else -> 2
    }

    private fun toJson(d: WeatherData): String {
        val fcArr = JSONArray()
        for (f in d.forecast) {
            fcArr.put(
                JSONObject()
                    .put("label", f.label)
                    .put("wmo", f.wmoCode)
                    .put("min", if (f.tempMin.isNaN()) JSONObject.NULL else f.tempMin)
                    .put("max", if (f.tempMax.isNaN()) JSONObject.NULL else f.tempMax)
                    .put("rain", f.rainProb)
            )
        }
        return JSONObject()
            .put("city", d.city)
            .put("temp", if (d.temp.isNaN()) JSONObject.NULL else d.temp)
            .put("feels", if (d.feelsLike.isNaN()) JSONObject.NULL else d.feelsLike)
            .put("wmo", d.wmoCode)
            .put("hum", d.humidity)
            .put("wind", if (d.windKmh.isNaN()) JSONObject.NULL else d.windKmh)
            .put("uv", if (d.uvMax.isNaN()) JSONObject.NULL else d.uvMax)
            .put("aqi", d.aqi)
            .put("pm25", if (d.pm25.isNaN()) JSONObject.NULL else d.pm25)
            .put("pm10", if (d.pm10.isNaN()) JSONObject.NULL else d.pm10)
            .put("srcId", d.sourceId)
            .put("srcTitle", d.sourceTitle)
            .put("note", d.note)
            .put("ts", d.updatedAt)
            .put("fc", fcArr)
            .toString()
    }

    private fun fromJson(raw: String): WeatherData? = try {
        val o = JSONObject(raw)
        val fc = mutableListOf<ForecastDay>()
        val arr = o.optJSONArray("fc")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                fc.add(
                    ForecastDay(
                        label = item.optString("label", ""),
                        wmoCode = item.optInt("wmo", 0),
                        tempMin = item.optDouble("min", Double.NaN),
                        tempMax = item.optDouble("max", Double.NaN),
                        rainProb = item.optInt("rain", -1)
                    )
                )
            }
        }
        WeatherData(
            city = o.optString("city", Prefs.DEFAULT_PLACE),
            temp = o.optDouble("temp", Double.NaN),
            feelsLike = o.optDouble("feels", Double.NaN),
            wmoCode = o.optInt("wmo", 0),
            humidity = o.optInt("hum", -1),
            windKmh = o.optDouble("wind", Double.NaN),
            uvMax = o.optDouble("uv", Double.NaN),
            aqi = o.optInt("aqi", -1),
            pm25 = o.optDouble("pm25", Double.NaN),
            pm10 = o.optDouble("pm10", Double.NaN),
            sourceId = o.optString("srcId", WeatherSource.OPEN_METEO.id),
            sourceTitle = o.optString("srcTitle", WeatherSource.OPEN_METEO.title),
            note = o.optString("note", ""),
            updatedAt = o.optLong("ts", 0L),
            forecast = fc
        )
    } catch (_: Exception) {
        null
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
