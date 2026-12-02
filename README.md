# Cartube

Xem YouTube trên màn hình xe qua Android Auto (điện thoại Android 15 trở lên, không cần root). Dùng cá nhân, cài bằng APK, không phát hành lên Google Play.

> **Chỉ xem video khi xe đã đỗ.** App không thể tự chặn việc xem khi xe đang chạy.

## Yêu cầu tương thích

- Điện thoại **Android 15 trở lên**, **không cần root**. Chưa kiểm tra trên thiết bị thật.
- `minSdk 35`, `targetSdk 36` theo kế hoạch. Cần thử trên cả Android 15 và Android 16. App chỉ dùng quyền thông thường, không dùng chức năng nào cần root.
- App không giới hạn phiên bản Android Auto: nó yêu cầu Car App API level 1 và dùng Car App Library 1.7.0.
- Khi thử trên xe, ghi lại phiên bản Android và Android Auto của điện thoại. Bản mới có thể thay đổi cách chấp nhận app cài ngoài.

## Build trên máy tính

Cần JDK 17 và Android SDK (platform 36, build-tools 36). Gradle 9.6.0 được tải tự động qua wrapper. Trên QUANG-PC đã cài: JDK tại `C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot`, SDK tại `%LOCALAPPDATA%\Android\Sdk` (khai báo trong `local.properties`).

Đặt `JAVA_HOME` nếu cửa sổ lệnh chưa nhận:

```powershell
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot"
```

Build, kiểm tra lint và chạy unit test:

```powershell
.\gradlew.bat assembleDebug lint testDebugUnitTest
```

File APK nằm ở `app\build\outputs\apk\debug\app-debug.apk`.

### Bản release (không bắt buộc)

Tạo key một lần, giữ file này cẩn thận và không đưa cho ai:

```powershell
keytool -genkeypair -v -keystore cartube.jks -alias cartube -keyalg RSA -keysize 2048 -validity 10000
```

Tạo file `keystore.properties` ở thư mục gốc với 4 dòng `storeFile=cartube.jks`, `storePassword=...`, `keyAlias=cartube`, `keyPassword=...`, rồi chạy `.\gradlew.bat assembleRelease`.

Bản debug chấp nhận mọi host Android Auto (kể cả giả lập DHU). Bản release chỉ chấp nhận danh sách host chính thức của Google.

## Cài lên điện thoại

Android Auto chỉ hiện app loại này khi app được ghi nhận là cài từ Google Play. Các bước dưới đây không cần root.

1. Bật chế độ nhà phát triển Android Auto: mở cài đặt Android Auto, chạm mục **Phiên bản** 10 lần, vào menu ⋮ chọn **Cài đặt cho nhà phát triển**, bật **Nguồn không xác định**.
2. Cài [Shizuku](https://shizuku.rikka.app/). Bật **Tùy chọn nhà phát triển** và **Gỡ lỗi không dây** trên điện thoại (cần đang nối Wi-Fi), rồi khởi động Shizuku theo hướng dẫn trong app. Sau mỗi lần khởi động lại máy cần khởi động lại Shizuku trước khi cài.
3. Cài [UnknownAuto](https://github.com/GitMag/UnknownAuto), cấp quyền Shizuku, rồi dùng nó để cài `app-debug.apk`. Cấp quyền "Cài ứng dụng không xác định" nếu được hỏi. Nếu Play Protect đòi quét, chọn **Chi tiết khác → Cài đặt mà không quét**.

UnknownAuto có thể báo **One more step / Confirm the update once more**: lần cài đầu chưa được ghi nhận đúng nên nó thử cách khác (đã gặp trên Galaxy A25, Android 16). Hãy nạp lại APK nếu cần, bấm Install và xác nhận cho đến khi thấy **✔ Android Auto will accept it**. Nếu đã cài một bản ký bằng key khác, hãy gỡ bản đó trước.

Nếu điện thoại đang cắm vào máy tính (đã bật Gỡ lỗi USB), có thể khởi động Shizuku qua cáp thay cho Gỡ lỗi không dây:

```powershell
$p = (adb shell pm path moe.shizuku.privileged.api) -replace '^package:','' -replace '/base\.apk$',''; adb shell "'$p/lib/arm64/libshizuku.so'"
```

### Cài bằng adb: chỉ đủ cho giả lập

Lệnh dưới đây làm app hiện trên giả lập DHU nhưng **không hiện trên xe thật** (đã gặp ngày 29/11/2026 trên Android 16). Android Auto ghi `CAR.VALIDATOR: Package DENIED` vì app do máy tính khởi tạo cài đặt (`initiatingPackageName=com.android.shell`). Hãy dùng UnknownAuto cho xe thật.

```powershell
adb install --user 0 -r -i com.android.vending app\build\outputs\apk\debug\app-debug.apk
```

Kiểm tra cách app được ghi nhận:

```powershell
adb shell "dumpsys package com.cartube.app | grep -E 'installerPackageName|initiatingPackageName'"
```

## Sử dụng

Mở Cartube trên màn hình xe. Bấm hình **con mắt** ở góc phải trên thì **thanh điều hướng hiện ở giữa** (chạm màn hình trước nếu con mắt đã ẩn): Quay lại, Trang chủ, Tìm, Phát/dừng, Chất lượng (HD), Dán link, Ẩn. Thanh tự ẩn sau 3 giây không bấm vào nó.

- **Chất lượng video:** bấm nút HD rồi chọn Tự động, 1080p, 720p, 480p, 360p, 240p hoặc 144p; cũng có thể chọn trong bánh răng của YouTube (giao diện máy tính). Lựa chọn được nhớ cho các video sau; video không có mức đã chọn thì dùng mức thấp hơn gần nhất.
- **Giao diện như máy tính** (mặc định): trang www.youtube.com với video, nút trình phát của YouTube (phát, chuyển bài, tắt tiếng, phụ đề, cài đặt, chế độ rạp, toàn màn hình) và danh sách phát bên phải. Chữ và nút nhỏ hơn bản di động. Tắt trong app trên điện thoại để về bản di động.
- **Bánh răng ở giao diện di động:** chạm vào video, bánh răng hiện ở góc phải trên (đã dịch sang trái để nút con mắt không che), chọn **Chất lượng**.
- **Tìm kiếm:** chạm ô hoặc biểu tượng tìm kiếm của YouTube, bàn phím của Android Auto sẽ mở. Android Auto có thể khoá bàn phím khi xe đang chạy.
- **Đăng nhập:** chạm ô email hoặc mật khẩu trên trang đăng nhập, bàn phím xe mở ra; gõ xong bấm nút xác nhận của bàn phím rồi chạm **Tiếp theo** trên trang. Mật khẩu **hiện rõ** trên màn hình xe, nên chỉ làm khi xe đỗ và không có người nhìn. Google có thể chặn đăng nhập trong trình duyệt nhúng; app không tìm cách lách. Chưa thử đăng nhập thật.
- Nút **con mắt** ở góc phải trên là nút Android Auto bắt buộc phải có; bấm để ẩn hoặc hiện thanh điều hướng.
- **Cùng với bản đồ:** Cartube cũng khai báo là app phát nhạc. Khi Maps ở ô lớn bên trái, thẻ bên phải hiện tên video, ảnh và nút dừng/chuyển bài của Cartube, tiếng vẫn phát. Thẻ không có hình video; Android Auto quyết định bố cục.
- Mở một video từ điện thoại: trong app YouTube bấm **Chia sẻ**, chọn **Mở trên xe (Cartube)**.
- Nút **Dán link** có thể không đọc được clipboard vì Android chỉ cho app đang mở trên điện thoại đọc. Khi đó dùng nút Chia sẻ.
- Trang và video phủ kín màn hình xe. Thanh dưới cùng của Android Auto không ẩn được.
- Trên trang xem video, trình phát chiếm hết màn hình nên không thấy bình luận hay video gợi ý; dùng nút Quay lại hoặc Trang chủ. Tắt tùy chọn **Video phủ kín màn hình** nếu muốn bố cục cũ.
- Cài đặt chặn quảng cáo, SponsorBlock, video phủ kín và chế độ máy tính bảng nằm trong app Cartube trên điện thoại.
- App tự chặn quảng cáo, bỏ qua đoạn tài trợ và cố giữ video phát khi màn hình điện thoại tắt. Chưa thử trên thiết bị thật; YouTube đổi giao diện web có thể làm các script này hỏng.

## Chuyển giao diện máy tính hoặc di động

Mở app **Cartube trên điện thoại**, mục **Giao diện YouTube trên xe**, chọn **Máy tính** hoặc **Di động**. Trang trên xe tải lại ngay. Hai tùy chọn "Video phủ kín màn hình" và "Chế độ máy tính bảng" chỉ dùng cho giao diện di động.

## Đăng nhập Google để xem thư viện

App dùng đăng nhập chính thức của Google trên điện thoại (quyền **chỉ đọc** YouTube) để hiện trên xe: kênh đã đăng ký, danh sách phát của bạn, video đã thích. App không lưu mật khẩu hay mã truy cập. Trang phát video vẫn ở chế độ chưa đăng nhập.

Cần tạo mã OAuth một lần trên [Google Cloud Console](https://console.cloud.google.com/):

1. Tạo dự án mới (tên tuỳ ý, ví dụ Cartube).
2. **APIs & Services → Library**: tìm **YouTube Data API v3**, bấm **Enable**.
3. **Google Auth Platform** (hoặc **OAuth consent screen**): điền tên app và email, chọn **External**. Giữ ở chế độ **Testing** và thêm Gmail của bạn vào **Test users**. Ở mục **Data access** thêm scope `https://www.googleapis.com/auth/youtube.readonly`.
4. **Clients → Create client**: loại **Android**, Package name `com.cartube.app`, SHA-1 của key ký APK. Với bản debug trên QUANG-PC: `C5:C6:88:58:AB:09:83:7F:1F:CE:DC:7F:D5:2E:2C:C9:2A:25:58:17`.
5. Mở app Cartube trên điện thoại, bấm **Đăng nhập Google**. Nếu Google cảnh báo app chưa được xác minh, đó là vì app đang ở chế độ thử của chính bạn.

Trên xe: bấm con mắt, rồi bấm nút **Thư viện** trên thanh điều hướng. Ở chế độ Testing, Google có thể bắt đăng nhập lại sau 7 ngày. Đổi key ký APK thì phải sửa SHA-1.

## Máy nóng hoặc giật khi dùng trên xe

- Giữ công tắc **Đỡ nóng máy** bật (mặc định): chỉ dùng video H.264 (giải mã bằng phần cứng), tối đa 30 hình/giây, chất lượng Tự động dừng ở 480p, màn hình xe vẽ ở 30 Hz, tắt hiệu ứng ánh sáng quanh trình phát.
- Tắt **Giao diện YouTube như trên máy tính** để dùng bản di động nhẹ hơn.
- App ghi số liệu (cỡ màn hình xe, mức nóng, cỡ video, số hình bị rớt) vào `Android/data/com.cartube.app/files/diagnostics.log`, không gửi đi đâu. Sau khi dùng trên xe, cắm vào máy tính và chạy:

```powershell
adb pull /sdcard/Android/data/com.cartube.app/files/diagnostics.log
```

## Thử trên máy tính bằng Desktop Head Unit (DHU)

1. Trong Android SDK cài gói `extras;google;auto`.
2. Trên điện thoại: cài đặt Android Auto, menu ⋮, **Khởi động máy chủ đầu phát**.
3. Cắm USB rồi chạy:

```powershell
adb forward tcp:5277 tcp:5277
```

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\extras\google\auto\desktop-head-unit.exe"
```

## Nguồn tham khảo

- Danh sách tính năng tham khảo [Avangelista/CarTube](https://github.com/Avangelista/CarTube) (iOS). Không dùng code của dự án đó.
- Dữ liệu đoạn tài trợ lấy từ [SponsorBlock](https://sponsor.ajay.app/) (API công khai, dữ liệu theo giấy phép CC BY-NC-SA 4.0).
- Các script trong `app/src/main/assets/scripts` được viết mới.
- Chặn quảng cáo trái với điều khoản của YouTube. Có thể tắt trong Cài đặt.
