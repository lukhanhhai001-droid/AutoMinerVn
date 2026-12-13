package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SafePathPlannerTest {
    private AreaSelection area() {
        AreaSelection area = new AreaSelection();
        area.setFirst(new BlockPos(0, 5, 0));
        area.setSecond(new BlockPos(4, 5, 4));
        return area;
    }

    @Test
    void findsShortestPathAroundBlockedTile() {
        AreaSelection area = area();
        BlockPos start = new BlockPos(0, 5, 2);
        BlockPos goal = new BlockPos(4, 5, 2);
        Set<BlockPos> blocked = Set.of(new BlockPos(2, 5, 2));

        List<BlockPos> path = SafePathPlanner.findPath(
            area, start, goal, pos -> !blocked.contains(pos)
        ).orElseThrow();

        assertEquals(start, path.get(0));
        assertEquals(goal, path.get(path.size() - 1));
        assertFalse(path.contains(new BlockPos(2, 5, 2)));
        assertEquals(7, path.size());
        assertTrue(path.stream().allMatch(area::contains));
    }

    @Test
    void rejectsGoalOutsideSelectionOrDifferentHeight() {
        AreaSelection area = area();
        BlockPos start = new BlockPos(0, 5, 0);

        assertTrue(SafePathPlanner.findPath(area, start, new BlockPos(5, 5, 0), p -> true).isEmpty());
        assertTrue(SafePathPlanner.findPath(area, start, new BlockPos(4, 4, 0), p -> true).isEmpty());
    }

    @Test
    void returnsEmptyWhenNoSafeRouteExists() {
        AreaSelection area = area();
        BlockPos start = new BlockPos(0, 5, 2);
        BlockPos goal = new BlockPos(4, 5, 2);

        assertTrue(SafePathPlanner.findPath(
            area, start, goal,
            pos -> pos.getZ() != 2
        ).isEmpty());
    }

    @Test
    void rejectsRouteWhenARequiredStepIsBlocked() {
        AreaSelection area = area();
        BlockPos start = new BlockPos(0, 5, 2);
        BlockPos goal = new BlockPos(2, 5, 2);

        List<BlockPos> path = SafePathPlanner.findPath(
            area, start, goal, pos -> true,
            (from, to) -> !(from.equals(new BlockPos(1, 5, 2))
                && to.equals(new BlockPos(2, 5, 2)))
        ).orElseThrow();

        assertEquals(start, path.get(0));
        assertEquals(goal, path.get(path.size() - 1));
        for (int i = 1; i < path.size(); i++) {
            assertFalse(path.get(i - 1).equals(new BlockPos(1, 5, 2))
                && path.get(i).equals(new BlockPos(2, 5, 2)));
        }
    }

    @Test
    void approachRoutesUseCardinalStepsAndAllowOneBlockElevationChanges() {
        BlockPos start = new BlockPos(0, 5, 0);
        BlockPos goal = new BlockPos(2, 6, 0);

        List<BlockPos> path = SafePathPlanner.findPathWithinBounds(
            start, goal, -4, 6, -4, 4,
            pos -> true,
            (from, to) -> Math.abs(from.getY() - to.getY()) <= 1
                && Math.abs(from.getX() - to.getX())
                    + Math.abs(from.getZ() - to.getZ()) == 1
        ).orElseThrow();

        assertEquals(start, path.get(0));
        assertEquals(goal, path.get(path.size() - 1));
        for (int i = 1; i < path.size(); i++) {
            BlockPos from = path.get(i - 1);
            BlockPos to = path.get(i);
            assertEquals(1, Math.abs(from.getX() - to.getX())
                + Math.abs(from.getZ() - to.getZ()), "movement must be cardinal");
            assertTrue(Math.abs(from.getY() - to.getY()) <= 1,
                "height may change by at most one block per step");
        }
    }

    @Test
    void canRouteOverRidgeHigherThanTwoBlocksAboveEndpoints() {
        BlockPos start = new BlockPos(0, 5, 0);
        BlockPos goal = new BlockPos(6, 5, 0);
        List<BlockPos> path = SafePathPlanner.findPathWithinBounds(
            start, goal, 0, 6, 0, 0,
            pos -> switch (pos.getX()) {
                case 0, 6 -> pos.getY() == 5;
                case 1, 5 -> pos.getY() == 6;
                case 2, 4 -> pos.getY() == 7;
                case 3 -> pos.getY() == 8;
                default -> false;
            },
            (from, to) -> Math.abs(from.getY() - to.getY()) <= 1
                && Math.abs(from.getX() - to.getX()) == 1
                && from.getZ() == to.getZ()
        ).orElseThrow();

        assertEquals(start, path.get(0));
        assertEquals(goal, path.get(path.size() - 1));
        assertEquals(8, path.stream().mapToInt(BlockPos::getY).max().orElseThrow());
    }

    @Test
    void sameStartAndGoalReturnsSinglePosition() {
        BlockPos point = new BlockPos(1, 5, 1);
        assertEquals(
            List.of(point),
            SafePathPlanner.findPath(area(), point, point, p -> true).orElseThrow()
        );
    }

    @Test
    void searchStopsAtConfiguredVisitedNodeLimit() {
        AreaSelection largeArea = new AreaSelection();
        largeArea.setFirst(new BlockPos(0, 5, 0));
        largeArea.setSecond(new BlockPos(250, 5, 199));
        BlockPos start = new BlockPos(0, 5, 0);
        BlockPos goal = new BlockPos(250, 5, 199);

        assertTrue(SafePathPlanner.findPath(
            largeArea, start, goal, pos -> true, (from, to) -> true
        ).isEmpty());
    }

    @Test
    void doesNotTreatIntegerCoordinateWraparoundAsAdjacent() {
        AreaSelection extreme = new AreaSelection();
        extreme.setFirst(new BlockPos(Integer.MIN_VALUE, 5, 0));
        extreme.setSecond(new BlockPos(Integer.MAX_VALUE, 5, 0));

        assertTrue(SafePathPlanner.findPath(
            extreme,
            new BlockPos(Integer.MAX_VALUE, 5, 0),
            new BlockPos(Integer.MIN_VALUE, 5, 0),
            pos -> true
        ).isEmpty());
    }


    @Test
    void allowsLegitimateStepsAtIntegerCoordinateEdges() {
        AreaSelection eastEdge = new AreaSelection();
        eastEdge.setFirst(new BlockPos(Integer.MAX_VALUE - 1, 5, 0));
        eastEdge.setSecond(new BlockPos(Integer.MAX_VALUE, 5, 0));
        assertEquals(
            List.of(new BlockPos(Integer.MAX_VALUE - 1, 5, 0),
                    new BlockPos(Integer.MAX_VALUE, 5, 0)),
            SafePathPlanner.findPath(
                eastEdge,
                new BlockPos(Integer.MAX_VALUE - 1, 5, 0),
                new BlockPos(Integer.MAX_VALUE, 5, 0),
                pos -> true
            ).orElseThrow()
        );

        AreaSelection westEdge = new AreaSelection();
        westEdge.setFirst(new BlockPos(Integer.MIN_VALUE, 5, 0));
        westEdge.setSecond(new BlockPos(Integer.MIN_VALUE + 1, 5, 0));
        assertEquals(
            List.of(new BlockPos(Integer.MIN_VALUE, 5, 0),
                    new BlockPos(Integer.MIN_VALUE + 1, 5, 0)),
            SafePathPlanner.findPath(
                westEdge,
                new BlockPos(Integer.MIN_VALUE, 5, 0),
                new BlockPos(Integer.MIN_VALUE + 1, 5, 0),
                pos -> true
            ).orElseThrow()
        );
    }

}
