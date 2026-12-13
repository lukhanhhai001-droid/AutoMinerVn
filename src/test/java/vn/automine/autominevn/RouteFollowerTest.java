package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RouteFollowerTest {
    @Test
    void followsWaypointsOnlyAfterExactPositionConfirmation() {
        RouteFollower follower = new RouteFollower();
        BlockPos start = new BlockPos(0, 5, 0);
        BlockPos middle = new BlockPos(1, 5, 0);
        BlockPos goal = new BlockPos(2, 5, 0);
        assertTrue(follower.setRoute(List.of(start, middle, goal)));

        assertEquals(middle, follower.nextWaypoint());
        assertFalse(follower.confirmReached(goal));
        assertEquals(middle, follower.nextWaypoint());
        assertTrue(follower.confirmReached(middle));
        assertEquals(goal, follower.nextWaypoint());
        assertTrue(follower.confirmReached(goal));
        assertTrue(follower.isComplete());
        assertNull(follower.nextWaypoint());
    }

    @Test
    void singlePositionRouteIsAlreadyComplete() {
        RouteFollower follower = new RouteFollower();
        assertTrue(follower.setRoute(List.of(new BlockPos(3, 5, 3))));

        assertTrue(follower.hasRoute());
        assertTrue(follower.isComplete());
        assertNull(follower.nextWaypoint());
    }

    @Test
    void emptyOrNullRouteClearsFollower() {
        RouteFollower follower = new RouteFollower();
        assertTrue(follower.setRoute(List.of(new BlockPos(0, 5, 0), new BlockPos(1, 5, 0))));
        assertTrue(follower.setRoute(List.of()));

        assertFalse(follower.hasRoute());
        assertFalse(follower.isComplete());
        assertNull(follower.nextWaypoint());

        assertFalse(follower.setRoute(null));
        assertFalse(follower.hasRoute());
    }

    @Test
    void rejectsNonAdjacentOrVerticalWaypoints() {
        RouteFollower follower = new RouteFollower();
        assertFalse(follower.setRoute(List.of(
            new BlockPos(0, 5, 0), new BlockPos(2, 5, 0)
        )));
        assertFalse(follower.hasRoute());

        assertFalse(follower.setRoute(List.of(
            new BlockPos(0, 5, 0), new BlockPos(0, 6, 0)
        )));
        assertFalse(follower.hasRoute());
    }


    @Test
    void allowsCardinalOneBlockSlopeForLayerTransition() {
        RouteFollower follower = new RouteFollower();
        BlockPos start = new BlockPos(0, 5, 0);
        BlockPos lower = new BlockPos(1, 4, 0);
        assertTrue(follower.setRoute(List.of(start, lower)));
        assertEquals(lower, follower.nextWaypoint());
        assertTrue(follower.confirmReached(lower));
        assertTrue(follower.isComplete());
    }

    @Test
    void routeSnapshotDoesNotChangeWhenCallerMutatesInputList() {
        RouteFollower follower = new RouteFollower();
        var mutableRoute = new java.util.ArrayList<>(List.of(
            new BlockPos(0, 5, 0), new BlockPos(1, 5, 0), new BlockPos(2, 5, 0)
        ));
        assertTrue(follower.setRoute(mutableRoute));

        mutableRoute.set(1, new BlockPos(100, 5, 100));
        mutableRoute.clear();

        assertEquals(new BlockPos(1, 5, 0), follower.nextWaypoint());
        assertEquals(3, follower.routeLength());
    }

    @Test
    void rejectsExtremeCoordinateJumpWithoutIntegerOverflow() {
        RouteFollower follower = new RouteFollower();
        assertFalse(follower.setRoute(List.of(
            new BlockPos(Integer.MIN_VALUE, 5, 0),
            new BlockPos(Integer.MAX_VALUE, 5, 0)
        )));
        assertFalse(follower.hasRoute());
    }

}
