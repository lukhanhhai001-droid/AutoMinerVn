package vn.automine.autominevn;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Starter controls only. Actual movement, block actions, inventory and hazard
 * handling are future milestones and are not implemented in this prototype.
 */
public final class AutoMineVNClient implements ClientModInitializer {
    private static final AreaSelection AREA = new AreaSelection();
    private static boolean running = false;
    private static boolean pickupEnabled = true;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category =
            KeyBinding.Category.create(Identifier.of("autominevn", "controls"));

        KeyBinding selectB1 = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.autominevn.select_b1", GLFW.GLFW_KEY_G, category));
        KeyBinding selectB2 = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.autominevn.select_b2", GLFW.GLFW_KEY_H, category));
        KeyBinding runPause = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.autominevn.run_pause", GLFW.GLFW_KEY_J, category));
        KeyBinding stop = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.autominevn.stop", GLFW.GLFW_KEY_K, category));
        KeyBinding pickupToggle = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.autominevn.pickup_toggle", GLFW.GLFW_KEY_P, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            while (selectB1.wasPressed()) {
                AREA.setFirst(client.player.getBlockPos());
                client.player.sendMessage(Text.literal("Auto MineVN: Đã chọn B1"), false);
            }
            while (selectB2.wasPressed()) {
                AREA.setSecond(client.player.getBlockPos());
                client.player.sendMessage(Text.literal(
                    "Auto MineVN: Đã chọn B2 — " + AREA.blockCount() + " block"), false);
            }
            while (runPause.wasPressed()) {
                if (!AREA.isComplete()) {
                    client.player.sendMessage(Text.literal("Hãy chọn B1 và B2 trước!"), false);
                } else {
                    running = !running;
                    client.player.sendMessage(Text.literal(running
                        ? "Trạng thái chạy thử bật (chưa tự đào)"
                        : "Auto MineVN: Tạm dừng"), false);
                }
            }
            while (stop.wasPressed()) {
                running = false;
                client.player.sendMessage(Text.literal("Auto MineVN: Đã dừng"), false);
            }
            while (pickupToggle.wasPressed()) {
                pickupEnabled = !pickupEnabled;
                client.player.sendMessage(Text.literal("Thu nhặt vật phẩm: "
                    + (pickupEnabled ? "BẬT" : "TẮT")), false);
            }
        });
    }
}
