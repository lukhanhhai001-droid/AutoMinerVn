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
    // Prefer standing on the surface above the target, with same-level side
    // approaches retained for tunnel/cave targets.
    private static final int[] FEET_Y_OFFSETS = {1, 0};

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

        // Prefer an adjacent tile on the surface directly above the target.
        // Same-height side approaches remain available inside tunnels.
        final int configuredDistance = AutoMineVNConfig.miningDistance;
        int[] feetOffsets = FEET_Y_OFFSETS;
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
        int vertical = requiredFeet.getY() - target.getY();
        boolean validApproach = (vertical == 0 && horizontal == 1)
            || (vertical == 1 && horizontal == 1);
        if (!validApproach || !MiningSafetyScanner.isSafeWalkingPosition(world, requiredFeet)) {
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
                || !MiningSafetyScanner.isSafeStandingPosition(
                    world, feet, entity.isOnGround(), entity.getY())) return false;
        int horizontal = Math.abs(feet.getX() - target.getX())
            + Math.abs(feet.getZ() - target.getZ());
        int vertical = feet.getY() - target.getY();
        // Never stand directly above a target; require a cardinal side tile.
        boolean validApproach = (vertical == 0 && horizontal == 1)
            || (vertical == 1 && horizontal == 1);
        if (!validApproach) return false;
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
        var shape = world.getBlockState(target).getOutlineShape(world, target);
        var bounds = shape.getBoundingBox();
        if ((bounds.maxX <= bounds.minX || bounds.maxY <= bounds.minY || bounds.maxZ <= bounds.minZ)) {
            bounds = world.getBlockState(target).getCollisionShape(world, target).getBoundingBox();
        }
        if ((bounds.maxX <= bounds.minX || bounds.maxY <= bounds.minY || bounds.maxZ <= bounds.minZ)) return false;

        double minX = target.getX() + bounds.minX + 0.001;
        double minY = target.getY() + bounds.minY + 0.001;
        double minZ = target.getZ() + bounds.minZ + 0.001;
        double maxX = target.getX() + bounds.maxX - 0.001;
        double maxY = target.getY() + bounds.maxY - 0.001;
        double maxZ = target.getZ() + bounds.maxZ - 0.001;
        double midX = (minX + maxX) * 0.5;
        double midY = (minY + maxY) * 0.5;
        double midZ = (minZ + maxZ) * 0.5;
        Vec3d[] points = {
            new Vec3d(midX, midY, midZ),
            new Vec3d(midX, maxY, midZ), new Vec3d(midX, minY, midZ),
            new Vec3d(minX, midY, midZ), new Vec3d(maxX, midY, midZ),
            new Vec3d(midX, midY, minZ), new Vec3d(midX, midY, maxZ)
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
