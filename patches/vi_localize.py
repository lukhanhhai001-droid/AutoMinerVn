from pathlib import Path
ROOT = Path("baritone")
R = {
"src/main/java/baritone/command/defaults/AxisCommand.java": {
"Set a goal to the axes":"Đặt mục tiêu đến trục tọa độ gần nhất",
"The axis command sets a goal that tells Baritone to head towards the nearest axis. That is, X=0 or Z=0.":"Lệnh axis đặt mục tiêu để Baritone đi đến trục tọa độ gần nhất, tức là X=0 hoặc Z=0."},
"src/main/java/baritone/command/defaults/BlacklistCommand.java": {
"Blacklist closest block":"Bỏ qua khối gần nhất","Blacklisted closest instances":"Đã thêm các khối gần nhất vào danh sách bỏ qua",
"GetToBlockProcess is not currently active":"Tiến trình tìm khối hiện không hoạt động","No known locations, unable to blacklist":"Không có vị trí đã biết nên không thể bỏ qua khối",
"While going to a block this command blacklists the closest block so that Baritone won't attempt to get to it.":"Khi đang tìm đến một khối, lệnh này bỏ qua khối gần nhất để Baritone không tiếp tục tìm đến đó."},
"src/main/java/baritone/command/defaults/BuildCommand.java": {
"> build <filename> - Loads and builds '<filename>.schematic'":"> build <filename> - Tải và xây dựng tệp '<filename>.schematic'",
"> build <filename> <x> <y> <z> - Custom position":"> build <filename> <x> <y> <z> - Xây dựng tại tọa độ tùy chỉnh",
"Build a schematic":"Xây dựng bản thiết kế","Build a schematic from a file.":"Xây dựng công trình từ tệp bản thiết kế.",
"Cannot load %s because I do not know which schematic format that is. Please rename the file to include the correct file extension.":"Không thể tải %s vì không xác định được định dạng bản thiết kế. Hãy đổi tên tệp và thêm phần mở rộng đúng.",
"Couldn't load the schematic. Either your schematic is corrupt or this is a bug.":"Không thể tải bản thiết kế. Tệp có thể bị hỏng hoặc đã xảy ra lỗi.",
"Successfully loaded schematic for building\nOrigin: %s":"Đã tải bản thiết kế thành công để xây dựng\nVị trí gốc: %s",
"Unsupported schematic format. Reckognized file extensions are: %s":"Định dạng bản thiết kế không được hỗ trợ. Các phần mở rộng được nhận diện: %s"},
"src/main/java/baritone/command/defaults/ComeCommand.java": {
"Start heading towards your camera":"Bắt đầu đi về phía vị trí camera",
"The come command tells Baritone to head towards your camera.":"Lệnh come yêu cầu Baritone đi đến vị trí camera của bạn.",
"This can be useful in hacked clients where freecam doesn't move your player position.":"Lệnh này hữu ích khi dùng freecam mà vị trí nhân vật không di chuyển theo camera."},
"src/main/java/baritone/command/defaults/DefaultCommands.java": {
"List modified settings":"Liệt kê cài đặt đã thay đổi","Path to your home waypoint":"Di chuyển đến điểm mốc nhà",
"Reset all settings or just one":"Đặt lại tất cả hoặc một cài đặt","Sets your home waypoint":"Đặt điểm mốc nhà của bạn"},
"src/main/java/baritone/command/defaults/ETACommand.java": {
"> eta - View ETA, if present":"> eta - Xem thời gian dự kiến nếu có",
"Be aware that the ETA to your goal is really unprecise":"Lưu ý: thời gian dự kiến đến mục tiêu chỉ mang tính tương đối",
"Next segment: %.1fs (%.0f ticks)\nGoal: %.1fs (%.0f ticks)":"Chặng tiếp theo: %.1fs (%.0f ticks)\nMục tiêu: %.1fs (%.0f ticks)",
"No process in control":"Hiện không có tiến trình nào điều khiển",
"The ETA command provides information about the estimated time until the next segment.":"Lệnh eta hiển thị thời gian ước tính để hoàn thành chặng tiếp theo.",
"View the current ETA":"Xem thời gian dự kiến hiện tại"},
"src/main/java/baritone/command/defaults/ExploreCommand.java": {
"> explore - Explore from your current position.":"> explore - Khám phá từ vị trí hiện tại",
"> explore <x> <z> - Explore from the specified X and Z position.":"> explore <x> <z> - Khám phá từ tọa độ X và Z được chỉ định",
"Explore things":"Khám phá khu vực","Exploring from %s":"Đang khám phá từ %s",
"Tell Baritone to explore randomly. If you used explorefilter before this, it will be applied.":"Yêu cầu Baritone khám phá ngẫu nhiên. Nếu đã dùng explorefilter trước đó, bộ lọc sẽ được áp dụng."},
"src/main/java/baritone/command/defaults/ExploreFilterCommand.java": {
"> explorefilter <path> [invert] - Load the JSON file referenced by the specified path. If invert is specified, it must be the literal word 'invert'.":"> explorefilter <path> [invert] - Tải tệp JSON tại đường dẫn đã chỉ định. Nếu dùng invert, phải nhập đúng từ 'invert'.",
"Apply an explore filter before using explore, which tells the explore process which chunks have been explored/not explored.":"Áp dụng bộ lọc trước khi dùng explore để xác định chunk nào đã hoặc chưa được khám phá.",
"Explore chunks from a json":"Lọc chunk cần khám phá bằng tệp JSON","Explore filter applied. Inverted: %s":"Đã áp dụng bộ lọc khám phá. Đảo ngược: %s",
"File not found":"Không tìm thấy tệp","Invalid JSON syntax":"Cú pháp JSON không hợp lệ",
"The JSON file will follow this format: [{\"x\":0,\"z\":0},...]":"Tệp JSON phải có định dạng: [{\"x\":0,\"z\":0},...]"},
"src/main/java/baritone/command/defaults/FarmCommand.java": {
"> farm - farms every crop it can find.":"> farm - Thu hoạch mọi loại cây trồng tìm thấy",
"> farm <range> - farm crops within range from the starting position.":"> farm <range> - Thu hoạch cây trồng trong phạm vi tính từ vị trí bắt đầu",
"> farm <range> <waypoint> - farm crops within range from waypoint.":"> farm <range> <waypoint> - Thu hoạch cây trồng trong phạm vi tính từ điểm mốc",
"Farm nearby crops":"Thu hoạch cây trồng gần đây","Multiple waypoints were found":"Tìm thấy nhiều điểm mốc",
"No waypoints found":"Không tìm thấy điểm mốc",
"The farm command starts farming nearby plants. It harvests mature crops and plants new ones.":"Lệnh farm thu hoạch cây trồng gần đó, thu hoạch cây trưởng thành và trồng cây mới."},
"src/main/java/baritone/command/defaults/FindCommand.java": {
"> find <block> [...] - Try finding the listed blocks":"> find <block> [...] - Tìm các khối đã liệt kê",
"Click to set goal to this position":"Nhấn để đặt mục tiêu tại vị trí này","Find positions of a certain block":"Tìm vị trí của một loại khối",
"No positions known, are you sure the blocks are cached?":"Không có vị trí nào được ghi nhận. Bạn đã lưu bộ nhớ đệm của khối chưa?",
"Tab completion will suggest only cached blocks and uncached blocks can not be found.":"Gợi ý khi nhập chỉ hiển thị khối đã có trong bộ nhớ đệm; không thể tìm khối chưa được lưu.",
"The find command searches through Baritone's cache and attempts to find the location of the block.":"Lệnh find tìm trong bộ nhớ đệm của Baritone để xác định vị trí khối."},
"src/main/java/baritone/command/defaults/FollowCommand.java": {
"> follow entities - Follows all entities.":"> follow entities - Theo dõi tất cả thực thể",
"> follow entity <entity1> <entity2> <...> - Follow certain entities (for example 'skeleton', 'horse' etc.)":"> follow entity <entity1> <entity2> <...> - Theo dõi các thực thể được chỉ định (ví dụ: skeleton, horse...)",
"> follow player <username1> <username2> <...> - Follow certain players":"> follow player <username1> <username2> <...> - Theo dõi người chơi được chỉ định",
"> follow players - Follow players":"> follow players - Theo dõi người chơi",
"Follow entity things":"Theo dõi thực thể","The follow command tells Baritone to follow certain kinds of entities.":"Lệnh follow yêu cầu Baritone theo dõi loại thực thể được chỉ định.",
"No valid entities in range!":"Không có thực thể hợp lệ trong phạm vi!"},
"src/main/java/baritone/command/defaults/GoalCommand.java": {
"> goal - Set the goal to your current position":"> goal - Đặt mục tiêu tại vị trí hiện tại",
"> goal <reset/clear/none> - Erase the goal":"> goal <reset/clear/none> - Xóa mục tiêu",
"> goal <x> <y> <z> - Set the goal to an X,Y,Z position":"> goal <x> <y> <z> - Đặt mục tiêu tại tọa độ X,Y,Z",
"> goal <x> <z> - Set the goal to an X,Z position":"> goal <x> <z> - Đặt mục tiêu tại tọa độ X,Z",
"> goal <y> - Set the goal to a Y level":"> goal <y> - Đặt mục tiêu tại độ cao Y",
"Set or clear the goal":"Đặt hoặc xóa mục tiêu","The goal command allows you to set or clear Baritone's goal.":"Lệnh goal cho phép bạn đặt hoặc xóa mục tiêu của Baritone."},
"src/main/java/baritone/command/defaults/GotoCommand.java": {
"> goto <block> - Go to a block, wherever it is in the world":"> goto <block> - Đi đến khối được chỉ định ở bất kỳ đâu trong thế giới",
"> goto <x> <y> <z> - Go to an X,Y,Z position":"> goto <x> <y> <z> - Đi đến tọa độ X,Y,Z",
"> goto <x> <z> - Go to an X,Z position":"> goto <x> <z> - Đi đến tọa độ X,Z",
"> goto <y> - Go to a Y level":"> goto <y> - Đi đến độ cao Y",
"The goto command tells Baritone to head towards a given goal or block.":"Lệnh goto yêu cầu Baritone di chuyển đến mục tiêu hoặc khối được chỉ định."},
"src/main/java/baritone/command/defaults/HelpCommand.java": {
"All Baritone commands (clickable):":"Tất cả lệnh Baritone (có thể nhấn):","Click to view full help":"Nhấn để xem hướng dẫn đầy đủ",
"Click to return to the help menu":"Nhấn để quay lại danh sách trợ giúp",
"View all commands or help on specific ones":"Xem tất cả lệnh hoặc hướng dẫn cho một lệnh cụ thể",
"Using this command, you can view detailed help information on how to use certain commands of Baritone.":"Lệnh này hiển thị hướng dẫn chi tiết cách sử dụng các lệnh của Baritone.",
"Usage:":"Cách dùng:","> help - Lists all commands and their short descriptions.":"> help - Liệt kê tất cả lệnh cùng mô tả ngắn.",
"> help <command> - Displays help information on a specific command.":"> help <command> - Hiển thị hướng dẫn cho một lệnh cụ thể."},
"src/main/java/baritone/command/defaults/InvertCommand.java": {
"> invert - Invert the current goal.":"> invert - Đảo ngược mục tiêu hiện tại","Run away from the current goal":"Di chuyển ra xa mục tiêu hiện tại",
"The invert command tells Baritone to head away from the current goal rather than towards it.":"Lệnh invert yêu cầu Baritone đi ra xa mục tiêu hiện tại thay vì tiến về phía mục tiêu."},
"src/main/java/baritone/command/defaults/LitematicaCommand.java": {
"Builds the loaded schematic":"Xây dựng bản thiết kế đã tải","Build a schematic currently open in Litematica.":"Xây dựng bản thiết kế hiện đang mở trong Litematica."},
"src/main/java/baritone/command/defaults/MineCommand.java": {
"> mine diamond_ore - Mines all diamonds it can find.":"> mine diamond_ore - Đào tất cả quặng kim cương có thể tìm thấy",
"Also see the legitMine settings (see #set l legitMine).":"Xem thêm cài đặt legitMine (dùng #set l legitMine).",
"Mine some blocks":"Đào các loại khối","Mining %s":"Đang đào %s",
"The mine command allows you to tell Baritone to search for and mine individual blocks.":"Lệnh mine yêu cầu Baritone tìm kiếm và đào các loại khối riêng lẻ.",
"The specified blocks can be ores, or any other block.":"Khối được chỉ định có thể là quặng hoặc bất kỳ loại khối nào khác."},
"src/main/java/baritone/command/defaults/PathCommand.java": {
"> path - Start the pathing.":"> path - Bắt đầu di chuyển theo đường đi","Now pathing":"Đang bắt đầu di chuyển",
"Start heading towards the goal":"Bắt đầu đi đến mục tiêu","The path command tells Baritone to head towards the current goal.":"Lệnh path yêu cầu Baritone di chuyển đến mục tiêu hiện tại."},
"src/main/java/baritone/command/defaults/PickupCommand.java": {
"> pickup - Pickup anything":"> pickup - Nhặt tất cả vật phẩm",
"> pickup <item1> <item2> <...> - Pickup certain items":"> pickup <item1> <item2> <...> - Chỉ nhặt các vật phẩm được chỉ định",
"Picking up all items":"Đang nhặt tất cả vật phẩm","Picking up these items:":"Đang nhặt các vật phẩm sau:","Pickup items":"Nhặt vật phẩm"},
"src/main/java/baritone/command/defaults/ProcCommand.java": {
"> proc - View process information, if present":"> proc - Xem thông tin tiến trình nếu có",
"Class: %s\nPriority: %f\nTemporary: %b\nDisplay name: %s\nLast command: %s":"Lớp: %s\nƯu tiên: %f\nTạm thời: %b\nTên hiển thị: %s\nLệnh gần nhất: %s",
"No process in control":"Hiện không có tiến trình nào điều khiển",
"The proc command provides miscellaneous information about the process currently controlling Baritone.":"Lệnh proc hiển thị thông tin về tiến trình hiện đang điều khiển Baritone.",
"View process state information":"Xem thông tin trạng thái tiến trình"},
"src/main/java/baritone/command/defaults/ReloadAllCommand.java": {
"Reloads Baritone's cache for this world":"Tải lại bộ nhớ đệm Baritone của thế giới này",
"The reloadall command reloads Baritone's world cache.":"Lệnh reloadall tải lại bộ nhớ đệm thế giới của Baritone."},
"src/main/java/baritone/command/defaults/RenderCommand.java": {
"Fix glitched chunks":"Sửa lỗi hiển thị chunk","The render command fixes glitched chunk rendering without having to reload all of them.":"Lệnh render sửa lỗi hiển thị chunk mà không cần tải lại toàn bộ chunk."},
"src/main/java/baritone/command/defaults/RepackCommand.java": {
"> repack - Repack chunks.":"> repack - Nạp lại dữ liệu chunk","Queued %d chunks for repacking":"Đã đưa %d chunk vào hàng đợi nạp lại",
"Re-cache chunks":"Làm mới bộ nhớ đệm chunk","Repack chunks around you. This basically re-caches them.":"Nạp lại dữ liệu các chunk xung quanh bạn, tức là làm mới bộ nhớ đệm của chúng."},
"src/main/java/baritone/command/defaults/SaveAllCommand.java": {
"Saves Baritone's cache for this world":"Lưu bộ nhớ đệm Baritone của thế giới này",
"The saveall command saves Baritone's world cache.":"Lệnh saveall lưu bộ nhớ đệm thế giới của Baritone."},
"src/main/java/baritone/command/defaults/SchematicaCommand.java": {
"Builds the loaded schematic":"Xây dựng bản thiết kế đã tải","Builds the schematic currently open in Schematica.":"Xây dựng bản thiết kế hiện đang mở trong Schematica."},
"src/main/java/baritone/command/defaults/SelCommand.java": {
"WorldEdit-like commands":"Các lệnh thao tác vùng chọn kiểu WorldEdit",
"The sel command allows you to manipulate Baritone's selections, similarly to WorldEdit.":"Lệnh sel cho phép bạn thao tác vùng chọn của Baritone tương tự WorldEdit.",
"Using these selections, you can clear areas, fill them with blocks, or something else.":"Bạn có thể dùng vùng chọn để xóa khu vực, lấp đầy bằng khối hoặc thực hiện thao tác khác.",
"The expand/contract/shift commands use a kind of selector to choose which selections to target. Supported ones are a/all, n/newest, and o/oldest.":"Các lệnh expand/contract/shift dùng bộ chọn để xác định vùng cần thao tác. Hỗ trợ: a/all (tất cả), n/newest (mới nhất), o/oldest (cũ nhất).",
"> sel pos1/p1/1 - Set position 1 to your current position.":"> sel pos1/p1/1 - Đặt vị trí 1 tại vị trí hiện tại",
"> sel pos1/p1/1 <x> <y> <z> - Set position 1 to a relative position.":"> sel pos1/p1/1 <x> <y> <z> - Đặt vị trí 1 theo tọa độ tương đối",
"> sel pos2/p2/2 - Set position 2 to your current position.":"> sel pos2/p2/2 - Đặt vị trí 2 tại vị trí hiện tại",
"> sel pos2/p2/2 <x> <y> <z> - Set position 2 to a relative position.":"> sel pos2/p2/2 <x> <y> <z> - Đặt vị trí 2 theo tọa độ tương đối",
"> sel clear/c - Clear the selection.":"> sel clear/c - Xóa vùng chọn",
"> sel undo/u - Undo the last action (setting positions, creating selections, etc.)":"> sel undo/u - Hoàn tác thao tác gần nhất (đặt vị trí, tạo vùng chọn...)",
"> sel set/fill/s/f [block] - Completely fill all selections with a block.":"> sel set/fill/s/f [block] - Lấp đầy vùng chọn bằng loại khối chỉ định",
"> sel walls/w [block] - Fill in the walls of the selection with a specified block.":"> sel walls/w [block] - Xây tường bao vùng chọn bằng loại khối chỉ định",
"> sel shell/shl [block] - The same as walls, but fills in a ceiling and floor too.":"> sel shell/shl [block] - Giống walls nhưng có thêm trần và sàn",
"> sel sphere/sph [block] - Fills the selection with a sphere bounded by the sides.":"> sel sphere/sph [block] - Tạo khối cầu trong giới hạn vùng chọn",
"> sel hsphere/hsph [block] - The same as sphere, but hollow.":"> sel hsphere/hsph [block] - Giống sphere nhưng rỗng bên trong",
"> sel cylinder/cyl [block] <axis> - Fills the selection with a cylinder bounded by the sides, oriented about the given axis. (default=y)":"> sel cylinder/cyl [block] <axis> - Tạo hình trụ trong giới hạn vùng chọn theo trục chỉ định (mặc định=y)",
"> sel hcylinder/hcyl [block] <axis> - The same as cylinder, but hollow.":"> sel hcylinder/hcyl [block] <axis> - Giống cylinder nhưng rỗng bên trong",
"> sel cleararea/ca - Basically 'set air'.":"> sel cleararea/ca - Thay các khối trong vùng chọn bằng không khí",
"> sel replace/r <blocks...> <with> - Replaces blocks with another block.":"> sel replace/r <blocks...> <with> - Thay các khối được chỉ định bằng loại khối khác",
"> sel copy/cp <x> <y> <z> - Copy the selected area relative to the specified or your position.":"> sel copy/cp <x> <y> <z> - Sao chép vùng chọn theo tọa độ chỉ định hoặc vị trí của bạn",
"> sel paste/p <x> <y> <z> - Build the copied area relative to the specified or your position.":"> sel paste/p <x> <y> <z> - Xây dựng vùng đã sao chép tại tọa độ chỉ định hoặc vị trí của bạn",
"> sel expand <target> <direction> <blocks> - Expand the targets.":"> sel expand <target> <direction> <blocks> - Mở rộng vùng chọn theo hướng chỉ định",
"> sel contract <target> <direction> <blocks> - Contract the targets.":"> sel contract <target> <direction> <blocks> - Thu nhỏ vùng chọn theo hướng chỉ định",
"> sel shift <target> <direction> <blocks> - Shift the targets (does not resize).":"> sel shift <target> <direction> <blocks> - Dịch chuyển vùng chọn, không đổi kích thước"},
"src/main/java/baritone/command/defaults/SurfaceCommand.java": {
"> surface - Used to get out of caves, mines, ...":"> surface - Dùng để thoát khỏi hang động, hầm mỏ...",
"> top - Used to get out of caves, mines, ...":"> top - Dùng để thoát khỏi hang động, hầm mỏ...",
"The surface/top command tells Baritone to head towards the closest surface-like area.":"Lệnh surface/top yêu cầu Baritone đi đến khu vực gần nhất giống mặt đất.",
"This can be the surface or the highest available air space, depending on circumstances.":"Tùy tình huống, đó có thể là mặt đất hoặc khoảng không cao nhất có thể tiếp cận.",
"Used to get out of caves, mines, ...":"Dùng để thoát khỏi hang động, hầm mỏ..."},
"src/main/java/baritone/command/defaults/ThisWayCommand.java": {
"> thisway <distance> - makes a GoalXZ distance blocks in front of you":"> thisway <distance> - Đặt mục tiêu cách phía trước bạn số khối đã chỉ định",
"Creates a GoalXZ some amount of blocks in the direction you're currently looking":"Tạo mục tiêu GoalXZ cách bạn một khoảng khối theo hướng đang nhìn",
"Travel in your current direction":"Di chuyển theo hướng hiện tại"},
"src/main/java/baritone/command/defaults/TunnelCommand.java": {
"> tunnel - No arguments, mines in a 1x2 radius.":"> tunnel - Không cần tham số, đào đường hầm cao 2 khối và rộng 1 khối",
"> tunnel <height> <width> <depth> - Tunnels in a user defined height, width and depth.":"> tunnel <height> <width> <depth> - Đào đường hầm theo chiều cao, chiều rộng và chiều sâu do bạn đặt",
"Creating a tunnel %s block(s) high, %s block(s) wide, and %s block(s) deep":"Đang tạo đường hầm cao %s khối, rộng %s khối và sâu %s khối",
"Set a goal to tunnel in your current direction":"Đặt mục tiêu đào đường hầm theo hướng hiện tại",
"The tunnel command sets a goal that tells Baritone to mine completely straight in the direction that you're facing.":"Lệnh tunnel đặt mục tiêu để Baritone đào thẳng theo hướng bạn đang nhìn.",
"Width and depth must at least be 1 block; Height must at least be 2 blocks, and cannot be greater than the build limit.":"Chiều rộng và chiều sâu phải ít nhất 1 khối; chiều cao phải ít nhất 2 khối và không vượt giới hạn xây dựng."},
"src/main/java/baritone/command/defaults/VersionCommand.java": {
"> version - View version information, if present":"> version - Xem thông tin phiên bản nếu có",
"Null version (this is normal in a dev environment)":"Phiên bản không xác định (bình thường trong môi trường phát triển)",
"The version command prints the version of Baritone you're currently running.":"Lệnh version hiển thị phiên bản Baritone bạn đang sử dụng.",
"View the Baritone version":"Xem phiên bản Baritone","You are running Baritone v%s":"Bạn đang sử dụng Baritone phiên bản %s"},
"src/main/java/baritone/command/defaults/WaypointsCommand.java": {
"> wp <c/clear> <tag> - Delete all waypoints with the specified tag.":"> wp <c/clear> <tag> - Xóa tất cả điểm mốc có thẻ được chỉ định",
"> wp <d/delete> <tag/name> - Delete a waypoint by tag or name.":"> wp <d/delete> <tag/name> - Xóa điểm mốc theo thẻ hoặc tên",
"> wp <g/goal> <tag/name> - Set a goal to a waypoint by tag or name.":"> wp <g/goal> <tag/name> - Đặt mục tiêu tại điểm mốc theo thẻ hoặc tên",
"> wp <goto> <tag/name> - Set a goal to a waypoint by tag or name and start pathing.":"> wp <goto> <tag/name> - Đặt mục tiêu tại điểm mốc và bắt đầu di chuyển",
"> wp <i/info/show> <tag/name> - Show info on a waypoint by tag or name.":"> wp <i/info/show> <tag/name> - Xem thông tin điểm mốc theo thẻ hoặc tên",
"> wp <l/list> <tag> - List all waypoints by tag.":"> wp <l/list> <tag> - Liệt kê điểm mốc theo thẻ",
"> wp <restore> <n> - Restore the last n deleted waypoints.":"> wp <restore> <n> - Khôi phục n điểm mốc đã xóa gần nhất",
"> wp <s/save> - Save an unnamed USER waypoint at your current position":"> wp <s/save> - Lưu điểm mốc USER không tên tại vị trí hiện tại",
"> wp <s/save> [tag] [name] [pos] - Save a waypoint with the specified tag, name and position.":"> wp <s/save> [tag] [name] [pos] - Lưu điểm mốc với thẻ, tên và vị trí chỉ định",
"> wp [l/list] - List all waypoints.":"> wp [l/list] - Liệt kê tất cả điểm mốc",
"All waypoints by tag %s:":"Tất cả điểm mốc theo thẻ %s:","All waypoints:":"Tất cả điểm mốc:",
"Cleared %d waypoints, click to restore them":"Đã xóa %d điểm mốc, nhấn để khôi phục",
"Click to delete this waypoint":"Nhấn để xóa điểm mốc này","Click to return to the waypoints list":"Nhấn để quay lại danh sách điểm mốc",
"Click to set goal to this waypoint":"Nhấn để đặt mục tiêu tại điểm mốc này","Click to show a command to recreate this waypoint":"Nhấn để hiển thị lệnh tạo lại điểm mốc này",
"Going to: %s":"Đang đi đến: %s","Manage waypoints":"Quản lý điểm mốc",
"Multiple waypoints were found:":"Tìm thấy nhiều điểm mốc:","No waypoints found":"Không tìm thấy điểm mốc",
"No waypoints found by that tag":"Không tìm thấy điểm mốc có thẻ đó",
"Restored %d waypoints":"Đã khôi phục %d điểm mốc",
"The waypoint command allows you to manage Baritone's waypoints.":"Lệnh waypoint cho phép bạn quản lý các điểm mốc của Baritone.",
"Waypoint added: ":"Đã thêm điểm mốc: ",
"Waypoints can be used to mark positions for later. Waypoints are each given a tag and an optional name.":"Điểm mốc dùng để đánh dấu vị trí để sử dụng sau này. Mỗi điểm mốc có một thẻ và tên tùy chọn."},
"src/api/java/baritone/api/command/exception/CommandInvalidArgumentException.java":{"Error at argument #%s: %s":"Lỗi tại tham số #%s: %s"},
"src/api/java/baritone/api/command/exception/CommandInvalidTypeException.java":{"Expected %s":"Cần kiểu dữ liệu %s","Expected %s, but got %s instead":"Cần kiểu dữ liệu %s nhưng nhận được %s"},
"src/api/java/baritone/api/command/exception/CommandNoParserForTypeException.java":{"Could not find a handler for type %s":"Không tìm thấy bộ xử lý cho kiểu dữ liệu %s"},
"src/api/java/baritone/api/command/exception/CommandNotEnoughArgumentsException.java":{"Not enough arguments (expected at least %d)":"Thiếu tham số (cần ít nhất %d tham số)"},
"src/api/java/baritone/api/command/exception/CommandNotFoundException.java":{"Command not found: %s":"Không tìm thấy lệnh: %s"},
"src/api/java/baritone/api/command/exception/CommandTooManyArgumentsException.java":{"Too many arguments (expected at most %d)":"Quá nhiều tham số (chỉ chấp nhận tối đa %d tham số)"},
"src/api/java/baritone/api/command/helpers/Paginator.java":{"Click to view next page":"Nhấn để xem trang tiếp theo","Click to view previous page":"Nhấn để xem trang trước"}
}
def main():
    count, missing = 0, []
    for rel, mapping in R.items():
        p = ROOT / rel
        if not p.exists():
            missing.append("MISSING FILE " + rel)
            continue
        s = p.read_text(encoding="utf-8")
        for old, new in mapping.items():
            if old in s:
                s = s.replace(old, new)
                count += 1
            else:
                missing.append("NOT FOUND " + rel + ": " + old[:60])
        p.write_text(s, encoding="utf-8")
    hp = ROOT / "src/main/java/baritone/command/defaults/HelpCommand.java"
    s = hp.read_text(encoding="utf-8")
    if "import java.util.Comparator;" not in s:
        s = s.replace("import java.util.Arrays;", "import java.util.Arrays;\nimport java.util.Comparator;")
    anchor = ".getRegistry().descendingStream()"
    if anchor in s:
        s = s.replace(anchor, anchor + ".sorted(Comparator.comparingInt(command -> command.getNames().get(0).equalsIgnoreCase(\"sel\") ? 0 : 1))", 1)
        count += 1
    else:
        missing.append("HelpCommand sel-first sorting anchor missing")
    hp.write_text(s, encoding="utf-8")
    print("Vietnamese string replacements applied:", count)
    print("Unmatched replacements:", len(missing))
    for item in missing:
        print("WARN:", item)
if __name__ == "__main__":
    main()
