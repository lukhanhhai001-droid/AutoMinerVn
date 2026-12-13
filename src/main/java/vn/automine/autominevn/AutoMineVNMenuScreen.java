package vn.automine.autominevn;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** In-game controls opened from the Mod Menu configuration entry. */
public final class AutoMineVNMenuScreen extends Screen {
    private final Screen parent;
    private final Runnable selectB1;
    private final Runnable selectB2;
    private final Runnable runPause;
    private final Runnable stop;
    private final Runnable pickup;

    public AutoMineVNMenuScreen(Screen parent, Runnable selectB1, Runnable selectB2,
                                Runnable runPause, Runnable stop, Runnable pickup) {
        super(Text.literal("Auto MineVN"));
        this.parent = parent;
        this.selectB1 = selectB1;
        this.selectB2 = selectB2;
        this.runPause = runPause;
        this.stop = stop;
        this.pickup = pickup;
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int top = this.height / 2 - 88;
        int width = Math.min(220, this.width - 24);
        int x = center - width / 2;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Chọn góc B1"), b -> { selectB1.run(); this.close(); })
            .dimensions(x, top, width, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Chọn góc B2"), b -> { selectB2.run(); this.close(); })
            .dimensions(x, top + 25, width, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Chạy / Tạm dừng"), b -> { runPause.run(); this.close(); })
            .dimensions(x, top + 50, width, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Dừng"), b -> { stop.run(); this.close(); })
            .dimensions(x, top + 75, width, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Bật / Tắt nhặt đồ"), b -> { pickup.run(); this.close(); })
            .dimensions(x, top + 100, width, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Cài đặt"), b -> {
            if (this.client != null) this.client.setScreen(new AutoMineVNSettingsScreen(this));
        }).dimensions(x, top + 125, width, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Quay lại"), b -> this.close())
            .dimensions(x, top + 150, width, 20).build());
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(this.parent);
    }

    @Override
    public void render(net.minecraft.client.gui.DrawContext context, int mouseX,
                       int mouseY, float delta) {
        // Draw a plain dim overlay; avoid the per-frame blur pipeline.
        context.fill(0, 0, this.width, this.height, 0x99000000);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
            this.width / 2, this.height / 2 - 100, 0x55FFFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() { return false; }
}
