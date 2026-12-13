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
    public enum Result { MOVING, ARRIVED, NO_SAFE_ROUTE, BLOCKED, STUCK }

    private final RouteFollower follower = new RouteFollower();
    private BlockPos plannedTarget;
    private BlockPos plannedStandPosition;
    private BlockPos lastConfirmedPosition;
    // Final approach must settle close to the exact center of its standing block.
    private static final double CENTER_TOLERANCE_SQUARED = 0.0100;
    private int ticksWithoutWaypointProgress;
    private double lastProgressX;
    private double lastProgressZ;
    private boolean jumpStartedForWaypoint;

    private static final double PROGRESS_EPSILON_SQUARED = 0.0025;
    // Smaller yaw steps and a wider steering window avoid repeated stop-turn-go movement.
    private static final float TURN_RATE_DEGREES = 12.0F;
    private static final float MOVE_ALIGNMENT_DEGREES = 45.0F;

    public Result tick(MinecraftClient client, AreaSelection area, BlockPos target) {
        return tick(client, area, target, null);
    }

    /** Follow the exact predecessor tile when supplied by the serpentine session. */
    public Result tick(MinecraftClient client, AreaSelection area, BlockPos target,
                       BlockPos requiredStandPosition) {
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
            double interactionReach = AutoMineVNConfig.effectiveReach(client.player.getBlockInteractionRange());
            Optional<MiningApproachPlanner.Plan> plan = requiredStandPosition == null
                ? MiningApproachPlanner.findPlan(client.world, area, feet, target,
                    eyePosition, interactionReach, client.player)
                : MiningApproachPlanner.findPlanAt(client.world, area, feet, target,
                    requiredStandPosition, eyePosition, interactionReach, client.player);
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
            plannedStandPosition = plan.get().standingPosition().toImmutable();
            lastConfirmedPosition = feet.toImmutable();
            ticksWithoutWaypointProgress = 0;
            lastProgressX = client.player.getX();
            lastProgressZ = client.player.getZ();
            jumpStartedForWaypoint = false;
        }

        BlockPos waypoint = follower.nextWaypoint();
        if (waypoint == null) {
            // The route is complete, but do not accept an off-center arrival.
            // Settle at the center of the planned standing block before mining.
            if (plannedStandPosition == null || !feet.equals(plannedStandPosition)) {
                stop(client);
                clear();
                return Result.BLOCKED;
            }
            double centerDx = plannedStandPosition.getX() + 0.5 - client.player.getX();
            double centerDz = plannedStandPosition.getZ() + 0.5 - client.player.getZ();
            if (centerDx * centerDx + centerDz * centerDz > CENTER_TOLERANCE_SQUARED) {
                steer(client, plannedStandPosition, 25.0F);
                client.options.sprintKey.setPressed(false);
                client.options.jumpKey.setPressed(false);
                return Result.MOVING;
            }
            stop(client);
            clear();
            return Result.ARRIVED;
        }

        // Keep steering toward the same waypoint while airborne. This is
        // important for a planned one-block drop or jump; replanning mid-air
        // used to discard the route and cause oscillation.
        if (!client.player.isOnGround()) {
            client.options.jumpKey.setPressed(false);
            steer(client, waypoint, 30.0F);
            client.options.sprintKey.setPressed(false);
            return Result.MOVING;
        }

        if (feet.equals(waypoint)) {
            // Advance as soon as the player enters the waypoint block. Do not
            // brake to stand exactly at its center: continuous walking makes
            // long routes feel much smoother and avoids a stop at every tile.
            if (!follower.confirmReached(feet)) {
                stop(client);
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
            // The final waypoint was entered, but the player may still be near
            // an edge of the block. Center before reporting arrival.
            double centerDx = plannedStandPosition.getX() + 0.5 - client.player.getX();
            double centerDz = plannedStandPosition.getZ() + 0.5 - client.player.getZ();
            if (centerDx * centerDx + centerDz * centerDz > CENTER_TOLERANCE_SQUARED) {
                steer(client, plannedStandPosition, 25.0F);
                client.options.sprintKey.setPressed(false);
                client.options.jumpKey.setPressed(false);
                return Result.MOVING;
            }
            stop(client);
            clear();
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
        } else if (++ticksWithoutWaypointProgress >= AutoMineVNConfig.routeReplanSeconds * 20) {
            stop(client);
            clear();
            return Result.STUCK;
        }

        steer(client, waypoint, MOVE_ALIGNMENT_DEGREES);
        client.options.sprintKey.setPressed(false);
        return Result.MOVING;
    }

    /**
     * Turns gradually while allowing forward movement once the heading is
     * close enough. Small yaw increments and continuous waypoint handoff reduce jerk.
     */
    private static void steer(MinecraftClient client, BlockPos waypoint,
                              float movementAlignment) {
        double dx = waypoint.getX() + 0.5 - client.player.getX();
        double dz = waypoint.getZ() + 0.5 - client.player.getZ();
        float desiredYaw = (float)(MathHelper.atan2(dz, dx)
            * (180.0 / Math.PI)) - 90.0F;
        float yawDelta = MathHelper.wrapDegrees(desiredYaw - client.player.getYaw());
        float yawStep = MathHelper.clamp(yawDelta,
            -TURN_RATE_DEGREES, TURN_RATE_DEGREES);
        client.player.setYaw(client.player.getYaw() + yawStep);
        client.player.setPitch(approachAngle(client.player.getPitch(), 0.0F, 4.0F));

        // Keep walking through gentle corrections; rotate in place only when badly misaligned.
        client.options.forwardKey.setPressed(Math.abs(yawDelta) <= movementAlignment);
        client.options.sprintKey.setPressed(false);
    }

    private static float approachAngle(float current, float target, float maxStep) {
        float delta = MathHelper.wrapDegrees(target - current);
        return current + MathHelper.clamp(delta, -maxStep, maxStep);
    }

    /** True while a route for this exact target is currently being followed. */
    public boolean isApproaching(BlockPos target) {
        return target != null && plannedTarget != null
            && plannedTarget.equals(target) && follower.hasRoute();
    }

    public void stop(MinecraftClient client) {
        if (client != null && client.options != null) {
            client.options.forwardKey.setPressed(false);
            client.options.sprintKey.setPressed(false);
            client.options.jumpKey.setPressed(false);
        }
    }

    public void clear() {
        follower.clear();
        plannedTarget = null;
        plannedStandPosition = null;
        lastConfirmedPosition = null;
        ticksWithoutWaypointProgress = 0;
        lastProgressX = 0.0;
        lastProgressZ = 0.0;
        jumpStartedForWaypoint = false;
    }
}
