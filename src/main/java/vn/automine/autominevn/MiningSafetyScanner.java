package vn.automine.autominevn;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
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

        BlockState targetState = world.getBlockState(target);
        if (!targetState.getFluidState().isEmpty()) {
            return "Mục tiêu là chất lỏng, bỏ qua để tránh rủi ro";
        }
        if (world.getBlockEntity(target) != null) {
            return "Mục tiêu có dữ liệu khối (rương/máy móc), bỏ qua để bảo vệ vật phẩm";
        }
        // Falling blocks directly above the target can drop into the mined space.
        // Scan a short vertical column only; do not load chunks or inspect distant terrain.
        for (int offset = 1; offset <= 4; offset++) {
            BlockPos above = target.up(offset);
            BlockState aboveState = world.getBlockState(above);
            if (aboveState.getBlock() instanceof FallingBlock) {
                return "Phát hiện block có thể rơi phía trên mục tiêu";
            }
            if (!aboveState.isAir() && aboveState.getFluidState().isEmpty()) break;
        }

        // Check the surrounding 3x3x3 shell, not only the six cardinal
        // neighbors. A diagonal fluid pocket can still flow into the mined
        // space after the supporting block is removed.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos neighbor = target.add(dx, dy, dz);
                    BlockState state = world.getBlockState(neighbor);
                    if (state.isOf(Blocks.LAVA)
                            || state.getFluidState().isOf(net.minecraft.fluid.Fluids.LAVA)) {
                        return "Phát hiện dung nham gần block mục tiêu";
                    }
                    if (state.getFluidState().isOf(net.minecraft.fluid.Fluids.WATER)) {
                        return "Phát hiện nước gần block mục tiêu";
                    }
                }
            }
        }
        return null;
    }

    /**
     * Checks whether a grounded player's feet and head spaces are clear,
     * non-fluid, and supported by a block with a collision surface.
     * Airborne players are ignored while jumping or falling.
     */
    public static boolean isSafeStandingPosition(World world, BlockPos feet, boolean onGround) {
        if (!onGround) return true;

        BlockPos head = feet.up();
        BlockPos supportPos = feet.down();
        BlockState feetState = world.getBlockState(feet);
        BlockState headState = world.getBlockState(head);
        BlockState support = world.getBlockState(supportPos);

        if (!feetState.getCollisionShape(world, feet).isEmpty()) return false;
        if (!headState.getCollisionShape(world, head).isEmpty()) return false;
        if (!feetState.getFluidState().isEmpty() || !headState.getFluidState().isEmpty()) return false;
        if (support.getFluidState().isEmpty() == false) return false;
        return !support.getCollisionShape(world, supportPos).isEmpty();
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
        if (from == null || to == null || Math.abs((long)from.getY() - to.getY()) > 1L) return false;
        long dx = Math.abs((long) from.getX() - to.getX());
        long dz = Math.abs((long) from.getZ() - to.getZ());
        return dx + dz == 1L
            && isSafeWalkingPosition(world, from)
            && isSafeWalkingPosition(world, to);
    }

    /**
     * Plans a safe route from any nearby starting position, including one-block slopes.
     * Search is bounded to a corridor around start and goal and capped by
     * SafePathPlanner.MAX_VISITED_NODES.
     */
    public static Optional<List<BlockPos>> findSafePathFromAnywhere(
            World world, BlockPos start, BlockPos goal) {
        if (world == null || start == null || goal == null
                || Math.abs((long)start.getY() - goal.getY()) > 64L) {
            return Optional.empty();
        }
        int margin = 24;
        int minX = (int)Math.max(Integer.MIN_VALUE, (long)Math.min(start.getX(), goal.getX()) - margin);
        int maxX = (int)Math.min(Integer.MAX_VALUE, (long)Math.max(start.getX(), goal.getX()) + margin);
        int minZ = (int)Math.max(Integer.MIN_VALUE, (long)Math.min(start.getZ(), goal.getZ()) - margin);
        int maxZ = (int)Math.min(Integer.MAX_VALUE, (long)Math.max(start.getZ(), goal.getZ()) + margin);
        // Once a layer has been reached, keep all travel on that same feet-Y.
        // A vertical transition is allowed only when moving to the next layer's
        // standing height (or when approaching from a different starting height).
        boolean sameLayer = start.getY() == goal.getY();
        return SafePathPlanner.findPathWithinBounds(
            start, goal, minX, maxX, minZ, maxZ,
            feet -> (!sameLayer || feet.getY() == goal.getY())
                && isSafeWalkingPosition(world, feet),
            (from, to) -> (!sameLayer || (from.getY() == goal.getY()
                    && to.getY() == goal.getY()))
                && isSafeWalkingStep(world, from, to)
        );
    }

    /**
     * Compatibility wrapper retained for callers that only need to detect
     * missing ground beneath a grounded player.
     */
    public static boolean hasMissingGround(World world, BlockPos feet, boolean onGround) {
        if (world == null || feet == null || !onGround) return false;
        BlockPos supportPos = feet.down();
        BlockState support = world.getBlockState(supportPos);
        // Only report genuinely missing/unsafe support. Obstructions in the
        // player's feet or head space must never trigger automatic floor placement.
        return !support.getFluidState().isEmpty()
            || support.getCollisionShape(world, supportPos).isEmpty();
    }
}
