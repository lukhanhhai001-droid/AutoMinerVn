package vn.automine.autominevn;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** In-game settings for route timing and safe mining distances. */
public final class AutoMineVNSettingsScreen extends Screen {
    private final Screen parent;

    public AutoMineVNSettingsScreen(Screen parent) {
        super(Text.literal("Auto MineVN - Cài đặt"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int width = Math.min(190, this.width - 24);
        int x = center - width / 2;

        addSettingButtons(center, this.height / 2 - 44,
            () -> AutoMineVNConfig.changeRouteReplanSeconds(-5),
            () -> AutoMineVNConfig.changeRouteReplanSeconds(5));
        addSettingButtons(center, this.height / 2 + 1,
            () -> AutoMineVNConfig.changeMiningDistance(-1),
            () -> AutoMineVNConfig.changeMiningDistance(1));
        addSettingButtons(center, this.height / 2 + 46,
            () -> AutoMineVNConfig.changeMiningReach(-1),
            () -> AutoMineVNConfig.changeMiningReach(1));

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Quay lại"), b -> this.close())
            .dimensions(x, this.height / 2 + 82, width, 20).build());
    }

    private void addSettingButtons(int center, int y, Runnable decrease, Runnable increase) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
            decrease.run();
            this.clearAndInit();
        }).dimensions(center - 75, y, 32, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            increase.run();
            this.clearAndInit();
        }).dimensions(center + 43, y, 32, 20).build());
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(this.parent);
    }

    @Override
    public void render(net.minecraft.client.gui.DrawContext context, int mouseX,
                       int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0x99000000);
        int center = this.width / 2;
        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
            center, this.height / 2 - 94, 0x55FFFF);

        int routeY = this.height / 2 - 62;
        int distanceY = this.height / 2 - 17;
        int reachY = this.height / 2 + 28;
        context.drawCenteredTextWithShadow(this.textRenderer,
            Text.literal("Thời gian vẽ lại lộ trình: " + AutoMineVNConfig.routeReplanSeconds + " giây"),
            center, routeY, 0xFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer,
            Text.literal("Khoảng cách đứng để đào: " + AutoMineVNConfig.miningDistance + " ô"),
            center, distanceY, 0xFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer,
            Text.literal("Tầm đào tối đa: " + AutoMineVNConfig.maxMiningReach + " ô"),
            center, reachY, 0xFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer,
            Text.literal("Không vượt tầm tương tác vanilla / máy chủ"),
            center, this.height / 2 + 68, 0xAAAAAA);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() { return false; }
}
