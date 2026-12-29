# Lịch Âm & Widget Thời Tiết (`vn.licham.widget`)

Ứng dụng **Lịch Âm Việt Nam, Phong Thủy & Widget Thời tiết/AQI** dành cho **Android 12 trở lên (`minSdk = 31`, `targetSdk = 35`)**, viết 100% bằng **Kotlin thuần** (Android Framework, **0 thư viện bên thứ 3**), build ở chế độ **Release chuẩn bảo mật** (R8 minify + shrink resources, ký APK Signature Scheme v3, dung lượng chỉ **~259 KB**).

## Tính năng đầy đủ (v1.2.1)

1. **Lịch Âm / Dương & Chi tiết ngày đầy đủ (`📅 Lịch`)**:
   - Thẻ **Hero Thời tiết & AQI** ở đầu trang (kèm nút cập nhật nhanh và hiển thị nguồn thời tiết đang dùng).
   - Lịch tháng Dương/Âm (offline UTC+7), tô nổi bật Hôm nay, Chủ Nhật, Mùng 1, Rằm.
   - Đầy đủ **Ngày Hoàng Đạo / Hắc Đạo** (12 Kiến Trừ), **6 Giờ Hoàng Đạo**, **12 Trực**, **Nhị Thập Bát Tú (28 Sao)**, **Lục Diệu**, **Nạp Âm 60 Hoa Giáp**, **Tuổi Xung**, **Hướng Hỷ Thần / Tài Thần** và cảnh báo ngày **Tam Nương / Nguyệt Kỵ**.
2. **Đổi ngày 2 chiều & 24 Tiết Khí (`🔄 Đổi ngày`)**:
   - Đổi Dương ↔ Âm hỗ trợ tháng nhuận, hiển thị trọn bộ thông tin Hoàng Đạo, Trực, Sao, Nạp Âm, Hỷ/Tài Thần.
   - **24 Tiết Khí & Lời khuyên theo mùa**: hiển thị tiết khí đang diễn ra, lời khuyên chăm sóc sức khỏe, tiết khí kế tiếp và bảng tra cứu đủ 24 tiết khí trong năm.
3. **Phong Thủy, Văn Khấn & Nhắc Lịch (`☯️ Phong thủy`)**:
   - **Gia chủ & Hợp tuổi**: tra cứu Mệnh Ngũ Hành / Nạp Âm, màu sắc & số hợp, **Cung Phi Bát Trạch** (4 hướng tốt / 4 hướng xấu), kiểm tra **tuổi làm nhà** (Kim Lâu, Hoang Ốc, Tam Tai), xem **Hợp tuổi** 2 năm sinh và nút áp dụng nhanh mẫu Widget hợp mệnh.
   - **Chọn ngày tốt**: lọc ngày đẹp trong 90 ngày tới theo 6 mục đích (Cưới hỏi, Khai trương, Động thổ, Nhập trạch, Xuất hành, Ký kết) tránh Tam Nương, Nguyệt Kỵ và tuổi xung.
   - **Văn khấn cổ truyền**: 6 bài văn khấn chuẩn Việt Nam (Mùng 1/Rằm, Thần Tài – Thổ Địa, Ngày giỗ, Động thổ, Nhập trạch, Khai trương) kèm nút sao chép nhanh.
   - **Nhắc lịch & Ngày giỗ**: tự động thông báo Mùng 1, Rằm, lễ lớn và sự kiện/ngày giỗ cá nhân theo giờ chọn (`BootReceiver` khôi phục sau khởi động lại).
4. **Cài đặt, Định vị hiện tại, Đa nguồn Thời tiết & Studio Widget (`🎨 Cài đặt`)**:
   - **Giao diện Sáng / Tối / Theo hệ thống** áp dụng xuyên suốt toàn ứng dụng.
   - **5 nguồn Thời tiết HTTPS** có tự động dự phòng về Open-Meteo: *Open-Meteo* (miễn phí), *MET Norway / Yr.no* (miễn phí), *wttr.in* (miễn phí), *OpenWeatherMap* (tùy chọn API key), *WeatherAPI.com* (tùy chọn API key).
   - **Định vị vị trí hiện tại đa nguồn & chọn nhanh 63 tỉnh/thành**: dò song song Fused / Mạng / GPS kèm fallback cho máy OEM (timeout 10 giây), phân giải địa danh Việt Nam 4 tầng (Android Geocoder API 33+ → BigDataCloud HTTPS → Nominatim HTTPS → tỉnh/thành gần nhất offline).
   - **4 Widget màn hình chính (`2x1`, `4x1`, `4x2`, `4x3`)** + **6 preset Glass** (*Kính mờ Tối, Kính mờ Sáng, Xanh Đêm, Hoàng Hôn, Lục Bảo, Trong suốt*), hiệu ứng thời tiết động, và **chọn ứng dụng mở nhanh** khi chạm từng vùng trên Widget (Đồng hồ / Lịch / Thời tiết).
5. **Widget ngoài màn hình khóa (`🔒 Khóa` — đủ cả 3 phương án)**:
   - **Phương án 1**: Widget gốc chuẩn `home_screen|keyguard` + Widget gọn **`Lịch Âm Màn hình khóa`** (`WidgetLock`) không lặp đồng hồ hệ thống (tương thích Android 16+/17 & Samsung Good Lock → LockStar).
   - **Phương án 2**: Thẻ Widget màn hình khóa qua **Thông báo tùy biến im lặng** (`DecoratedCustomViewStyle` + `VISIBILITY_PUBLIC`, nút Cập nhật nhanh — chạy trên mọi máy Android 12+).
   - **Phương án 3**: Vẽ trực tiếp Lịch Âm + Dự báo 3 ngày + AQI lên **Hình nền màn hình khóa (`WallpaperManager.FLAG_LOCK`)** với 5 nền màu sẵn hoặc ảnh từ máy (qua System Picker — **không cần quyền đọc bộ nhớ**), chỉnh vị trí dọc/độ đậm và tự động cập nhật lúc 00:02 mỗi ngày & khi có thời tiết mới.
   - Công tắc **ẩn tên ngày giỗ / sự kiện cá nhân ngoài màn hình khóa** áp dụng cho cả 3 phương án.

## Cải thiện bảo mật

| Hạng mục | Cấu hình |
| :--- | :--- |
| Chế độ build | **Release** (`debuggable = false`), bật **R8** (`isMinifyEnabled = true`, `isShrinkResources = true`) |
| Chữ ký APK | Release Keystore riêng (RSA 2048-bit, **APK Signature Scheme v3**) |
| Sao lưu dữ liệu | `android:allowBackup="false"` (không sao lưu tọa độ GPS hay API key thời tiết) |
| Bảo mật mạng | `network_security_config.xml` chặn toàn bộ HTTP (`cleartextTrafficPermitted="false"`), chỉ cho phép các domain HTTPS thời tiết & geocoding hợp lệ; giới hạn dung lượng phản hồi, timeout ngắn, chặn redirect HTTP |
| Quyền tối thiểu | Chỉ dùng `INTERNET`, `ACCESS_COARSE_LOCATION` & `ACCESS_FINE_LOCATION` (chỉ đọc 1 lần khi nhấn lấy vị trí — người dùng tự chọn Gần đúng hoặc Chính xác trên Android 12+), `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SET_WALLPAPER`. **Không dùng `ACCESS_BACKGROUND_LOCATION`, quyền đọc bộ nhớ/ảnh hay `AccessibilityService`** |
| IPC & đầu vào | Mọi `PendingIntent` dùng `FLAG_IMMUTABLE`; `ReminderReceiver`, `InternalRefreshReceiver`, `DailyTickReceiver` đặt `exported="false"`; kiểm tra chặt `lat/lon`, mã màu hex và định dạng API key |

## Tải file APK

- **Phiên bản mới nhất (`v1.2.1`, Android 12+, 259 KB)**: Tải trực tiếp tại mục **Releases** (`v1.2.1`) hoặc [`releases/lich-am-widget-v1.2.1-release.apk`](releases/lich-am-widget-v1.2.1-release.apk).
- **SHA-256 (`v1.2.1`)**: `e7d649de8336d9af9313237c3ee3c647cf0bb870ce685e61806838daf3e14826`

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
