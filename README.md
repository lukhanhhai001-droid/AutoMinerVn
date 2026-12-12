# Auto MineVN

**Auto MineVN** là mod Fabric phía client dành cho Minecraft Java **1.21.11**, thiết kế để hỗ trợ đào theo vùng B1–B2 bằng các thao tác chơi bình thường. Mục tiêu triển khai là dùng được trên Zalith Launcher Android và các launcher Fabric tương thích.

## Điều khiển

| Phím | Chức năng |
|---|---|
| G | Chọn góc B1 tại vị trí người chơi |
| H | Chọn góc B2 tại vị trí người chơi |
| J | Chạy / Tạm dừng thủ công |
| K | Dừng phiên đào |
| P | Bật / Tắt chờ nhặt vật phẩm |

Mở **Mods → Auto MineVN → Configure** để dùng menu. Cần cài **Mod Menu** tương thích nếu muốn mở cấu hình từ danh sách Mods.

## Cách hoạt động

1. Chọn hai góc B1 và B2 để tạo vùng hình hộp.
2. Mod lập thứ tự đào zíc-zắc theo từng hàng, hoàn thành lớp trên rồi chuyển xuống lớp dưới.
3. Mod tìm đường đi ngang cùng độ cao bằng phím tiến thông thường, sau đó đào từng block khi block nằm trong tầm tương tác vanilla và đang được ngắm trúng.
4. Mod chọn công cụ phù hợp trong 9 ô hotbar, có kiểm tra độ bền dự phòng.
5. Khi đào xong, mod chờ world cập nhật rồi mới cộng tiến độ. Có thể bật chờ item rơi gần vị trí vừa đào.
6. Phần trăm hoàn thành, số block và mục tiêu hiện tại được hiển thị trên HUD/action bar.

## Xử lý lỗi và tạm dừng

- Lỗi tạm thời như hụt ngắm, thao tác đào bị từ chối hoặc máy chủ cập nhật chậm sẽ được thử lại sau khoảng nghỉ; không còn tự tạm dừng chỉ vì đã đủ 3 lần thử.
- Phím **J** dùng để tạm dừng hoặc chạy tiếp; phím **K** dừng phiên.
- Các tình huống an toàn nghiêm trọng vẫn có thể tự tạm dừng, ví dụ phát hiện nguy cơ chất lỏng/trọng lực gần mục tiêu, người chơi thiếu nền an toàn hoặc không có công cụ phù hợp. Đây là chốt bảo vệ, không phải lỗi thử lại thông thường.
- Giới hạn vùng tối đa **1.000.000 block** để tránh chọn nhầm khu vực quá lớn.

## Giới hạn hiện tại

- Bộ di chuyển hiện chỉ xử lý đường đi ngang cùng độ cao; chưa tự nhảy, leo dốc, vượt hố sâu hoặc xử lý địa hình phức tạp.
- Cơ chế đào hiện là tiếp cận mục tiêu rồi đào trong tầm tương tác bình thường; **chưa phải cơ chế vừa đi vừa đào liên tục ở vị trí cách người chơi 2 block**.
- Chưa có khung viền vùng chọn 3D xuyên địa hình như Litematica.
- Việc nhặt vật phẩm hiện chỉ chờ item rơi gần block vừa đào, không bảo đảm thu gom được vật phẩm ở xa.
- Cần thử nghiệm thực tế trong game và trên máy chủ mục tiêu; CI build thành công không thay thế cho kiểm thử gameplay.

Mod không mở rộng tầm đào, không dịch chuyển tức thời, không bỏ qua bảo vệ máy chủ và không có chức năng né anti-cheat. Chỉ sử dụng trên máy chủ cho phép.

## Tương thích

Mod yêu cầu:
- Minecraft Java **1.21.11**
- Fabric Loader tương thích
- Fabric API tương thích với 1.21.11
- Java **21**

Có thể cài cùng JAR trên Zalith Launcher, PojavLauncher, Fold Craft Launcher hoặc launcher PC nếu profile đáp ứng các yêu cầu trên. Đây là tương thích theo nền tảng Fabric; từng thiết bị/launcher vẫn cần kiểm thử riêng.

## Cài đặt

1. Tạo profile Minecraft Java 1.21.11 với Fabric Loader.
2. Cài Fabric API tương thích.
3. Chép JAR Auto MineVN vào thư mục `mods` của đúng profile.
4. Khởi động bằng Java 21.
5. Chọn B1/B2 rồi nhấn **J** để chạy.

## Build từ mã nguồn

Yêu cầu JDK 21. Trong thư mục dự án:

```bash
gradle build
```

JAR nằm trong `build/libs/`. GitHub Actions tự chạy build khi có commit lên nhánh `main`.
