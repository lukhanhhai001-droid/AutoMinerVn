# Auto MineVN

**Auto MineVN** là mod Fabric phía client cho Minecraft Java **1.21.11**, hỗ trợ đào theo vùng B1–B2 bằng thao tác di chuyển và đào thông thường của Minecraft. Dự án hướng đến Fabric trên PC và launcher Android như Zalith Launcher.

## Điều khiển

| Phím | Chức năng |
|---|---|
| G | Chọn góc B1 tại vị trí người chơi |
| H | Chọn góc B2 tại vị trí người chơi |
| J | Chạy / Tạm dừng |
| K | Dừng phiên đào |
| P | Bật / Tắt chờ nhặt vật phẩm |

Mở **Mods → Auto MineVN → Configure** (cần Mod Menu tương thích) để mở menu điều khiển và phần **Cài đặt** trong game.

## Cách hoạt động

1. Chọn hai góc B1 và B2 để tạo vùng hình hộp.
2. Mod lập lộ trình zíc-zắc theo từng hàng, ưu tiên hoàn thành tầng cao trước rồi chuyển dần xuống tầng thấp.
3. Khi sang tầng thấp, có hai kiểu xuống tầng trong **Cài đặt**:
   - **Đi bộ xuống đúng tầng:** tìm đường an toàn để người chơi xuống cao độ của tầng mục tiêu trước khi tiếp tục đào. Khi mục tiêu ở tầng thấp hơn, bộ tìm vị trí đứng không chọn ô đứng phía trên mục tiêu.
   - **Đào block dưới chân:** nếu người chơi đang đứng trên block hỗ trợ thuộc vùng B1–B2 và tầng mục tiêu nằm thấp hơn, mod có thể đào block hỗ trợ ngay dưới chân để người chơi rơi xuống. Block hỗ trợ ngoài vùng chọn sẽ không bị đào; mod chuyển sang tìm đường đi bộ.
4. Nếu block mục tiêu bị che bởi vật cản trực tiếp trên đường ngắm, mod có thể tự phá tối đa **2 block cản đường gần phía trước** để mở lối. Chỉ xử lý vật cản nằm trong vùng B1–B2, trong tầm đào vanilla và không có dung nham nguy hiểm gần đó. Block phá mở đường không được tính vào tiến độ vùng đào.
5. Sau khi đến vị trí tiếp cận, mod chỉ đào khi tia ngắm vanilla xác nhận đúng block mục tiêu và block nằm trong tầm tương tác thực tế của người chơi/máy chủ.
6. Mod chọn công cụ phù hợp trong 9 ô hotbar và giữ lại một phần độ bền dự phòng.
7. Có thể bật chờ vật phẩm rơi gần block vừa đào. Tiến độ, tầng hiện tại và tọa độ mục tiêu được hiển thị trên HUD/action bar.
8. Block mới xuất hiện trong vùng chọn có thể được ưu tiên xử lý trước lộ trình đang chạy.

## Cài đặt trong game

Các giá trị được lưu trong `config/autominevn.properties`.

| Tùy chọn | Mặc định | Phạm vi |
|---|---:|---:|
| Thời gian vẽ lại lộ trình khi bị kẹt | 15 giây | 5–60 giây |
| Khoảng cách đứng để đào | 2 block | 1–4 block |
| Tầm đào tối đa mong muốn | 4.5 block | 2.0–4.5 block |
| Kiểu xuống tầng | Đi bộ xuống đúng tầng | Đi bộ / Đào block dưới chân |

Tầm đào cấu hình không thể vượt quá tầm tương tác vanilla do trò chơi cung cấp.

## Xử lý lỗi và giới hạn an toàn

- Khi đường đi bị chặn hoặc người chơi không tiến triển trong thời gian cấu hình, mod dừng di chuyển và tính lại lộ trình.
- Các lỗi tạm thời như hụt ngắm, máy chủ cập nhật chậm hoặc thao tác đào bị từ chối được thử lại sau khoảng nghỉ.
- Mod không tự đặt block hỗ trợ.
- Chế độ đào dưới chân chỉ đào block hỗ trợ nằm trong vùng đã chọn; không đào block ở ngoài vùng B1–B2 để tạo đường xuống.
- Dung nham gần mục tiêu, thiếu công cụ phù hợp hoặc điều kiện đứng không an toàn có thể khiến mục tiêu được tạm hoãn/thử lại.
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
