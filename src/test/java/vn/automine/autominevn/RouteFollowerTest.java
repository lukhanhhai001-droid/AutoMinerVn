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
        follower.setRoute(List.of(start, middle, goal));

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
        follower.setRoute(List.of(new BlockPos(3, 5, 3)));

        assertTrue(follower.hasRoute());
        assertTrue(follower.isComplete());
        assertNull(follower.nextWaypoint());
    }

    @Test
    void emptyOrNullRouteClearsFollower() {
        RouteFollower follower = new RouteFollower();
        follower.setRoute(List.of(new BlockPos(0, 5, 0), new BlockPos(1, 5, 0)));
        follower.setRoute(List.of());

        assertFalse(follower.hasRoute());
        assertFalse(follower.isComplete());
        assertNull(follower.nextWaypoint());

        follower.setRoute(null);
        assertFalse(follower.hasRoute());
    }
}
