package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.List;

/**
 * Produces a deterministic serpentine plan.
 *
 * Each layer is completed from maxY to minY. Within a layer, rows advance
 * along Z and alternate their X direction so adjacent rows join at their ends.
 * This class only calculates coordinates; it never sends movement or mining
 * actions to a server.
 */
public final class SerpentinePlanner {
    private SerpentinePlanner() {}

    public static long size(AreaSelection area) {
        return area.isComplete() ? area.blockCount() : 0L;
    }

    /**
     * Returns the planned position at a zero-based index without allocating
     * the entire cuboid. Returns null when the index is outside the plan.
     */
    public static BlockPos positionAt(AreaSelection area, long index) {
        if (!area.isComplete() || index < 0 || index >= size(area)) return null;

        long width = (long) area.maxX() - area.minX() + 1L;
        long depth = (long) area.maxZ() - area.minZ() + 1L;
        long rowsPerLayer = depth;
        long blocksPerLayer = width * rowsPerLayer;

        long layer = index / blocksPerLayer;
        long withinLayer = index % blocksPerLayer;
        long rowInTraversal = withinLayer / width;
        long offset = withinLayer % width;

        int y = (int) (area.maxY() - layer);
        // Alternate the row order and X direction on every layer. This makes
        // the first block of the next layer directly below the last block of
        // the previous layer, allowing a natural one-block descent.
        long row = (layer & 1L) == 0L
            ? rowInTraversal
            : depth - 1L - rowInTraversal;
        int z = (int) (area.minZ() + row);
        boolean reverseX = ((row & 1L) != 0L) ^ ((layer & 1L) != 0L);
        int x = reverseX
            ? (int) (area.maxX() - offset)
            : (int) (area.minX() + offset);

        return new BlockPos(x, y, z);
    }

    /**
     * Convenience method for small selections and previews.
     * For large areas, use size() and positionAt() to avoid a large list.
     */
    public static List<BlockPos> createPlan(AreaSelection area) {
        long count = size(area);
        if (count == 0L) return List.of();
        if (count > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Khu vực quá lớn để tạo danh sách trong bộ nhớ");
        }

        List<BlockPos> plan = new ArrayList<>((int) count);
        for (long i = 0; i < count; i++) {
            plan.add(positionAt(area, i));
        }
        return List.copyOf(plan);
    }
}
