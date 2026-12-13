# Auto MineVN

**Auto MineVN** là mod Fabric phía client cho Minecraft Java **1.21.11**, hỗ trợ đào ngẫu nhiên trong vùng hình hộp B1–B2 bằng thao tác di chuyển và đào thông thường của Minecraft. Dự án hướng đến Fabric trên PC và launcher Android như Zalith Launcher.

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

1. Chọn hai góc B1 và B2 để tạo vùng hình hộp. Mọi block mục tiêu đều phải nằm bên trong vùng này.
2. Mod quét từ lớp cao nhất xuống lớp thấp nhất. Mỗi lớp được quét toàn bộ trước khi chuyển xuống lớp kế tiếp.
3. Trong cùng một lớp, mod quét toàn bộ ô rồi chọn block gần nhân vật nhất trước; nếu nhân vật đứng yên, nó vẫn tiếp tục xử lý các block gần nhất còn lại trong lớp đó. Ngân sách quét mỗi tick đã tăng gấp đôi. Nếu mục tiêu không đào được/không có tiến triển trong 5 giây, mod đưa mục tiêu xuống cuối hàng đợi của lớp và chuyển sang block khác; sau đó có thể thử lại mục tiêu cũ.
4. Block nằm dưới chân và block có hình dạng không đầy đủ đều được xét theo hình dạng outline thực tế, gồm cỏ, hoa, tuyết phủ/lớp tuyết, thảm và đường ray. Mod tìm điểm ngắm nằm trên bề mặt thật của block thay vì chỉ nhắm tâm khối.
5. Nếu có block mới xuất hiện trong vùng, mod quét lại lớp đó. Nếu block mới ở cao hơn lớp đang đào, mod tạm dừng mục tiêu cũ và ưu tiên lớp cao hơn trước; block ở lớp thấp hơn sẽ được xử lý khi tới lượt lớp đó.
6. Nếu block mục tiêu bị che trên đường ngắm, mod có thể kiểm tra nhiều mặt để tìm vật cản gần nhất. Vật cản chỉ được đào nếu nằm trong vùng B1–B2, trong tầm tương tác và theo giới hạn được đặt trong **Cài đặt**. Block mở đường không được tính vào tiến độ vùng đào.
7. Mod chỉ bắt đầu đào mục tiêu khi tia ngắm vanilla xác nhận đúng block và block nằm trong tầm tương tác thực tế của người chơi/máy chủ.
8. Mod chọn công cụ phù hợp trong 9 ô hotbar và giữ lại một phần độ bền dự phòng.
9. Có thể bật/tắt nhặt vật phẩm. Tiến độ, tầng hiện tại và tọa độ mục tiêu được hiển thị trên HUD/action bar.

### Chuyển tầng

Khi hoàn tất một lớp, mod dừng đào, tìm một vị trí đứng an toàn có đủ footprint 3×3 nằm trong vùng B1–B2, đi đến đúng tâm vị trí đó rồi nhả toàn bộ phím di chuyển. Chỉ sau khi người chơi đứng yên, mod mới đào lối 3×3 (đào tám ô xung quanh trước, ô giữa sau) để rơi xuống tầng kế tiếp. Mod chờ người chơi tiếp đất rồi mới quét lớp mới; nếu không tìm được vị trí hoặc không thể xuống tầng an toàn, phiên đào sẽ dừng thay vì đi vòng hoặc chuyển tầng giả.

## Cài đặt trong game

Mở **Mods → Auto MineVN → Configure → Cài đặt**.

| Tùy chọn | Mặc định | Phạm vi |
|---|---:|---:|
| Thời gian tính lại đường đi khi bị kẹt | 15 giây | 5–60 giây |
| Tầm đào tối đa mong muốn | 4.5 block | 2.0–4.5 block |
| Số block cản được đào cho mỗi mục tiêu | 6 block | 1–12 block |
| Tầm tìm block cản | 3.5 block | 2.0–4.5 block |
| Tự đào block che mục tiêu | Bật | Bật/Tắt |
| Tự nhặt vật phẩm | Bật | Bật/Tắt |

Khoảng cách đứng khi đào mục tiêu thông thường được cố định ở **1 block**. Mod chọn công cụ có tốc độ tốt nhất trong hotbar, nhưng vẫn có thể đào bằng tay các block không yêu cầu công cụ chuyên dụng. Block vanilla không thể đào (độ cứng âm, ví dụ bedrock/barrier) sẽ được bỏ qua để tránh kẹt. Tầm đào cấu hình không thể vượt quá tầm tương tác vanilla do trò chơi cung cấp.

Các giá trị được lưu trong `config/autominevn.properties`.

## Xử lý lỗi và giới hạn an toàn

- Khi đường đi bị chặn hoặc người chơi không tiến triển trong thời gian cấu hình, mod dừng di chuyển và tính lại đường đi.
- Các lỗi tạm thời như hụt ngắm, máy chủ cập nhật chậm hoặc thao tác đào bị từ chối được thử lại sau khoảng nghỉ.
- Mod không tự đặt block hỗ trợ.
- Cụm 3×3 chuyển tầng và mọi mục tiêu đào đều bị giới hạn bởi vùng B1–B2.
- Block cản chỉ được đào nếu nằm trong vùng B1–B2, không phải chất lỏng và không có dung nham nguy hiểm gần đó.
- Thiếu công cụ phù hợp hoặc điều kiện đứng không an toàn có thể khiến mục tiêu được thử lại.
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

> CI build thành công xác nhận mã nguồn biên dịch và các kiểm thử tự động vượt qua; không thay thế cho kiểm thử gameplay trên launcher và máy chủ thực tế.
