from pathlib import Path
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "meteor-source")
settings_path = root / "src/main/java/meteordevelopment/meteorclient/pathing/BaritoneSettings.java"
manager_path = root / "src/main/java/meteordevelopment/meteorclient/pathing/BaritonePathManager.java"
font_path = root / "src/main/java/meteordevelopment/meteorclient/renderer/text/Font.java"

settings = settings_path.read_text(encoding="utf-8")
manager = manager_path.read_text(encoding="utf-8")
font = font_path.read_text(encoding="utf-8")

groups = {
    'settings.createGroup("Checkboxes")': 'settings.createGroup("Bật / Tắt")',
    'settings.createGroup("Numbers")': 'settings.createGroup("Số thập phân")',
    'settings.createGroup("Whole Numbers")': 'settings.createGroup("Số nguyên")',
    'settings.createGroup("Strings")': 'settings.createGroup("Văn bản")',
    'settings.createGroup("Colors")': 'settings.createGroup("Màu sắc")',
    'settings.createGroup("Block Lists")': 'settings.createGroup("Danh sách khối")',
    'settings.createGroup("Item Lists")': 'settings.createGroup("Danh sách vật phẩm")',
}
for old, new in groups.items():
    if old not in settings:
        raise SystemExit(f"Không tìm thấy nhóm cài đặt cần sửa: {old}")
    settings = settings.replace(old, new)

name_count = settings.count(".name(setting.getName())")
desc_count = settings.count(".description(getDescription(setting.getName()))")
if name_count < 5 or desc_count < 5:
    raise SystemExit(f"Không khớp cấu trúc BaritoneSettings: name={name_count}, description={desc_count}")

settings = settings.replace(".name(setting.getName())", ".name(vnName(setting.getName()))")
settings = settings.replace(".description(getDescription(setting.getName()))", ".description(vnDescription(setting.getName()))")

# Các nhánh nội bộ phải so sánh bằng ID gốc, không dùng tên hiển thị đã dịch.
settings = settings.replace("switch (wrapper.name)", "switch (setting.getName())")
settings = settings.replace('if (wrapper.name.equals("maxFallHeightNoWater"))', 'if (setting.getName().equals("maxFallHeightNoWater"))')
settings = settings.replace(".name(wrapper.name)", ".name(vnName(setting.getName()))")

marker = "    // Descriptions\n"
if marker not in settings:
    raise SystemExit("Không tìm thấy vị trí chèn bộ dịch trong BaritoneSettings.java")

helpers = r'''
    // Vietnamese display-only localization. Baritone setting IDs and behavior remain unchanged.
    private static final Map<String, String> VN_NAMES = new HashMap<>();
    private static final Map<String, String> VN_WORDS = new HashMap<>();
    private static final Map<String, String> VN_DESCRIPTIONS = new HashMap<>();

    static {
        String[][] words = {
            {"allow","cho phép"},{"only","chỉ"},{"exposed","lộ ra"},{"ores","quặng"},{"distance","khoảng cách"},
            {"break","phá"},{"breaking","phá"},{"place","đặt"},{"placing","đặt"},{"block","khối"},{"blocks","khối"},
            {"item","vật phẩm"},{"items","vật phẩm"},{"avoid","tránh"},{"avoiding","tránh"},{"water","nước"},
            {"lava","dung nham"},{"walk","đi bộ"},{"walking","đi bộ"},{"sprint","chạy nhanh"},{"step","bước"},
            {"fall","rơi"},{"height","độ cao"},{"auto","tự động"},{"tool","công cụ"},{"inventory","túi đồ"},
            {"jump","nhảy"},{"parkour","parkour"},{"diagonal","chéo"},{"ascend","đi lên"},{"descend","đi xuống"},
            {"path","đường đi"},{"pathing","tìm đường"},{"goal","mục tiêu"},{"render","hiển thị"},{"selection","vùng chọn"},
            {"color","màu"},{"current","hiện tại"},{"next","tiếp theo"},{"best","tốt nhất"},{"line","đường"},
            {"width","độ rộng"},{"size","kích thước"},{"opacity","độ trong suốt"},{"radius","bán kính"},
            {"range","phạm vi"},{"max","tối đa"},{"min","tối thiểu"},{"maximum","tối đa"},{"minimum","tối thiểu"},
            {"cache","bộ nhớ đệm"},{"cached","đã lưu đệm"},{"chunk","chunk"},{"chunks","chunk"},{"scan","quét"},
            {"tick","tick"},{"ticks","tick"},{"time","thời gian"},{"timeout","thời hạn"},{"delay","độ trễ"},
            {"speed","tốc độ"},{"cost","chi phí"},{"penalty","mức phạt"},{"factor","hệ số"},{"multiplier","hệ số nhân"},
            {"coefficient","hệ số"},{"avoidance","né tránh"},{"mob","sinh vật"},{"spawner","lồng sinh vật"},
            {"entity","thực thể"},{"follow","theo dõi"},{"build","xây dựng"},{"builder","xây dựng"},
            {"layer","tầng"},{"layers","các tầng"},{"mine","đào"},{"mining","đào"},{"farm","thu hoạch"},
            {"crop","cây trồng"},{"crops","cây trồng"},{"replant","trồng lại"},{"sprint","chạy nhanh"},
            {"safe","an toàn"},{"safewalk","đi an toàn"},{"assume","giả định"},{"external","bên ngoài"},
            {"internal","nội bộ"},{"command","lệnh"},{"commands","lệnh"},{"prefix","tiền tố"},
            {"chat","trò chuyện"},{"control","điều khiển"},{"debug","gỡ lỗi"},{"notification","thông báo"},
            {"desktop","máy tính"},{"toast","thông báo nổi"},{"goal","đích đến"},{"coordinate","tọa độ"},
            {"coordinates","tọa độ"},{"world","thế giới"},{"explore","khám phá"},{"exploring","khám phá"},
            {"random","ngẫu nhiên"},{"looking","nhìn"},{"rotation","xoay"},{"pitch","góc dọc"},{"yaw","góc ngang"},
            {"bucket","xô nước"},{"sword","kiếm"},{"silk","tơ"},{"touch","chạm"},{"durability","độ bền"},
            {"save","lưu"},{"load","tải"},{"cache","bộ nhớ đệm"},{"expire","hết hạn"},{"seconds","giây"},
            {"second","giây"},{"milliseconds","mili giây"},{"ms","ms"},{"pixels","pixel"},{"pixel","pixel"},
            {"default","mặc định"},{"value","giá trị"},{"count","số lượng"},{"length","độ dài"},
            {"direction","hướng"},{"offset","độ lệch"},{"orientation","hướng đặt"},{"ignore","bỏ qua"},
            {"existing","có sẵn"},{"valid","hợp lệ"},{"invalid","không hợp lệ"},{"correct","đúng"},
            {"incorrect","sai"},{"failed","thất bại"},{"failure","thất bại"},{"success","thành công"},
            {"finish","hoàn tất"},{"finished","đã hoàn tất"},{"pause","tạm dừng"},{"resume","tiếp tục"},
            {"update","cập nhật"},{"updates","cập nhật"},{"falling","rơi"},{"fallingblocks","khối rơi"},
            {"portal","cổng"},{"enter","đi vào"},{"breakfromabove","phá từ phía trên"},{"above","phía trên"},
            {"below","phía dưới"},{"near","gần"},{"closest","gần nhất"},{"far","xa"},{"unloaded","chưa tải"},
            {"loaded","đã tải"},{"region","khu vực"},{"regions","khu vực"},{"ram","RAM"},
            {"map","bản đồ"},{"art","hình ảnh"},{"schematic","bản thiết kế"},{"file","tệp"},
            {"extension","phần mở rộng"},{"repeat","lặp lại"},{"repeated","lặp lại"},{"substitute","thay thế"},
            {"substitutes","các thay thế"},{"ignore","bỏ qua"},{"waterbucket","xô nước"},
            {"air","không khí"},{"water","nước"},{"one","một"},{"two","hai"},{"three","ba"},
            {"fast","nhanh"},{"slow","chậm"},{"primary","chính"},{"secondary","phụ"},
            {"heuristic","ước lượng"},{"verify","xác minh"},{"verification","xác minh"},
            {"history","lịch sử"},{"length","độ dài"},{"prune","dọn dẹp"},{"regions","khu vực"},
            {"repack","đóng gói lại"},{"cache","bộ nhớ đệm"},{"caching","lưu bộ nhớ đệm"},
            {"transparency","độ trong suốt"},{"animated","hoạt ảnh"},{"animation","hoạt ảnh"},
            {"ignoredepth","bỏ qua chiều sâu"},{"depth","chiều sâu"},{"beam","tia sáng"},
            {"linewidth","độ rộng đường"},{"box","hộp"},{"boxes","các hộp"},{"corner","góc"},
            {"corners","các góc"},{"pathcutoff","giới hạn đường đi"},{"cutoff","giới hạn"},
            {"lookahead","nhìn trước"},{"planning","lập kế hoạch"},{"plan","kế hoạch"},
            {"movement","di chuyển"},{"movements","các bước di chuyển"},{"traverse","băng qua"},
            {"overshoot","đi quá đích"},{"sneaky","lén lút"},{"notify","thông báo"},
            {"waypoint","điểm mốc"},{"death","tử vong"},{"bed","giường"},{"portal","cổng"},
            {"container","thùng chứa"},{"rightclick","nhấp chuột phải"},{"click","nhấp"},
            {"sword","kiếm"},{"potion","thuốc"},{"effects","hiệu ứng"},{"fatigue","mệt mỏi"},
            {"haste","đào nhanh"},{"waterfall","thác nước"},{"externalautotool","công cụ tự động bên ngoài"},
            {"walkonbottomslab","đi trên nửa khối dưới"},{"bottom","dưới"},{"slab","phiến"},
            {"safe","an toàn"},{"compatibility","tương thích"},{"anticheat","chống gian lận"},
            {"parkourplace","đặt khối khi parkour"},{"throwaway","đặt tạm"},{"acceptable","được phép dùng"},
            {"blocks","khối"},{"items","vật phẩm"},{"list","danh sách"},{"lists","danh sách"},
            {"string","văn bản"},{"strings","văn bản"},{"color","màu sắc"},{"colors","màu sắc"},
            {"boolean","bật tắt"},{"number","số"},{"numbers","số"},{"whole","nguyên"},
            {"integer","số nguyên"},{"float","số thực"},{"double","số thập phân"}
        };
        for (String[] pair : words) VN_WORDS.put(pair[0], pair[1]);

        VN_DESCRIPTIONS.put("allowBreak", "Cho phép AutoMineVN phá các khối trên đường đi.");
        VN_DESCRIPTIONS.put("allowPlace", "Cho phép đặt khối khi cần di chuyển hoặc vượt chướng ngại.");
        VN_DESCRIPTIONS.put("allowSprint", "Cho phép chạy nhanh khi tìm đường.");
        VN_DESCRIPTIONS.put("autoTool", "Tự chọn công cụ phù hợp nhất để phá khối.");
        VN_DESCRIPTIONS.put("blocksToAvoid", "Danh sách khối cần tránh khi tìm đường.");
        VN_DESCRIPTIONS.put("blocksToAvoidBreaking", "Các khối không nên phá, trừ khi bắt buộc.");
        VN_DESCRIPTIONS.put("blocksToDisallowBreaking", "Các khối tuyệt đối không được phá.");
        VN_DESCRIPTIONS.put("assumeWalkOnWater", "Giả định có thể đi trên mặt nước tĩnh.");
        VN_DESCRIPTIONS.put("assumeWalkOnLava", "Giả định có thể đi trên dung nham.");
        VN_DESCRIPTIONS.put("assumeStep", "Giả định có hiệu ứng bước cao.");
        VN_DESCRIPTIONS.put("maxFallHeightNoWater", "Giới hạn độ cao rơi xuống đất khi không dùng xô nước.");
        VN_DESCRIPTIONS.put("maxFallHeightBucket", "Giới hạn độ cao rơi khi có thể dùng xô nước.");
        VN_DESCRIPTIONS.put("allowOnlyExposedOres", "Chỉ cho phép đào quặng đang lộ ra ngoài.");
        VN_DESCRIPTIONS.put("allowOnlyExposedOresDistance", "Phạm vi tìm quặng lộ thiên.");
        VN_DESCRIPTIONS.put("mineGoalUpdateInterval", "Khoảng thời gian giữa các lần quét lại mục tiêu đào.");
        VN_DESCRIPTIONS.put("mineScanDroppedItems", "Có tính vật phẩm rơi đúng loại là mục tiêu khi đào hay không.");
        VN_DESCRIPTIONS.put("pauseMiningForFallingBlocks", "Chờ các khối rơi ổn định rồi mới tiếp tục đào.");
        VN_DESCRIPTIONS.put("itemSaver", "Ngừng dùng công cụ trước khi độ bền giảm về 0.");
        VN_DESCRIPTIONS.put("itemSaverThreshold", "Độ bền cần giữ lại trên công cụ.");
        VN_DESCRIPTIONS.put("legitMine", "Không dùng dữ liệu xuyên khối để xác định vị trí quặng.");
        VN_DESCRIPTIONS.put("legitMineYLevel", "Độ cao Y dùng khi đào theo tầng.");
        VN_DESCRIPTIONS.put("renderPath", "Hiển thị đường đi hiện tại.");
        VN_DESCRIPTIONS.put("renderGoal", "Hiển thị vị trí mục tiêu.");
        VN_DESCRIPTIONS.put("renderSelection", "Hiển thị vùng đã chọn.");
        VN_DESCRIPTIONS.put("chatControl", "Cho phép điều khiển bằng lệnh trong khung chat.");
        VN_DESCRIPTIONS.put("prefix", "Ký tự mở đầu cho lệnh Baritone trong chat.");
        VN_DESCRIPTIONS.put("allowInventory", "Cho phép chuyển vật phẩm trong túi đồ lên thanh công cụ.");
        VN_DESCRIPTIONS.put("walkWhileBreaking", "Tiếp tục di chuyển trong lúc phá khối chắn đường.");
        VN_DESCRIPTIONS.put("preferSilkTouch", "Ưu tiên công cụ có phù phép Chạm nhẹ.");
        VN_DESCRIPTIONS.put("replantCrops", "Trồng lại cây trồng sau khi thu hoạch.");
        VN_DESCRIPTIONS.put("replantNetherWart", "Trồng lại Nether Wart sau khi thu hoạch.");
    }

    private static String vnName(String id) {
        String known = VN_NAMES.get(id);
        if (known != null) return known;
        String spaced = id.replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase();
        StringBuilder out = new StringBuilder();
        for (String token : spaced.split("[^a-z0-9]+")) {
            if (token.isEmpty()) continue;
            String translated = VN_WORDS.get(token);
            if (translated == null) translated = token;
            if (out.length() > 0) out.append(' ');
            out.append(translated);
        }
        return out.length() == 0 ? id : Character.toUpperCase(out.charAt(0)) + out.substring(1);
    }

    private static String vnDescription(String id) {
        String known = VN_DESCRIPTIONS.get(id);
        if (known != null) return known;
        String original = getDescription(id);
        return original != null ? original : "Chưa có mô tả tiếng Việt.";
    }

'''
settings = settings.replace(marker, helpers + "\n" + marker)

if 'vnDescription(setting.getName())' not in settings or 'switch (setting.getName())' not in settings:
    raise SystemExit("Kiểm tra bản vá BaritoneSettings thất bại")

old = 'return "Baritone";'
if old not in manager:
    raise SystemExit("Không tìm thấy tên Path Manager trong BaritonePathManager.java")
manager = manager.replace(old, 'return "AutoMineVN";', 1)


# Extend Meteor's custom font atlas with Vietnamese Unicode blocks.
old_chars = """            STBTTPackedchar.create(128), // Latin Extended-A
            STBTTPackedchar.create(144), // Greek and Coptic
            STBTTPackedchar.create(256), // Cyrillic
            STBTTPackedchar.create(1) // infinity symbol"""
new_chars = """            STBTTPackedchar.create(128), // Latin Extended-A
            STBTTPackedchar.create(208), // Latin Extended-B (Vietnamese ơ, ư)
            STBTTPackedchar.create(112), // Combining Diacritical Marks
            STBTTPackedchar.create(256), // Latin Extended Additional (Vietnamese tone letters)
            STBTTPackedchar.create(144), // Greek and Coptic
            STBTTPackedchar.create(256), // Cyrillic
            STBTTPackedchar.create(1) // infinity symbol"""
old_ranges = """        packRange.put(STBTTPackRange.create().set(height, 256, null, 128, cdata[2], (byte) 2, (byte) 2));
        packRange.put(STBTTPackRange.create().set(height, 880, null, 144, cdata[3], (byte) 2, (byte) 2));
        packRange.put(STBTTPackRange.create().set(height, 1024, null, 256, cdata[4], (byte) 2, (byte) 2));
        packRange.put(STBTTPackRange.create().set(height, 8734, null, 1, cdata[5], (byte) 2, (byte) 2)); // lol"""
new_ranges = """        packRange.put(STBTTPackRange.create().set(height, 256, null, 128, cdata[2], (byte) 2, (byte) 2));
        packRange.put(STBTTPackRange.create().set(height, 384, null, 208, cdata[3], (byte) 2, (byte) 2));
        packRange.put(STBTTPackRange.create().set(height, 768, null, 112, cdata[4], (byte) 2, (byte) 2));
        packRange.put(STBTTPackRange.create().set(height, 7680, null, 256, cdata[5], (byte) 2, (byte) 2));
        packRange.put(STBTTPackRange.create().set(height, 880, null, 144, cdata[6], (byte) 2, (byte) 2));
        packRange.put(STBTTPackRange.create().set(height, 1024, null, 256, cdata[7], (byte) 2, (byte) 2));
        packRange.put(STBTTPackRange.create().set(height, 8734, null, 1, cdata[8], (byte) 2, (byte) 2)); // infinity symbol"""
if old_chars not in font or old_ranges not in font:
    raise SystemExit("Không tìm thấy cấu trúc Font.java cần mở rộng glyph tiếng Việt")
font = font.replace(old_chars, new_chars).replace(old_ranges, new_ranges)

font_path.write_text(font, encoding="utf-8")
settings_path.write_text(settings, encoding="utf-8")
manager_path.write_text(manager, encoding="utf-8")
print(f"Đã Việt hóa nhóm menu, {name_count} tên cài đặt, {desc_count} mô tả; bổ sung glyph tiếng Việt cho font Meteor.")
