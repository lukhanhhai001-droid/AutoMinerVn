package vn.automine.autominevn;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.DrawContext;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItem;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Box;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Area selection, session controls, guarded single-block mining and validated
 * waypoint movement between layers. Uses ordinary game inputs and never extends
 * reach or bypasses server protections.
 */
public final class AutoMineVNClient implements ClientModInitializer {
    private static final AreaSelection AREA = new AreaSelection();
    private static final MiningSession SESSION = new MiningSession();
    private static int hudTicker;
    private static int waitForServerTicks;
    // 100 client ticks without mining progress = five seconds.
    private static int targetNoProgressTicks;
    private static BlockPos noProgressTarget;
    private static int failureCooldownTicks;
    private static BlockPos pendingPickupPos;
    private static int pickupWaitTicks;
    private static final int PICKUP_WAIT_LIMIT_TICKS = 200;
    private static boolean startedBreaking;
    // Re-align the camera to a stalled target every five seconds if the vanilla ray misses.
    private static BlockPos aimRetryTarget;
    private static int aimRetryTicks;
    private static final MiningMovementController MOVEMENT = new MiningMovementController();
    private static BlockPos breakingPos;
    // Temporary in-area block that physically occludes the current serpentine target.
    private static BlockPos occlusionTarget;
    private static BlockPos occlusionPlanTarget;
    private static int obstructionBlocksCleared;
    // If a support block cannot be mined, fall back to walking down for this position.
    private static BlockPos skippedDescentSupport;
    // Newly placed blocks inside the selected cuboid are queued ahead of the normal plan.
    private static final ArrayDeque<BlockPos> newBlockTargets = new ArrayDeque<>();
    private static final Set<BlockPos> queuedNewBlocks = new HashSet<>();
    // Incremental scan of a newly populated priority layer; bounded per tick to avoid freezes.
    private static int priorityLayerY = Integer.MIN_VALUE;
    private static long priorityLayerScanIndex;
    private static boolean priorityLayerScanning;
    private static final int PRIORITY_SCAN_BUDGET_PER_TICK = 36864;
    private static boolean pendingPickupAdvancesSession;
    private record PickupTask(BlockPos pos, boolean advancesSession) {
        private PickupTask { pos = pos.toImmutable(); }
    }
    private static final ArrayDeque<PickupTask> deferredPickupTasks = new ArrayDeque<>();
    private static final int SERVER_CONFIRM_TIMEOUT_TICKS = 60;

    // Random, layer-by-layer mining state. Only coordinates inside AREA are ever selected.
    private static final Random RANDOM = new Random();
    private static final ArrayList<BlockPos> layerTargets = new ArrayList<>();
    private static final ArrayList<BlockPos> descentTargets = new ArrayList<>();
    private static final Set<BlockPos> completedCells = new HashSet<>();
    private static int activeLayerY;
    private static long layerScanIndex;
    private static boolean layerScanComplete;
    private static boolean descendingLayer;
    private static BlockPos descentCenter;
    // Wait for the player to settle after clearing a layer before scanning below.
    private static boolean layerTransitionPending;
    private static int pendingLayerY;
    private static int layerTransitionTicks;
    // A validated standing tile and visible side block used to walk to a safe 3×3 shaft location.
    private record DescentApproach(BlockPos target, BlockPos stand) {}
    private static DescentApproach descentApproach;


    @Override
    public void onInitializeClient() {
        AutoMineVNConfig.load();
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

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.world == null) return;

            int x = 8;
            int y = 8;
            drawContext.drawTextWithShadow(client.textRenderer,
                Text.literal("AUTO MINEVN"), x, y, 0x55FFFF);
            y += 12;
            drawContext.drawTextWithShadow(client.textRenderer,
                Text.literal("B1: " + (AREA.first() == null ? "Chưa chọn" : formatPos(AREA.first()))),
                x, y, 0xFFFFFF);
            y += 11;
            drawContext.drawTextWithShadow(client.textRenderer,
                Text.literal("B2: " + (AREA.second() == null ? "Chưa chọn" : formatPos(AREA.second()))),
                x, y, 0xFFFFFF);
            y += 11;
            drawContext.drawTextWithShadow(client.textRenderer,
                Text.literal("Nhặt vật phẩm: " + (AutoMineVNConfig.pickupEnabled ? "BẬT" : "TẮT")),
                x, y, AutoMineVNConfig.pickupEnabled ? 0x55FF55 : 0xFFAA55);
            y += 11;
            String state = SESSION.statusMessage();
            drawContext.drawTextWithShadow(client.textRenderer,
                Text.literal("Trạng thái: " + state), x, y, 0xFFFFFF);
            y += 11;
            drawContext.drawTextWithShadow(client.textRenderer,
                Text.literal("Tiến độ: " + SESSION.progressPercent() + "%  ("
                    + SESSION.completed() + "/" + SESSION.total() + ")"),
                x, y, 0xFFFFFF);
            y += 11;
            BlockPos target = getActiveTarget(client);
            String layerText = target == null ? "--" : Integer.toString(target.getY());
            String blockText = SESSION.total() <= 0 ? "0/0"
                : (Math.min(SESSION.completed() + 1, SESSION.total()) + "/" + SESSION.total());
            drawContext.drawTextWithShadow(client.textRenderer,
                Text.literal("Lớp hiện tại: " + layerText + "  Block: " + blockText),
                x, y, 0xFFFFAA);
            y += 11;
            drawContext.drawTextWithShadow(client.textRenderer,
                Text.literal("Đích: " + (target == null ? "--" : formatPos(target))),
                x, y, 0xDDDDDD);
            y += 11;
            drawContext.drawTextWithShadow(client.textRenderer,
                Text.literal("J: Chạy/Tạm dừng thủ công   K: Dừng   P: Nhặt"),
                x, y, 0xAAAAAA);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;
            while (selectB1.wasPressed()) {
                resetBreaking(client);
                clearPendingPickup();
                if (SESSION.state() == MiningSession.State.RUNNING
                        || SESSION.state() == MiningSession.State.PAUSED) SESSION.stop();
                AREA.setFirst(client.player.getBlockPos());
                client.player.sendMessage(Text.literal("Auto MineVN: Đã chọn B1 tại "
                    + formatPos(AREA.first())), false);
            }
            while (selectB2.wasPressed()) {
                resetBreaking(client);
                clearPendingPickup();
                if (SESSION.state() == MiningSession.State.RUNNING
                        || SESSION.state() == MiningSession.State.PAUSED) SESSION.stop();
                AREA.setSecond(client.player.getBlockPos());
                long selectedBlocks = AREA.blockCount();
                String limitNotice = selectedBlocks > AreaSelection.MAX_BLOCKS
                    ? " — VƯỢT GIỚI HẠN 1.000.000 BLOCK, hãy chọn vùng nhỏ hơn" : "";
                client.player.sendMessage(Text.literal("Auto MineVN: Đã chọn B2 tại "
                    + formatPos(AREA.second()) + " — " + selectedBlocks + " block" + limitNotice), false);
            }
            while (runPause.wasPressed()) {
                if (!AREA.isComplete()) {
                    client.player.sendMessage(Text.literal("Hãy chọn B1 và B2 trước!"), false);
                } else if (SESSION.state() == MiningSession.State.IDLE
                        || SESSION.state() == MiningSession.State.STOPPED
                        || SESSION.state() == MiningSession.State.COMPLETED
                        || SESSION.state() == MiningSession.State.ERROR) {
                    resetBreaking(client);
                    clearPendingPickup();
                    failureCooldownTicks = 0;
                    SESSION.start(AREA);
                    resetRandomMining(client);
                    client.player.sendMessage(Text.literal("Auto MineVN: "
                        + SESSION.statusMessage() + " — đào ngẫu nhiên trong vùng " + SESSION.total() + " block"), false);
                } else {
                    SESSION.togglePause();
                    if (SESSION.state() != MiningSession.State.RUNNING) resetBreaking(client);
                    client.player.sendMessage(Text.literal("Auto MineVN: "
                        + SESSION.statusMessage()), false);
                }
            }
            while (stop.wasPressed()) {
                resetBreaking(client);
                clearPendingPickup();
                SESSION.stop();
                client.player.sendMessage(Text.literal("Auto MineVN: Đã dừng"), false);
            }
            while (pickupToggle.wasPressed()) {
                AutoMineVNConfig.togglePickupEnabled();
                if (!AutoMineVNConfig.pickupEnabled && pendingPickupPos != null) finishPendingPickup(client);
                client.player.sendMessage(Text.literal("Thu nhặt vật phẩm: "
                    + (AutoMineVNConfig.pickupEnabled ? "BẬT" : "TẮT")), false);
            }

            if (failureCooldownTicks > 0) failureCooldownTicks--;
            if (SESSION.state() == MiningSession.State.RUNNING) {
                // Newly placed blocks take priority even while the previous
                // target's drops are being collected. Resume that pickup wait
                // after the priority queue has been cleared.
                tickMining(client);
            }
            if (++hudTicker >= 10) {
                hudTicker = 0;
                if (SESSION.state() != MiningSession.State.IDLE) {
                    BlockPos activeTarget = getActiveTarget(client);
                    String target = activeTarget == null ? "--" : formatPos(activeTarget);
                    client.player.sendMessage(Text.literal("Auto MineVN | "
                        + SESSION.progressPercent() + "% | " + SESSION.completed() + "/"
                        + SESSION.total() + " | Đích: " + target + " | "
                        + SESSION.statusMessage()), true);
                }
            }
        });
    }

    public static net.minecraft.client.gui.screen.Screen createConfigScreen(net.minecraft.client.gui.screen.Screen parent) {
        MinecraftClient client = MinecraftClient.getInstance();
        return new AutoMineVNMenuScreen(parent,
            () -> selectCorner(client, true),
            () -> selectCorner(client, false),
            () -> toggleMining(client),
            () -> stopMining(client),
            () -> togglePickup(client)
        );
    }

    private static void selectCorner(MinecraftClient client, boolean first) {
        if (client.player == null) return;
        resetBreaking(client);
        clearPendingPickup();
        if (SESSION.state() == MiningSession.State.RUNNING || SESSION.state() == MiningSession.State.PAUSED) SESSION.stop();
        if (first) AREA.setFirst(client.player.getBlockPos()); else AREA.setSecond(client.player.getBlockPos());
        client.player.sendMessage(Text.literal("Auto MineVN: Đã chọn " + (first ? "B1" : "B2")
            + " tại " + formatPos(first ? AREA.first() : AREA.second())), false);
    }

    private static void toggleMining(MinecraftClient client) {
        if (client.player == null) return;
        if (!AREA.isComplete()) {
            client.player.sendMessage(Text.literal("Hãy chọn B1 và B2 trước!"), false);
        } else if (SESSION.state() == MiningSession.State.IDLE
                || SESSION.state() == MiningSession.State.STOPPED
                || SESSION.state() == MiningSession.State.COMPLETED
                || SESSION.state() == MiningSession.State.ERROR) {
            resetBreaking(client);
            clearPendingPickup();
            failureCooldownTicks = 0;
            SESSION.start(AREA);
            resetRandomMining(client);
        } else {
            SESSION.togglePause();
            if (SESSION.state() != MiningSession.State.RUNNING) resetBreaking(client);
        }
    }

    private static void stopMining(MinecraftClient client) {
        resetBreaking(client);
        clearPendingPickup();
        SESSION.stop();
    }

    private static void togglePickup(MinecraftClient client) {
        AutoMineVNConfig.togglePickupEnabled();
        if (!AutoMineVNConfig.pickupEnabled && pendingPickupPos != null) finishPendingPickup(client);
        if (client.player != null) client.player.sendMessage(Text.literal("Thu nhặt: "
            + (AutoMineVNConfig.pickupEnabled ? "BẬT" : "TẮT")), false);
    }

    /** Called by the client-world mixin after an air cell becomes a real block. */
    public static void onBlockAppeared(BlockPos pos) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (pos == null || client.world == null || SESSION.state() != MiningSession.State.RUNNING
                || !AREA.contains(pos) || client.world.getBlockState(pos).isAir()) return;

        // A new block above the current layer immediately pre-empts lower work.
        // A block on the current layer causes a fresh scan of that whole layer.
        if (pos.getY() < activeLayerY) {
            if (!layerTransitionPending || pos.getY() < pendingLayerY) return;
            activeLayerY = pendingLayerY;
        }
        layerTransitionPending = false;
        layerTransitionTicks = 0;
        if (completedCells.remove(pos.toImmutable())) {
            SESSION.reopenOneCompletedCell();
        }
        activeLayerY = Math.max(activeLayerY, pos.getY());
        layerTargets.clear();
        layerScanIndex = 0L;
        layerScanComplete = false;
        SESSION.setCurrentTarget(null);
        newBlockTargets.clear();
        queuedNewBlocks.clear();
        resetBreaking(client);
        MOVEMENT.clear();
    }

    /**
     * Called only after the client world confirms a non-air block became air.
     * Advance the matching route target immediately; drop pickup is independent
     * and must never hold the mining route at the completed cell.
     */
    public static void onBlockRemoved(BlockPos pos) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (pos == null || client.world == null
                || SESSION.state() != MiningSession.State.RUNNING
                || !client.world.getBlockState(pos).isAir()) return;

        if (pos.equals(occlusionTarget)) {
            completeOcclusionBlock(client, pos);
            return;
        }
        if (queuedNewBlocks.contains(pos)) {
            finishNewBlockTarget(pos);
            resetBreaking(client);
            beginPickupWait(pos, false);
            return;
        }
        if (descendingLayer && descentTargets.contains(pos)) {
            removeDescentTarget(pos);
            resetBreaking(client);
            completeCell(pos);
            SESSION.markCurrentMined();
            SESSION.setCurrentTarget(null);
            beginPickupWait(pos, false);
            return;
        }
        if (pos.equals(SESSION.currentTarget())) {
            if (descendingLayer) removeDescentTarget(pos);
            resetBreaking(client);
            completeCell(pos);
            SESSION.markCurrentMined();
            SESSION.setCurrentTarget(null);
            beginPickupWait(pos, false);
        }
    }

    /** Scans a newly populated layer in small batches, highest Y first. */
    private static void scanPriorityLayer(MinecraftClient client) {
        if (!priorityLayerScanning || client.world == null || !AREA.isComplete()) return;
        long width = (long) AREA.maxX() - AREA.minX() + 1L;
        long depth = (long) AREA.maxZ() - AREA.minZ() + 1L;
        long total = width * depth;
        int scanned = 0;
        while (priorityLayerScanIndex < total && scanned < PRIORITY_SCAN_BUDGET_PER_TICK) {
            long row = priorityLayerScanIndex / width;
            long offset = priorityLayerScanIndex % width;
            int z = (int) (AREA.minZ() + row);
            int x = (int) ((row & 1L) == 0L
                ? AREA.minX() + offset : AREA.maxX() - offset);
            BlockPos candidate = new BlockPos(x, priorityLayerY, z);
            if (!client.world.getBlockState(candidate).isAir()
                    && queuedNewBlocks.add(candidate)) {
                newBlockTargets.addLast(candidate);
            }
            priorityLayerScanIndex++;
            scanned++;
        }
        if (priorityLayerScanIndex >= total) priorityLayerScanning = false;
    }

    private static void discardInactiveNewTargets(MinecraftClient client) {
        while (!newBlockTargets.isEmpty()) {
            BlockPos first = newBlockTargets.peekFirst();
            if (first != null && AREA.contains(first) && !client.world.getBlockState(first).isAir()) break;
            newBlockTargets.removeFirst();
            if (first != null) queuedNewBlocks.remove(first);
        }
    }

    private static void finishNewBlockTarget(BlockPos pos) {
        if (pos == null) return;
        if (pos.equals(newBlockTargets.peekFirst())) newBlockTargets.removeFirst();
        else newBlockTargets.remove(pos);
        queuedNewBlocks.remove(pos);
    }

    private static void tickMining(MinecraftClient client) {
        if (client.interactionManager == null || failureCooldownTicks > 0) return;

        discardInactiveNewTargets(client);
        BlockPos target = newBlockTargets.peekFirst();
        boolean miningNewBlock = target != null;
        boolean miningDescentBlock = false;

        if (!miningNewBlock) {
            if (layerTransitionPending && !tickLayerTransition(client)) return;
            target = SESSION.currentTarget();
            if (target == null) {
                if (!layerScanComplete) {
                    scanCurrentLayer(client);
                    if (!layerScanComplete) return;
                }
                if (descendingLayer) {
                    if (!descentTargets.isEmpty()) {
                        target = descentTargets.get(0);
                        SESSION.setCurrentTarget(target);
                    } else {
                        beginLayerTransition(client);
                        return;
                    }
                } else if (!layerTargets.isEmpty()) {
                    target = chooseNearestTarget(client);
                    SESSION.setCurrentTarget(target);
                } else if (activeLayerY > AREA.minY()) {
                    // First settle onto the next layer; the transition handler then creates the 3×3 shaft.
                    beginLayerTransition(client);
                    return;
                } else {
                    SESSION.finishIfComplete();
                    return;
                }
            } else {
                miningDescentBlock = descendingLayer && descentTargets.contains(target);
            }
        }

        if (target == null || !AREA.contains(target)) {
            resetBreaking(client);
            registerFailure("Mục tiêu không nằm trong vùng đã chọn", !miningNewBlock);
            return;
        }

        if (occlusionPlanTarget != null && !occlusionPlanTarget.equals(target)) {
            occlusionTarget = null;
            occlusionPlanTarget = null;
            obstructionBlocksCleared = 0;
            resetBreaking(client);
        }
        if (occlusionTarget != null && (!AREA.contains(occlusionTarget)
                || client.world.getBlockState(occlusionTarget).isAir())) {
            completeOcclusionBlock(client, occlusionTarget);
        }
        if (AutoMineVNConfig.clearRouteObstructions && occlusionTarget == null
                && !miningNewBlock && !miningDescentBlock
                && obstructionBlocksCleared < AutoMineVNConfig.maxRouteObstructionBlocks) {
            queuePathObstruction(client, target);
        }
        if (occlusionTarget != null) {
            target = occlusionTarget;
            miningNewBlock = true;
            miningDescentBlock = false;
        }

        BlockState state = client.world.getBlockState(target);
        if (state.isAir()) {
            resetBreaking(client);
            if (occlusionTarget != null && target.equals(occlusionTarget)) {
                completeOcclusionBlock(client, target);
            } else if (miningNewBlock) {
                finishNewBlockTarget(target);
            } else {
                if (miningDescentBlock) removeDescentTarget(target);
                completeCell(target);
                SESSION.markCurrentMined();
                SESSION.setCurrentTarget(null);
            }
            beginPickupWait(target, false);
            return;
        }

        String hazard = MiningSafetyScanner.inspectTarget(client.world, target);
        if (hazard != null) {
            resetBreaking(client);
            if (miningNewBlock) {
                finishNewBlockTarget(target);
                client.player.sendMessage(Text.literal("Auto MineVN: Bỏ qua block mới không an toàn: " + hazard), true);
                return;
            }
            registerFailure("Tạm thời bỏ qua mục tiêu nguy hiểm: " + hazard, true);
            return;
        }

        if (MiningSafetyScanner.hasMissingGround(
                client.world, client.player.getBlockPos(), client.player.isOnGround(),
                client.player.getY())) {
            resetBreaking(client);
            registerFailure("Vị trí đứng chưa an toàn; không tự đặt block", !miningNewBlock);
            return;
        }
        if (!ensureSuitableTool(client, state)) {
            resetBreaking(client);
            if (tickNoProgress(target)) deferStalledTarget(client, target, miningNewBlock);
            return;
        }

        BlockPos feet = client.player.getBlockPos();
        // Partial blocks (plants, snow layers, etc.) may share the player's
        // feet/head cell. Let the normal approach planner find a safe side tile
        // instead of silently discarding those valid targets.

        double reach = AutoMineVNConfig.effectiveReach(client.player.getBlockInteractionRange());
        BlockHitResult blockHit = null;

        boolean atApproach = MiningApproachPlanner.isApproachPosition(
            client.world, client.player, feet, target, client.player.getEyePos(), reach);
        if (!atApproach) {
            MiningMovementController.Result movement = MOVEMENT.tick(client, AREA, target);
            if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                    || movement == MiningMovementController.Result.BLOCKED
                    || movement == MiningMovementController.Result.STUCK) {
                MOVEMENT.stop(client);
                registerFailure(movement == MiningMovementController.Result.STUCK
                        ? "Đứng yên " + AutoMineVNConfig.routeReplanSeconds + " giây; đang tính lại đường"
                        : "Không tìm được ô đứng hợp lệ gần block mục tiêu", !miningNewBlock);
            }
            return;
        }

        MOVEMENT.stop(client);
        MOVEMENT.clear();
        // Aim at the actual outline of the block, not its cube center. This
        // supports thin/partial blocks such as snow layers, grass, flowers,
        // carpets, rails and other non-full-cube shapes.
        Vec3d aimPoint = findVisibleAimPoint(client, target);
        if (aimPoint != null) {
            aimAt(client, aimPoint);
            HitResult hit = client.player.raycast(reach, 1.0F, false);
            if (hit instanceof BlockHitResult block && block.getBlockPos().equals(target)) {
                blockHit = block;
            }
        } else {
            queuePathObstruction(client, target);
            resetBreaking(client);
            if (occlusionTarget == null) {
                registerFailure("Chưa nhìn thấy bề mặt block mục tiêu", !miningNewBlock);
            }
            return;
        }

        if (blockHit == null) {
            resetBreaking(client);
            if (tickNoProgress(target)) deferStalledTarget(client, target, miningNewBlock);
            return;
        }

        MOVEMENT.stop(client);
        Direction side = blockHit.getSide();
        if (!target.equals(breakingPos)) {
            resetBreaking(client);
            breakingPos = target.toImmutable();
            startedBreaking = client.interactionManager.attackBlock(target, side);
            waitForServerTicks = 0;
            if (!startedBreaking) {
                if (tickNoProgress(target)) deferStalledTarget(client, target, miningNewBlock);
                resetBreaking(client);
            }
            return;
        }

        if (startedBreaking) {
            client.interactionManager.updateBlockBreakingProgress(target, side);
            waitForServerTicks++;
            noProgressTarget = target.toImmutable();
            if (client.world.getBlockState(target).isAir()) {
                resetBreaking(client);
                if (occlusionTarget != null && target.equals(occlusionTarget)) {
                    completeOcclusionBlock(client, target);
                    return;
                }
                if (miningNewBlock) {
                    finishNewBlockTarget(target);
                } else {
                    if (miningDescentBlock) removeDescentTarget(target);
                    completeCell(target);
                    SESSION.markCurrentMined();
                    SESSION.setCurrentTarget(null);
                }
                beginPickupWait(target, false);
            } else if (waitForServerTicks >= 100) {
                deferStalledTarget(client, target, miningNewBlock);
            }
        }
    }

    /** Scan one horizontal layer in bounded batches; empty cells count toward progress. */
    private static void scanCurrentLayer(MinecraftClient client) {
        long width = (long) AREA.maxX() - AREA.minX() + 1L;
        long depth = (long) AREA.maxZ() - AREA.minZ() + 1L;
        long cells = width * depth;
        int scanned = 0;
        while (layerScanIndex < cells && scanned < PRIORITY_SCAN_BUDGET_PER_TICK) {
            long row = layerScanIndex / width;
            long offset = layerScanIndex % width;
            int z = (int)(AREA.minZ() + row);
            // Serpentine traversal: alternate the X direction on every Z row.
            // This avoids returning to the same side of the region after each row.
            int x = (int)((row & 1L) == 0L
                ? AREA.minX() + offset : AREA.maxX() - offset);
            BlockPos pos = new BlockPos(x, activeLayerY, z);
            BlockState state = client.world.getBlockState(pos);
            if (!completedCells.contains(pos) && !state.isAir()) {
                // Vanilla-unbreakable blocks (for example bedrock/barrier)
                // cannot be mined by a client mod; count them as non-actionable.
                if (state.getHardness(client.world, pos) < 0.0F) {
                    if (completedCells.add(pos)) SESSION.markCurrentMined();
                } else {
                    layerTargets.add(pos.toImmutable());
                }
            } else if (completedCells.add(pos)) {
                SESSION.markCurrentMined();
            }
            layerScanIndex++;
            scanned++;
        }
        if (layerScanIndex >= cells) {
            layerScanComplete = true;
        }
    }

    /**
     * Consume targets in the serpentine order established by scanCurrentLayer.
     * Alternating row direction reduces long return walks while the movement
     * controller still plans a safe route to the exact visible side of each block.
     * Targets deferred after a failed approach are appended to the tail.
     */
    private static BlockPos chooseNearestTarget(MinecraftClient client) {
        return layerTargets.isEmpty() ? null : layerTargets.remove(0);
    }

    /**
     * Find the nearest safe standing tile whose complete 3×3 footprint is inside
     * the selected area and has a visible side block that can anchor a normal route.
     */
    private static DescentApproach findDescentApproach(MinecraftClient client) {
        if (client.player == null || client.world == null || !AREA.isComplete()) return null;
        BlockPos origin = client.player.getBlockPos();
        double reach = AutoMineVNConfig.effectiveReach(client.player.getBlockInteractionRange());
        for (int radius = 0; radius <= 12; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    BlockPos stand = origin.add(dx, 0, dz);
                    if (stand.equals(origin)) {
                        double centerDx = stand.getX() + 0.5 - client.player.getX();
                        double centerDz = stand.getZ() + 0.5 - client.player.getZ();
                        if (centerDx * centerDx + centerDz * centerDz > 0.0100) continue;
                    }
                    if (stand.getX() - 1 < AREA.minX() || stand.getX() + 1 > AREA.maxX()
                            || stand.getZ() - 1 < AREA.minZ() || stand.getZ() + 1 > AREA.maxZ()
                            || stand.getY() - 1 < AREA.minY() || stand.getY() - 1 > AREA.maxY()
                            || !MiningSafetyScanner.isSafeWalkingPosition(client.world, stand)) continue;

                    for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        BlockPos anchor = stand.add(side[0], -1, side[1]);
                        if (!AREA.contains(anchor)) continue;
                        BlockState state = client.world.getBlockState(anchor);
                        if (state.isAir() || state.getHardness(client.world, anchor) < 0.0F
                                || MiningSafetyScanner.inspectTarget(client.world, anchor) != null) continue;
                        var plan = MiningApproachPlanner.findPlanAt(
                            client.world, AREA, origin, anchor, stand,
                            client.player.getEyePos(), reach, client.player);
                        if (plan.isPresent()) return new DescentApproach(anchor.toImmutable(), stand.toImmutable());
                    }
                }
            }
        }
        return null;
    }

    /** Build a 3×3 shaft below the player; clear the eight outer blocks before the center support. */
    private static boolean prepareDescentTargets(MinecraftClient client) {
        if (client.player == null || !client.player.isOnGround()) return false;
        descendingLayer = true;
        descentTargets.clear();
        int y = client.player.getBlockPos().getY() - 1;
        int cx = client.player.getBlockPos().getX();
        int cz = client.player.getBlockPos().getZ();
        descentCenter = new BlockPos(cx, y, cz);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = new BlockPos(cx + dx, y, cz + dz);
                if (!AREA.contains(pos) || completedCells.contains(pos)) continue;
                if (client.world.getBlockState(pos).isAir()) {
                    if (completedCells.add(pos)) SESSION.markCurrentMined();
                } else if (dx != 0 || dz != 0) {
                    descentTargets.add(pos.toImmutable());
                }
            }
        }
        if (AREA.contains(descentCenter) && !completedCells.contains(descentCenter)
                && !client.world.getBlockState(descentCenter).isAir()) {
            descentTargets.add(descentCenter.toImmutable());
        } else if (AREA.contains(descentCenter) && completedCells.add(descentCenter)) {
            SESSION.markCurrentMined();
        }
        return true;
    }

    private static void removeDescentTarget(BlockPos pos) {
        descentTargets.remove(pos);
    }

    /** Begin a natural, controlled drop before starting the next layer scan. */
    private static void beginLayerTransition(MinecraftClient client) {
        if (layerTransitionPending) return;
        layerTransitionPending = true;
        pendingLayerY = activeLayerY - 1;
        layerTransitionTicks = 0;
        descentApproach = null;
        SESSION.setCurrentTarget(null);
        resetBreaking(client);
        MOVEMENT.stop(client);
        MOVEMENT.clear();
        if (client.player != null) {
            client.player.sendMessage(Text.literal(
                "Auto MineVN: Đã xong lớp " + activeLayerY + ", đang chuyển xuống lớp " + pendingLayerY), true);
        }
    }

    /**
     * Let vanilla gravity carry the player down; do not start scanning/moving
     * toward the next layer while the player is still falling. A bounded timeout
     * avoids waiting forever over a gap or unusual server movement correction.
     */
    private static boolean tickLayerTransition(MinecraftClient client) {
        if (!layerTransitionPending || client.player == null) return true;
        layerTransitionTicks++;

        // Stage 1: find a safe 3×3 footprint, walk to its center, stop completely,
        // and only then start clearing the shaft. Never wait for a fall before digging.
        if (!descendingLayer) {
            if (!client.player.isOnGround()) {
                MOVEMENT.stop(client);
                if (layerTransitionTicks < 80) return false;
                client.player.sendMessage(Text.literal(
                    "Auto MineVN: Chưa đứng vững để chuyển tầng; đã dừng để tránh đi vòng"), true);
                SESSION.stop();
                layerTransitionPending = false;
                return false;
            }

            if (descentApproach == null) {
                descentApproach = findDescentApproach(client);
                if (descentApproach == null) {
                    MOVEMENT.stop(client);
                    client.player.sendMessage(Text.literal(
                        "Auto MineVN: Không tìm thấy vị trí an toàn có đủ diện tích 3×3 trong vùng đã chọn"), true);
                    SESSION.stop();
                    layerTransitionPending = false;
                    return false;
                }
            }

            BlockPos stand = descentApproach.stand();
            double dx = stand.getX() + 0.5 - client.player.getX();
            double dz = stand.getZ() + 0.5 - client.player.getZ();
            boolean centered = stand.equals(client.player.getBlockPos())
                && dx * dx + dz * dz <= 0.0100;
            if (!centered) {
                MiningMovementController.Result move = MOVEMENT.tick(
                    client, AREA, descentApproach.target(), stand);
                if (move == MiningMovementController.Result.ARRIVED) {
                    MOVEMENT.stop(client);
                    MOVEMENT.clear();
                } else if (move == MiningMovementController.Result.NO_SAFE_ROUTE
                        || move == MiningMovementController.Result.BLOCKED
                        || move == MiningMovementController.Result.STUCK) {
                    MOVEMENT.stop(client);
                    MOVEMENT.clear();
                    client.player.sendMessage(Text.literal(
                        "Auto MineVN: Đường đến vị trí đào giếng 3×3 bị chặn; đã dừng để không chạy vòng"), true);
                    SESSION.stop();
                    layerTransitionPending = false;
                    return false;
                } else {
                    return false;
                }
            }

            MOVEMENT.stop(client);
            MOVEMENT.clear();
            if (!prepareDescentTargets(client)) {
                client.player.sendMessage(Text.literal(
                    "Auto MineVN: Không thể chuẩn bị lối xuống 3×3 tại vị trí đã chọn"), true);
                SESSION.stop();
                layerTransitionPending = false;
                return false;
            }
            descentApproach = null;
            if (!descentTargets.isEmpty()) {
                layerTransitionPending = false;
                layerTransitionTicks = 0;
                SESSION.setCurrentTarget(null);
                client.player.sendMessage(Text.literal(
                    "Auto MineVN: Đã đến vị trí phù hợp, đứng yên và đào lối 3×3 xuống lớp " + pendingLayerY), true);
                return false;
            }

            // The opening is already clear; wait for gravity to place the player below.
            descendingLayer = true;
            layerTransitionTicks = 0;
        }

        MOVEMENT.stop(client);
        // Stage 2: the shaft is open; only start scanning after landing.
        double desiredFeetY = pendingLayerY;
        boolean reachedNextHeight = client.player.getY() <= desiredFeetY + 0.05;
        boolean settledAtNextLayer = reachedNextHeight && client.player.isOnGround();
        if (!settledAtNextLayer) {
            if (layerTransitionTicks < 100) return false;
            MOVEMENT.stop(client);
            client.player.sendMessage(Text.literal(
                "Auto MineVN: Chưa rơi xuống tầng kế tiếp; dừng để tránh chạy vòng hoặc đào sai tầng"), true);
            SESSION.stop();
            layerTransitionPending = false;
            return false;
        }

        // The player has landed through the completed 3×3 shaft.
        activeLayerY = pendingLayerY;
        layerTargets.clear();
        descentTargets.clear();
        descendingLayer = false;
        descentCenter = null;
        layerScanIndex = 0L;
        layerScanComplete = false;
        layerTransitionPending = false;
        layerTransitionTicks = 0;
        SESSION.setCurrentTarget(null);
        MOVEMENT.clear();
        client.player.sendMessage(Text.literal("Auto MineVN: Bắt đầu quét lớp " + activeLayerY), true);
        return true;
    }

    private static Vec3d findVisibleAimPoint(MinecraftClient client, BlockPos target) {
        Vec3d eye = client.player.getEyePos();
        BlockState state = client.world.getBlockState(target);
        var shape = state.getOutlineShape(client.world, target);
        Box bounds = shape.getBoundingBox();
        if (bounds.maxX <= bounds.minX || bounds.maxY <= bounds.minY || bounds.maxZ <= bounds.minZ) {
            bounds = state.getCollisionShape(client.world, target).getBoundingBox();
        }
        if (bounds.maxX <= bounds.minX || bounds.maxY <= bounds.minY || bounds.maxZ <= bounds.minZ) {
            return null;
        }

        // Aim only at the four side faces; the top and bottom faces are excluded.
        double minX = target.getX() + bounds.minX + 0.002;
        double minY = target.getY() + bounds.minY + 0.002;
        double minZ = target.getZ() + bounds.minZ + 0.002;
        double maxX = target.getX() + bounds.maxX - 0.002;
        double maxY = target.getY() + bounds.maxY - 0.002;
        double maxZ = target.getZ() + bounds.maxZ - 0.002;
        double[] samples = {0.18, 0.50, 0.82};
        ArrayList<Vec3d> sidePoints = new ArrayList<>();
        for (double fy : samples) {
            for (double fz : samples) {
                sidePoints.add(new Vec3d(minX, minY + (maxY - minY) * fy, minZ + (maxZ - minZ) * fz));
                sidePoints.add(new Vec3d(maxX, minY + (maxY - minY) * fy, minZ + (maxZ - minZ) * fz));
            }
            for (double fx : samples) {
                sidePoints.add(new Vec3d(minX + (maxX - minX) * fx, minY + (maxY - minY) * fy, minZ));
                sidePoints.add(new Vec3d(minX + (maxX - minX) * fx, minY + (maxY - minY) * fy, maxZ));
            }
        }
        Vec3d bestPoint = null;
        double bestDistance = Double.MAX_VALUE;
        for (Vec3d point : sidePoints) {
            double distance = eye.squaredDistanceTo(point);
            if (distance >= bestDistance) continue;
            BlockHitResult hit = client.world.raycast(new net.minecraft.world.RaycastContext(
                eye, point, net.minecraft.world.RaycastContext.ShapeType.OUTLINE,
                net.minecraft.world.RaycastContext.FluidHandling.NONE, client.player));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target)
                    && hit.getSide().getAxis() != Direction.Axis.Y) {
                bestPoint = point;
                bestDistance = distance;
            }
        }
        return bestPoint;
    }

    private static void aimAt(MinecraftClient client, Vec3d point) {
        Vec3d delta = point.subtract(client.player.getEyePos());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float)(MathHelper.atan2(delta.z, delta.x) * (180.0 / Math.PI)) - 90.0F;
        float pitch = (float)(-(MathHelper.atan2(delta.y, horizontal) * (180.0 / Math.PI)));
        client.player.setYaw(yaw);
        client.player.setPitch(pitch);
    }

    private static void completeCell(BlockPos pos) {
        if (pos != null) completedCells.add(pos.toImmutable());
    }

    private static void resetRandomMining(MinecraftClient client) {
        layerTargets.clear();
        descentTargets.clear();
        completedCells.clear();
        activeLayerY = AREA.isComplete() ? AREA.maxY() : 0;
        layerScanIndex = 0L;
        layerScanComplete = false;
        noProgressTarget = null;
        targetNoProgressTicks = 0;
        descendingLayer = false;
        descentCenter = null;
        layerTransitionPending = false;
        pendingLayerY = activeLayerY - 1;
        layerTransitionTicks = 0;
        SESSION.setCurrentTarget(null);
    }

    private static void beginPickupWait(BlockPos minedPos, boolean advancesSession) {
        if (!AutoMineVNConfig.pickupEnabled) {
            if (advancesSession) SESSION.markCurrentMined();
            return;
        }
        // Preserve an earlier drop task when a newly placed priority block
        // interrupts its pickup wait.
        if (pendingPickupPos != null) {
            deferredPickupTasks.addLast(
                new PickupTask(pendingPickupPos, pendingPickupAdvancesSession));
        }
        pendingPickupPos = minedPos.toImmutable();
        pendingPickupAdvancesSession = advancesSession;
        pickupWaitTicks = 0;
    }

    private static void tickPickupWait(MinecraftClient client) {
        if (!AutoMineVNConfig.pickupEnabled || pendingPickupPos == null) {
            finishPendingPickup(client);
            return;
        }
        Box searchBox = new Box(pendingPickupPos).expand(2.5);
        boolean dropsRemain = !client.world.getEntitiesByClass(
            ItemEntity.class, searchBox, item -> item.isAlive() && !item.getStack().isEmpty()
        ).isEmpty();
        pickupWaitTicks++;
        if (dropsRemain) {
            // Approach the drop using the same conservative, same-height route
            // planner. The controller keeps movement inside the selected area.
            MiningMovementController.Result pickupMove =
                MOVEMENT.tick(client, AREA, pendingPickupPos);
            if (pickupMove == MiningMovementController.Result.BLOCKED
                    || pickupMove == MiningMovementController.Result.NO_SAFE_ROUTE) {
                MOVEMENT.stop(client);
            }
        } else {
            MOVEMENT.stop(client);
            MOVEMENT.clear();
            finishPendingPickup(client);
            return;
        }
        if (pickupWaitTicks >= PICKUP_WAIT_LIMIT_TICKS) {
            MOVEMENT.stop(client);
            MOVEMENT.clear();
            finishPendingPickup(client);
        }
    }

    private static void finishPendingPickup(MinecraftClient client) {
        if (pendingPickupPos == null) return;
        BlockPos finishedPos = pendingPickupPos;
        boolean advancesSession = pendingPickupAdvancesSession;
        pendingPickupPos = null;
        pendingPickupAdvancesSession = false;
        pickupWaitTicks = 0;
        // A block can be placed back into the cell while its drops are being
        // collected. Never advance the plan unless that exact planned cell is
        // still air at confirmation time.
        if (advancesSession && SESSION.state() == MiningSession.State.RUNNING
                && finishedPos.equals(SESSION.currentTarget())) {
            if (client != null && client.world != null
                    && client.world.getBlockState(finishedPos).isAir()) {
                SESSION.markCurrentMined();
            } else if (client != null && client.world != null) {
                onBlockAppeared(finishedPos);
            }
        }
        if (!deferredPickupTasks.isEmpty()) {
            PickupTask next = deferredPickupTasks.removeFirst();
            pendingPickupPos = next.pos();
            pendingPickupAdvancesSession = next.advancesSession();
        }
    }

    private static void clearPendingPickup() {
        occlusionTarget = null;
        occlusionPlanTarget = null;
        obstructionBlocksCleared = 0;
        skippedDescentSupport = null;
        newBlockTargets.clear();
        queuedNewBlocks.clear();
        pendingPickupPos = null;
        pendingPickupAdvancesSession = false;
        deferredPickupTasks.clear();
        priorityLayerY = Integer.MIN_VALUE;
        priorityLayerScanIndex = 0L;
        priorityLayerScanning = false;
        aimRetryTarget = null;
        aimRetryTicks = 0;
        pickupWaitTicks = 0;
    }

    private static BlockPos getActiveTarget(MinecraftClient client) {
        if (occlusionTarget != null && AREA.contains(occlusionTarget)
                && client.world != null
                && !client.world.getBlockState(occlusionTarget).isAir()) {
            return occlusionTarget;
        }
        if (client.world != null) discardInactiveNewTargets(client);
        if (!newBlockTargets.isEmpty()) return newBlockTargets.peekFirst();
        return SESSION.currentTarget();
    }

    /**
     * Finds the first solid block between the player's eyes and the planned
     * block. Only nearby blocks inside the selected cuboid may be cleared.
     */
    private static void queuePathObstruction(MinecraftClient client, BlockPos plannedTarget) {
        if (client == null || client.player == null || client.world == null
                || plannedTarget == null || !AREA.contains(plannedTarget)
                || !AutoMineVNConfig.clearRouteObstructions) return;

        Vec3d eye = client.player.getEyePos();
        Vec3d[] aimPoints = {
            Vec3d.ofCenter(plannedTarget),
            new Vec3d(plannedTarget.getX() + 0.5, plannedTarget.getY() + 0.5, plannedTarget.getZ() + 0.01),
            new Vec3d(plannedTarget.getX() + 0.5, plannedTarget.getY() + 0.5, plannedTarget.getZ() + 0.99),
            new Vec3d(plannedTarget.getX() + 0.01, plannedTarget.getY() + 0.5, plannedTarget.getZ() + 0.5),
            new Vec3d(plannedTarget.getX() + 0.99, plannedTarget.getY() + 0.5, plannedTarget.getZ() + 0.5),
            new Vec3d(plannedTarget.getX() + 0.5, plannedTarget.getY() + 0.99, plannedTarget.getZ() + 0.5),
            new Vec3d(plannedTarget.getX() + 0.5, plannedTarget.getY() + 0.01, plannedTarget.getZ() + 0.5)
        };

        BlockPos obstruction = null;
        double nearestDistanceSquared = Double.MAX_VALUE;
        double maxReach = AutoMineVNConfig.effectiveReach(
            client.player.getBlockInteractionRange());
        double maxDistanceSquared = AutoMineVNConfig.maxObstructionDistance
            * AutoMineVNConfig.maxObstructionDistance;

        // Check several faces, not just the center ray. This catches blocks
        // that hide a usable side of the planned target from the current angle.
        for (Vec3d point : aimPoints) {
            BlockHitResult hit = client.world.raycast(new net.minecraft.world.RaycastContext(
                eye, point,
                net.minecraft.world.RaycastContext.ShapeType.OUTLINE,
                net.minecraft.world.RaycastContext.FluidHandling.NONE,
                client.player));
            if (hit.getType() != HitResult.Type.BLOCK
                    || hit.getBlockPos().equals(plannedTarget)) continue;

            BlockPos candidate = hit.getBlockPos();
            if (!AREA.contains(candidate)) continue;
            double distanceSquared = eye.squaredDistanceTo(Vec3d.ofCenter(candidate));
            if (distanceSquared > maxDistanceSquared || distanceSquared > maxReach * maxReach
                    || distanceSquared >= nearestDistanceSquared) continue;

            BlockPos feet = client.player.getBlockPos();
            if (candidate.equals(feet) || candidate.equals(feet.up())) continue;
            BlockState state = client.world.getBlockState(candidate);
            if (state.isAir() || !state.getFluidState().isEmpty()
                    || MiningSafetyScanner.inspectTarget(client.world, candidate) != null) continue;

            obstruction = candidate.toImmutable();
            nearestDistanceSquared = distanceSquared;
        }

        if (obstruction == null) return;
        occlusionTarget = obstruction;
        occlusionPlanTarget = plannedTarget.toImmutable();
        resetBreaking(client);
    }

    /** Completes a temporary path block without counting it as area progress. */
    private static void completeOcclusionBlock(MinecraftClient client, BlockPos pos) {
        if (pos != null && pos.equals(occlusionTarget)) {
            occlusionTarget = null;
            obstructionBlocksCleared = Math.min(
                AutoMineVNConfig.maxRouteObstructionBlocks, obstructionBlocksCleared + 1);
            resetBreaking(client);
        }
    }

    private static boolean tickNoProgress(BlockPos target) {
        if (target == null) return false;
        if (!target.equals(noProgressTarget)) {
            noProgressTarget = target.toImmutable();
            targetNoProgressTicks = 0;
        }
        return ++targetNoProgressTicks >= 100;
    }

    /** Move a target that cannot be mined after five seconds to the back of its layer. */
    private static void deferStalledTarget(MinecraftClient client, BlockPos target, boolean priorityTarget) {
        if (target == null) return;
        if (target.equals(occlusionTarget)) {
            occlusionTarget = null;
            occlusionPlanTarget = null;
        } else if (priorityTarget) {
            if (newBlockTargets.remove(target)) newBlockTargets.addLast(target.toImmutable());
        } else {
            layerTargets.add(target.toImmutable());
            SESSION.setCurrentTarget(null);
        }
        resetBreaking(client);
        noProgressTarget = null;
        targetNoProgressTicks = 0;
        failureCooldownTicks = 10;
        if (client.player != null) client.player.sendMessage(Text.literal(
            "Auto MineVN: Block không đào được sau 5 giây, chuyển sang block khác"), true);
    }

    private static void registerFailure(String reason, boolean affectsCurrentPlanTarget) {
        // Priority blocks and temporary obstructions are not the current
        // serpentine cell; their failures must not corrupt plan retry state.
        if (affectsCurrentPlanTarget) SESSION.markCurrentFailed(reason);
        failureCooldownTicks = 20;
    }
    private static void resetBreaking(MinecraftClient client) {
        MOVEMENT.stop(client);
        if (client.interactionManager != null && startedBreaking) {
            client.interactionManager.cancelBlockBreaking();
        }
        startedBreaking = false;
        breakingPos = null;
        waitForServerTicks = 0;
    }

    /**
     * Selects the fastest suitable tool in the hotbar that has safe durability.
     * Uses normal inventory selection and ordinary mining interactions.
     */
    private static boolean ensureSuitableTool(MinecraftClient client, BlockState state) {
        var inventory = client.player.getInventory();
        int selected = inventory.getSelectedSlot();
        ItemStack held = inventory.getStack(selected);
        int bestSlot = isUsableTool(held, state) ? selected : -1;
        float bestSpeed = bestSlot >= 0 ? held.getMiningSpeedMultiplier(state) : -1.0F;

        // A correct tool is faster, but Minecraft still allows hand-mining
        // many blocks (including grass and snow layers). Do not reject a
        // target merely because no hotbar item is marked as a suitable tool.
        for (int slot = 0; slot < 9; slot++) {
            ItemStack candidate = inventory.getStack(slot);
            if (!isUsableTool(candidate, state)) continue;
            float speed = candidate.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                bestSlot = slot;
            }
        }
        if (bestSlot < 0) return false;
        if (bestSlot != selected) {
            inventory.setSelectedSlot(bestSlot);
            client.player.sendMessage(Text.literal(
                "Auto MineVN: Đã chọn tốc độ đào tốt nhất ở ô " + (bestSlot + 1)), false);
        }
        return true;
    }

    // Keep a durability reserve so a tool is not selected for a block when
    // it is already close to breaking. The same check is applied to backups.
    private static final int TOOL_DURABILITY_RESERVE = 10;

    private static boolean isUsableTool(ItemStack stack, BlockState state) {
        return !stack.isDamageable()
            || stack.getMaxDamage() - stack.getDamage() > TOOL_DURABILITY_RESERVE;
    }

    private static String formatPos(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}

