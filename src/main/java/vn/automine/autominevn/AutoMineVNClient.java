package vn.automine.autominevn;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Client controls and status display.
 *
 * MiningSession currently plans and tracks progress only. It intentionally
 * does not simulate movement, send repeated attack packets, or bypass server
 * protections. Real block actions will be connected only with explicit
 * in-world confirmation and safety checks.
 */
public final class AutoMineVNClient implements ClientModInitializer {
    private static final AreaSelection AREA = new AreaSelection();
    private static final MiningSession SESSION = new MiningSession();
    private static boolean pickupEnabled = true;
    private static int hudTicker = 0;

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
            if (client.player == null || client.world == null) return;

            while (selectB1.wasPressed()) {
                AREA.setFirst(client.player.getBlockPos());
                client.player.sendMessage(Text.literal("Auto MineVN: Đã chọn B1 tại "
                    + formatPos(AREA.first())), false);
            }

            while (selectB2.wasPressed()) {
                AREA.setSecond(client.player.getBlockPos());
                client.player.sendMessage(Text.literal("Auto MineVN: Đã chọn B2 tại "
                    + formatPos(AREA.second()) + " — " + AREA.blockCount() + " block"), false);
            }

            while (runPause.wasPressed()) {
                if (!AREA.isComplete()) {
                    client.player.sendMessage(Text.literal("Hãy chọn B1 và B2 trước!"), false);
                } else if (SESSION.state() == MiningSession.State.IDLE
                        || SESSION.state() == MiningSession.State.STOPPED
                        || SESSION.state() == MiningSession.State.COMPLETED
                        || SESSION.state() == MiningSession.State.ERROR) {
                    SESSION.start(AREA);
                    client.player.sendMessage(Text.literal("Auto MineVN: " +
                        SESSION.statusMessage() + " — kế hoạch " + SESSION.total() + " block"), false);
                } else {
                    SESSION.togglePause();
                    client.player.sendMessage(Text.literal("Auto MineVN: "
                        + SESSION.statusMessage()), false);
                }
            }

            while (stop.wasPressed()) {
                SESSION.stop();
                client.player.sendMessage(Text.literal("Auto MineVN: Đã dừng"), false);
            }

            while (pickupToggle.wasPressed()) {
                pickupEnabled = !pickupEnabled;
                client.player.sendMessage(Text.literal("Thu nhặt vật phẩm: "
                    + (pickupEnabled ? "BẬT" : "TẮT")), false);
            }

            if (++hudTicker >= 10) {
                hudTicker = 0;
                if (SESSION.state() != MiningSession.State.IDLE) {
                    String target = SESSION.currentTarget() == null
                        ? "--" : formatPos(SESSION.currentTarget());
                    client.player.sendMessage(Text.literal(
                        "Auto MineVN | " + SESSION.progressPercent() + "% | "
                        + SESSION.completed() + "/" + SESSION.total()
                        + " | Đích: " + target + " | " + SESSION.statusMessage()
                    ), true);
                }
            }
        });
    }

    private static String formatPos(net.minecraft.util.math.BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}
