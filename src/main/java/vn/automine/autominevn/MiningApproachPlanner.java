package vn.automine.autominevn;

import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Finds a safe standing tile directly beside the target block.
 * The player walks to that adjacent tile before mining with vanilla reach.
 */
public final class MiningApproachPlanner {
    private static final int HORIZONTAL_SEARCH_RADIUS = 1;
    private static final int MIN_HORIZONTAL_MANHATTAN = 1;
    private static final int MAX_HORIZONTAL_MANHATTAN = 1;
    // Prefer standing directly on top of the target so it can be mined downward.
    // If that tile is unsafe or unreachable, try a directly adjacent side tile
    // only; never settle for a position two horizontal blocks away.
    private static final int[] FEET_Y_OFFSETS = {1, 0, -1};

    private MiningApproachPlanner() {}

    public record Plan(BlockPos standingPosition, List<BlockPos> route) {
        public Plan {
            standingPosition = standingPosition.toImmutable();
            route = route.stream().map(BlockPos::toImmutable).toList();
        }
    }

    public static Optional<Plan> findPlan(
            World world,
            AreaSelection area,
            BlockPos currentFeet,
            BlockPos target,
            Vec3d currentEyePosition,
            double interactionReach,
            Entity raycastEntity) {
        if (world == null || area == null || !area.isComplete()
                || currentFeet == null || target == null || currentEyePosition == null
                || !Double.isFinite(interactionReach) || interactionReach <= 0
                || !area.contains(target)) {
            return Optional.empty();
        }

        double safeReach = Math.max(0.1, interactionReach - 0.30);
        double reachSquared = safeReach * safeReach;
        Vec3d targetCenter = Vec3d.ofCenter(target);
        List<BlockPos> candidates = new ArrayList<>();

        // First try the tile directly above the target. This lets the player mine
        // downward from the top surface using ordinary vanilla reach.
        BlockPos aboveTarget = target.up();
        if (MiningSafetyScanner.isSafeWalkingPosition(world, aboveTarget)) {
            Vec3d eye = eyePositionAt(aboveTarget);
            if (eye.squaredDistanceTo(targetCenter) <= reachSquared
                    && hasExactLineOfSight(world, raycastEntity, eye, target, safeReach)) {
                candidates.add(aboveTarget);
            }
        }

        // Fallback: approach from a side tile exactly one horizontal block away.
        // Every candidate is checked for exact vanilla line of sight.

        for (int dy : FEET_Y_OFFSETS) {
            for (int dx = -HORIZONTAL_SEARCH_RADIUS; dx <= HORIZONTAL_SEARCH_RADIUS; dx++) {
                for (int dz = -HORIZONTAL_SEARCH_RADIUS; dz <= HORIZONTAL_SEARCH_RADIUS; dz++) {
                    int horizontalDistance = Math.abs(dx) + Math.abs(dz);
                    if (horizontalDistance < MIN_HORIZONTAL_MANHATTAN
                            || horizontalDistance > MAX_HORIZONTAL_MANHATTAN) continue;

                    BlockPos feet = target.add(dx, dy, dz);
                    if (!MiningSafetyScanner.isSafeWalkingPosition(world, feet)) continue;

                    Vec3d eye = eyePositionAt(feet);
                    if (eye.squaredDistanceTo(targetCenter) > reachSquared) continue;
                    if (!hasExactLineOfSight(world, raycastEntity, eye, target, safeReach)) continue;
                    candidates.add(feet);
                }
            }
        }

        // Every candidate is directly beside the target; choose the reachable
        // adjacent tile requiring the shortest safe walking route.
        candidates.sort(Comparator
            .comparingInt((BlockPos feet) -> feet.equals(aboveTarget) ? 0 : 1)
            .thenComparingInt(feet -> manhattan(currentFeet, feet))
            .thenComparingInt(feet -> Math.abs(feet.getY() - currentFeet.getY())));

        for (BlockPos feet : candidates) {
            Optional<List<BlockPos>> route =
                MiningSafetyScanner.findSafePathFromAnywhere(world, currentFeet, feet);
            if (route.isPresent()) return Optional.of(new Plan(feet, route.get()));
        }
        return Optional.empty();
    }

    /** True when the player's current tile is a safe, reachable approach to this target. */
    public static boolean isApproachPosition(World world, Entity entity, BlockPos feet,
                                              BlockPos target, Vec3d eye, double reach) {
        if (world == null || entity == null || feet == null || target == null || eye == null
                || !Double.isFinite(reach) || reach <= 0
                || !MiningSafetyScanner.isSafeWalkingPosition(world, feet)) return false;
        int horizontal = Math.abs(feet.getX() - target.getX())
            + Math.abs(feet.getZ() - target.getZ());
        int vertical = Math.abs(feet.getY() - target.getY());
        if (!feet.equals(target.up())
                && (horizontal < MIN_HORIZONTAL_MANHATTAN
                    || horizontal > MAX_HORIZONTAL_MANHATTAN || vertical > 1)) return false;
        double safeReach = Math.max(0.1, reach - 0.30);
        return eye.squaredDistanceTo(Vec3d.ofCenter(target)) <= safeReach * safeReach
            && hasExactLineOfSight(world, entity, eye, target, safeReach);
    }

    private static boolean hasExactLineOfSight(
            World world, Entity entity, Vec3d eye, BlockPos target, double reach) {
        Vec3d[] points = {
            new Vec3d(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.01),
            new Vec3d(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.99),
            new Vec3d(target.getX() + 0.01, target.getY() + 0.5, target.getZ() + 0.5),
            new Vec3d(target.getX() + 0.99, target.getY() + 0.5, target.getZ() + 0.5),
            new Vec3d(target.getX() + 0.5, target.getY() + 0.99, target.getZ() + 0.5),
            new Vec3d(target.getX() + 0.5, target.getY() + 0.01, target.getZ() + 0.5)
        };
        for (Vec3d point : points) {
            if (eye.squaredDistanceTo(point) > reach * reach) continue;
            BlockHitResult hit = world.raycast(new RaycastContext(
                eye, point, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, entity));
            if (hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK
                    && hit.getBlockPos().equals(target)) return true;
        }
        return false;
    }

    private static Vec3d eyePositionAt(BlockPos feet) {
        return new Vec3d(feet.getX() + 0.5, feet.getY() + 1.62, feet.getZ() + 0.5);
    }

    private static int manhattan(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX())
            + Math.abs(a.getY() - b.getY())
            + Math.abs(a.getZ() - b.getZ());
    }
}
