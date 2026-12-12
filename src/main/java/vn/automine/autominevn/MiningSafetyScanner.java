package vn.automine.autominevn;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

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
        for (BlockPos neighbor : new BlockPos[] {
                target.up(), target.down(), target.north(),
                target.south(), target.east(), target.west()
        }) {
            BlockState state = world.getBlockState(neighbor);
            if (state.isOf(Blocks.LAVA)) {
                return "Phát hiện dung nham sát block mục tiêu";
            }
            if (state.isOf(Blocks.WATER)) {
                return "Phát hiện nước sát block mục tiêu";
            }
        }
        return null;
    }

    /**
     * Reports a missing supporting block beneath a grounded player.
     * Airborne players are ignored to avoid false alarms while jumping/falling.
     */
    public static boolean hasMissingGround(World world, BlockPos feet, boolean onGround) {
        if (!onGround) return false;
        BlockPos supportPos = feet.down();
        BlockState support = world.getBlockState(supportPos);
        return support.isAir() || !support.isSolidBlock(world, supportPos);
    }
}
