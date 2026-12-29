# Lịch Âm & Widget Thời Tiết (`vn.licham.widget`)

Ứng dụng **Lịch Âm Việt Nam** gọn nhẹ cho **Android 12 trở lên (`minSdk = 31`, `targetSdk = 35`)**, viết 100% bằng **Kotlin thuần** (Android Framework, **0 thư viện bên thứ 3**), build ở chế độ **Release chuẩn bảo mật** (R8 minify + shrink resources, ký APK Signature Scheme v3).

## Tính năng chính

1. **Lịch Âm / Dương (Offline)**:
   - Lịch tháng Dương lịch kết hợp ngày Âm lịch, tô nổi bật Mùng 1, Rằm, Chủ nhật và ngày lễ.
   - Chi tiết Can Chi (Ngày / Tháng / Năm), 24 Tiết khí, ngày lễ Việt Nam và sự kiện cá nhân.
2. **Đổi ngày 2 chiều (Dương ↔ Âm)**:
   - Thuật toán thiên văn Việt Nam (UTC+7), hỗ trợ đầy đủ **tháng nhuận** và kiểm tra ngày Âm không tồn tại.
3. **Nhắc lịch Mùng 1, Rằm & Ngày giỗ**:
   - Đặt lịch nhắc hằng ngày (chọn giờ nhắc, tùy chọn nhắc trước 1 ngày) qua `AlarmManager`, tự khôi phục sau khi khởi động lại máy (`BootReceiver`).
   - Thêm/xóa sự kiện và ngày giỗ cá nhân (theo Âm lịch hoặc Dương lịch).
4. **4 Widget màn hình chính (`2x1`, `4x1`, `4x2`, `4x3`) + Studio tùy biến**:
   - Đồng hồ, ngày Dương/Âm, trạng thái pin, thanh tuần 7 ngày, thời tiết hiện tại & dự báo 3 ngày, chất lượng không khí (US AQI, PM2.5, PM10) qua **Open-Meteo HTTPS**.
   - Hiệu ứng thời tiết động (mưa, tuyết, ánh sáng dịu) bằng `ViewFlipper` + hỗ trợ `previewLayout` trực tiếp của Android 12+.
5. **Widget ngoài màn hình khóa (Đủ cả 3 phương án trong tab `🔒 Khóa`)**:
   - **Phương án 1 — Widget màn hình khóa gốc (`home_screen|keyguard`)**: Bật chuẩn `keyguard` cho toàn bộ 5 Widget, kèm 1 Widget riêng **`Lịch Âm Màn hình khóa`** (`WidgetLock`) thiết kế gọn không lặp đồng hồ hệ thống — dùng trực tiếp trên Android 16+/17 hoặc Samsung Good Lock → LockStar.
   - **Phương án 2 — Thẻ Lịch Âm ngoài màn hình khóa (mọi máy Android 12+)**: Thông báo tùy biến (`DecoratedCustomViewStyle` + `VISIBILITY_PUBLIC`, tắt chuông/rung) hiển thị Ngày Âm, Can Chi, Thời tiết, AQI + nút Cập nhật nhanh.
   - **Phương án 3 — Widget trực tiếp trên Hình nền khóa (`WallpaperManager.FLAG_LOCK`, mọi máy Android 12+)**: Vẽ khung kính mờ Lịch Âm, Dự báo 3 ngày & AQI lên nền gradient có sẵn hoặc ảnh người dùng chọn (qua System Picker — **không cần quyền đọc bộ nhớ**), chỉnh vị trí dọc, độ đậm và tự động cập nhật mỗi ngày (00:02) & khi có thời tiết mới.
   - **Bảo vệ quyền riêng tư**: Có công tắc ẩn tên ngày giỗ / sự kiện cá nhân ngoài màn hình khóa cho cả 3 phương án.

## Cải thiện bảo mật

| Hạng mục | Cấu hình trong dự án này |
| :--- | :--- |
| Chế độ build | **Release** (`debuggable = false`), bật **R8** (`isMinifyEnabled = true`, `isShrinkResources = true`) |
| Chữ ký APK | Ký bằng Release Keystore riêng (RSA 2048-bit, **APK Signature Scheme v3**) |
| Sao lưu dữ liệu | `android:allowBackup="false"` |
| Bảo mật mạng | `network_security_config.xml` chặn toàn bộ HTTP (`cleartextTrafficPermitted="false"`), chỉ gọi HTTPS tới `api.open-meteo.com` và `air-quality-api.open-meteo.com`, giới hạn dung lượng phản hồi và timeout |
| Quyền tối thiểu | Chỉ dùng `INTERNET`, `ACCESS_COARSE_LOCATION` (chỉ khi người dùng nhấn lấy vị trí), `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SET_WALLPAPER` (normal permission). **Không dùng `ACCESS_BACKGROUND_LOCATION`, `ACCESS_FINE_LOCATION`, quyền đọc ảnh hay `AccessibilityService`** |
| IPC & đầu vào | Toàn bộ `PendingIntent` dùng `FLAG_IMMUTABLE`; `ReminderReceiver`, `InternalRefreshReceiver`, `DailyTickReceiver` đặt `exported="false"`; kiểm tra chặt `lat/lon`; cooldown chống spam cập nhật thời tiết |

## Tải file APK

- **Phiên bản mới nhất (`v1.1.0`, Android 12+, 154 KB)**: Tải trực tiếp tại mục **Releases** (`v1.1.0`) hoặc [`releases/lich-am-widget-v1.1.0-release.apk`](releases/lich-am-widget-v1.1.0-release.apk).
- **SHA-256 (`v1.1.0`)**: `3c85fef57bfb8155aff2e5de8572caf6af5ea51a182eb696613695c8181ba0de`

## Hướng dẫn tự build từ mã nguồn

1. Tạo file `keystore.properties` ở thư mục gốc (không commit lên Git):
   ```properties
   storeFile=release.keystore
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=YOUR_KEY_ALIAS
   keyPassword=YOUR_KEY_PASSWORD
   ```
2. Chạy unit test và build Release APK:
   ```bash
   gradle testReleaseUnitTest assembleRelease
   ```
3. APK đầu ra nằm tại `app/build/outputs/apk/release/app-release.apk`.

---

## Tác giả & Donate

❤️ **Donate ủng hộ tác giả `1017851916` Vietcombank**
