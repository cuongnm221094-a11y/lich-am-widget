package vn.licham.widget

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lấy vị trí hiện tại CHỈ khi người dùng nhấn nút trong ứng dụng (KHÔNG theo dõi chạy nền).
 * - Hỗ trợ cả vị trí Gần đúng (ACCESS_COARSE_LOCATION) lẫn Chính xác (ACCESS_FINE_LOCATION).
 * - Chạy song song các nguồn khả dụng (Fused / Network / GPS) kèm fallback requestLocationUpdates
 *   cho máy OEM hay treo getCurrentLocation, giới hạn timeout 10 giây và dọn tài nguyên ngay khi xong.
 * - Phân giải tên địa điểm 4 tầng: Android Geocoder (async API 33+) -> BigDataCloud HTTPS ->
 *   Nominatim HTTPS -> tỉnh/thành Việt Nam gần nhất offline -> tọa độ (không bao giờ trả về tên cũ).
 */
object Gps {

    sealed class Result {
        data class Success(val location: Location, val source: String) : Result()
        data object PermissionDenied : Result()
        data object LocationDisabled : Result()
        data object Unavailable : Result()
    }

    private const val FRESH_CACHE_MS = 60_000L
    private const val FALLBACK_LIVE_DELAY_MS = 2_500L
    private const val TIMEOUT_MS = 10_000L
    private const val GEOCODE_TIMEOUT_MS = 4_500L
    private const val MAX_GEO_BYTES = 64 * 1024
    private const val USER_AGENT = "LichAmWidget/1.2.1 (vn.licham.widget)"

    private val PLUS_CODE_REGEX = Regex("^[2-9CFGHJMPQRVWX]{4,8}\\+[2-9CFGHJMPQRVWX]{2,3}.*")

    @Volatile
    private var activeCleanup: (() -> Unit)? = null

    fun hasFinePermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasCoarsePermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasPermission(ctx: Context): Boolean =
        hasFinePermission(ctx) || hasCoarsePermission(ctx)

    fun isLocationEnabled(ctx: Context): Boolean {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return try {
            lm.isLocationEnabled
        } catch (_: Exception) {
            true
        }
    }

    fun cancelActive() {
        val cleanup = activeCleanup
        activeCleanup = null
        cleanup?.invoke()
    }

    internal fun isValidCoord(lat: Double, lon: Double): Boolean =
        lat.isFinite() && lon.isFinite() &&
            lat in -90.0..90.0 && lon in -180.0..180.0 &&
            !(abs(lat) < 1e-6 && abs(lon) < 1e-6)

    private fun isValidLocation(loc: Location?): Boolean =
        loc != null && isValidCoord(loc.latitude, loc.longitude)

    private fun isProviderEnabledSafe(lm: LocationManager, provider: String): Boolean = try {
        lm.allProviders.contains(provider) && lm.isProviderEnabled(provider)
    } catch (_: Exception) {
        false
    }

    @SuppressLint("MissingPermission")
    fun lastKnown(ctx: Context): Location? {
        if (!hasPermission(ctx)) return null
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = linkedSetOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        try {
            providers.addAll(lm.allProviders)
        } catch (_: Exception) {
        }

        var best: Location? = null
        for (p in providers) {
            val loc = try {
                lm.getLastKnownLocation(p)
            } catch (_: Exception) {
                null
            }
            if (!isValidLocation(loc) || loc == null) continue
            if (best == null) {
                best = loc
                continue
            }
            val timeDiff = loc.time - best.time
            val isMuchNewer = timeDiff > 120_000L
            val isMuchOlder = timeDiff < -120_000L
            val isMoreAccurate = loc.hasAccuracy() && (!best.hasAccuracy() || loc.accuracy < best.accuracy)
            if (isMuchNewer || (!isMuchOlder && (timeDiff > 0 && !best.hasAccuracy() || isMoreAccurate))) {
                best = loc
            }
        }
        return best
    }

    @SuppressLint("MissingPermission")
    fun requestOnce(ctx: Context, onResult: (Result) -> Unit) {
        val appCtx = ctx.applicationContext
        val mainHandler = Handler(Looper.getMainLooper())

        fun deliver(r: Result) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                onResult(r)
            } else {
                mainHandler.post { onResult(r) }
            }
        }

        if (!hasPermission(appCtx)) {
            deliver(Result.PermissionDenied)
            return
        }
        val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            deliver(Result.Unavailable)
            return
        }
        if (!isLocationEnabled(appCtx)) {
            deliver(Result.LocationDisabled)
            return
        }

        // Hủy lần dò trước đó nếu còn chạy
        cancelActive()

        // Nếu vừa có vị trí lưu đệm rất mới (<= 60 giây), dùng ngay cho phản hồi tức thì
        val cachedNow = lastKnown(appCtx)
        if (cachedNow != null && cachedNow.time > 0L) {
            val ageMs = System.currentTimeMillis() - cachedNow.time
            if (ageMs in 0L..FRESH_CACHE_MS) {
                deliver(Result.Success(cachedNow, "${cachedNow.provider ?: "cache"}-fresh"))
                return
            }
        }

        val candidates = mutableListOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        )
        if (hasFinePermission(appCtx)) {
            candidates.add(LocationManager.GPS_PROVIDER)
        }
        val enabledProviders = candidates.filter { isProviderEnabledSafe(lm, it) }.toMutableList()
        if (enabledProviders.isEmpty() && isProviderEnabledSafe(lm, LocationManager.GPS_PROVIDER)) {
            enabledProviders.add(LocationManager.GPS_PROVIDER)
        }

        if (enabledProviders.isEmpty()) {
            if (cachedNow != null) {
                deliver(Result.Success(cachedNow, "lastKnown"))
            } else {
                deliver(Result.Unavailable)
            }
            return
        }

        val done = AtomicBoolean(false)
        val liveStarted = AtomicBoolean(false)
        val pendingCurrent = AtomicInteger(enabledProviders.size)
        val signals = mutableListOf<CancellationSignal>()
        val listeners = mutableListOf<LocationListener>()

        lateinit var timeoutRunnable: Runnable
        lateinit var fallbackLiveRunnable: Runnable

        fun cleanupOnly() {
            mainHandler.removeCallbacks(timeoutRunnable)
            mainHandler.removeCallbacks(fallbackLiveRunnable)
            synchronized(signals) {
                signals.forEach { runCatching { it.cancel() } }
                signals.clear()
            }
            synchronized(listeners) {
                listeners.forEach { l -> runCatching { lm.removeUpdates(l) } }
                listeners.clear()
            }
        }

        fun finish(result: Result) {
            if (!done.compareAndSet(false, true)) return
            activeCleanup = null
            cleanupOnly()
            deliver(result)
        }

        fun startLiveUpdatesFallback() {
            if (done.get() || !liveStarted.compareAndSet(false, true)) return
            mainHandler.post {
                if (done.get()) return@post
                var attached = 0
                for (provider in enabledProviders) {
                    val listener = LocationListener { location ->
                        if (isValidLocation(location)) {
                            finish(Result.Success(location, "$provider-live"))
                        }
                    }
                    val ok = try {
                        lm.requestLocationUpdates(
                            provider,
                            500L,
                            0f,
                            listener,
                            Looper.getMainLooper()
                        )
                        true
                    } catch (_: Exception) {
                        false
                    }
                    if (ok) {
                        synchronized(listeners) { listeners.add(listener) }
                        attached++
                    }
                }
                if (attached == 0 && pendingCurrent.get() <= 0) {
                    val fb = lastKnown(appCtx)
                    finish(if (fb != null) Result.Success(fb, "lastKnown") else Result.Unavailable)
                }
            }
        }

        timeoutRunnable = Runnable {
            val fb = lastKnown(appCtx)
            finish(if (fb != null) Result.Success(fb, "lastKnown") else Result.Unavailable)
        }
        fallbackLiveRunnable = Runnable {
            startLiveUpdatesFallback()
        }

        activeCleanup = {
            if (done.compareAndSet(false, true)) {
                cleanupOnly()
            }
        }

        mainHandler.postDelayed(timeoutRunnable, TIMEOUT_MS)
        mainHandler.postDelayed(fallbackLiveRunnable, FALLBACK_LIVE_DELAY_MS)

        // Chạy song song getCurrentLocation trên mọi provider đang bật
        for (provider in enabledProviders) {
            val sig = CancellationSignal()
            synchronized(signals) { signals.add(sig) }
            try {
                lm.getCurrentLocation(provider, sig, appCtx.mainExecutor) { loc ->
                    if (isValidLocation(loc) && loc != null) {
                        finish(Result.Success(loc, provider))
                    } else if (pendingCurrent.decrementAndGet() <= 0 && !done.get()) {
                        startLiveUpdatesFallback()
                    }
                }
            } catch (_: Exception) {
                if (pendingCurrent.decrementAndGet() <= 0 && !done.get()) {
                    startLiveUpdatesFallback()
                }
            }
        }
    }

    /**
     * Phân giải tên địa điểm Việt Nam 4 tầng (gọi trên background thread).
     * KHÔNG BAO GIỜ trả lại địa điểm cũ khi thất bại.
     */
    fun resolvePlaceName(ctx: Context, lat: Double, lon: Double): String {
        if (!isValidCoord(lat, lon)) return Prefs.DEFAULT_PLACE

        // Tầng 1: Android Geocoder (dùng API 33+ async khi khả dụng)
        resolveWithAndroidGeocoder(ctx, lat, lon)?.let { return it }

        // Tầng 2: HTTPS BigDataCloud (không cần API key, hỗ trợ tiếng Việt)
        resolveWithBigDataCloud(lat, lon)?.let { return it }

        // Tầng 3: HTTPS OpenStreetMap Nominatim (dự phòng khi BigDataCloud lỗi)
        resolveWithNominatim(lat, lon)?.let { return it }

        // Tầng 4: Tỉnh/thành Việt Nam gần nhất offline (đủ 63 tỉnh/thành)
        nearestVietnamProvince(lat, lon)?.let { return it }

        // Tầng 5: Hiển thị tọa độ hiện tại để phản ánh đúng vị trí thực
        return "${Prefs.formatCoord(lat)}, ${Prefs.formatCoord(lon)}"
    }

    private fun resolveWithAndroidGeocoder(ctx: Context, lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        return try {
            val geocoder = Geocoder(ctx.applicationContext, Locale("vi", "VN"))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val latch = CountDownLatch(1)
                var resolved: String? = null
                geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        resolved = formatAndroidAddress(addresses.firstOrNull())
                        latch.countDown()
                    }

                    override fun onError(errorMessage: String?) {
                        latch.countDown()
                    }
                })
                latch.await(3_500L, TimeUnit.MILLISECONDS)
                resolved
            } else {
                @Suppress("DEPRECATION")
                val list = geocoder.getFromLocation(lat, lon, 1)
                formatAndroidAddress(list?.firstOrNull())
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatAndroidAddress(addr: Address?): String? {
        if (addr == null) return null
        val sub = addr.subAdminArea?.takeIf { it.isNotBlank() }
            ?: addr.locality?.takeIf { it.isNotBlank() }
            ?: addr.subLocality?.takeIf { it.isNotBlank() }
        val city = addr.adminArea?.takeIf { it.isNotBlank() }
            ?: addr.locality?.takeIf { it.isNotBlank() }
        return formatPlaceParts(sub, city)
    }

    private fun resolveWithBigDataCloud(lat: Double, lon: Double): String? {
        val url = "https://api.bigdatacloud.net/data/reverse-geocode-client" +
            "?latitude=${Prefs.formatCoord(lat)}&longitude=${Prefs.formatCoord(lon)}&localityLanguage=vi"
        val body = httpGetHttps(url) ?: return null
        return parseBigDataCloudPlace(body)
    }

    private fun resolveWithNominatim(lat: Double, lon: Double): String? {
        val url = "https://nominatim.openstreetmap.org/reverse" +
            "?format=jsonv2&lat=${Prefs.formatCoord(lat)}&lon=${Prefs.formatCoord(lon)}&accept-language=vi&zoom=12"
        val body = httpGetHttps(url) ?: return null
        return parseNominatimPlace(body)
    }

    internal fun parseBigDataCloudPlace(json: String): String? = try {
        val o = JSONObject(json)
        val locality = o.optString("locality", "").trim()
        val city = o.optString("city", "").trim()
        val sub = o.optString("principalSubdivision", "").trim()
        val primary = locality.ifBlank { city }
        val secondary = sub.ifBlank { city }
        formatPlaceParts(primary, secondary)
    } catch (_: Exception) {
        null
    }

    internal fun parseNominatimPlace(json: String): String? = try {
        val root = JSONObject(json)
        val addr = root.optJSONObject("address")
        if (addr != null) {
            val primary = listOf("city_district", "county", "district", "town", "suburb", "village")
                .firstNotNullOfOrNull { k -> addr.optString(k, "").trim().takeIf { it.isNotEmpty() } }
            val secondary = listOf("city", "state", "province", "municipality")
                .firstNotNullOfOrNull { k -> addr.optString(k, "").trim().takeIf { it.isNotEmpty() } }
            formatPlaceParts(primary, secondary) ?: formatPlaceParts(root.optString("name", ""), null)
        } else {
            formatPlaceParts(root.optString("name", ""), null)
        }
    } catch (_: Exception) {
        null
    }

    internal fun formatPlaceParts(primaryRaw: String?, secondaryRaw: String?): String? {
        val p = cleanPlacePart(primaryRaw, stripProvincePrefix = false)
        val s = cleanPlacePart(secondaryRaw, stripProvincePrefix = true)
        val combined = when {
            p == null && s == null -> null
            p == null -> s
            s == null -> p
            p.equals(s, ignoreCase = true) -> s
            p.contains(s, ignoreCase = true) -> p
            s.contains(p, ignoreCase = true) -> s
            else -> {
                val joined = "$p, $s"
                if (joined.length <= 36) joined else s
            }
        }
        return combined?.trim()?.take(48)?.ifEmpty { null }
    }

    private fun cleanPlacePart(raw: String?, stripProvincePrefix: Boolean): String? {
        var s = raw?.trim()?.replace(Regex("\\s+"), " ") ?: return null
        if (s.isEmpty() || s.equals("Unnamed Road", ignoreCase = true)) return null
        if (PLUS_CODE_REGEX.matches(s) || s.all { it.isDigit() || it == '-' || it == ' ' }) return null

        val lower = s.lowercase(Locale.ROOT)
        s = when {
            lower == "thành phố hồ chí minh" || lower == "ho chi minh city" || lower == "tp hồ chí minh" ->
                "TP. Hồ Chí Minh"
            lower == "thành phố hà nội" || lower == "hanoi" || lower == "ha noi" ->
                "Hà Nội"
            lower == "thành phố đà nẵng" || lower == "da nang" ->
                "Đà Nẵng"
            lower == "thành phố hải phòng" || lower == "hai phong" ->
                "Hải Phòng"
            lower == "thành phố cần thơ" || lower == "can tho" ->
                "Cần Thơ"
            lower == "thành phố huế" || lower == "thừa thiên huế" || lower == "thua thien hue" ->
                "Huế"
            stripProvincePrefix && lower.startsWith("tỉnh ") ->
                s.substring(5).trim()
            stripProvincePrefix && lower.startsWith("thành phố ") ->
                s.substring(10).trim()
            lower.startsWith("thành phố ") ->
                "TP. " + s.substring(10).trim()
            else -> s
        }
        return s.takeIf { it.isNotEmpty() }
    }

    /**
     * Tra cứu tỉnh/thành phố Việt Nam gần nhất bằng công thức Haversine (100% offline).
     */
    internal fun nearestVietnamProvince(lat: Double, lon: Double, maxKm: Double = 85.0): String? {
        if (!isValidCoord(lat, lon)) return null
        var bestName: String? = null
        var bestDist = Double.MAX_VALUE
        for (c in Prefs.VN_CITIES) {
            val d = haversineKm(lat, lon, c.lat, c.lon)
            if (d < bestDist) {
                bestDist = d
                bestName = c.name
            }
        }
        return if (bestDist <= maxKm) bestName else null
    }

    internal fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    private fun httpGetHttps(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlStr)
            if (url.protocol != "https") return null
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = GEOCODE_TIMEOUT_MS.toInt()
                readTimeout = GEOCODE_TIMEOUT_MS.toInt()
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Language", "vi-VN,vi;q=0.9")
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
                    if (total > MAX_GEO_BYTES) return null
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
}
