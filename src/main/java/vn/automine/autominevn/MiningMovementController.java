package vn.automine.autominevn;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Optional;

/**
 * Conservative waypoint movement using the game's ordinary forward input.
 * It never teleports, changes velocity, jumps, sprints, or leaves the selected
 * cuboid. Any unexpected position or unsafe next step stops movement.
 */
public final class MiningMovementController {
    public enum Result { MOVING, ARRIVED, NO_SAFE_ROUTE, BLOCKED }

    private final RouteFollower follower = new RouteFollower();
    private BlockPos plannedTarget;
    private BlockPos lastConfirmedPosition;
    private int ticksWithoutWaypointProgress;
    private double lastProgressX;
    private double lastProgressZ;
    private static final int MOVEMENT_TIMEOUT_TICKS = 120;
    private static final double PROGRESS_EPSILON_SQUARED = 0.0025;
    private static final double WAYPOINT_CENTER_EPSILON_SQUARED = 0.035;

    public Result tick(MinecraftClient client, AreaSelection area, BlockPos target) {
        if (client == null || client.player == null || client.world == null
                || client.options == null || area == null || target == null) {
            stop(client);
            return Result.BLOCKED;
        }

        // Keep following the current waypoint during a planned one-block descent.
        // Gravity must be allowed to finish the step; clearing the route here made
        // every lower layer look unreachable as soon as the player left an edge.
        if (!client.player.isOnGround()) {
            BlockPos airborneWaypoint = follower.nextWaypoint();
            if (airborneWaypoint == null) {
                stop(client);
                return Result.BLOCKED;
            }
            double airDx = airborneWaypoint.getX() + 0.5 - client.player.getX();
            double airDz = airborneWaypoint.getZ() + 0.5 - client.player.getZ();
            float airYaw = (float)(MathHelper.atan2(airDz, airDx) * (180.0 / Math.PI)) - 90.0F;
            float airDelta = MathHelper.wrapDegrees(airYaw - client.player.getYaw());
            client.player.setYaw(client.player.getYaw() + MathHelper.clamp(airDelta, -18.0F, 18.0F));
            client.options.forwardKey.setPressed(Math.abs(airDelta) <= 30.0F);
            client.options.sprintKey.setPressed(false);
            return Result.MOVING;
        }

        BlockPos feet = client.player.getBlockPos();
        if (!area.contains(target)) {
            stop(client);
            clear();
            return Result.NO_SAFE_ROUTE;
        }

        // Arrive on a cardinal tile directly beside the target: the block is
        // then one block in front of the player, rather than merely inside reach.
        if (isAdjacentStandingTile(feet, target)) {
            stop(client);
            clear();
            return Result.ARRIVED;
        }

        if (plannedTarget == null || !plannedTarget.equals(target)
                || !follower.hasRoute()) {
            // Use the player's real eye position and the interaction manager's
            // vanilla reach. The planner only accepts a cardinal standing tile
            // exactly one block beside the target.
            Vec3d eyePosition = client.player.getEyePos();
            double interactionReach = client.player.getBlockInteractionRange();
            Optional<MiningApproachPlanner.Plan> plan = MiningApproachPlanner.findPlan(
                client.world, area, feet, target, eyePosition, interactionReach
            );
            if (plan.isEmpty()) {
                stop(client);
                clear();
                return Result.NO_SAFE_ROUTE;
            }
            List<BlockPos> route = plan.get().route();
            if (!follower.setRoute(route)) {
                stop(client);
                clear();
                return Result.NO_SAFE_ROUTE;
            }
            plannedTarget = target.toImmutable();
            lastConfirmedPosition = feet.toImmutable();
            ticksWithoutWaypointProgress = 0;
            lastProgressX = client.player.getX();
            lastProgressZ = client.player.getZ();
        }

        BlockPos expectedWaypoint = follower.nextWaypoint();
        if (expectedWaypoint == null) {
            stop(client);
            clear();
            return Result.ARRIVED;
        }

        if (feet.equals(expectedWaypoint)) {
            // Do not advance as soon as the player's bounding box crosses the
            // block border. Center on the waypoint first so turns and layer
            // transitions start from a predictable position.
            double centerDx = expectedWaypoint.getX() + 0.5 - client.player.getX();
            double centerDz = expectedWaypoint.getZ() + 0.5 - client.player.getZ();
            if (centerDx * centerDx + centerDz * centerDz
                    > WAYPOINT_CENTER_EPSILON_SQUARED) {
                float centerYaw = (float)(MathHelper.atan2(centerDz, centerDx)
                    * (180.0 / Math.PI)) - 90.0F;
                float centerDelta = MathHelper.wrapDegrees(centerYaw - client.player.getYaw());
                client.player.setYaw(client.player.getYaw()
                    + MathHelper.clamp(centerDelta, -22.0F, 22.0F));
                client.options.forwardKey.setPressed(Math.abs(centerDelta) <= 12.0F);
                client.options.sprintKey.setPressed(false);
                return Result.MOVING;
            }
            stop(client);
            if (!follower.confirmReached(feet)) {
                stop(client);
                clear();
                return Result.BLOCKED;
            }
            lastConfirmedPosition = feet.toImmutable();
            ticksWithoutWaypointProgress = 0;
            lastProgressX = client.player.getX();
            lastProgressZ = client.player.getZ();
        } else if (lastConfirmedPosition == null
                || !feet.equals(lastConfirmedPosition)) {
            // The player must remain on the current route tile until the next
            // waypoint is actually entered. Do not compare distance to the next
            // tile center here: at the start of a one-block step that distance
            // is naturally about one block, which previously marked every
            // normal step as BLOCKED before forward movement could begin.
            stop(client);
            clear();
            return Result.BLOCKED;
        }

        BlockPos next = follower.nextWaypoint();
        if (next == null) {
            stop(client);
            clear();
            return Result.ARRIVED;
        }
        if (!MiningSafetyScanner.isSafeWalkingStep(client.world, feet, next)) {
            stop(client);
            clear();
            return Result.BLOCKED;
        }

        double dx = next.getX() + 0.5 - client.player.getX();
        double dz = next.getZ() + 0.5 - client.player.getZ();
        float yaw = (float)(MathHelper.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        float yawDelta = MathHelper.wrapDegrees(yaw - client.player.getYaw());
        float yawStep = MathHelper.clamp(yawDelta, -22.0F, 22.0F);
        client.player.setYaw(client.player.getYaw() + yawStep);
        client.player.setPitch(approachAngle(client.player.getPitch(), 0.0F, 5.0F));
        if (Math.abs(yawDelta) > 5.0F) {
            client.options.forwardKey.setPressed(false);
            return Result.MOVING;
        }

        double movedX = client.player.getX() - lastProgressX;
        double movedZ = client.player.getZ() - lastProgressZ;
        if (movedX * movedX + movedZ * movedZ >= PROGRESS_EPSILON_SQUARED) {
            ticksWithoutWaypointProgress = 0;
            lastProgressX = client.player.getX();
            lastProgressZ = client.player.getZ();
        } else if (++ticksWithoutWaypointProgress >= MOVEMENT_TIMEOUT_TICKS) {
            stop(client);
            clear();
            return Result.BLOCKED;
        }
        client.options.forwardKey.setPressed(true);
        // Sprint only on longer, safe straight-route segments. Slow to walking
        // speed for the final waypoint so the player does not overshoot the stop.
        // User preference: travel at ordinary walking speed, never sprint.
        client.options.sprintKey.setPressed(false);
        return Result.MOVING;
    }

    private static float approachAngle(float current, float target, float maxStep) {
        float delta = MathHelper.wrapDegrees(target - current);
        return current + MathHelper.clamp(delta, -maxStep, maxStep);
    }

    private static boolean isAdjacentStandingTile(BlockPos feet, BlockPos target) {
        int dx = Math.abs(feet.getX() - target.getX());
        int dz = Math.abs(feet.getZ() - target.getZ());
        return feet.getY() == target.getY() && dx + dz == 1;
    }

    public void stop(MinecraftClient client) {
        if (client != null && client.options != null) {
            client.options.forwardKey.setPressed(false);
            client.options.sprintKey.setPressed(false);
        }
    }

    public void clear() {
        follower.clear();
        plannedTarget = null;
        lastConfirmedPosition = null;
        ticksWithoutWaypointProgress = 0;
        lastProgressX = 0.0;
        lastProgressZ = 0.0;
    }
}
