package vn.automine.autominevn;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** All user-adjustable AutoMineVN options in one persistent settings screen. */
public final class AutoMineVNSettingsScreen extends Screen {
    private final Screen parent;

    public AutoMineVNSettingsScreen(Screen parent) {
        super(Text.literal("Auto MineVN - Cài đặt"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int rowWidth = Math.min(330, this.width - 20);
        int left = center - rowWidth / 2;
        int y = Math.max(24, this.height / 2 - 108);
        int gap = 25;

        addSettingRow(left, y, rowWidth, "Thời gian vẽ lại lộ trình",
            AutoMineVNConfig.routeReplanSeconds + " giây",
            () -> AutoMineVNConfig.changeRouteReplanSeconds(-5),
            () -> AutoMineVNConfig.changeRouteReplanSeconds(5));
        addSettingRow(left, y + gap, rowWidth, "Tầm đào tối đa",
            AutoMineVNConfig.maxMiningReach + " block",
            () -> AutoMineVNConfig.changeMiningReach(-1),
            () -> AutoMineVNConfig.changeMiningReach(1));
        addSettingRow(left, y + gap * 2, rowWidth, "Số block cản được đào",
            Integer.toString(AutoMineVNConfig.maxRouteObstructionBlocks),
            () -> AutoMineVNConfig.changeMaxRouteObstructionBlocks(-1),
            () -> AutoMineVNConfig.changeMaxRouteObstructionBlocks(1));
        addSettingRow(left, y + gap * 3, rowWidth, "Tầm tìm block cản",
            AutoMineVNConfig.maxObstructionDistance + " block",
            () -> AutoMineVNConfig.changeMaxObstructionDistance(-1),
            () -> AutoMineVNConfig.changeMaxObstructionDistance(1));

        addToggleRow(left, y + gap * 4, rowWidth, "Tự đào block che mục tiêu",
            AutoMineVNConfig.clearRouteObstructions,
            AutoMineVNConfig::toggleRouteObstructionClearing);
        addToggleRow(left, y + gap * 5, rowWidth, "Tự nhặt vật phẩm",
            AutoMineVNConfig.pickupEnabled,
            AutoMineVNConfig::togglePickupEnabled);

        this.addDrawableChild(ButtonWidget.builder(
            Text.literal("Khoảng cách đứng đào: 1 block (cố định)"), b -> {})
            .dimensions(left, y + gap * 6, rowWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Quay lại"), b -> this.close())
            .dimensions(left, y + gap * 7, rowWidth, 20).build());
    }

    private void addSettingRow(int left, int y, int rowWidth, String label, String value,
                               Runnable decrease, Runnable increase) {
        int sideWidth = 28;
        int gap = 4;
        int valueWidth = rowWidth - sideWidth * 2 - gap * 2;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
            decrease.run();
            this.clearAndInit();
        }).dimensions(left, y, sideWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal(label + ": " + value), b -> {})
            .dimensions(left + sideWidth + gap, y, valueWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            increase.run();
            this.clearAndInit();
        }).dimensions(left + sideWidth * 2 + gap * 2 + valueWidth, y, sideWidth, 20).build());
    }

    private void addToggleRow(int left, int y, int rowWidth, String label,
                              boolean enabled, Runnable toggle) {
        this.addDrawableChild(ButtonWidget.builder(
            Text.literal(label + ": " + (enabled ? "BẬT" : "TẮT")), b -> {
                toggle.run();
                this.clearAndInit();
            }).dimensions(left, y, rowWidth, 20).build());
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(this.parent);
    }

    @Override
    public void render(net.minecraft.client.gui.DrawContext context, int mouseX,
                       int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0x99000000);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
            this.width / 2, Math.max(8, this.height / 2 - 124), 0x55FFFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() { return false; }
}
