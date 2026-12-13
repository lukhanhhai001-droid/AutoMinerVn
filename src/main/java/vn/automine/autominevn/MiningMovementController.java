package vn.automine.autominevn;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Optional;

/**
 * Smooth, conservative waypoint movement using ordinary walking input.
 * Uses a normal jump only for a validated one-block ascent. Never sprints,
 * teleports, changes velocity, or intentionally leaves the planned route.
 */
public final class MiningMovementController {
    public enum Result { MOVING, ARRIVED, NO_SAFE_ROUTE, BLOCKED }

    private final RouteFollower follower = new RouteFollower();
    private BlockPos plannedTarget;
    private Vec3d plannedAimPoint;
    private BlockPos lastConfirmedPosition;
    private int ticksWithoutWaypointProgress;
    private double lastProgressX;
    private double lastProgressZ;
    private boolean jumpStartedForWaypoint;

    private static final int MOVEMENT_TIMEOUT_TICKS = 40;
    private static final double PROGRESS_EPSILON_SQUARED = 0.0004;
    private static final double WAYPOINT_CENTER_EPSILON_SQUARED = 0.025;
    private static final float TURN_RATE_DEGREES = 45.0F;
    private static final float DIRECTION_INPUT_THRESHOLD = 0.38268343F;

    public Result tick(MinecraftClient client, AreaSelection area, BlockPos target) {
        if (client == null || client.player == null || client.world == null
                || client.options == null || area == null || target == null) {
            stop(client);
            return Result.BLOCKED;
        }

        BlockPos feet = client.player.getBlockPos();
        if (!area.contains(target)) {
            stop(client);
            clear();
            return Result.NO_SAFE_ROUTE;
        }

        if (plannedTarget == null || !plannedTarget.equals(target)
                || !follower.hasRoute()) {
            Vec3d eyePosition = client.player.getEyePos();
            double interactionReach = client.player.getBlockInteractionRange();
            Optional<MiningApproachPlanner.Plan> plan = MiningApproachPlanner.findPlan(
                client.world, area, feet, target, eyePosition, interactionReach,
                client.player
            );
            List<BlockPos> route;
            Vec3d aimPoint;
            if (plan.isPresent()) {
                route = plan.get().route();
                aimPoint = plan.get().aimPoint();
            } else if (target.equals(feet.down())) {
                // Fallback for a block directly under the player's feet:
                // leave the target cell by walking to a safe cardinal neighbor.
                // Do not require a successful simulated face ray first; after
                // reaching the adjacent tile, normal vanilla aiming validates
                // the exact target before mining it.
                Optional<List<BlockPos>> escapeRoute =
                    findFloorEscapeRoute(client, feet, target);
                if (escapeRoute.isEmpty()) {
                    stop(client);
                    clear();
                    return Result.NO_SAFE_ROUTE;
                }
                route = escapeRoute.get();
                aimPoint = null;
            } else {
                stop(client);
                clear();
                return Result.NO_SAFE_ROUTE;
            }
            if (!follower.setRoute(route)) {
                stop(client);
                clear();
                return Result.NO_SAFE_ROUTE;
            }
            plannedTarget = target.toImmutable();
            plannedAimPoint = aimPoint;
            lastConfirmedPosition = feet.toImmutable();
            ticksWithoutWaypointProgress = 0;
            lastProgressX = client.player.getX();
            lastProgressZ = client.player.getZ();
            jumpStartedForWaypoint = false;
        }

        BlockPos waypoint = follower.nextWaypoint();
        if (waypoint == null) {
            stop(client);
            return Result.ARRIVED;
        }

        // Keep steering toward the same waypoint while airborne. This is
        // important for a planned one-block drop or jump; replanning mid-air
        // used to discard the route and cause oscillation.
        if (!client.player.isOnGround()) {
            client.options.jumpKey.setPressed(false);
            steer(client, waypoint);
            client.options.sprintKey.setPressed(false);
            return Result.MOVING;
        }

        if (feet.equals(waypoint)) {
            double centerDx = waypoint.getX() + 0.5 - client.player.getX();
            double centerDz = waypoint.getZ() + 0.5 - client.player.getZ();
            if (centerDx * centerDx + centerDz * centerDz
                    > WAYPOINT_CENTER_EPSILON_SQUARED) {
                steer(client, waypoint);
                return Result.MOVING;
            }

            stop(client);
            if (!follower.confirmReached(feet)) {
                clear();
                return Result.BLOCKED;
            }
            lastConfirmedPosition = feet.toImmutable();
            ticksWithoutWaypointProgress = 0;
            lastProgressX = client.player.getX();
            lastProgressZ = client.player.getZ();
            jumpStartedForWaypoint = false;
        } else if (lastConfirmedPosition == null
                || !feet.equals(lastConfirmedPosition)) {
            stop(client);
            clear();
            return Result.BLOCKED;
        }

        waypoint = follower.nextWaypoint();
        if (waypoint == null) {
            stop(client);
            return Result.ARRIVED;
        }
        if (!MiningSafetyScanner.isSafeWalkingStep(client.world, feet, waypoint)) {
            stop(client);
            clear();
            return Result.BLOCKED;
        }

        // A one-block rise cannot be walked up in vanilla without jumping.
        // Trigger one ordinary jump for this waypoint; never hold jump while
        // airborne, and never repeat it until the waypoint is reached.
        if (waypoint.getY() > feet.getY()) {
            if (!jumpStartedForWaypoint) {
                client.options.jumpKey.setPressed(true);
                jumpStartedForWaypoint = true;
            } else {
                client.options.jumpKey.setPressed(false);
            }
        } else {
            client.options.jumpKey.setPressed(false);
            jumpStartedForWaypoint = false;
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

        steer(client, waypoint);
        client.options.sprintKey.setPressed(false);
        return Result.MOVING;
    }

    /**
     * Finds a safe adjacent standing tile when the active target is the
     * selected block directly beneath the player. This fallback deliberately
     * does not require a raycast aim point: it only moves the player off the
     * target, then the normal mining path verifies the exact block hit.
     */
    private static Optional<List<BlockPos>> findFloorEscapeRoute(
            MinecraftClient client, BlockPos feet, BlockPos target) {
        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        List<BlockPos> bestRoute = null;
        for (int[] direction : directions) {
            BlockPos candidate = target.add(direction[0], 1, direction[1]);
            if (!MiningSafetyScanner.isSafeWalkingPosition(client.world, candidate)) continue;
            Optional<List<BlockPos>> route =
                MiningSafetyScanner.findSafePathFromAnywhere(client.world, feet, candidate);
            if (route.isPresent()
                    && (bestRoute == null || route.get().size() < bestRoute.size())) {
                bestRoute = route.get();
            }
        }
        return Optional.ofNullable(bestRoute);
    }

    /**
     * Turns gradually while allowing forward movement once the heading is
     * close enough. This removes the old rotate-stop-rotate-stop behaviour.
     */
    private static void steer(MinecraftClient client, BlockPos waypoint) {
        double dx = waypoint.getX() + 0.5 - client.player.getX();
        double dz = waypoint.getZ() + 0.5 - client.player.getZ();
        float desiredYaw = (float)(MathHelper.atan2(dz, dx)
            * (180.0 / Math.PI)) - 90.0F;
        float yawDelta = MathHelper.wrapDegrees(desiredYaw - client.player.getYaw());
        float yawStep = MathHelper.clamp(yawDelta,
            -TURN_RATE_DEGREES, TURN_RATE_DEGREES);
        float nextYaw = client.player.getYaw() + yawStep;
        client.player.setYaw(nextYaw);
        client.player.setPitch(approachAngle(client.player.getPitch(), 0.0F, 8.0F));

        // Translate the waypoint direction into forward/back/strafe input
        // relative to the current camera yaw. This keeps walking toward the
        // waypoint while the camera turns, instead of standing still until
        // alignment is complete. Diagonal input is normalized by Minecraft.
        float remainingYaw = (float)Math.toRadians(
            MathHelper.wrapDegrees(desiredYaw - nextYaw));
        float forward = (float)Math.cos(remainingYaw);
        float sideways = (float)Math.sin(remainingYaw);
        client.options.forwardKey.setPressed(forward > DIRECTION_INPUT_THRESHOLD);
        client.options.backKey.setPressed(forward < -DIRECTION_INPUT_THRESHOLD);
        client.options.rightKey.setPressed(sideways > DIRECTION_INPUT_THRESHOLD);
        client.options.leftKey.setPressed(sideways < -DIRECTION_INPUT_THRESHOLD);
        client.options.sprintKey.setPressed(false);
    }

    private static float approachAngle(float current, float target, float maxStep) {
        float delta = MathHelper.wrapDegrees(target - current);
        return current + MathHelper.clamp(delta, -maxStep, maxStep);
    }

    /** True while a route for this exact target is currently being followed. */
    public boolean isApproaching(BlockPos target) {
        return target != null && plannedTarget != null
            && plannedTarget.equals(target) && follower.hasRoute()
            && !follower.isComplete();
    }

    /** Exact face sample validated by the approach planner for this target. */
    public Vec3d aimPointFor(BlockPos target) {
        return target != null && target.equals(plannedTarget) ? plannedAimPoint : null;
    }

    /** True when the player reached the planned standing tile for this target. */
    public boolean hasCompletedApproach(BlockPos target) {
        return target != null && target.equals(plannedTarget)
            && follower.hasRoute() && follower.isComplete();
    }

    public void stop(MinecraftClient client) {
        if (client != null && client.options != null) {
            client.options.forwardKey.setPressed(false);
            client.options.backKey.setPressed(false);
            client.options.leftKey.setPressed(false);
            client.options.rightKey.setPressed(false);
            client.options.sprintKey.setPressed(false);
            client.options.jumpKey.setPressed(false);
        }
    }

    public void clear() {
        follower.clear();
        plannedTarget = null;
        plannedAimPoint = null;
        lastConfirmedPosition = null;
        ticksWithoutWaypointProgress = 0;
        lastProgressX = 0.0;
        lastProgressZ = 0.0;
        jumpStartedForWaypoint = false;
    }
}
