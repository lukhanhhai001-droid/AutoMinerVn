package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Small deterministic route cursor. It never moves the player: the client
 * controller must validate the live world and perform ordinary movement.
 */
public final class RouteFollower {
    private List<BlockPos> route = List.of();
    private int nextIndex;

    public void setRoute(List<BlockPos> newRoute) {
        if (newRoute == null || newRoute.isEmpty()) {
            clear();
            return;
        }
        route = List.copyOf(newRoute);
        nextIndex = Math.min(1, route.size());
    }

    public void clear() {
        route = List.of();
        nextIndex = 0;
    }

    public boolean hasRoute() {
        return !route.isEmpty();
    }

    public boolean isComplete() {
        return hasRoute() && nextIndex >= route.size();
    }

    public BlockPos nextWaypoint() {
        return hasRoute() && !isComplete() ? route.get(nextIndex) : null;
    }

    /**
     * Advances only when the caller confirms the player reached the exact
     * next waypoint. Unexpected positions never silently skip route nodes.
     */
    public boolean confirmReached(BlockPos actualFeetPosition) {
        BlockPos expected = nextWaypoint();
        if (expected == null || actualFeetPosition == null
                || !expected.equals(actualFeetPosition)) {
            return false;
        }
        nextIndex++;
        return true;
    }

    public int nextIndex() {
        return nextIndex;
    }

    public int routeLength() {
        return route.size();
    }
}
