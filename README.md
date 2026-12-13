# Auto MineVN Pro

**Auto MineVN Pro** là mod Fabric phía client dành cho Minecraft Java **1.21.11**. Dự án hướng tới điều hướng và đào theo vùng với kiểm tra an toàn, chạy trên launcher Fabric cho PC và Android (bao gồm Zalith Launcher khi profile đáp ứng yêu cầu).

## Điều khiển

| Phím | Chức năng |
|---|---|
| G | Chọn góc B1 tại vị trí người chơi |
| H | Chọn góc B2 tại vị trí người chơi |
| J | Chạy / Tạm dừng thủ công |
| K | Dừng phiên đào |
| P | Bật / Tắt chờ nhặt vật phẩm |

Mở **Mods → Auto MineVN → Configure** để dùng menu. Cần cài Mod Menu tương thích nếu muốn mở cấu hình từ danh sách Mods.

## Nguyên tắc hoạt động

1. Chọn hai góc B1 và B2 để tạo vùng hình hộp.
2. Lập thứ tự đào zíc-zắc theo từng hàng, hoàn thành lớp trên rồi chuyển xuống lớp dưới.
3. Bộ tiếp cận tìm vị trí đứng an toàn có thể nhìn thấy đúng block mục tiêu.
4. Bộ tìm đường A* kiểm tra từng ô đứng và từng bước di chuyển; đường đi có thể thay đổi độ cao tối đa một block mỗi bước.
5. Trước khi đào, mod kiểm tra lại tia ngắm vanilla và chỉ tương tác với đúng tọa độ mục tiêu.
6. Tiến độ chỉ tăng sau khi world nhận xác nhận block đã biến mất.
7. Công cụ phù hợp được chọn từ 9 ô hotbar, có kiểm tra độ bền dự phòng.

## An toàn và phục hồi

- Không mở rộng tầm tương tác, không đào xuyên vật cản và không dịch chuyển tức thời.
- Nếu không nhìn thấy đúng mục tiêu, mod tìm vị trí tiếp cận khác thay vì đào block chắn đường.
- Tìm đường có giới hạn node để tránh chiếm dụng tài nguyên vô hạn.
- Có kiểm tra nguy cơ chất lỏng, block rơi, nền đứng và không gian người chơi.
- J dùng để tạm dừng/chạy tiếp; K dừng phiên.
- Các thao tác đào vẫn được máy chủ xác nhận; mod không bỏ qua bảo vệ máy chủ.

## Giới hạn cần biết

- Đường đi là lập kế hoạch dựa trên dữ liệu thế giới client; máy chủ có thể từ chối hoặc hiệu chỉnh chuyển động.
- Kiểm tra ô đứng chưa thay thế mô phỏng va chạm toàn thân cho mọi hình dạng block tùy biến.
- Tự động nhặt vật phẩm hiện chỉ theo dõi item rơi gần block vừa đào.
- Cần kiểm thử thực tế trong game và trên máy chủ mục tiêu; CI build thành công không thay thế cho kiểm thử gameplay.

## Tương thích

- Minecraft Java **1.21.11**
- Fabric Loader và Fabric API tương thích
- Java **21**
- PC và launcher Android hỗ trợ profile Fabric Java 21, bao gồm Zalith Launcher

Cùng một JAR có thể dùng trên PC và Android; từng launcher/thiết bị vẫn cần kiểm thử riêng.

## Cài đặt

1. Tạo profile Minecraft Java 1.21.11 với Fabric Loader.
2. Cài Fabric API tương thích.
3. Chép JAR Auto MineVN vào thư mục mods của đúng profile.
4. Khởi động bằng Java 21.
5. Chọn B1/B2 rồi nhấn J để chạy.

## Build từ mã nguồn

Yêu cầu JDK 21:

```bash
gradle build
```

JAR nằm trong `build/libs/`. GitHub Actions tự chạy build khi có commit lên nhánh chính hoặc nhánh phát triển.
