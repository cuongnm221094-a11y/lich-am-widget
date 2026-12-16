package vn.licham.widget

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Màn hình chính thuần Android Framework (không cần AppCompat/AndroidX).
 * Chứa 4 tab: Lịch, Đổi ngày, Nhắc lịch, Widget và thanh footer tác giả & donate.
 */
class MainActivity : Activity() {

    private lateinit var ui: Ui
    private lateinit var contentHost: FrameLayout
    private lateinit var tabViews: List<View>
    private lateinit var tabButtons: List<TextView>
    private lateinit var homeTab: HomeTab
    private lateinit var widgetTab: WidgetTab

    private var pendingPermission: String? = null
    private var pendingCallback: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Pal.BG
        window.navigationBarColor = Pal.CARD

        ui = Ui(this)
        val root = ui.col().apply {
            setBackgroundColor(Pal.BG)
            setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
                insets
            }
        }

        // Thanh tiêu đề gọn
        val header = ui.row().apply {
            setBackgroundColor(Pal.CARD)
            setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
        }
        val title = ui.tv("🌙 Lịch Âm & Widget Thời tiết", 17f, Pal.TEXT, bold = true)
        header.addView(title, ui.lpWeight(1f))
        root.addView(header, ui.lpMatch())

        // Vùng hiển thị tab
        contentHost = FrameLayout(this)
        root.addView(
            contentHost,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        homeTab = HomeTab(ui)
        val convertTab = ConvertTab(ui)
        val reminderTab = ReminderTab(ui, ::askPermission) { homeTab.refresh() }
        widgetTab = WidgetTab(ui, ::askPermission)

        tabViews = listOf(
            homeTab.view(),
            convertTab.view(),
            reminderTab.view(),
            widgetTab.view()
        )
        tabViews.forEach { contentHost.addView(it) }

        // Thanh điều hướng 4 tab dưới cùng
        val navBar = ui.row().apply {
            setBackgroundColor(Pal.CARD)
            setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(4))
        }
        val labels = listOf("📅\nLịch", "🔄\nĐổi ngày", "🔔\nNhắc lịch", "🎨\nWidget")
        tabButtons = labels.mapIndexed { idx, txt ->
            ui.tv(txt, 11.5f, Pal.SUB, bold = true).apply {
                gravity = Gravity.CENTER
                setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6))
                setOnClickListener { selectTab(idx) }
            }.also { navBar.addView(it, ui.lpWeight(1f)) }
        }
        root.addView(navBar, ui.lpMatch())

        // Footer: Thông tin tác giả & Donate (chạm để sao chép STK)
        val divider = View(this).apply { setBackgroundColor(Pal.BORDER) }
        root.addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))

        val footer = ui.col().apply {
            setBackgroundColor(Pal.BG)
            gravity = Gravity.CENTER
            setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(6))
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Vietcombank", DONATE_ACCOUNT))
                ui.toast("Đã sao chép STK: $DONATE_ACCOUNT (Vietcombank)")
            }
        }
        footer.addView(
            ui.tv("Tác giả • Lịch Âm & Widget v1.0.1", 10.5f, Pal.SUB).apply {
                gravity = Gravity.CENTER
            },
            ui.lpMatch()
        )
        footer.addView(
            ui.tv("❤️ Donate ủng hộ tác giả 1017851916 Vietcombank", 11.5f, Pal.AMBER, bold = true).apply {
                gravity = Gravity.CENTER
            },
            ui.lpMatch(topDp = 1)
        )
        root.addView(footer, ui.lpMatch())

        setContentView(root)
        selectTab(0)

        // Đặt lịch nhắc và tải dữ liệu thời tiết nền nếu đã cũ
        Reminders.schedule(this)
        BaseWidget.asyncFetchAndRender(this, force = false) {
            runOnUiThread { widgetTab.renderPreview() }
        }
    }

    private fun selectTab(index: Int) {
        tabViews.forEachIndexed { i, v ->
            v.visibility = if (i == index) View.VISIBLE else View.GONE
        }
        tabButtons.forEachIndexed { i, b ->
            val active = i == index
            b.setTextColor(if (active) Color.WHITE else Pal.SUB)
            b.background = if (active) ui.rect(Pal.INDIGO, 10) else null
        }
        if (index == 3) {
            widgetTab.renderPreview()
        }
    }

    private fun askPermission(permission: String, onGranted: () -> Unit) {
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            onGranted()
            return
        }
        pendingPermission = permission
        pendingCallback = onGranted
        requestPermissions(arrayOf(permission), REQ_PERM)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERM) {
            val cb = pendingCallback
            pendingPermission = null
            pendingCallback = null
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                cb?.invoke()
            } else {
                ui.toast("Bạn chưa cấp quyền — ứng dụng vẫn hoạt động bình thường với chế độ thủ công.")
            }
        }
    }

    companion object {
        private const val REQ_PERM = 1001
        private const val DONATE_ACCOUNT = "1017851916"
    }
}
