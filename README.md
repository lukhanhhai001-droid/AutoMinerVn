# Auto MineVN

Mod Fabric phía client cho Minecraft Java **1.21.11**. Mục tiêu là hỗ trợ lập kế hoạch đào theo vùng đã chọn và thực hiện từng block bằng tương tác đào bình thường của Minecraft.

## Phím mặc định

| Phím | Chức năng |
|---|---|
| M | Mở menu Auto MineVN |
| G | Chọn góc B1 tại vị trí người chơi |
| H | Chọn góc B2 tại vị trí người chơi |
| J | Chạy / Tạm dừng |
| K | Dừng phiên |
| P | Bật / Tắt chờ vật phẩm rơi |

Mở **Mods → Auto MineVN → Configure** để điều khiển. Cần cài thêm **Mod Menu** tương thích Minecraft 1.21.11; không còn phím M mở menu.

## Đã có trong mã hiện tại

- Giới hạn vùng đào tối đa 1.000.000 block để tránh chọn nhầm vùng khổng lồ; phép tính số block dùng bão hòa để tránh tràn số.\n- Chọn vùng hình hộp bằng hai góc B1/B2 và lập kế hoạch theo thứ tự zíc-zắc: hoàn thành từng hàng, đảo chiều hàng kế tiếp; hoàn thành lớp trên rồi mới xuống lớp dưới.
- Có bộ tìm đường BFS và bộ điều khiển di chuyển thận trọng bằng phím tiến thông thường, chỉ đi ngang cùng độ cao trong vùng đã chọn; dừng nếu đang trên không, bước đi không an toàn hoặc không tiến triển. Chưa hỗ trợ nhảy, leo dốc, đi theo đường thẳng đứng hay mô phỏng đầy đủ hitbox người chơi.
- Chỉ xử lý block nằm trong vùng đã chọn, trong tầm tương tác bình thường và đang được ngắm trúng.
- Tự tìm công cụ phù hợp nhất trong 9 ô hotbar dựa trên khả năng đào và độ bền còn lại; tạm dừng nếu không có công cụ phù hợp đủ bền.
- Chờ thay đổi block từ world trước khi tăng tiến độ; có timeout và giới hạn thử lại.
- Tạm dừng khi phát hiện nước/dung nham sát block mục tiêu hoặc block có trọng lực (như cát/sỏi) phía trên mục tiêu trong phạm vi kiểm tra; kiểm tra vị trí đứng có khoảng trống ở chân/đầu, không có chất lỏng và có mặt đỡ bên dưới.
- Tùy chọn chờ item entity gần block vừa đào tối đa 40 tick; nếu vật phẩm vẫn ngoài tầm sau thời gian chờ, mod thông báo rõ và tiếp tục, chưa tự đi nhặt vật phẩm ở xa.
- Chọn lại B1/B2 hoặc dừng sẽ xóa trạng thái chờ nhặt cũ để không mang tiến độ của phiên trước sang phiên mới.
- Thông báo trạng thái và phần trăm tiến độ trên action bar.

## Giới hạn cần biết

Đây **chưa phải bản hoàn thiện 100%** và chưa được xác nhận bằng thử nghiệm trong game trên máy chủ thật. Bản hiện tại chỉ tự di chuyển ngang cùng độ cao theo lộ trình an toàn cơ bản; chưa tự đi nhặt vật phẩm ở xa, chưa đặt block làm sàn, chưa tự tìm đường qua hố sâu/nước hoặc xử lý địa hình phức tạp và chưa có màn hình GUI riêng. Nếu block ngoài tầm với mà không có đường an toàn, mod sẽ báo lỗi/thử lại rồi tạm dừng.

Mod không mở rộng tầm đào, không bỏ qua bảo vệ máy chủ và không có chức năng né anti-cheat. Hãy chỉ dùng trên máy chủ cho phép.

## Tương thích launcher

Auto MineVN là mod Fabric phía client, không gọi API riêng của một launcher. Vì vậy cùng một JAR có thể dùng trên launcher Android hoặc PC **nếu launcher đó chạy được Minecraft Java 1.21.11, Fabric Loader và Fabric API trên Java 21**.

| Launcher | Mục tiêu tương thích | Điều kiện |
|---|---|---|
| Zalith Launcher | Android | Profile Fabric 1.21.11, Java 21 |
| PojavLauncher | Android | Profile Fabric 1.21.11, Java 21 |
| Fold Craft Launcher (FCL) | Android | Profile Fabric 1.21.11, Java 21 |
| Prism Launcher | PC | Instance Fabric 1.21.11, Java 21 |
| MultiMC | PC | Instance Fabric 1.21.11, Java 21 |
| Minecraft Launcher | PC | Cần cài Fabric cho phiên bản 1.21.11 |

**Lưu ý kiểm chứng:** Đây là khả năng tương thích theo nền tảng Fabric, không phải tuyên bố đã thử thực tế trên mọi launcher. Hiện CI chỉ xác nhận dự án biên dịch và chạy unit test; từng launcher, thiết bị Android và máy chủ cần được kiểm thử riêng. Không dùng được trên profile Forge/NeoForge/Quilt nếu chưa có bản tương thích tương ứng. Một số thiết bị có thể không chạy được Java 21 hoặc thiếu bộ nhớ phù hợp.

### Cài cùng một JAR

1. Tạo profile Minecraft Java 1.21.11 với Fabric Loader.
2. Cài Fabric API đúng phiên bản 1.21.11 vào profile đó.
3. Chép file `autominevn-*.jar` vào thư mục `mods` của đúng profile.
4. Khởi động profile bằng Java 21.
5. Nhấn **M** trong game để mở menu Auto MineVN. Nếu muốn đổi phím, mở **Options → Controls** và tìm nhóm **Auto MineVN**.

Trên Android, thư mục `mods` phải thuộc đúng instance mà launcher đang mở; không chép JAR vào thư mục của một profile khác.

## Build

Yêu cầu JDK 21. Trong thư mục dự án:

```bash
gradle build
```

JAR được tạo trong `build/libs/`. GitHub Actions tự build khi có commit lên nhánh `main`.
