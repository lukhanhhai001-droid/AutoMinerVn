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
 * Area selection, session controls, guarded single-block mining and conservative
 * same-height waypoint movement. Uses ordinary game inputs and never extends
 * reach or bypasses server protections.
 */
public final class AutoMineVNClient implements ClientModInitializer {
    private static final AreaSelection AREA = new AreaSelection();
    private static final MiningSession SESSION = new MiningSession();
    private static boolean pickupEnabled = true;
    private static int hudTicker;
    private static int waitForServerTicks;
    private static int failureCooldownTicks;
    private static BlockPos pendingPickupPos;
    private static int pickupWaitTicks;
    private static final int PICKUP_WAIT_LIMIT_TICKS = 200;
    private static boolean startedBreaking;
    private static final MiningMovementController MOVEMENT = new MiningMovementController();
    private static BlockPos breakingPos;
    // Temporary in-area block that physically occludes the current serpentine target.
    private static BlockPos occlusionTarget;
    // Newly placed blocks inside the selected cuboid are queued ahead of the normal plan.
    private static final ArrayDeque<BlockPos> newBlockTargets = new ArrayDeque<>();
    private static final Set<BlockPos> queuedNewBlocks = new HashSet<>();
    private static boolean pendingPickupAdvancesSession;
    private record PickupTask(BlockPos pos, boolean advancesSession) {
        private PickupTask { pos = pos.toImmutable(); }
    }
    private static final ArrayDeque<PickupTask> deferredPickupTasks = new ArrayDeque<>();
    private static final int SERVER_CONFIRM_TIMEOUT_TICKS = 60;
    private static BlockPos pendingFloorPos;
    private static int floorConfirmTicks;
    private static int floorPlacementCooldown;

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
                Text.literal("Nhặt vật phẩm: " + (pickupEnabled ? "BẬT" : "TẮT")),
                x, y, pickupEnabled ? 0x55FF55 : 0xFFAA55);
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
                pickupEnabled = !pickupEnabled;
                if (!pickupEnabled && pendingPickupPos != null) finishPendingPickup(client);
                client.player.sendMessage(Text.literal("Thu nhặt vật phẩm: "
                    + (pickupEnabled ? "BẬT" : "TẮT")), false);
            }

            if (failureCooldownTicks > 0) failureCooldownTicks--;
            if (SESSION.state() == MiningSession.State.RUNNING) {
                // Newly placed blocks take priority even while the previous
                // target's drops are being collected. Resume that pickup wait
                // after the priority queue has been cleared.
                if (pendingPickupPos != null && newBlockTargets.isEmpty()) tickPickupWait(client);
                else tickMining(client);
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
        pickupEnabled = !pickupEnabled;
        if (!pickupEnabled && pendingPickupPos != null) finishPendingPickup(client);
        if (client.player != null) client.player.sendMessage(Text.literal("Thu nhặt: "
            + (pickupEnabled ? "BẬT" : "TẮT")), false);
    }

    /** Called by the client-world mixin after an air cell becomes a real block. */
    public static void onBlockAppeared(BlockPos pos) {
        if (pos == null || SESSION.state() != MiningSession.State.RUNNING || !AREA.contains(pos)) return;
        BlockPos immutable = pos.toImmutable();
        // Do not re-queue the temporary support block that this mod itself placed.
        if (immutable.equals(pendingFloorPos)) return;
        if (queuedNewBlocks.add(immutable)) newBlockTargets.addFirst(immutable);
        if (immutable.equals(occlusionTarget)) occlusionTarget = null;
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
        BlockPos sessionTarget = SESSION.currentTarget();
        // Fast-forward over already-empty cells in bounded batches. A large
        // selected cuboid may contain many air blocks; checking only one per
        // tick makes target discovery needlessly slow.
        int emptyCellsScanned = 0;
        while (newBlockTargets.isEmpty() && sessionTarget != null && emptyCellsScanned < 256
                && AREA.contains(sessionTarget)
                && client.world.getBlockState(sessionTarget).isAir()) {
            SESSION.markCurrentMined();
            emptyCellsScanned++;
            sessionTarget = SESSION.currentTarget();
        }
        if (sessionTarget == null) {
            resetBreaking(client);
            return;
        }
        if (!AREA.contains(sessionTarget)) {
            resetBreaking(client);
            registerFailure("Mục tiêu nằm ngoài vùng đã chọn", true);
            return;
        }

        // If a temporary obstruction was removed or changed to air, resume the
        // original serpentine target immediately without advancing its progress.
        if (occlusionTarget != null && (occlusionTarget.equals(sessionTarget)
                || !AREA.contains(occlusionTarget)
                || client.world.getBlockState(occlusionTarget).isAir())) {
            occlusionTarget = null;
            resetBreaking(client);
        }
        BlockPos newBlockTarget = newBlockTargets.peekFirst();
        // A physical obstruction must be cleared before the newly queued block
        // behind it can be reached. New blocks still preempt the normal plan.
        boolean miningObstruction = occlusionTarget != null;
        boolean miningNewBlock = !miningObstruction && newBlockTarget != null;
        BlockPos target = miningObstruction ? occlusionTarget
            : (miningNewBlock ? newBlockTarget : sessionTarget);
        BlockState state = client.world.getBlockState(target);
        if (state.isAir()) {
            resetBreaking(client);
            if (miningObstruction) {
                occlusionTarget = null;
                return;
            }
            if (miningNewBlock) {
                finishNewBlockTarget(target);
                beginPickupWait(target, false);
                return;
            }
            beginPickupWait(target, true);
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
                !miningObstruction && !miningNewBlock);
            return;
        }

        if (MiningSafetyScanner.hasMissingGround(
                client.world, client.player.getBlockPos(), client.player.isOnGround())) {
            resetBreaking(client);
            if (!tickFloorPlacement(client)) {
                registerFailure("Chưa thể đặt nền an toàn; sẽ tự thử lại",
                    !miningObstruction && !miningNewBlock);
            }
            return;
        }

        if (!ensureSuitableTool(client, state)) {
            resetBreaking(client);
            registerFailure("Chưa có công cụ phù hợp còn đủ độ bền; sẽ tự thử lại",
                !miningObstruction && !miningNewBlock);
            return;
        }

        BlockPos feetBlock = BlockPos.ofFloored(client.player.getX(),
            client.player.getY() - 0.05, client.player.getZ());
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

        // Aim at the center of the side face that faces the player.
        // A point in the block center can be hidden by the block above when
        // the view ray crosses the target's upper edge from an adjacent tile.
        BlockPos playerBlock = client.player.getBlockPos();
        double aimX = target.getX() + 0.5;
        double aimZ = target.getZ() + 0.5;
        if (playerBlock.getX() < target.getX()) {
            aimX = target.getX() + 0.02;
        } else if (playerBlock.getX() > target.getX()) {
            aimX = target.getX() + 0.98;
        } else if (playerBlock.getZ() < target.getZ()) {
            aimZ = target.getZ() + 0.02;
        } else if (playerBlock.getZ() > target.getZ()) {
            aimZ = target.getZ() + 0.98;
        }
        // If the player is standing directly on the target, mine its top
        // face instead of trying to path down to a same-height side position.
        // The previous side-only check made the bot walk/idle forever here.
        boolean standingAboveTarget = target.equals(feetBlock.down());
        Vec3d center = new Vec3d(
            aimX, standingAboveTarget ? target.getY() + 0.98 : target.getY() + 0.50, aimZ
        );
        // First test whether the target is already visible from the player's
        // current position. Requiring an exact same-height adjacent tile here
        // caused valid nearby/newly-placed blocks to remain selected forever.
        // If the vanilla ray can reach the block, mine it from that face;
        // otherwise use the existing safe movement planner to approach it.

        Vec3d delta = center.subtract(client.player.getEyePos());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float)(MathHelper.atan2(delta.z, delta.x) * (180.0 / Math.PI)) - 90.0F;
        float pitch = (float)(-(MathHelper.atan2(delta.y, horizontal) * (180.0 / Math.PI)));
        float yawDelta = MathHelper.wrapDegrees(yaw - client.player.getYaw());
        float pitchDelta = MathHelper.wrapDegrees(pitch - client.player.getPitch());
        client.player.setYaw(client.player.getYaw()
            + MathHelper.clamp(yawDelta, -28.0F, 28.0F));
        client.player.setPitch(client.player.getPitch()
            + MathHelper.clamp(pitchDelta, -20.0F, 20.0F));

        // Give the camera time to settle before checking the target ray.
        // This avoids repeated failed mining attempts while turning.
        if (Math.abs(yawDelta) > 1.5F || Math.abs(pitchDelta) > 1.5F) {
            resetBreaking(client);
            return;
        }

        // Raycast with the vanilla interaction reach; never extend block reach.
        double reach = client.player.getBlockInteractionRange();
        HitResult hit = client.player.raycast(reach, 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit)) {
            resetBreaking(client);
            MiningMovementController.Result movement = MOVEMENT.tick(client, AREA, target);
            if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                    || movement == MiningMovementController.Result.BLOCKED) {
                MOVEMENT.stop(client);
                registerFailure("Chưa tìm được đường đi an toàn tới block; sẽ tự tìm lại",
                    !miningObstruction && !miningNewBlock);
            }
            return;
        }
        if (!blockHit.getBlockPos().equals(target)) {
            BlockPos blocker = blockHit.getBlockPos().toImmutable();
            BlockState blockerState = client.world.getBlockState(blocker);
            // Mine any real block that the vanilla ray hits before the active target,
            // including lower blocks beside/near the target. Restrict this to
            // the selected cuboid so the bot never tunnels outside the user's region.
            if (AREA.contains(blocker)
                    && !blockerState.isAir()
                    && !blocker.equals(target)) {
                // Any in-area block actually hit by the vanilla ray becomes
                // the immediate target, including blocks placed after start.
                occlusionTarget = blocker;
                resetBreaking(client);
                return;
            }
            resetBreaking(client);
            // An out-of-area block must never be mined, but it may hide the
            // target from this position. Reposition using the safe route.
            MiningMovementController.Result movement = MOVEMENT.tick(client, AREA, target);
            if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                    || movement == MiningMovementController.Result.BLOCKED) {
                MOVEMENT.stop(client);
                registerFailure("Đường nhìn bị cản ngoài vùng; đang tìm vị trí tiếp cận an toàn",
                    !miningObstruction && !miningNewBlock);
            }
            return;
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
                registerFailure("Thao tác đào bị từ chối",
                    !miningObstruction && !miningNewBlock);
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
                    occlusionTarget = null;
                    return;
                }
                if (miningNewBlock) {
                    finishNewBlockTarget(target);
                    beginPickupWait(target, false);
                    return;
                }
                beginPickupWait(target, true);
            } else if (waitForServerTicks >= SERVER_CONFIRM_TIMEOUT_TICKS) {
                resetBreaking(client);
                registerFailure("Chưa nhận xác nhận block từ máy chủ",
                    !miningObstruction && !miningNewBlock);
            }
        }
    }

    /**
     * Places one ordinary block beneath the player only when both the target
     * cell and clicked support cell are inside the selected cuboid. Mining
     * remains paused until the world confirms the placed block.
     */
    private static boolean tickFloorPlacement(MinecraftClient client) {
        if (client.interactionManager == null || !client.player.isOnGround()) return false;
        if (floorPlacementCooldown > 0) {
            floorPlacementCooldown--;
            return true;
        }

        if (pendingFloorPos != null) {
            BlockState placed = client.world.getBlockState(pendingFloorPos);
            if (!placed.isAir() && placed.getFluidState().isEmpty()
                    && !placed.getCollisionShape(client.world, pendingFloorPos).isEmpty()) {
                pendingFloorPos = null;
                floorConfirmTicks = 0;
                return true;
            }
            if (++floorConfirmTicks >= SERVER_CONFIRM_TIMEOUT_TICKS) {
                pendingFloorPos = null;
                floorConfirmTicks = 0;
                floorPlacementCooldown = 20;
                return false;
            }
            return true;
        }

        BlockPos placePos = client.player.getBlockPos().down();
        BlockPos supportPos = placePos.down();
        if (!AREA.contains(placePos) || !AREA.contains(supportPos)) return false;

        BlockState replaceState = client.world.getBlockState(placePos);
        BlockState supportState = client.world.getBlockState(supportPos);
        if (!replaceState.isReplaceable() || !replaceState.getFluidState().isEmpty()
                || client.world.getBlockEntity(placePos) != null
                || !supportState.getFluidState().isEmpty()
                || supportState.getCollisionShape(client.world, supportPos).isEmpty()) {
            return false;
        }

        int slot = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.getItem() instanceof BlockItem blockItem) {
                BlockState candidate = blockItem.getBlock().getDefaultState();
                if (!candidate.isAir() && candidate.getFluidState().isEmpty()
                        && !candidate.getCollisionShape(client.world, placePos).isEmpty()) {
                    slot = i;
                    break;
                }
            }
        }
        if (slot < 0) return false;

        client.player.getInventory().setSelectedSlot(slot);
        Vec3d hitPos = new Vec3d(placePos.getX() + 0.5,
            supportPos.getY() + 1.0, placePos.getZ() + 0.5);
        BlockHitResult hit = new BlockHitResult(hitPos, Direction.UP, supportPos, false);
        ActionResult result = client.interactionManager.interactBlock(
            client.player, Hand.MAIN_HAND, hit);
        if (result.isAccepted()) {
            pendingFloorPos = placePos.toImmutable();
            floorConfirmTicks = 0;
            return true;
        }
        floorPlacementCooldown = 20;
        return false;
    }

    private static void beginPickupWait(BlockPos minedPos, boolean advancesSession) {
        if (!pickupEnabled) {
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
        if (!pickupEnabled || pendingPickupPos == null) {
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
        newBlockTargets.clear();
        queuedNewBlocks.clear();
        pendingPickupPos = null;
        pendingPickupAdvancesSession = false;
        deferredPickupTasks.clear();
        pickupWaitTicks = 0;
        pendingFloorPos = null;
        floorConfirmTicks = 0;
        floorPlacementCooldown = 0;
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

