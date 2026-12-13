package vn.automine.autominevn;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** In-game settings with visible labels and persistent values. */
public final class AutoMineVNSettingsScreen extends Screen {
    private final Screen parent;

    public AutoMineVNSettingsScreen(Screen parent) {
        super(Text.literal("Auto MineVN - Cài đặt"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int rowWidth = Math.min(300, this.width - 20);
        int left = center - rowWidth / 2;
        int y = this.height / 2 - 76;

        addSettingRow(left, y, rowWidth, "Thời gian vẽ lại lộ trình",
            AutoMineVNConfig.routeReplanSeconds + " giây",
            () -> AutoMineVNConfig.changeRouteReplanSeconds(-5),
            () -> AutoMineVNConfig.changeRouteReplanSeconds(5));
        addSettingRow(left, y + 42, rowWidth, "Khoảng cách đứng để đào",
            AutoMineVNConfig.miningDistance + " block",
            () -> AutoMineVNConfig.changeMiningDistance(-1),
            () -> AutoMineVNConfig.changeMiningDistance(1));
        addSettingRow(left, y + 84, rowWidth, "Tầm đào tối đa",
            AutoMineVNConfig.maxMiningReach + " block",
            () -> AutoMineVNConfig.changeMiningReach(-1),
            () -> AutoMineVNConfig.changeMiningReach(1));

        this.addDrawableChild(ButtonWidget.builder(
            Text.literal("Kiểu xuống tầng: " + AutoMineVNConfig.descentModeLabel()),
            b -> {
                AutoMineVNConfig.toggleDescentMode();
                this.clearAndInit();
            }).dimensions(left, y + 126, rowWidth, 22).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Quay lại"), b -> this.close())
            .dimensions(left, y + 158, rowWidth, 20).build());
    }

    private void addSettingRow(int left, int y, int rowWidth, String label, String value,
                               Runnable decrease, Runnable increase) {
        int sideWidth = 30;
        int gap = 4;
        int valueWidth = rowWidth - sideWidth * 2 - gap * 2;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
            decrease.run();
            this.clearAndInit();
        }).dimensions(left, y, sideWidth, 22).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal(label + ": " + value), b -> {})
            .dimensions(left + sideWidth + gap, y, valueWidth, 22).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            increase.run();
            this.clearAndInit();
        }).dimensions(left + sideWidth * 2 + gap * 2 + valueWidth, y, sideWidth, 22).build());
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
            this.width / 2, this.height / 2 - 112, 0x55FFFF);
        context.drawCenteredTextWithShadow(this.textRenderer,
            Text.literal("Chọn - / + để điều chỉnh; bấm kiểu xuống tầng để đổi chế độ."),
            this.width / 2, this.height / 2 + 96, 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() { return false; }
}
