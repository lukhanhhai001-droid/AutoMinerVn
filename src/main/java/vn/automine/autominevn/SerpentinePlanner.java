package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.List;

/** Builds a row-by-row serpentine coordinate plan; it does not mine or move. */
public final class SerpentinePlanner {
    private SerpentinePlanner() {}

    public static List<BlockPos> createPlan(AreaSelection area) {
        if (!area.isComplete()) return List.of();
        List<BlockPos> plan = new ArrayList<>();
        for (int y = area.maxY(); y >= area.minY(); y--) {
            boolean reverse = false;
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                if (!reverse) {
                    for (int x = area.minX(); x <= area.maxX(); x++)
                        plan.add(new BlockPos(x, y, z));
                } else {
                    for (int x = area.maxX(); x >= area.minX(); x--)
                        plan.add(new BlockPos(x, y, z));
                }
                reverse = !reverse;
            }
        }
        return List.copyOf(plan);
    }
}
