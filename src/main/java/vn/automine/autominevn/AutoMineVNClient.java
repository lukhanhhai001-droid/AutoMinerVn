package vn.automine.autominevn;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.DrawContext;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItem;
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
    private static int hudTicker;
    private static int waitForServerTicks;
    private static int failureCooldownTicks;
    private static boolean startedBreaking;
    private static final MiningMovementController MOVEMENT = new MiningMovementController();
    private static BlockPos breakingPos;
    // Temporary in-area block that physically occludes the current serpentine target.
    private static BlockPos occlusionTarget;
    // Newly placed blocks inside the selected cuboid are queued ahead of the normal plan.
    private static final ArrayDeque<BlockPos> newBlockTargets = new ArrayDeque<>();
    private static final Set<BlockPos> queuedNewBlocks = new HashSet<>();
    private static final int SERVER_CONFIRM_TIMEOUT_TICKS = 60;
    private static BlockPos pendingFloorPos;
    private static int floorConfirmTicks;
    private static int floorPlacementCooldown;
    // Temporary priority target used to open the next layer directly beneath the player.
    private static BlockPos floorOverrideTarget;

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
                Text.literal("J: Chạy/Tạm dừng thủ công   K: Dừng"),
                x, y, 0xAAAAAA);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;
            while (selectB1.wasPressed()) {
                resetBreaking(client);
                clearMiningTransientState();
                if (SESSION.state() == MiningSession.State.RUNNING
                        || SESSION.state() == MiningSession.State.PAUSED) SESSION.stop();
                AREA.setFirst(client.player.getBlockPos());
                client.player.sendMessage(Text.literal("Auto MineVN: Đã chọn B1 tại "
                    + formatPos(AREA.first())), false);
            }
            while (selectB2.wasPressed()) {
                resetBreaking(client);
                clearMiningTransientState();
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
                    clearMiningTransientState();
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
                clearMiningTransientState();
                SESSION.stop();
                client.player.sendMessage(Text.literal("Auto MineVN: Đã dừng"), false);
            }
            if (failureCooldownTicks > 0) failureCooldownTicks--;
            if (SESSION.state() == MiningSession.State.RUNNING) {
                // Keep mining the next planned/priority target immediately.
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
            () -> stopMining(client)
        );
    }

    private static void selectCorner(MinecraftClient client, boolean first) {
        if (client.player == null) return;
        resetBreaking(client);
        clearMiningTransientState();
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
            clearMiningTransientState();
            failureCooldownTicks = 0;
            SESSION.start(AREA);
        } else {
            SESSION.togglePause();
            if (SESSION.state() != MiningSession.State.RUNNING) resetBreaking(client);
        }
    }

    private static void stopMining(MinecraftClient client) {
        resetBreaking(client);
        clearMiningTransientState();
        SESSION.stop();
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
        while (newBlockTargets.isEmpty() && sessionTarget != null && emptyCellsScanned < 1024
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
        // behind it can be reached. Newly placed blocks and the floor transition
        // target both preempt the normal serpentine plan.
        boolean miningObstruction = occlusionTarget != null;
        boolean miningNewBlock = !miningObstruction && newBlockTarget != null;
        boolean miningFloorOverride = !miningObstruction && !miningNewBlock
            && floorOverrideTarget != null;
        BlockPos target = miningObstruction ? occlusionTarget
            : (miningNewBlock ? newBlockTarget
                : (miningFloorOverride ? floorOverrideTarget : sessionTarget));
        BlockState state = client.world.getBlockState(target);
        if (state.isAir()) {
            resetBreaking(client);
            if (miningObstruction) {
                occlusionTarget = null;
                return;
            }
            if (miningFloorOverride) {
                floorOverrideTarget = null;
                return;
            }
            if (miningNewBlock) {
                finishNewBlockTarget(target);
                return;
            }
            if (!miningObstruction) SESSION.markCurrentMined();
            return;
        }

        String hazard = MiningSafetyScanner.inspectTarget(client.world, target);
        if (hazard != null) {
            resetBreaking(client);
            if (miningFloorOverride) {
                floorOverrideTarget = null;
                client.player.sendMessage(Text.literal(
                    "Auto MineVN: Không đào block dưới chân vì không an toàn: " + hazard), true);
                return;
            }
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

        // Do not place temporary support blocks when the mined floor opens.
        // Let vanilla gravity carry the player through the cleared layer; the
        // next target is then handled by the normal approach / under-feet logic.

        if (!ensureSuitableTool(client, state)) {
            resetBreaking(client);
            registerFailure("Chưa có công cụ phù hợp còn đủ độ bền; sẽ tự thử lại",
                !miningObstruction && !miningNewBlock);
            return;
        }

        BlockPos feetBlock = BlockPos.ofFloored(client.player.getX(),
            client.player.getY() - 0.05, client.player.getZ());
        BlockPos headBlock = feetBlock.up();
        // A block occupying the player's head cell cannot be mined safely.
        // A block directly beneath the feet is different: keep it as the active
        // target and first walk to a safe adjacent tile, instead of skipping it
        // (which previously made floor-level targets disappear from the plan).
        if (target.equals(headBlock)) {
            resetBreaking(client);
            if (miningObstruction) {
                occlusionTarget = null;
            } else if (miningNewBlock) {
                finishNewBlockTarget(target);
            } else {
                SESSION.skipCurrent("Bỏ qua block nằm trong vị trí đầu người chơi");
            }
            return;
        }
        // Safety placement is only a last resort over a drop deeper than
        // two full blocks. Never place into the active under-feet target:
        // that block must be mined to descend to the next selected layer.
        if (!target.equals(feetBlock.down()) && tickFloorPlacement(client)) {
            resetBreaking(client);
            return;
        }

        if (target.equals(feetBlock)) {
            resetBreaking(client);
            MiningMovementController.Result movement = MOVEMENT.tick(client, AREA, target);
            if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                    || movement == MiningMovementController.Result.BLOCKED) {
                MOVEMENT.stop(client);
                registerFailure("Đang tìm vị trí bên cạnh để đào block dưới chân",
                    !miningObstruction && !miningNewBlock);
                if (movement == MiningMovementController.Result.BLOCKED) {
                    failureCooldownTicks = 5;
                }
            }
            return;
        }

        // First honor the player's current view: if the vanilla ray already
        // hits the exact target, begin mining immediately without unnecessary
        // camera movement.
        double reach = client.player.getBlockInteractionRange();
        HitResult currentHit = client.player.raycast(reach, 1.0F, false);
        BlockHitResult blockHit = currentHit instanceof BlockHitResult currentBlockHit
                && currentBlockHit.getBlockPos().equals(target)
            ? currentBlockHit : null;

        // Descend naturally through the selected layers: when the next target
        // is the support block directly under the player's feet, look straight
        // down and mine it with the normal vanilla raycast. Only do this when
        // another selected layer exists below and that lower block is solid,
        // so the player lands safely inside the selected cuboid.
        boolean targetUnderFeet = target.equals(feetBlock.down());
        if (targetUnderFeet && target.getY() > AREA.minY()) {
            BlockPos landingBlock = target.down();
            BlockState landingState = client.world.getBlockState(landingBlock);
            if (!landingState.getFluidState().isEmpty()
                    || landingState.getCollisionShape(client.world, landingBlock).isEmpty()) {
                resetBreaking(client);
                MiningMovementController.Result movement = MOVEMENT.tick(client, AREA, target);
                if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                        || movement == MiningMovementController.Result.BLOCKED) {
                    MOVEMENT.stop(client);
                    queueUnderFeetFloorTarget(client, target);
                    registerFailure("Không có nền an toàn để xuống lớp dưới",
                        !miningObstruction && !miningNewBlock);
                }
                return;
            }
            MOVEMENT.stop(client);
            MOVEMENT.clear();
            client.player.setPitch(90.0F);
            HitResult floorHit = client.player.raycast(reach, 1.0F, false);
            blockHit = floorHit instanceof BlockHitResult floorBlockHit
                    && floorBlockHit.getBlockPos().equals(target)
                ? floorBlockHit : null;
            if (blockHit == null) {
                resetBreaking(client);
                return;
            }
        } else if (targetUnderFeet) {
            // At the bottom boundary there is no selected layer to land on.
            // Step aside and mine the boundary block from its side instead.
            resetBreaking(client);
            MiningMovementController.Result movement = MOVEMENT.tick(client, AREA, target);
            if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                    || movement == MiningMovementController.Result.BLOCKED) {
                MOVEMENT.stop(client);
                registerFailure("Đang tìm vị trí bên cạnh để đào block dưới chân",
                    !miningObstruction && !miningNewBlock);
            }
            return;
        }

        // While following a route, do not rotate back toward the target every
        // tick. That old behavior fought the movement controller's waypoint
        // steering and caused the player to turn in place or oscillate.
        if (blockHit == null && MOVEMENT.isApproaching(target)) {
            MiningMovementController.Result movement = MOVEMENT.tick(client, AREA, target);
            if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                    || movement == MiningMovementController.Result.BLOCKED) {
                MOVEMENT.stop(client);
                if (movement == MiningMovementController.Result.NO_SAFE_ROUTE) {
                    queueUnderFeetFloorTarget(client, target);
                }
                registerFailure("Đường tới block bị chặn; đang tính lại hướng tiếp cận",
                    !miningObstruction && !miningNewBlock);
                if (movement == MiningMovementController.Result.BLOCKED) {
                    failureCooldownTicks = 5;
                }
            }
            return;
        }

        if (blockHit == null) {
            // Aim at the target's near face, then verify the exact block with
            // the normal vanilla interaction ray. No other block is mined.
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
            boolean standingAboveTarget = target.equals(feetBlock.down());
            Vec3d aimPoint = MOVEMENT.aimPointFor(target);
            if (aimPoint == null) {
                aimPoint = new Vec3d(
                    aimX,
                    standingAboveTarget ? target.getY() + 0.98 : target.getY() + 0.50,
                    aimZ
                );
            }

            Vec3d delta = aimPoint.subtract(client.player.getEyePos());
            double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
            float yaw = (float)(MathHelper.atan2(delta.z, delta.x)
                * (180.0 / Math.PI)) - 90.0F;
            float pitch = (float)(-(MathHelper.atan2(delta.y, horizontal)
                * (180.0 / Math.PI)));
            float yawDelta = MathHelper.wrapDegrees(yaw - client.player.getYaw());
            float pitchDelta = MathHelper.wrapDegrees(pitch - client.player.getPitch());
            // Snap the view to the selected face in one client tick, then
            // confirm the exact vanilla ray hit before sending a mining action.
            client.player.setYaw(client.player.getYaw()
                + MathHelper.clamp(yawDelta, -180.0F, 180.0F));
            client.player.setPitch(client.player.getPitch()
                + MathHelper.clamp(pitchDelta, -90.0F, 90.0F));

            // Turn toward the selected face faster, then verify the exact
            // vanilla ray hit before starting the normal mining interaction.
            if (Math.abs(yawDelta) > 2.5F || Math.abs(pitchDelta) > 2.5F) {
                resetBreaking(client);
                return;
            }

            HitResult aimedHit = client.player.raycast(reach, 1.0F, false);
            if (aimedHit instanceof BlockHitResult aimedBlockHit
                    && aimedBlockHit.getBlockPos().equals(target)) {
                blockHit = aimedBlockHit;
            } else {
                resetBreaking(client);
                if (MOVEMENT.hasCompletedApproach(target)) MOVEMENT.clear();
                MiningMovementController.Result movement = MOVEMENT.tick(client, AREA, target);
                if (movement == MiningMovementController.Result.NO_SAFE_ROUTE
                        || movement == MiningMovementController.Result.BLOCKED) {
                    MOVEMENT.stop(client);
                    if (movement == MiningMovementController.Result.NO_SAFE_ROUTE) {
                        queueUnderFeetFloorTarget(client, target);
                    }
                    registerFailure("Chưa tìm được vị trí an toàn nhìn thấy đúng block mục tiêu",
                        !miningObstruction && !miningNewBlock);
                    if (movement == MiningMovementController.Result.BLOCKED) {
                        failureCooldownTicks = 5;
                    }
                }
                return;
            }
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
                if (miningFloorOverride) {
                    floorOverrideTarget = null;
                    return;
                }
                if (miningNewBlock) {
                    finishNewBlockTarget(target);
                        return;
                }
                if (!miningObstruction) SESSION.markCurrentMined();
            } else if (waitForServerTicks >= SERVER_CONFIRM_TIMEOUT_TICKS) {
                resetBreaking(client);
                registerFailure("Chưa nhận xác nhận block từ máy chủ",
                    !miningObstruction && !miningNewBlock);
            }
        }
    }

    /**
     * If the next lower-layer target has no safe approach, prioritize the
     * solid selected block directly under the player so the miner can open
     * a descent shaft rather than repeatedly trying the unreachable waypoint.
     */
    private static void queueUnderFeetFloorTarget(MinecraftClient client, BlockPos failedTarget) {
        if (client == null || client.player == null || failedTarget == null
                || floorOverrideTarget != null) return;
        BlockPos feet = BlockPos.ofFloored(client.player.getX(),
            client.player.getY() - 0.05, client.player.getZ());
        BlockPos underFeet = feet.down();
        if (!AREA.contains(underFeet) || underFeet.getY() <= AREA.minY()
                || underFeet.equals(failedTarget)
                || client.world.getBlockState(underFeet).isAir()) return;
        floorOverrideTarget = underFeet.toImmutable();
    }

    /**
     * Places one ordinary block directly beneath the player only when there
     * are at least two consecutive air blocks below. The placement is
     * anchored to a solid side face, so it never attempts unsupported placement.
     * The caller excludes the active block-under-feet mining target.
     */
    private static boolean tickFloorPlacement(MinecraftClient client) {
        if (client.interactionManager == null || client.player == null) return false;
        // Do not interfere with a natural layer transition while airborne.
        // Safety placement is considered only while firmly standing.
        if (!client.player.isOnGround()) return false;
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

        BlockPos feet = BlockPos.ofFloored(client.player.getX(),
            client.player.getY() - 0.05, client.player.getZ());
        BlockPos placePos = feet.down();
        if (!AREA.contains(placePos)) return false;

        // Count empty cells starting immediately below the feet. Require
        // at least THREE consecutive air blocks (strictly deeper than 2).
        // One- and two-block gaps must never trigger support placement.
        int gapDepth = 0;
        BlockPos scan = placePos;
        while (gapDepth < 16 && client.world.getBlockState(scan).isAir()) {
            gapDepth++;
            scan = scan.down();
        }
        if (gapDepth < 3) return false;

        BlockState replaceState = client.world.getBlockState(placePos);
        if (!replaceState.isReplaceable() || !replaceState.getFluidState().isEmpty()
                || client.world.getBlockEntity(placePos) != null) return false;

        // Vanilla placement needs a real neighboring support face. Search
        // horizontal neighbors at the placement height; do not place in midair.
        Direction[] sides = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
        BlockPos supportPos = null;
        Direction clickedFace = null;
        for (Direction side : sides) {
            BlockPos candidate = placePos.offset(side);
            if (!AREA.contains(candidate)) continue;
            BlockState support = client.world.getBlockState(candidate);
            if (support.getFluidState().isEmpty()
                    && !support.getCollisionShape(client.world, candidate).isEmpty()
                    && client.world.getBlockEntity(candidate) == null) {
                supportPos = candidate;
                clickedFace = side.getOpposite();
                break;
            }
        }
        if (supportPos == null) return false;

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
            placePos.getY() + 0.5, placePos.getZ() + 0.5);
        switch (clickedFace.getAxis()) {
            case X -> hitPos = new Vec3d(
                clickedFace == Direction.EAST ? supportPos.getX() + 1.0 : supportPos.getX(),
                placePos.getY() + 0.5, placePos.getZ() + 0.5);
            case Y -> hitPos = new Vec3d(placePos.getX() + 0.5,
                clickedFace == Direction.UP ? supportPos.getY() + 1.0 : supportPos.getY(),
                placePos.getZ() + 0.5);
            case Z -> hitPos = new Vec3d(placePos.getX() + 0.5,
                placePos.getY() + 0.5, clickedFace == Direction.SOUTH
                    ? supportPos.getZ() + 1.0 : supportPos.getZ());
        }
        BlockHitResult hit = new BlockHitResult(hitPos, clickedFace, supportPos, false);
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

    private static void clearMiningTransientState() {
        occlusionTarget = null;
        newBlockTargets.clear();
        queuedNewBlocks.clear();
        pendingFloorPos = null;
        floorConfirmTicks = 0;
        floorPlacementCooldown = 0;
        floorOverrideTarget = null;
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

