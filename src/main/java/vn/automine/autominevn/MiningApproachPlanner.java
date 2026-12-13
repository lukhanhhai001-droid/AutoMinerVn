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
 * Finds a safe cardinally adjacent standing tile one block from the target.
 * The player must settle at the center of that tile before mining.
 */
public final class MiningApproachPlanner {
    // Stand beside the target at a reachable floor height; never stand on the target.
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

        // When walking down to a lower layer, never choose a standing tile
        // above that target: first reach its own Y level (or one below it).
        // Dig-down mode retains the normal candidate set because the client
        // may mine a selected support block underfoot before approaching.
        // Fixed one-block approach: stop in the adjacent tile and mine the block in front.
        final int configuredDistance = 1;
        int[] feetOffsets = target.getY() < currentFeet.getY()
                && AutoMineVNConfig.descentMode == 0
            ? new int[] {0, -1} : FEET_Y_OFFSETS;
        for (int dy : feetOffsets) {
            for (int dx = -configuredDistance; dx <= configuredDistance; dx++) {
                for (int dz = -configuredDistance; dz <= configuredDistance; dz++) {
                    int horizontalDistance = Math.abs(dx) + Math.abs(dz);
                    if (horizontalDistance != configuredDistance) continue;

                    BlockPos feet = target.add(dx, dy, dz);
                    if (!MiningSafetyScanner.isSafeWalkingPosition(world, feet)) continue;

                    Vec3d eye = eyePositionAt(feet);
                    if (eye.squaredDistanceTo(targetCenter) > reachSquared) continue;
                    if (!hasExactLineOfSight(world, raycastEntity, eye, target, safeReach)) continue;
                    candidates.add(feet);
                }
            }
        }

        // Every candidate uses the configured horizontal distance; choose the
        // reachable tile requiring the shortest safe walking route.
        candidates.sort(Comparator
            .comparingInt((BlockPos feet) -> manhattan(currentFeet, feet))
            .thenComparingInt(feet -> Math.abs(feet.getY() - currentFeet.getY())));

        for (BlockPos feet : candidates) {
            Optional<List<BlockPos>> route =
                MiningSafetyScanner.findSafePathFromAnywhere(world, currentFeet, feet);
            if (route.isPresent()) return Optional.of(new Plan(feet, route.get()));
        }
        return Optional.empty();
    }


    /**
     * Builds a route to one exact standing tile chosen by the serpentine plan.
     * Never substitutes a neighboring side tile: the previous route cell is required.
     */
    public static Optional<Plan> findPlanAt(
            World world, AreaSelection area, BlockPos currentFeet, BlockPos target,
            BlockPos requiredFeet, Vec3d currentEyePosition, double interactionReach,
            Entity raycastEntity) {
        if (world == null || area == null || !area.isComplete()
                || currentFeet == null || target == null || requiredFeet == null
                || currentEyePosition == null || raycastEntity == null
                || !Double.isFinite(interactionReach) || interactionReach <= 0
                || !area.contains(target)) return Optional.empty();

        int horizontal = Math.abs(requiredFeet.getX() - target.getX())
            + Math.abs(requiredFeet.getZ() - target.getZ());
        int vertical = Math.abs(requiredFeet.getY() - target.getY());
        // Normal route cells stand one block horizontally from the target.
        // At the start of a lower layer, stand in the air cell directly above
        // its first block so that block can be mined as the descent support.
        boolean directAbove = horizontal == 0 && requiredFeet.equals(target.up());
        if ((!directAbove && (horizontal != 1 || vertical > 1))
                || !MiningSafetyScanner.isSafeWalkingPosition(world, requiredFeet)) {
            return Optional.empty();
        }

        double safeReach = Math.max(0.1, interactionReach - 0.30);
        Vec3d eye = eyePositionAt(requiredFeet);
        if (eye.squaredDistanceTo(Vec3d.ofCenter(target)) > safeReach * safeReach
                || !hasExactLineOfSight(world, raycastEntity, eye, target, safeReach)) {
            return Optional.empty();
        }

        Optional<List<BlockPos>> route =
            MiningSafetyScanner.findSafePathFromAnywhere(world, currentFeet, requiredFeet);
        return route.map(path -> new Plan(requiredFeet, path));
    }

    /** True only when centered on the required route-predecessor tile. */
    public static boolean isExactApproachPosition(World world, Entity entity, BlockPos feet,
            BlockPos target, BlockPos requiredFeet, Vec3d eye, double reach) {
        if (requiredFeet == null || !requiredFeet.equals(feet)) return false;
        return isApproachPosition(world, entity, feet, target, eye, reach);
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
        boolean directAbove = horizontal == 0 && feet.equals(target.up());
        if (!directAbove && (horizontal != 1 || vertical > 1)) return false;
        // A valid side tile is not enough: require the player to stand centered
        // within that exact block so the mining line is straight and not skewed.
        double centerDx = feet.getX() + 0.5 - entity.getX();
        double centerDz = feet.getZ() + 0.5 - entity.getZ();
        if (centerDx * centerDx + centerDz * centerDz > 0.0100) return false;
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
