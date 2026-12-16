package vn.licham.widget

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import org.json.JSONObject
import java.util.Random

/**
 * Tạo bitmap hiệu ứng thời tiết (mưa, tuyết, ánh sáng dịu) cho ViewFlipper trên Widget.
 */
object Fx {

    val MODES = listOf("auto", "rain", "snow", "glow", "none")
    val MODE_LABELS = listOf("Tự động theo thời tiết", "Mưa rơi", "Tuyết rơi", "Ánh sáng dịu", "Tắt hiệu ứng")

    fun resolveKind(prefs: SharedPreferences): String {
        val mode = prefs.getString("fx_mode", "auto") ?: "auto"
        if (mode != "auto") return mode
        val wjson = prefs.getString("wjson", null) ?: return "glow"
        return try {
            val code = JSONObject(wjson).getJSONObject("current").optInt("weather_code", 0)
            when (code) {
                in 51..67, in 80..82, 95, 96, 99 -> "rain"
                in 71..77, 85, 86 -> "snow"
                else -> "glow"
            }
        } catch (_: Exception) {
            "glow"
        }
    }

    fun renderFrames(kind: String, w: Int, h: Int, radiusPx: Float, alphaPct: Int): Pair<Bitmap, Bitmap> {
        val a = (alphaPct.coerceIn(10, 100) * 255) / 100
        return buildTile(kind, w, h, radiusPx, a, 101L) to buildTile(kind, w, h, radiusPx, a, 202L)
    }

    private fun buildTile(kind: String, w: Int, h: Int, radiusPx: Float, alpha: Int, seed: Long): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(64), h.coerceAtLeast(32), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val clip = Path().apply {
            addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radiusPx, radiusPx, Path.Direction.CW)
        }
        c.clipPath(clip)
        val rnd = Random(seed)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (kind) {
            "rain" -> {
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = 2.2f
                val count = (w * h / 2200).coerceIn(14, 48)
                for (i in 0 until count) {
                    val x = rnd.nextFloat() * w
                    val y = rnd.nextFloat() * h
                    val len = 12f + rnd.nextFloat() * 18f
                    paint.color = Color.argb((alpha * (0.35f + rnd.nextFloat() * 0.55f)).toInt(), 186, 230, 253)
                    c.drawLine(x, y, x - len * 0.25f, y + len, paint)
                }
            }
            "snow" -> {
                val count = (w * h / 2600).coerceIn(12, 42)
                for (i in 0 until count) {
                    val x = rnd.nextFloat() * w
                    val y = rnd.nextFloat() * h
                    val r = 2f + rnd.nextFloat() * 3.2f
                    paint.color = Color.argb((alpha * (0.4f + rnd.nextFloat() * 0.55f)).toInt(), 255, 255, 255)
                    c.drawCircle(x, y, r, paint)
                }
            }
            "glow" -> {
                val cx = if (seed == 101L) w * 0.82f else w * 0.68f
                val cy = if (seed == 101L) h * 0.22f else h * 0.30f
                val r = (w.coerceAtLeast(h) * 0.65f).coerceAtLeast(60f)
                paint.shader = RadialGradient(
                    cx, cy, r,
                    intArrayOf(
                        Color.argb((alpha * 0.40f).toInt(), 251, 191, 36),
                        Color.argb((alpha * 0.14f).toInt(), 56, 189, 248),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                paint.shader = null
            }
            else -> {
                paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.TRANSPARENT, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
        }
        return bmp
    }
}
