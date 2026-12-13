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
import java.util.HashSet;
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
    private static final int PRIORITY_SCAN_BUDGET_PER_TICK = 18432;
    private static boolean pendingPickupAdvancesSession;
    private record PickupTask(BlockPos pos, boolean advancesSession) {
        private PickupTask { pos = pos.toImmutable(); }
    }
    private static final ArrayDeque<PickupTask> deferredPickupTasks = new ArrayDeque<>();
    private static final int SERVER_CONFIRM_TIMEOUT_TICKS = 60;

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
                    client.player.sendMessage(Text.literal("Auto MineVN: "
                        + SESSION.statusMessage() + " — kế hoạch " + SESSION.total() + " block"), false);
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
        AutoMineVNConfig.pickupEnabled = !AutoMineVNConfig.pickupEnabled;
        if (!AutoMineVNConfig.pickupEnabled && pendingPickupPos != null) finishPendingPickup(client);
        if (client.player != null) client.player.sendMessage(Text.literal("Thu nhặt: "
            + (AutoMineVNConfig.pickupEnabled ? "BẬT" : "TẮT")), false);
    }

    /** Called by the client-world mixin after an air cell becomes a real block. */
    public static void onBlockAppeared(BlockPos pos) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (pos == null || client.world == null || SESSION.state() != MiningSession.State.RUNNING
                || !AREA.contains(pos)) return;
        BlockPos current = SESSION.currentTarget();
        // Only interrupt the current route for a block at the current or a higher layer.
        if (current != null && pos.getY() < current.getY()) return;

        if (priorityLayerY == Integer.MIN_VALUE || pos.getY() > priorityLayerY) {
            newBlockTargets.clear();
            queuedNewBlocks.clear();
            priorityLayerY = pos.getY();
            priorityLayerScanIndex = 0L;
            priorityLayerScanning = true;
            resetBreaking(client);
        } else if (pos.getY() < priorityLayerY) {
            return;
        }
        BlockPos immutable = pos.toImmutable();
        if (!client.world.getBlockState(immutable).isAir() && queuedNewBlocks.add(immutable)) {
            newBlockTargets.addLast(immutable);
        }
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
        if (pos.equals(SESSION.currentTarget())) {
            resetBreaking(client);
            SESSION.markCurrentMined();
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
        scanPriorityLayer(client);
        discardInactiveNewTargets(client);
        if (newBlockTargets.isEmpty() && priorityLayerScanning) return;
        if (newBlockTargets.isEmpty() && !priorityLayerScanning) {
            priorityLayerY = Integer.MIN_VALUE;
            priorityLayerScanIndex = 0L;
        }
        BlockPos sessionTarget = SESSION.currentTarget();
        // Fast-forward over already-empty cells in bounded batches. A large
        // selected cuboid may contain many air blocks; checking only one per
        // tick makes target discovery needlessly slow.
        int emptyCellsScanned = 0;
        while (newBlockTargets.isEmpty() && sessionTarget != null && emptyCellsScanned < 18432
                && AREA.contains(sessionTarget)
                && client.world.getBlockState(sessionTarget).isAir()) {
            SESSION.markCurrentMined();
            emptyCellsScanned++;
            sessionTarget = SESSION.currentTarget();
        }
        if (sessionTarget == null) {
            resetBreaking(client);
            if (pendingPickupPos != null) tickPickupWait(client);
            return;
        }
        if (!AREA.contains(sessionTarget)) {
            resetBreaking(client);
            registerFailure("Mục tiêu nằm ngoài vùng đã chọn", true);
            return;
        }

        // Reset the obstruction-clear budget whenever the planned cell changes.
        if (occlusionPlanTarget != null && !occlusionPlanTarget.equals(sessionTarget)) {
            occlusionTarget = null;
            occlusionPlanTarget = null;
            obstructionBlocksCleared = 0;
            resetBreaking(client);
        }
        // If a temporary obstruction was removed or changed to air, resume the
        // original serpentine target immediately without advancing its progress.
        if (occlusionTarget != null) {
            if (occlusionTarget.equals(sessionTarget) || !AREA.contains(occlusionTarget)) {
                occlusionTarget = null;
                resetBreaking(client);
            } else if (client.world.getBlockState(occlusionTarget).isAir()) {
                completeOcclusionBlock(client, occlusionTarget);
            }
        }
        BlockPos newBlockTarget = newBlockTargets.peekFirst();
        // Detect the first solid block between the player and the current target.
        // At most two nearby blocks inside the selected area are cleared per target.
        if (AutoMineVNConfig.clearRouteObstructions && occlusionTarget == null && newBlockTarget == null
                && obstructionBlocksCleared < AutoMineVNConfig.maxRouteObstructionBlocks) {
            queuePathObstruction(client, sessionTarget);
        }
        boolean miningObstruction = occlusionTarget != null;
        boolean miningNewBlock = !miningObstruction && newBlockTarget != null;
        BlockPos target = miningObstruction ? occlusionTarget
            : (miningNewBlock ? newBlockTarget : sessionTarget);
        BlockPos feetBlock = client.player.getBlockPos();
        if (skippedDescentSupport != null && !skippedDescentSupport.equals(feetBlock.down())) {
            skippedDescentSupport = null;
        }
        long blocksPerLayer = ((long) AREA.maxX() - AREA.minX() + 1L)
            * ((long) AREA.maxZ() - AREA.minZ() + 1L);
        boolean enteringLowerLayer = !miningObstruction && !miningNewBlock
            && target.equals(sessionTarget) && SESSION.completed() > 0
            && blocksPerLayer > 0 && SESSION.completed() % blocksPerLayer == 0;
        // Layer transitions must never mine the block beneath the player.
        // The normal approach planner finds a safe side tile at the lower layer.
        // Keep the legacy flag false so no other branch can trigger underfoot mining.
        boolean miningDescentBlock = false;
        BlockState state = client.world.getBlockState(target);
        if (state.isAir()) {
            resetBreaking(client);
            if (miningObstruction) {
                completeOcclusionBlock(client, target);
                return;
            }
            if (miningNewBlock) {
                finishNewBlockTarget(target);
                beginPickupWait(target, false);
                return;
            }
            // Advance immediately; drop collection is queued separately.
            SESSION.markCurrentMined();
            beginPickupWait(target, false);
            return;
        }

        String hazard = MiningSafetyScanner.inspectTarget(client.world, target);
        if (hazard != null) {
            resetBreaking(client);
            if (miningNewBlock) {
                finishNewBlockTarget(target);
                if (target.equals(occlusionTarget)) occlusionTarget = null;
                client.player.sendMessage(Text.literal(
                    "Auto MineVN: Bỏ qua block mới không an toàn: " + hazard), true);
                return;
            }
            registerFailure("Tạm thời bỏ qua mục tiêu nguy hiểm: " + hazard,
                !miningObstruction && !miningNewBlock && !miningDescentBlock);
            return;
        }

        if (MiningSafetyScanner.hasMissingGround(
                client.world, client.player.getBlockPos(), client.player.isOnGround())) {
            // Never place support blocks automatically. Wait for a safe, grounded position.
            resetBreaking(client);
            registerFailure("Vị trí đứng chưa an toàn; không tự đặt block",
                !miningObstruction && !miningNewBlock && !miningDescentBlock);
            return;
        }

        if (!ensureSuitableTool(client, state)) {
            resetBreaking(client);
            registerFailure("Chưa có công cụ phù hợp còn đủ độ bền; sẽ tự thử lại",
                !miningObstruction && !miningNewBlock && !miningDescentBlock);
            return;
        }

        // Use the player's actual feet cell, not the support block below it.
        // This distinction is essential when mining the block directly underfoot.
        BlockPos headBlock = feetBlock.up();
        if (target.equals(feetBlock) || target.equals(headBlock)) {
            resetBreaking(client);
            if (miningObstruction) {
                occlusionTarget = null;
            } else if (miningNewBlock) {
                finishNewBlockTarget(target);
            } else {
                SESSION.skipCurrent("Bỏ qua block đang chiếm vị trí người chơi");
            }
            return;
        }

        // Walk to the target's layer or mine the selected support block underfoot,
        // depending on the configured descent mode. Otherwise use a safe side approach.
        double reach = AutoMineVNConfig.effectiveReach(client.player.getBlockInteractionRange());
        // Ordinary cells require the immediately previous route cell.
        // The first cell of each lower layer has no predecessor on that layer,
        // so let the planner find a safe side-standing tile and walk there.
        // It must never choose the air cell directly above the target.
        BlockPos requiredRouteStand = null;
        if (!miningObstruction && !miningNewBlock && !enteringLowerLayer
                && target.equals(sessionTarget) && SESSION.completed() > 0) {
            BlockPos previousRouteCell =
                SerpentinePlanner.positionAt(AREA, SESSION.completed() - 1);
            if (previousRouteCell != null && previousRouteCell.getY() == target.getY()) {
                requiredRouteStand = previousRouteCell;
            }
        }
        boolean atApproach = miningObstruction || miningDescentBlock
            || (requiredRouteStand == null
                ? MiningApproachPlanner.isApproachPosition(client.world, client.player,
                    feetBlock, target, client.player.getEyePos(), reach)
                : MiningApproachPlanner.isExactApproachPosition(client.world, client.player,
                    feetBlock, target, requiredRouteStand, client.player.getEyePos(), reach));
        if (!atApproach) {
            MiningMovementController.Result movement =
                MOVEMENT.tick(client, AREA, target, requiredRouteStand);
            if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                    || movement == MiningMovementController.Result.BLOCKED
                    || movement == MiningMovementController.Result.STUCK) {
                MOVEMENT.stop(client);
                registerFailure(movement == MiningMovementController.Result.STUCK
                        ? "Đứng yên " + AutoMineVNConfig.routeReplanSeconds
                            + " giây; đang vẽ lại lộ trình"
                        : "Không tìm được đường đến ô sát block mục tiêu",
                    !miningObstruction && !miningNewBlock && !miningDescentBlock);
            }
            return;
        }
        MOVEMENT.stop(client);
        MOVEMENT.clear();

        // Only after reaching a validated approach tile, test the normal vanilla ray.
        HitResult currentHit = client.player.raycast(reach, 1.0F, false);
        BlockHitResult blockHit = currentHit instanceof BlockHitResult currentBlockHit
                && currentBlockHit.getBlockPos().equals(target)
            ? currentBlockHit : null;

        // While following a route, do not rotate back toward the target every
        // tick. That old behavior fought the movement controller's waypoint
        // steering and caused the player to turn in place or oscillate.
        if (blockHit == null && MOVEMENT.isApproaching(target)) {
            MiningMovementController.Result movement = MOVEMENT.tick(client, AREA, target);
            if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                    || movement == MiningMovementController.Result.BLOCKED
                    || movement == MiningMovementController.Result.STUCK) {
                MOVEMENT.stop(client);
                registerFailure(movement == MiningMovementController.Result.STUCK
                        ? "Đứng yên " + AutoMineVNConfig.routeReplanSeconds
                            + " giây; đang vẽ lại lộ trình"
                        : "Đường tới block bị chặn; đang tính lại hướng tiếp cận",
                    !miningObstruction && !miningNewBlock && !miningDescentBlock);
            }
            return;
        }

        if (blockHit == null) {
            // Keep gently correcting toward the exact target. If the ray has
            // missed continuously for five seconds, perform a full re-alignment
            // instead of remaining stuck with a tiny yaw/pitch error.
            if (!target.equals(aimRetryTarget)) {
                aimRetryTarget = target.toImmutable();
                aimRetryTicks = 0;
            }
            aimRetryTicks++;

            Vec3d aimPoint = Vec3d.ofCenter(target);
            Vec3d delta = aimPoint.subtract(client.player.getEyePos());
            double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
            float desiredYaw = (float)(MathHelper.atan2(delta.z, delta.x)
                * (180.0 / Math.PI)) - 90.0F;
            float desiredPitch = (float)(-(MathHelper.atan2(delta.y, horizontal)
                * (180.0 / Math.PI)));
            float yawDelta = MathHelper.wrapDegrees(desiredYaw - client.player.getYaw());
            float pitchDelta = MathHelper.wrapDegrees(desiredPitch - client.player.getPitch());

            if (aimRetryTicks >= 100) {
                // 100 client ticks ~= 5 seconds at 20 TPS: correct even a
                // persistent slight misalignment, then resume vanilla ray checks.
                client.player.setYaw(desiredYaw);
                client.player.setPitch(desiredPitch);
                aimRetryTicks = 0;
            } else {
                client.player.setYaw(client.player.getYaw()
                    + MathHelper.clamp(yawDelta, -67.5F, 67.5F));
                client.player.setPitch(client.player.getPitch()
                    + MathHelper.clamp(pitchDelta, -52.5F, 52.5F));
            }

            HitResult aimedHit = client.player.raycast(reach, 1.0F, false);
            if (aimedHit instanceof BlockHitResult aimedBlockHit
                    && aimedBlockHit.getBlockPos().equals(target)) {
                blockHit = aimedBlockHit;
                aimRetryTarget = null;
                aimRetryTicks = 0;
            } else {
                // Do not leave the adjacent standing tile or mine another block.
                resetBreaking(client);
                return;
            }
        } else {
            aimRetryTarget = null;
            aimRetryTicks = 0;
        }

        // We have a direct vanilla hit on the selected target: stop any
        // approach movement and begin normal server-validated mining.
        MOVEMENT.stop(client);
        MOVEMENT.clear();
        Direction side = blockHit.getSide();
        if (!target.equals(breakingPos)) {
            resetBreaking(client);
            breakingPos = target.toImmutable();
            startedBreaking = client.interactionManager.attackBlock(target, side);
            waitForServerTicks = 0;
            if (!startedBreaking) {
                if (miningDescentBlock) skippedDescentSupport = target.toImmutable();
                registerFailure("Thao tác đào bị từ chối",
                    !miningObstruction && !miningNewBlock && !miningDescentBlock);
                resetBreaking(client);
            }
            return;
        }

        if (startedBreaking) {
            client.interactionManager.updateBlockBreakingProgress(target, side);
            waitForServerTicks++;
            if (client.world.getBlockState(target).isAir()) {
                resetBreaking(client);
                if (miningObstruction) {
                    completeOcclusionBlock(client, target);
                    return;
                }
                if (miningNewBlock) {
                    finishNewBlockTarget(target);
                    beginPickupWait(target, false);
                    return;
                }
                if (miningDescentBlock) {
                    // A layer-entry support is the actual first target of the
                    // new layer and must advance progress. Legacy support blocks
                    // outside that exact target remain auxiliary descent blocks.
                    if (target.equals(SESSION.currentTarget())) {
                        SESSION.markCurrentMined();
                    }
                    MOVEMENT.clear();
                    beginPickupWait(target, false);
                    return;
                }
                // Move to the next block immediately; collect this
                // block's drops later without interrupting mining.
                SESSION.markCurrentMined();
                beginPickupWait(target, false);
            } else if (waitForServerTicks >= SERVER_CONFIRM_TIMEOUT_TICKS) {
                if (miningDescentBlock) skippedDescentSupport = target.toImmutable();
                resetBreaking(client);
                registerFailure("Chưa nhận xác nhận block từ máy chủ",
                    !miningObstruction && !miningNewBlock && !miningDescentBlock);
            }
        }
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
        ItemStack held = inventory.getStack(inventory.getSelectedSlot());
        if (isUsableTool(held, state)) return true;

        int bestSlot = -1;
        float bestSpeed = -1.0F;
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
        inventory.setSelectedSlot(bestSlot);
        client.player.sendMessage(Text.literal(
            "Auto MineVN: Đã chuyển sang công cụ phù hợp ở ô " + (bestSlot + 1)), false);
        return true;
    }

    // Keep a durability reserve so a tool is not selected for a block when
    // it is already close to breaking. The same check is applied to backups.
    private static final int TOOL_DURABILITY_RESERVE = 10;

    private static boolean isUsableTool(ItemStack stack, BlockState state) {
        return !stack.isEmpty() && stack.isSuitableFor(state)
            && (!stack.isDamageable()
                || stack.getMaxDamage() - stack.getDamage() > TOOL_DURABILITY_RESERVE);
    }

    private static String formatPos(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}

