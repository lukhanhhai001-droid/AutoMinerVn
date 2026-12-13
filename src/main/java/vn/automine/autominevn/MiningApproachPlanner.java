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
 * Finds a safe, reachable standing tile from which a vanilla ray can hit the
 * exact target block. Planning only: this class never moves the player.
 */
public final class MiningApproachPlanner {
    private static final int HORIZONTAL_SEARCH_RADIUS = 1;
    private static final int MAX_HORIZONTAL_MANHATTAN = 1;
    private static final int[] FEET_Y_OFFSETS = {-1, 0, 1};

    private MiningApproachPlanner() {}

    public record Plan(BlockPos standingPosition, List<BlockPos> route, Vec3d aimPoint) {
        public Plan {
            standingPosition = standingPosition.toImmutable();
            route = route.stream().map(BlockPos::toImmutable).toList();
            if (aimPoint == null) throw new IllegalArgumentException("aimPoint");
        }
    }

    private record Candidate(BlockPos feet, Vec3d aimPoint) {}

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
                || raycastEntity == null
                || !Double.isFinite(interactionReach) || interactionReach <= 0
                || !area.contains(target)) {
            return Optional.empty();
        }

        // Use the live eye-to-feet offset rather than assuming every player
        // pose has the default 1.62 eye height. This keeps simulated candidate
        // rays aligned with the actual player's dimensions and pose.
        double eyeHeight = currentEyePosition.y - raycastEntity.getY();
        if (!Double.isFinite(eyeHeight) || eyeHeight < 1.0 || eyeHeight > 2.5) {
            return Optional.empty();
        }
        // Keep a margin for server position correction and eye-height
        // differences. A candidate is valid only if the target is actually
        // visible from that exact standing position.
        double safeReach = Math.max(0.1, interactionReach - 0.30);
        double reachSquared = safeReach * safeReach;
        Vec3d targetCenter = Vec3d.ofCenter(target);
        List<Candidate> candidates = new ArrayList<>();

        for (int dy : FEET_Y_OFFSETS) {
            for (int dx = -HORIZONTAL_SEARCH_RADIUS; dx <= HORIZONTAL_SEARCH_RADIUS; dx++) {
                for (int dz = -HORIZONTAL_SEARCH_RADIUS; dz <= HORIZONTAL_SEARCH_RADIUS; dz++) {
                    int horizontalDistance = Math.abs(dx) + Math.abs(dz);
                    if (horizontalDistance == 0
                            || horizontalDistance > MAX_HORIZONTAL_MANHATTAN) continue;

                    BlockPos feet = target.add(dx, dy, dz);
                    if (!MiningSafetyScanner.isSafeWalkingPosition(world, feet)) continue;

                    Vec3d eye = eyePositionAt(feet, eyeHeight);
                    if (eye.squaredDistanceTo(targetCenter) > reachSquared) continue;
                    Optional<Vec3d> aimPoint =
                        findExactAimPoint(world, raycastEntity, eye, target, safeReach);
                    aimPoint.ifPresent(point -> candidates.add(new Candidate(feet, point)));
                }
            }
        }

        // The mining position must be directly beside the target (one horizontal block away). Prefer
        // the smallest target offset first; among equally close positions,
        // prefer the shortest trip from the player and the least elevation
        // change. This prevents choosing a convenient but unnecessarily
        // distant stand tile.
        candidates.sort(Comparator
            .comparingInt((Candidate candidate) -> manhattan(candidate.feet(), target))
            .thenComparingInt(candidate -> manhattan(currentFeet, candidate.feet()))
            .thenComparingInt(candidate -> Math.abs(candidate.feet().getY() - currentFeet.getY())));

        for (Candidate candidate : candidates) {
            Optional<List<BlockPos>> route =
                MiningSafetyScanner.findSafePathFromAnywhere(world, currentFeet, candidate.feet());
            if (route.isPresent()) {
                return Optional.of(new Plan(candidate.feet(), route.get(), candidate.aimPoint()));
            }
        }
        return Optional.empty();
    }

    private static Optional<Vec3d> findExactAimPoint(
            World world, Entity entity, Vec3d eye, BlockPos target, double reach) {
        // Test the center of each face. This avoids rejecting a valid side
        // approach merely because the center ray grazes a neighboring block.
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
                    && hit.getBlockPos().equals(target)) return Optional.of(point);
        }
        return Optional.empty();
    }

    private static Vec3d eyePositionAt(BlockPos feet, double eyeHeight) {
        return new Vec3d(feet.getX() + 0.5,
            feet.getY() + eyeHeight, feet.getZ() + 0.5);
    }

    private static int manhattan(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX())
            + Math.abs(a.getY() - b.getY())
            + Math.abs(a.getZ() - b.getZ());
    }
}
