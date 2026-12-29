package vn.licham.widget

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Tab 5: Cấu hình Widget ngoài màn hình khóa (hỗ trợ đủ cả 3 phương án cho Android 12+):
 * 1) Widget gốc chuẩn home_screen|keyguard (Android 16+/17 & Samsung Good Lock LockStar)
 * 2) Thẻ Widget ngoài màn hình khóa qua Thông báo tùy biến im lặng (mọi máy Android 12+)
 * 3) Vẽ trực tiếp Lịch Âm + Thời tiết + AQI lên Hình nền khóa FLAG_LOCK (mọi máy Android 12+)
 */
class LockTab(
    private val ui: Ui,
    private val askPerm: (String, () -> Unit, () -> Unit) -> Unit,
    private val pickImage: ((Uri) -> Unit) -> Unit
) {

    private lateinit var lockWidgetPreview: FrameLayout
    private lateinit var wpPreviewImg: ImageView
    private lateinit var wpStatusTv: TextView
    private lateinit var photoInfoTv: TextView

    fun view(): View {
        val scroll = ScrollView(ui.ctx).apply { isFillViewport = true }
        val root = ui.col().apply {
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(20))
        }
        val prefs = Prefs.get(ui.ctx)

        // Quyền riêng tư chung cho cả 3 phương án màn hình khóa
        val privCard = ui.card(root)
        privCard.addView(ui.tv("🛡️ Bảo mật & Riêng tư màn hình khóa", 15f, Pal.TEXT, bold = true))
        privCard.addView(
            ui.check(
                "Ẩn tên ngày giỗ / sự kiện cá nhân ngoài màn hình khóa (chỉ hiện lễ lớn, Mùng 1, Rằm)",
                prefs.getBoolean("lock_hide_events", false)
            ) { hide ->
                prefs.edit().putBoolean("lock_hide_events", hide).apply()
                LockSync.syncAll(ui.ctx, includeWallpaper = true, forceWallpaper = false)
                refreshPreviews()
            },
            ui.lpMatch(topDp = 4)
        )

        // ============================================================
        // PHƯƠNG ÁN 1: Widget màn hình khóa gốc (keyguard)
        // ============================================================
        val c1 = ui.card(root)
        c1.addView(ui.tv("1️⃣ Widget màn hình khóa gốc (Keyguard)", 15.5f, Pal.TEXT, bold = true))

        val isSamsung = Build.MANUFACTURER.equals("samsung", ignoreCase = true)
        val guideText = when {
            Build.VERSION.SDK_INT >= 36 ->
                "Máy bạn chạy Android ${Build.VERSION.RELEASE} (hỗ trợ Widget màn hình khóa gốc). Khóa máy → vuốt sang trang Widget → nhấn Thêm → chọn \"Lịch Âm Màn hình khóa\" (hoặc bất kỳ cỡ 2x1–4x3)."
            isSamsung ->
                "Máy Samsung (${Build.MODEL}, Android ${Build.VERSION.RELEASE}): tất cả 5 Widget đã bật chuẩn keyguard. Cài Good Lock → LockStar để đặt trực tiếp \"Lịch Âm Màn hình khóa\" ra màn hình khóa & AOD."
            else ->
                "Máy bạn chạy Android ${Build.VERSION.RELEASE}: tất cả 5 Widget đã bật chuẩn keyguard (sẵn sàng cho Android 16+ / ROM hỗ trợ). Với máy chưa có widget gốc ngoài màn hình khóa, hãy bật Phương án 2 hoặc 3 bên dưới."
        }
        c1.addView(ui.tv(guideText, 12.5f, Pal.SUB), ui.lpMatch(topDp = 4, bottomDp = 10))

        lockWidgetPreview = FrameLayout(ui.ctx)
        c1.addView(lockWidgetPreview, ui.lpMatch(bottomDp = 10))

        c1.addView(
            ui.btn("📌 Ghim Widget gọn \"Lịch Âm Màn hình khóa\"", Pal.FIELD, Pal.ACCENT) {
                pinLockWidget()
            },
            ui.lpMatch()
        )

        // ============================================================
        // PHƯƠNG ÁN 2: Thẻ Widget ngoài màn hình khóa (Thông báo im lặng)
        // ============================================================
        val c2 = ui.card(root)
        c2.addView(ui.tv("2️⃣ Thẻ Lịch Âm ngoài màn hình khóa (Mọi máy)", 15.5f, Pal.TEXT, bold = true))
        c2.addView(
            ui.tv(
                "Hiển thị thẻ widget Lịch Âm, Can Chi, Thời tiết & AQI ngay trên màn hình khóa (im lặng, không chuông/rung, có nút Cập nhật nhanh).",
                12.5f,
                Pal.SUB
            ),
            ui.lpMatch(topDp = 4, bottomDp = 6)
        )

        lateinit var notifChk: android.widget.CheckBox
        notifChk = ui.check("Bật thẻ Lịch Âm ngoài màn hình khóa", LockNotification.isEnabled(ui.ctx)) { on ->
            if (on && Build.VERSION.SDK_INT >= 33) {
                askPerm(
                    Manifest.permission.POST_NOTIFICATIONS,
                    {
                        prefs.edit().putBoolean("lock_notif_on", true).apply()
                        LockNotification.sync(ui.ctx)
                        LockSync.scheduleMidnightTick(ui.ctx)
                        ui.toast("Đã bật thẻ Lịch Âm ngoài màn hình khóa!")
                    },
                    {
                        notifChk.isChecked = false
                    }
                )
            } else {
                prefs.edit().putBoolean("lock_notif_on", on).apply()
                LockNotification.sync(ui.ctx)
                LockSync.scheduleMidnightTick(ui.ctx)
                ui.toast(if (on) "Đã bật thẻ màn hình khóa!" else "Đã tắt thẻ màn hình khóa")
            }
        }
        c2.addView(notifChk, ui.lpMatch(bottomDp = 8))

        val nBtnRow = ui.row()
        nBtnRow.addView(
            ui.btn("🔄 Cập nhật thẻ ngay", Pal.INDIGO, Color.WHITE) {
                if (!LockNotification.isEnabled(ui.ctx)) {
                    ui.toast("Hãy bật công tắc thẻ màn hình khóa ở trên trước")
                } else {
                    LockSync.fetchWeatherAndSyncAll(ui.ctx, force = true) {
                        Handler(Looper.getMainLooper()).post {
                            ui.toast("Đã cập nhật thẻ Lịch Âm & Thời tiết!")
                        }
                    }
                }
            },
            ui.lpWeight(1f, rightDp = 8)
        )
        nBtnRow.addView(
            ui.btn("⚙️ Cài đặt kênh", Pal.FIELD, Pal.TEXT) {
                openLockChannelSettings()
            },
            ui.lpWeight(0.85f)
        )
        c2.addView(nBtnRow, ui.lpMatch())

        // ============================================================
        // PHƯƠNG ÁN 3: Vẽ trực tiếp lên Hình nền màn hình khóa (FLAG_LOCK)
        // ============================================================
        val c3 = ui.card(root)
        c3.addView(ui.tv("3️⃣ Widget trực tiếp trên Hình nền khóa (Mọi máy)", 15.5f, Pal.TEXT, bold = true))
        c3.addView(
            ui.tv(
                "Vẽ khung Lịch Âm, Dự báo 3 ngày & AQI sắc nét ngay lên nền màn hình khóa (không nằm trong thanh thông báo, không bị vuốt xóa, gần như không tốn pin).",
                12.5f,
                Pal.SUB
            ),
            ui.lpMatch(topDp = 4, bottomDp = 10)
        )

        // Xem trước màn hình khóa tỷ lệ điện thoại
        val previewBox = FrameLayout(ui.ctx).apply {
            background = ui.rect(Color.BLACK, 18, Pal.BORDER, 2)
            setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4))
        }
        wpPreviewImg = ImageView(ui.ctx).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
        }
        previewBox.addView(
            wpPreviewImg,
            FrameLayout.LayoutParams(ui.dp(186), ui.dp(390), Gravity.CENTER)
        )
        c3.addView(
            previewBox,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = ui.dp(10)
            }
        )

        // Chọn nhanh 5 nền màu có sẵn
        c3.addView(ui.tv("Chọn nền màu sẵn hoặc ảnh từ máy:", 12.5f, Pal.SUB), ui.lpMatch(bottomDp = 6))
        val bgRow = ui.row()
        LockWallpaper.BG_PRESETS.forEachIndexed { idx, preset ->
            val b = ui.btn(preset.name, preset.bottom, Color.WHITE) {
                LockWallpaper.clearCustomPhoto(ui.ctx)
                prefs.edit().putInt("lock_wp_bg", idx).apply()
                updatePhotoInfo()
                renderWallpaperPreview()
            }
            b.textSize = 10.5f
            b.setPadding(ui.dp(3), ui.dp(6), ui.dp(3), ui.dp(6))
            bgRow.addView(b, ui.lpWeight(1f, rightDp = if (idx < LockWallpaper.BG_PRESETS.lastIndex) 4 else 0))
        }
        c3.addView(bgRow, ui.lpMatch(bottomDp = 8))

        val photoRow = ui.row()
        photoRow.addView(
            ui.btn("🖼️ Chọn ảnh nền từ máy", Pal.FIELD, Pal.ACCENT) {
                pickImage { uri ->
                    wpStatusTv.text = "Đang xử lý ảnh nền…"
                    Thread {
                        val ok = LockWallpaper.importUserPhoto(ui.ctx, uri)
                        Handler(Looper.getMainLooper()).post {
                            if (ok) {
                                updatePhotoInfo()
                                renderWallpaperPreview()
                                wpStatusTv.text = "✅ Đã nạp ảnh nền (chạm Áp dụng để đặt lên màn hình khóa)"
                            } else {
                                wpStatusTv.text = "⚠️ Không đọc được tệp ảnh đã chọn"
                            }
                        }
                    }.start()
                }
            },
            ui.lpWeight(1.2f, rightDp = 8)
        )
        photoRow.addView(
            ui.btn("🎨 Dùng nền màu", Pal.FIELD, Pal.TEXT) {
                LockWallpaper.clearCustomPhoto(ui.ctx)
                updatePhotoInfo()
                renderWallpaperPreview()
                wpStatusTv.text = "Đã chuyển về nền gradient mặc định"
            },
            ui.lpWeight(0.9f)
        )
        c3.addView(photoRow, ui.lpMatch(bottomDp = 4))

        photoInfoTv = ui.tv("", 11.5f, Pal.SUB)
        c3.addView(photoInfoTv, ui.lpMatch(bottomDp = 6))

        // Thanh trượt chỉnh vị trí & độ đậm
        addWpSlider(c3, "Vị trí khung trên màn hình khóa", "lock_wp_y", 25, 82, prefs.getInt("lock_wp_y", 62), "%")
        addWpSlider(c3, "Độ đậm nền khung kính", "lock_wp_alpha", 25, 95, prefs.getInt("lock_wp_alpha", 74), "%")

        c3.addView(
            ui.check("Hiển thị dự báo thời tiết 3 ngày", prefs.getBoolean("lock_wp_forecast", true)) { on ->
                prefs.edit().putBoolean("lock_wp_forecast", on).apply()
                renderWallpaperPreview()
            }
        )
        c3.addView(
            ui.check("Hiển thị chỉ số không khí AQI", prefs.getBoolean("lock_wp_aqi", true)) { on ->
                prefs.edit().putBoolean("lock_wp_aqi", on).apply()
                renderWallpaperPreview()
            }
        )
        c3.addView(
            ui.check("Tự động cập nhật ảnh nền khóa mỗi ngày & khi có thời tiết mới", LockWallpaper.isAutoEnabled(ui.ctx)) { on ->
                prefs.edit().putBoolean("lock_wp_auto", on).apply()
                LockSync.scheduleMidnightTick(ui.ctx)
                ui.toast(if (on) "Đã bật tự động cập nhật hình nền khóa" else "Đã tắt tự động cập nhật hình nền khóa")
            }
        )

        wpStatusTv = ui.tv("", 12f, Pal.SUB)
        c3.addView(
            ui.btn("✨ Áp dụng lên màn hình khóa ngay", Pal.GREEN, Color.parseColor("#064E3B")) {
                wpStatusTv.text = "Đang vẽ và đặt hình nền màn hình khóa…"
                LockSync.syncAll(ui.ctx, includeWallpaper = true, forceWallpaper = true) { ok ->
                    Handler(Looper.getMainLooper()).post {
                        wpStatusTv.text = if (ok) {
                            "✅ Đã đặt Lịch Âm & Thời tiết lên màn hình khóa! Hãy khóa máy để xem."
                        } else {
                            "⚠️ Không thể đặt hình nền khóa (kiểm tra quyền đặt hình nền của máy)."
                        }
                    }
                }
            },
            ui.lpMatch(topDp = 10)
        )
        c3.addView(wpStatusTv, ui.lpMatch(topDp = 6))

        scroll.addView(root)
        updatePhotoInfo()
        refreshPreviews()
        return scroll
    }

    private fun addWpSlider(
        parent: LinearLayout,
        title: String,
        key: String,
        min: Int,
        max: Int,
        current: Int,
        unit: String
    ) {
        val label = ui.tv("$title: $current$unit", 12.5f, Pal.SUB)
        val sb = SeekBar(ui.ctx).apply {
            this.max = max - min
            progress = (current - min).coerceIn(0, max - min)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val v = min + progress
                    label.text = "$title: $v$unit"
                    if (fromUser) {
                        Prefs.get(ui.ctx).edit().putInt(key, v).apply()
                        renderWallpaperPreview()
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        parent.addView(label, ui.lpMatch(topDp = 4))
        parent.addView(sb, ui.lpMatch(bottomDp = 4))
    }

    private fun updatePhotoInfo() {
        photoInfoTv.text = if (LockWallpaper.hasCustomPhoto(ui.ctx)) {
            "Đang dùng: Ảnh cá nhân đã lưu an toàn trong app"
        } else {
            val idx = Prefs.get(ui.ctx).getInt("lock_wp_bg", 0).coerceIn(0, LockWallpaper.BG_PRESETS.lastIndex)
            "Đang dùng: Nền gradient \"${LockWallpaper.BG_PRESETS[idx].name}\""
        }
    }

    fun refreshPreviews() {
        renderLockWidgetPreview()
        renderWallpaperPreview()
    }

    private fun renderLockWidgetPreview() {
        val rv = Renderer.build(ui.ctx, Renderer.LOCK_TARGET.layoutRes, Renderer.LOCK_TARGET.kind)
        val v = rv.apply(ui.ctx, lockWidgetPreview)
        lockWidgetPreview.removeAllViews()
        lockWidgetPreview.addView(
            v,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, ui.dp(92))
        )
    }

    private fun renderWallpaperPreview() {
        wpPreviewImg.setImageBitmap(LockWallpaper.renderBitmap(ui.ctx, 360, 760, drawMockClock = true))
    }

    private fun pinLockWidget() {
        val mgr = AppWidgetManager.getInstance(ui.ctx)
        if (!mgr.isRequestPinAppWidgetSupported) {
            ui.toast("Launcher không hỗ trợ ghim nhanh. Hãy thêm \"Lịch Âm Màn hình khóa\" từ mục Tiện ích.")
            return
        }
        val ok = mgr.requestPinAppWidget(ComponentName(ui.ctx, WidgetLock::class.java), null, null)
        if (!ok) {
            ui.toast("Không thể ghim trực tiếp. Hãy thêm Widget từ màn hình chính hoặc LockStar.")
        }
    }

    private fun openLockChannelSettings() {
        LockNotification.ensureChannel(ui.ctx)
        try {
            val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, ui.ctx.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, LockNotification.CHANNEL_ID)
            }
            ui.ctx.startActivity(intent)
        } catch (_: Exception) {
            ui.toast("Hãy mở Cài đặt → Ứng dụng → Lịch Âm → Thông báo → Thẻ Lịch Âm màn hình khóa")
        }
    }
}
