# Lịch Âm & Widget Thời Tiết (`vn.licham.widget`)

Ứng dụng **Lịch Âm Việt Nam** gọn nhẹ, viết 100% bằng **Kotlin thuần** (Android Framework, **0 thư viện bên thứ 3**), build ở chế độ **Release chuẩn bảo mật** (bật R8 tối ưu dung lượng chỉ **~77 KB**).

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
   - Hiệu ứng thời tiết động (mưa, tuyết, ánh sáng dịu) bằng `ViewFlipper`.
   - Xem trước trực tiếp, 5 preset màu, tùy chỉnh màu sắc / độ đậm nền / bo góc / cỡ chữ và ghim nhanh ra màn hình chính.

## Cải thiện bảo mật so với bản debug gốc

| Hạng mục | Cấu hình trong dự án này |
| :--- | :--- |
| Chế độ build | **Release** (`debuggable = false`), bật **R8** (`isMinifyEnabled = true`, `isShrinkResources = true`) |
| Chữ ký APK | Ký bằng Release Keystore riêng (RSA 2048-bit, **APK Signature Scheme v2 + v3**) |
| Sao lưu dữ liệu | `android:allowBackup="false"` |
| Bảo mật mạng | `network_security_config.xml` chặn toàn bộ HTTP (`cleartextTrafficPermitted="false"`), chỉ gọi HTTPS tới `api.open-meteo.com` và `air-quality-api.open-meteo.com`, giới hạn kích thước phản hồi và timeout |
| Quyền tối thiểu | Chỉ dùng `INTERNET`, `ACCESS_COARSE_LOCATION` (chỉ khi người dùng nhấn lấy vị trí lúc mở app), `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`. **Không dùng `ACCESS_BACKGROUND_LOCATION` hay `ACCESS_FINE_LOCATION`** |
| IPC & đầu vào | Toàn bộ `PendingIntent` dùng `FLAG_IMMUTABLE`; `ReminderReceiver` & `InternalRefreshReceiver` đặt `exported="false"`; kiểm tra chặt `lat/lon` trước khi ghép URL; giới hạn tần suất (cooldown) cập nhật thời tiết |

## Tải file APK

- Tải trực tiếp tại mục **Releases** (`v1.0.1`) hoặc trong thư mục [`releases/lich-am-widget-v1.0.1-release.apk`](releases/lich-am-widget-v1.0.1-release.apk).
- **SHA-256 (`v1.0.1`)**: `0c4d2a82f74349129fe6b60f4886e2b533a3431717b98784ad4cec229beaf603`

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
