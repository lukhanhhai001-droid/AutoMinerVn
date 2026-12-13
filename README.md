# Auto MineVN

**Auto MineVN** là mod Fabric phía client cho Minecraft Java **1.21.11**, hỗ trợ đào theo vùng B1–B2 bằng thao tác di chuyển và đào thông thường của Minecraft. Dự án hướng đến Fabric trên PC và launcher Android như Zalith Launcher.

## Điều khiển

| Phím | Chức năng |
|---|---|
| G | Chọn góc B1 tại vị trí người chơi |
| H | Chọn góc B2 tại vị trí người chơi |
| J | Chạy / Tạm dừng |
| K | Dừng phiên đào |
| P | Bật / Tắt nhặt vật phẩm |

Mở **Mods → Auto MineVN → Configure** (cần Mod Menu tương thích) để mở menu điều khiển và phần **Cài đặt** trong game. Các thiết lập có thể thay đổi trực tiếp trong game và được lưu vào cấu hình.

## Cách hoạt động

1. Chọn hai góc B1 và B2 để tạo vùng hình hộp.
2. Mod lập lộ trình zíc-zắc theo từng hàng, hoàn thành tầng hiện tại rồi mới chuyển xuống tầng kế tiếp.
3. Khi đào, nhân vật chỉ đứng ở ô bên cạnh mục tiêu, cùng độ cao với block mục tiêu. Không chọn ô ngay phía trên mục tiêu và không đào block dưới chân để chuyển tầng.
4. Khi sang tầng thấp, mod tìm đường tới một vị trí đứng an toàn bên cạnh block đầu tiên của tầng mới, sau đó tiếp tục lộ trình zíc-zắc.
5. Nếu block mục tiêu bị che trên đường ngắm, mod kiểm tra nhiều mặt của block để tìm vật cản gần nhất. Có thể đào liên tiếp các block cản đường trong vùng B1–B2, trong tầm tương tác và theo giới hạn được đặt trong **Cài đặt**. Block mở đường không được tính vào tiến độ vùng đào.
6. Mod chỉ bắt đầu đào mục tiêu khi tia ngắm vanilla xác nhận đúng block và block nằm trong tầm tương tác thực tế của người chơi/máy chủ.
7. Mod chọn công cụ phù hợp trong 9 ô hotbar và giữ lại một phần độ bền dự phòng.
8. Có thể bật/tắt nhặt vật phẩm. Tiến độ, tầng hiện tại và tọa độ mục tiêu được hiển thị trên HUD/action bar.
9. Block mới xuất hiện trong vùng chọn có thể được ưu tiên xử lý trước lộ trình đang chạy.

## Cài đặt trong game

Mở **Mods → Auto MineVN → Configure → Cài đặt**.

| Tùy chọn | Mặc định | Phạm vi |
|---|---:|---:|
| Thời gian vẽ lại lộ trình | 15 giây | 5–60 giây |
| Tầm đào tối đa mong muốn | 4.5 block | 2.0–4.5 block |
| Số block cản được đào cho mỗi mục tiêu | 6 block | 1–12 block |
| Tầm tìm block cản lộ trình | 3.5 block | 2.0–4.5 block |
| Tự đào block che lộ trình | Bật | Bật/Tắt |
| Tự nhặt vật phẩm | Bật | Bật/Tắt |

Khoảng cách đứng khi đào được cố định ở **1 block**: nhân vật đứng bên cạnh mục tiêu, cùng độ cao, không đứng trên mục tiêu. Tầm đào cấu hình không thể vượt quá tầm tương tác vanilla do trò chơi cung cấp.

Các giá trị được lưu trong `config/autominevn.properties`.

## Xử lý lỗi và giới hạn an toàn

- Khi đường đi bị chặn hoặc người chơi không tiến triển trong thời gian cấu hình, mod dừng di chuyển và tính lại lộ trình.
- Các lỗi tạm thời như hụt ngắm, máy chủ cập nhật chậm hoặc thao tác đào bị từ chối được thử lại sau khoảng nghỉ.
- Mod không tự đặt block hỗ trợ.
- Block cản chỉ được đào nếu nằm trong vùng B1–B2, không phải chất lỏng và không có dung nham nguy hiểm gần đó.
- Thiếu công cụ phù hợp hoặc điều kiện đứng không an toàn có thể khiến mục tiêu được tạm hoãn/thử lại.
- Giới hạn vùng chọn tối đa **1.000.000 block** để tránh chọn nhầm khu vực quá lớn.
- Mod không mở rộng tầm đào, không dịch chuyển tức thời và không bỏ qua kiểm tra của máy chủ. Máy chủ có thể từ chối thao tác hoặc hạn chế hành vi của client mod.

## Tương thích

- Minecraft Java **1.21.11**
- Fabric Loader tương thích
- Fabric API tương thích với 1.21.11
- Java **21**

Có thể cài JAR trên Zalith Launcher, PojavLauncher, Fold Craft Launcher hoặc launcher PC nếu profile đáp ứng các yêu cầu trên. Từng thiết bị, launcher và máy chủ vẫn cần kiểm thử thực tế.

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

> CI build thành công xác nhận mã nguồn biên dịch được; không thay thế cho kiểm thử gameplay trên launcher và máy chủ thực tế.
