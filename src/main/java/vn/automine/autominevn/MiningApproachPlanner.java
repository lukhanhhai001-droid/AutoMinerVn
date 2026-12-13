package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Finds a safe standing tile from which the current target is within ordinary
 * interaction reach. Planning only: this class never moves the player.
 */
public final class MiningApproachPlanner {
    // A player standing beside a block has feet one block ABOVE the target's
    // block coordinate. Using Y=0 here selected an occupied/unsupported tile
    // in ordinary terrain, so the planner often returned no route at all.
    private static final BlockPos[] STANDING_OFFSETS = {
        new BlockPos(1, 1, 0), new BlockPos(-1, 1, 0),
        new BlockPos(0, 1, 1), new BlockPos(0, 1, -1)
    };

    private MiningApproachPlanner() {}

    public record Plan(BlockPos standingPosition, List<BlockPos> route) {
        public Plan {
            standingPosition = standingPosition.toImmutable();
            route = route.stream().map(BlockPos::toImmutable).toList();
        }
    }

    /**
     * Considers cardinal standing positions beside the target with feet one
     * block above the target coordinate, as in normal Minecraft walking.
     * Every candidate and route edge is checked against the live world.
     */
    public static Optional<Plan> findPlan(
            World world,
            AreaSelection area,
            BlockPos currentFeet,
            BlockPos target,
            Vec3d currentEyePosition,
            double interactionReach) {
        if (world == null || area == null || !area.isComplete()
                || currentFeet == null || target == null || currentEyePosition == null
                || !Double.isFinite(interactionReach) || interactionReach <= 0
                || !area.contains(target)) {
            return Optional.empty();
        }

        // Keep a small margin so minor differences in eye height and server-side
        // position correction do not leave the player just outside reach.
        double safeReach = Math.max(0.1, interactionReach - 0.35);
        double reachSquared = safeReach * safeReach;
        Vec3d targetCenter = Vec3d.ofCenter(target);
        // Check the geometrically closest side first. The previous implementation
        // ran A* for all four sides on every target, even after finding a good route.
        // Early exit avoids up to three unnecessary searches per block.
        List<BlockPos> candidates = java.util.Arrays.stream(STANDING_OFFSETS)
            .map(target::add)
            .filter(feet -> !feet.equals(currentFeet))
            .filter(feet -> MiningSafetyScanner.isSafeWalkingPosition(world, feet))
            .filter(feet -> eyePositionAt(feet).squaredDistanceTo(targetCenter) <= reachSquared)
            .sorted(Comparator.comparingInt(feet ->
                Math.abs(feet.getX() - currentFeet.getX())
                + Math.abs(feet.getY() - currentFeet.getY())
                + Math.abs(feet.getZ() - currentFeet.getZ())))
            .toList();
        for (BlockPos feet : candidates) {
            Optional<List<BlockPos>> route =
                MiningSafetyScanner.findSafePathFromAnywhere(world, currentFeet, feet);
            if (route.isPresent()) return Optional.of(new Plan(feet, route.get()));
        }
        return Optional.empty();
    }

    private static Vec3d eyePositionAt(BlockPos feet) {
        return new Vec3d(feet.getX() + 0.5, feet.getY() + 1.62, feet.getZ() + 0.5);
    }

}
