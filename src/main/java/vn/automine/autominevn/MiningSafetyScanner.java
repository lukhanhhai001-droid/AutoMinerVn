package vn.automine.autominevn;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.List;
import java.util.Optional;

/**
 * Conservative local hazard checks. This scanner reports hazards only; it
 * never attempts to navigate around them or alter the terrain.
 */
public final class MiningSafetyScanner {
    private MiningSafetyScanner() {}

    /**
     * Returns a Vietnamese pause reason when a fluid hazard is adjacent to
     * the target, or null when the immediate six-block neighborhood is clear.
     */
    public static String inspectTarget(World world, BlockPos target) {
        if (world == null || target == null) return "Không thể kiểm tra block mục tiêu";

        // Lava is the only environmental hazard that blocks a mining target.
        // Water, falling blocks, and ordinary block entities are not treated
        // as route hazards; normal Minecraft/server rules still apply.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos neighbor = target.add(dx, dy, dz);
                    BlockState state = world.getBlockState(neighbor);
                    if (isLava(state)) {
                        return "Phát hiện dung nham gần block mục tiêu";
                    }
                }
            }
        }
        return null;
    }

    private static boolean isLava(BlockState state) {
        return state.isOf(Blocks.LAVA)
            || state.getFluidState().isOf(net.minecraft.fluid.Fluids.LAVA);
    }

    /**
     * Checks whether a grounded player's feet and head spaces are clear,
     * non-fluid, and supported by a block with a collision surface.
     * Airborne players are ignored while jumping or falling.
     */
    public static boolean isSafeStandingPosition(World world, BlockPos feet, boolean onGround) {
        return isSafeStandingPosition(world, feet, onGround, feet == null ? 0.0 : feet.getY());
    }

    /**
     * Also recognizes a player standing on the upper surface of a bottom slab
     * whose block cell is the player's feet cell (fractional player Y).
     */
    public static boolean isSafeStandingPosition(
            World world, BlockPos feet, boolean onGround, double actualFeetY) {
        if (world == null || feet == null || !onGround) return true;

        BlockPos head = feet.up();
        BlockPos supportPos = feet.down();
        BlockState feetState = world.getBlockState(feet);
        BlockState headState = world.getBlockState(head);
        BlockState support = world.getBlockState(supportPos);
        var feetShape = feetState.getCollisionShape(world, feet);
        boolean feetCellSupport = false;
        if (!feetShape.isEmpty()) {
            var bounds = feetShape.getBoundingBox();
            double surfaceY = feet.getY() + bounds.maxY;
            feetCellSupport = bounds.maxY > 0.0 && bounds.maxY < 1.0
                && Math.abs(surfaceY - actualFeetY) < 0.08;
        }

        if (!feetShape.isEmpty() && !feetCellSupport) return false;
        if (!headState.getCollisionShape(world, head).isEmpty()) return false;
        if (isLava(feetState) || isLava(headState) || isLava(support)) return false;
        return !support.getCollisionShape(world, supportPos).isEmpty() || feetCellSupport;
    }

    /**
     * Predicate suitable for SafePathPlanner: the candidate must remain
     * inside the selected cuboid and have clear, dry feet/head space with
     * a solid collision surface below. This validates a standing tile only;
     * it does not prove that the transition between tiles is traversable.
     */
    public static boolean isSafePathPosition(World world, AreaSelection area, BlockPos feet) {
        return area != null && area.isComplete() && area.contains(feet)
            && isSafeStandingPosition(world, feet, true);
    }

    /**
     * Validates one horizontal walking step. A step must be exactly one
     * cardinal block at the same height, stay inside the selected area, and
     * have safe standing positions at both ends. This is a conservative
     * tile-level check, not a full player-width collision simulation.
     */
    public static boolean isSafeStep(World world, AreaSelection area,
                                     BlockPos from, BlockPos to) {
        if (from == null || to == null || from.getY() != to.getY()) return false;
        long dx = Math.abs((long) from.getX() - to.getX());
        long dz = Math.abs((long) from.getZ() - to.getZ());
        if (dx + dz != 1L) return false;
        return isSafePathPosition(world, area, from)
            && isSafePathPosition(world, area, to);
    }

    /**
     * Builds a conservative route using live world checks for every tile and
     * every cardinal step. Planning only: callers must not assume this moves
     * the player or guarantees that a multiplayer server will accept movement.
     */
    public static Optional<List<BlockPos>> findSafePath(
            World world, AreaSelection area, BlockPos start, BlockPos goal) {
        if (world == null || area == null) return Optional.empty();
        return SafePathPlanner.findPath(
            area,
            start,
            goal,
            feet -> isSafePathPosition(world, area, feet),
            (from, to) -> isSafeStep(world, area, from, to)
        );
    }

    /** Safe grounded walking tile, independent of the selected mining cuboid. */
    public static boolean isSafeWalkingPosition(World world, BlockPos feet) {
        return world != null && feet != null
            && isSafeStandingPosition(world, feet, true);
    }

    /** Safe cardinal step used while approaching a target from outside the cuboid. */
    public static boolean isSafeWalkingStep(World world, BlockPos from, BlockPos to) {
        return isSafeWalkingStep(world, from, to, false);
    }

    private static boolean isSafeWalkingStep(World world, BlockPos from, BlockPos to,
                                             boolean allowUnsafeStart) {
        if (from == null || to == null || Math.abs((long)from.getY() - to.getY()) > 1L) return false;
        long dx = Math.abs((long) from.getX() - to.getX());
        long dz = Math.abs((long) from.getZ() - to.getZ());
        return dx + dz == 1L
            && (allowUnsafeStart || isSafeWalkingPosition(world, from))
            && isSafeWalkingPosition(world, to);
    }

    /**
     * Plans a safe route from any nearby starting position, including one-block slopes.
     * Search is bounded to a corridor around start and goal and capped by
     * SafePathPlanner.MAX_VISITED_NODES.
     */
    public static Optional<List<BlockPos>> findSafePathFromAnywhere(
            World world, BlockPos start, BlockPos goal) {
        if (world == null || start == null || goal == null) {
            return Optional.empty();
        }
        // Wider corridor permits approaching from outside the selected cuboid.
        int margin = 48;
        int minX = (int)Math.max(Integer.MIN_VALUE, (long)Math.min(start.getX(), goal.getX()) - margin);
        int maxX = (int)Math.min(Integer.MAX_VALUE, (long)Math.max(start.getX(), goal.getX()) + margin);
        int minZ = (int)Math.max(Integer.MIN_VALUE, (long)Math.min(start.getZ(), goal.getZ()) - margin);
        int maxZ = (int)Math.min(Integer.MAX_VALUE, (long)Math.max(start.getZ(), goal.getZ()) + margin);
        // Allow validated one-block rises and drops even when start and goal
        // share a Y level; otherwise a single stair or shallow ridge can make
        // an otherwise reachable target appear to have no route.
        return SafePathPlanner.findPathWithinBounds(
            start, goal, minX, maxX, minZ, maxZ,
            // The player's current feet cell may be airborne or temporarily
            // unsupported. Allow it as the route origin; every next tile must
            // still be a valid standing position.
            feet -> feet.equals(start) || isSafeWalkingPosition(world, feet),
            (from, to) -> isSafeWalkingStep(world, from, to, from.equals(start))
        );
    }

    /**
     * Compatibility wrapper retained for callers that only need to detect
     * missing ground beneath a grounded player.
     */
    public static boolean hasMissingGround(
            World world, BlockPos feet, boolean onGround, double actualFeetY) {
        if (world == null || feet == null || !onGround) return false;
        BlockPos supportPos = feet.down();
        BlockState support = world.getBlockState(supportPos);
        BlockState feetState = world.getBlockState(feet);
        var feetShape = feetState.getCollisionShape(world, feet);
        boolean standingOnPartialBlockInFeetCell = false;
        if (!feetShape.isEmpty()) {
            var bounds = feetShape.getBoundingBox();
            standingOnPartialBlockInFeetCell = bounds.maxY > 0.0 && bounds.maxY < 1.0
                && Math.abs(feet.getY() + bounds.maxY - actualFeetY) < 0.08;
        }
        return !support.getFluidState().isEmpty()
            || (support.getCollisionShape(world, supportPos).isEmpty()
                && !standingOnPartialBlockInFeetCell);
    }

    public static boolean hasMissingGround(World world, BlockPos feet, boolean onGround) {
        return hasMissingGround(world, feet, onGround, feet == null ? 0.0 : feet.getY());
    }
}
