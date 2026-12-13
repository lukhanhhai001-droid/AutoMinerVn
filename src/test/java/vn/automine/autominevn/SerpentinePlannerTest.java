package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SerpentinePlannerTest {
    @Test
    void traversesRowsInAlternatingDirectionsAndLayersTopDown() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(0, 4, 0));
        area.setSecond(new BlockPos(1, 3, 1));

        List<BlockPos> plan = SerpentinePlanner.createPlan(area);

        assertEquals(8, plan.size());
        assertEquals(List.of(
            new BlockPos(0, 4, 0), new BlockPos(1, 4, 0),
            new BlockPos(1, 4, 1), new BlockPos(0, 4, 1),
            new BlockPos(0, 3, 1), new BlockPos(1, 3, 1),
            new BlockPos(1, 3, 0), new BlockPos(0, 3, 0)
        ), plan);
    }

    @Test
    void positionAtMatchesPlanAndRejectsOutOfRangeIndexes() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(-2, 7, 5));
        area.setSecond(new BlockPos(0, 7, 6));

        List<BlockPos> plan = SerpentinePlanner.createPlan(area);
        for (int i = 0; i < plan.size(); i++) {
            assertEquals(plan.get(i), SerpentinePlanner.positionAt(area, i));
        }
        assertNull(SerpentinePlanner.positionAt(area, -1));
        assertNull(SerpentinePlanner.positionAt(area, plan.size()));
    }

    @Test
    void reversedCornersStillProduceUniquePositionsInsideSelection() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(4, 2, 3));
        area.setSecond(new BlockPos(2, 1, 1));

        List<BlockPos> plan = SerpentinePlanner.createPlan(area);

        assertEquals(area.blockCount(), plan.size());
        assertEquals((long) plan.size(), plan.stream().distinct().count());
        assertTrue(plan.stream().allMatch(area::contains));
        assertEquals(new BlockPos(2, 2, 1), plan.get(0));
        assertEquals(new BlockPos(2, 1, 1), plan.get(plan.size() - 1));
    }


    @Test
    void eachNewLayerStartsDirectlyBelowPreviousLayerEnd() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(0, 5, 0));
        area.setSecond(new BlockPos(2, 3, 3));

        long blocksPerLayer = 12;
        for (int layer = 0; layer < 2; layer++) {
            BlockPos endOfLayer = SerpentinePlanner.positionAt(
                area, (layer + 1L) * blocksPerLayer - 1L);
            BlockPos startOfNextLayer = SerpentinePlanner.positionAt(
                area, (layer + 1L) * blocksPerLayer);
            assertEquals(endOfLayer.getX(), startOfNextLayer.getX());
            assertEquals(endOfLayer.getZ(), startOfNextLayer.getZ());
            assertEquals(endOfLayer.getY() - 1, startOfNextLayer.getY());
        }
    }

    @Test
    void selectionContainsBothCornersAndCountsInclusiveVolume() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(2, 3, 4));
        area.setSecond(new BlockPos(4, 5, 6));

        assertEquals(27, area.blockCount());
        assertTrue(area.contains(new BlockPos(2, 3, 4)));
        assertTrue(area.contains(new BlockPos(4, 5, 6)));
        assertFalse(area.contains(new BlockPos(5, 5, 6)));
    }
}
