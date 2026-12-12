package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;

/** Stores the two corners of the selected cuboid. */
public final class AreaSelection {
    /** Prevent accidental multi-billion-block sessions and arithmetic overflow. */
    public static final long MAX_BLOCKS = 1_000_000L;

    private BlockPos first;
    private BlockPos second;

    public void setFirst(BlockPos pos) { first = pos == null ? null : pos.toImmutable(); }
    public void setSecond(BlockPos pos) { second = pos == null ? null : pos.toImmutable(); }
    public boolean isComplete() { return first != null && second != null; }
    public BlockPos first() { return first; }
    public BlockPos second() { return second; }

    public int minX() { return Math.min(first.getX(), second.getX()); }
    public int maxX() { return Math.max(first.getX(), second.getX()); }
    public int minY() { return Math.min(first.getY(), second.getY()); }
    public int maxY() { return Math.max(first.getY(), second.getY()); }
    public int minZ() { return Math.min(first.getZ(), second.getZ()); }
    public int maxZ() { return Math.max(first.getZ(), second.getZ()); }

    public boolean contains(BlockPos pos) {
        if (!isComplete() || pos == null) return false;
        return pos.getX() >= minX() && pos.getX() <= maxX()
            && pos.getY() >= minY() && pos.getY() <= maxY()
            && pos.getZ() >= minZ() && pos.getZ() <= maxZ();
    }

    /** Returns a saturated count so malformed/extreme corners cannot overflow. */
    public long blockCount() {
        if (!isComplete()) return 0L;
        long x = (long) maxX() - minX() + 1L;
        long y = (long) maxY() - minY() + 1L;
        long z = (long) maxZ() - minZ() + 1L;
        if (x > Long.MAX_VALUE / y) return Long.MAX_VALUE;
        long xy = x * y;
        if (xy > Long.MAX_VALUE / z) return Long.MAX_VALUE;
        return xy * z;
    }

    public boolean isWithinBlockLimit() {
        return isComplete() && blockCount() <= MAX_BLOCKS;
    }
}
