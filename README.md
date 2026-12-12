# Auto MineVN

Mod Fabric phía client cho Minecraft Java **1.21.11**. Mục tiêu là hỗ trợ lập kế hoạch đào theo vùng đã chọn và thực hiện từng block bằng tương tác đào bình thường của Minecraft.

## Phím mặc định

| Phím | Chức năng |
|---|---|
| G | Chọn góc B1 tại vị trí người chơi |
| H | Chọn góc B2 tại vị trí người chơi |
| J | Chạy / Tạm dừng |
| K | Dừng phiên |
| P | Bật / Tắt chờ vật phẩm rơi |

Có thể đổi phím trong **Options → Controls → Auto MineVN**.

## Đã có trong mã hiện tại

- Chọn vùng hình hộp bằng hai góc B1/B2 và lập kế hoạch theo thứ tự zíc-zắc: hoàn thành từng hàng, đảo chiều hàng kế tiếp; hoàn thành lớp trên rồi mới xuống lớp dưới.
- Có bộ tìm đường BFS theo mặt phẳng ngang, giới hạn trong vùng đã chọn; hỗ trợ kiểm tra từng bước chuyển riêng. Bộ kiểm tra bước hiện xác nhận hai ô kề cạnh cùng độ cao và an toàn ở hai đầu; chưa mô phỏng đầy đủ hitbox người chơi. Bộ lập đường chỉ trả về lộ trình, chưa điều khiển người chơi.
- Chỉ xử lý block nằm trong vùng đã chọn, trong tầm tương tác bình thường và đang được ngắm trúng.
- Tự tìm công cụ phù hợp nhất trong 9 ô hotbar dựa trên khả năng đào và độ bền còn lại; tạm dừng nếu không có công cụ phù hợp đủ bền.
- Chờ thay đổi block từ world trước khi tăng tiến độ; có timeout và giới hạn thử lại.
- Tạm dừng khi phát hiện nước/dung nham sát block mục tiêu hoặc block có trọng lực (như cát/sỏi) phía trên mục tiêu trong phạm vi kiểm tra; kiểm tra vị trí đứng có khoảng trống ở chân/đầu, không có chất lỏng và có mặt đỡ bên dưới.
- Tùy chọn chờ item entity gần block vừa đào tối đa 40 tick.
- Chọn lại B1/B2 hoặc dừng sẽ xóa trạng thái chờ nhặt cũ để không mang tiến độ của phiên trước sang phiên mới.
- Thông báo trạng thái và phần trăm tiến độ trên action bar.

## Giới hạn cần biết

Đây **chưa phải bản hoàn thiện 100%** và chưa được xác nhận bằng thử nghiệm trong game trên máy chủ thật. Bản hiện tại chưa tự di chuyển người chơi, chưa tự đi nhặt vật phẩm ở xa, chưa đặt block làm sàn, chưa tự tìm đường tránh hố/nước hoặc xử lý địa hình phức tạp và chưa có màn hình GUI riêng. Nếu block ngoài tầm với hoặc không ngắm trúng, mod sẽ báo lỗi/thử lại rồi tạm dừng thay vì tự tiến đến.

Mod không mở rộng tầm đào, không bỏ qua bảo vệ máy chủ và không có chức năng né anti-cheat. Hãy chỉ dùng trên máy chủ cho phép.

## Build

Yêu cầu JDK 21. Trong thư mục dự án:

```bash
gradle build
```

JAR được tạo trong `build/libs/`. GitHub Actions tự build khi có commit lên nhánh `main`.
