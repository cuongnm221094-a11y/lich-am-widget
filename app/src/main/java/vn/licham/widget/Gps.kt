package vn.licham.widget

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import java.util.Locale

/**
 * Lấy vị trí thô (ACCESS_COARSE_LOCATION) CHỈ khi người dùng mở ứng dụng và cho phép.
 * Không sử dụng quyền vị trí chạy nền (ACCESS_BACKGROUND_LOCATION).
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
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            Build.VERSION.SDK_INT >= 31 && lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
            else -> null
        }

        if (provider == null) {
            onResult(lastKnown(ctx))
            return
        }

        if (Build.VERSION.SDK_INT >= 30) {
            try {
                lm.getCurrentLocation(provider, null, ctx.mainExecutor) { loc ->
                    onResult(loc ?: lastKnown(ctx))
                }
                return
            } catch (_: Exception) {
                // fallback
            }
        }

        try {
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(
                provider,
                object : LocationListener {
                    override fun onLocationChanged(location: Location) = onResult(location)
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                },
                Looper.getMainLooper()
            )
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
