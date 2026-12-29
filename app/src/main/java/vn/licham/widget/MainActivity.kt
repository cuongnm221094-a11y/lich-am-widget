package vn.licham.widget

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Màn hình chính thuần Android Framework (Android 12+, 0 thư viện ngoài).
 * Gồm 5 tab: Lịch, Đổi ngày, Phong thủy & Nhắc lịch, Cài đặt & Widget, Màn hình khóa
 * cùng thanh footer tác giả & donate Vietcombank.
 */
class MainActivity : Activity() {

    private lateinit var ui: Ui
    private lateinit var contentHost: FrameLayout
    private lateinit var tabViews: List<View>
    private lateinit var tabButtons: List<TextView>
    private lateinit var homeTab: HomeTab
    private lateinit var widgetTab: WidgetTab
    private lateinit var lockTab: LockTab

    private var currentTab = 0
    private var pendingRequireAll = true
    private var pendingShowDefaultDeniedToast = true
    private var pendingCallback: (() -> Unit)? = null
    private var pendingDeniedCallback: ((Boolean) -> Unit)? = null
    private var pendingImageCallback: ((Uri) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentTab = savedInstanceState?.getInt(STATE_TAB, 0)?.coerceIn(0, 4) ?: 0

        ui = Ui(this)
        val root = ui.col().apply {
            setBackgroundColor(ui.c.bg)
            setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }

        // Thanh tiêu đề gọn
        val header = ui.row().apply {
            setBackgroundColor(ui.c.card)
            setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
        }
        val title = ui.tv("🌙 Lịch Âm & Widget Thời tiết", 16.5f, ui.c.text, bold = true)
        header.addView(title, ui.lpWeight(1f))
        root.addView(header, ui.lpMatch())

        val topDiv = View(this).apply { setBackgroundColor(ui.c.border) }
        root.addView(topDiv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))

        // Vùng hiển thị tab
        contentHost = FrameLayout(this)
        root.addView(
            contentHost,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        homeTab = HomeTab(ui) {
            ui.toast("Đang cập nhật thời tiết (${Prefs.weatherSource(this).title})…")
            LockSync.fetchWeatherAndSyncAll(this, force = true) {
                runOnUiThread {
                    homeTab.refresh()
                    widgetTab.renderPreview()
                    lockTab.refreshPreviews()
                }
            }
        }
        val convertTab = ConvertTab(ui)
        val fengTab = FengTab(
            ui = ui,
            askPerm = { p, ok -> askPermission(p, ok) },
            onEventsChanged = {
                homeTab.refresh()
                LockSync.syncAll(this, includeWallpaper = true, forceWallpaper = false)
            },
            onApplyPreset = { preset ->
                widgetTab.applyPreset(preset)
                selectTab(3)
            }
        )
        widgetTab = WidgetTab(
            ui = ui,
            askLocationPerm = { requireFine, ok, deny ->
                askPermissions(
                    permissions = arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ),
                    requireAll = requireFine,
                    onGranted = ok,
                    onDenied = deny,
                    showToastOnDeny = false
                )
            },
            onThemeChanged = { recreate() },
            onWeatherUpdated = {
                homeTab.refresh()
                lockTab.refreshPreviews()
            }
        )
        lockTab = LockTab(ui, ::askPermission, ::pickImage)

        tabViews = listOf(
            homeTab.view(),
            convertTab.view(),
            fengTab.view(),
            widgetTab.view(),
            lockTab.view()
        )
        tabViews.forEach { contentHost.addView(it) }

        val navDiv = View(this).apply { setBackgroundColor(ui.c.border) }
        root.addView(navDiv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))

        // Thanh điều hướng 5 tab dưới cùng
        val navBar = ui.row().apply {
            setBackgroundColor(ui.c.card)
            setPadding(ui.dp(3), ui.dp(6), ui.dp(3), ui.dp(4))
        }
        val labels = listOf("📅\nLịch", "🔄\nĐổi ngày", "☯️\nPhong thủy", "🎨\nCài đặt", "🔒\nKhóa")
        tabButtons = labels.mapIndexed { idx, txt ->
            ui.tv(txt, 10.2f, ui.c.sub, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(ui.dp(2), ui.dp(6), ui.dp(2), ui.dp(6))
                setOnClickListener { selectTab(idx) }
            }.also { navBar.addView(it, ui.lpWeight(1f)) }
        }
        root.addView(navBar, ui.lpMatch())

        // Footer: Thông tin tác giả & Donate (chạm để sao chép STK)
        val divider = View(this).apply { setBackgroundColor(ui.c.border) }
        root.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))

        val footer = ui.col().apply {
            setBackgroundColor(ui.c.bg)
            gravity = Gravity.CENTER
            setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(6))
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Vietcombank", DONATE_ACCOUNT))
                ui.toast("Đã sao chép STK: $DONATE_ACCOUNT (Vietcombank)")
            }
        }
        footer.addView(
            ui.tv("Tác giả • Lịch Âm & Widget v1.2.1", 10.5f, ui.c.sub).apply {
                gravity = Gravity.CENTER
            },
            ui.lpMatch()
        )
        footer.addView(
            ui.tv("❤️ Donate ủng hộ tác giả 1017851916 Vietcombank", 11.5f, ui.c.amber, bold = true).apply {
                gravity = Gravity.CENTER
            },
            ui.lpMatch(topDp = 1)
        )
        root.addView(footer, ui.lpMatch())

        setContentView(root)
        applySystemBarAppearance()
        selectTab(currentTab)

        // Đặt lịch nhắc, lịch cập nhật 00:02 và đồng bộ thời tiết/màn hình khóa
        Reminders.schedule(this)
        LockSync.scheduleMidnightTick(this)
        LockSync.fetchWeatherAndSyncAll(this, force = false) {
            runOnUiThread {
                homeTab.refresh()
                widgetTab.renderPreview()
                lockTab.refreshPreviews()
            }
        }
    }

    private fun applySystemBarAppearance() {
        val controller = window.insetsController ?: return
        val lightFlags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        controller.setSystemBarsAppearance(if (ui.c.isDark) 0 else lightFlags, lightFlags)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, currentTab)
    }

    private fun selectTab(index: Int) {
        currentTab = index
        tabViews.forEachIndexed { i, v ->
            v.visibility = if (i == index) View.VISIBLE else View.GONE
        }
        tabButtons.forEachIndexed { i, b ->
            val active = i == index
            b.setTextColor(if (active) Color.WHITE else ui.c.sub)
            b.background = if (active) ui.rect(ui.c.indigo, 10) else null
        }
        when (index) {
            0 -> homeTab.refresh()
            3 -> widgetTab.renderPreview()
            4 -> lockTab.refreshPreviews()
        }
    }

    override fun onDestroy() {
        Gps.cancelActive()
        super.onDestroy()
    }

    private fun askPermission(permission: String, onGranted: () -> Unit, onDenied: () -> Unit = {}) {
        askPermissions(
            permissions = arrayOf(permission),
            requireAll = true,
            onGranted = onGranted,
            onDenied = { onDenied() },
            showToastOnDeny = true
        )
    }

    private fun askPermissions(
        permissions: Array<String>,
        requireAll: Boolean,
        onGranted: () -> Unit,
        onDenied: (Boolean) -> Unit = {},
        showToastOnDeny: Boolean = true
    ) {
        val alreadyGranted = if (requireAll) {
            permissions.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        } else {
            permissions.any { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        }
        if (alreadyGranted) {
            onGranted()
            return
        }
        pendingRequireAll = requireAll
        pendingShowDefaultDeniedToast = showToastOnDeny
        pendingCallback = onGranted
        pendingDeniedCallback = onDenied
        requestPermissions(permissions, REQ_PERM)
    }

    private fun pickImage(onPicked: (Uri) -> Unit) {
        pendingImageCallback = onPicked
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_PICK_IMAGE)
        } catch (_: Exception) {
            pendingImageCallback = null
            ui.toast("Không tìm thấy trình chọn ảnh trên thiết bị")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_IMAGE) {
            val cb = pendingImageCallback
            pendingImageCallback = null
            val uri = if (resultCode == RESULT_OK) data?.data else null
            if (uri != null) {
                cb?.invoke(uri)
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERM) {
            val okCb = pendingCallback
            val denyCb = pendingDeniedCallback
            val reqAll = pendingRequireAll
            val showToast = pendingShowDefaultDeniedToast
            pendingCallback = null
            pendingDeniedCallback = null
            val granted = grantResults.isNotEmpty() && if (reqAll) {
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            } else {
                grantResults.any { it == PackageManager.PERMISSION_GRANTED }
            }
            if (granted) {
                okCb?.invoke()
            } else {
                val permanentlyDenied = permissions.isNotEmpty() &&
                    permissions.none { shouldShowRequestPermissionRationale(it) }
                denyCb?.invoke(permanentlyDenied)
                if (showToast) {
                    ui.toast("Bạn chưa cấp quyền — ứng dụng vẫn hoạt động bình thường với chế độ thủ công.")
                }
            }
        }
    }

    companion object {
        private const val STATE_TAB = "cur_tab"
        private const val REQ_PERM = 1001
        private const val REQ_PICK_IMAGE = 1002
        private const val DONATE_ACCOUNT = "1017851916"
    }
}
