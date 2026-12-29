package vn.licham.widget

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import java.util.Locale

/**
 * Lấy vị trí thô (ACCESS_COARSE_LOCATION) CHỈ khi người dùng mở ứng dụng và cho phép.
 * Dùng API Android 12+ (getCurrentLocation), KHÔNG dùng quyền vị trí chạy nền.
 */
object Gps {

    fun hasPermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun lastKnown(ctx: Context): Location? {
        if (!hasPermission(ctx)) return null
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        var best: Location? = null
        val providers = try {
            lm.getProviders(true)
        } catch (_: Exception) {
            emptyList()
        }
        for (p in providers) {
            val loc = try {
                lm.getLastKnownLocation(p)
            } catch (_: SecurityException) {
                null
            }
            if (loc != null && (best == null || loc.time > best.time)) {
                best = loc
            }
        }
        return best
    }

    @SuppressLint("MissingPermission")
    fun requestOnce(ctx: Context, onResult: (Location?) -> Unit) {
        if (!hasPermission(ctx)) {
            onResult(null)
            return
        }
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            onResult(null)
            return
        }

        val provider = when {
            lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }

        if (provider == null) {
            onResult(lastKnown(ctx))
            return
        }

        try {
            lm.getCurrentLocation(provider, null, ctx.mainExecutor) { loc ->
                onResult(loc ?: lastKnown(ctx))
            }
        } catch (_: Exception) {
            onResult(lastKnown(ctx))
        }
    }

    fun resolvePlaceName(ctx: Context, lat: Double, lon: Double): String {
        if (!Geocoder.isPresent()) return Prefs.place(ctx)
        return try {
            @Suppress("DEPRECATION")
            val list = Geocoder(ctx, Locale("vi", "VN")).getFromLocation(lat, lon, 1)
            val addr = list?.firstOrNull()
            val candidate = addr?.subAdminArea
                ?: addr?.locality
                ?: addr?.adminArea
                ?: addr?.subLocality
            candidate?.trim()?.take(48)?.ifEmpty { Prefs.DEFAULT_PLACE } ?: Prefs.DEFAULT_PLACE
        } catch (_: Exception) {
            Prefs.place(ctx)
        }
    }
}
