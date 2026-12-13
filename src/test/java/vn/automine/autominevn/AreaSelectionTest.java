package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AreaSelectionTest {
    @Test
    void countsInclusiveCornersRegardlessOfSelectionOrder() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(5, 3, 8));
        area.setSecond(new BlockPos(2, 1, 4));

        assertEquals(4L * 3L * 5L, area.blockCount());
        assertTrue(area.contains(new BlockPos(2, 1, 4)));
        assertTrue(area.contains(new BlockPos(5, 3, 8)));
        assertFalse(area.contains(new BlockPos(6, 3, 8)));
    }

    @Test
    void rejectsIncompleteAndNullPositions() {
        AreaSelection area = new AreaSelection();
        assertFalse(area.contains(new BlockPos(0, 0, 0)));
        area.setFirst(new BlockPos(0, 0, 0));
        assertFalse(area.isComplete());
        assertFalse(area.isWithinBlockLimit());
        area.setSecond(null);
        assertFalse(area.isComplete());
    }

    @Test
    void acceptsExactlyTheMaximumAndRejectsOneMoreBlock() {
        AreaSelection atLimit = new AreaSelection();
        atLimit.setFirst(new BlockPos(0, 0, 0));
        atLimit.setSecond(new BlockPos(999_999, 0, 0));
        assertEquals(AreaSelection.MAX_BLOCKS, atLimit.blockCount());
        assertTrue(atLimit.isWithinBlockLimit());

        AreaSelection overLimit = new AreaSelection();
        overLimit.setFirst(new BlockPos(0, 0, 0));
        overLimit.setSecond(new BlockPos(1_000_000, 0, 0));
        assertFalse(overLimit.isWithinBlockLimit());
    }

    @Test
    void extremeCoordinatesSaturateInsteadOfOverflowing() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE));
        area.setSecond(new BlockPos(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));

        assertEquals(Long.MAX_VALUE, area.blockCount());
        assertFalse(area.isWithinBlockLimit());
    }
}
