package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic route cursor. It never moves the player: the client
 * controller must validate the live world and perform ordinary movement.
 */
public final class RouteFollower {
    private List<BlockPos> route = List.of();
    private int nextIndex;

    /**
     * Installs a contiguous route of cardinal steps, including one-block slopes. Invalid routes clear the
     * old route and return false, preventing a caller from following malformed
     * or vertically discontinuous waypoints.
     */
    public boolean setRoute(List<BlockPos> newRoute) {
        if (newRoute == null || newRoute.isEmpty()) {
            clear();
            return newRoute != null;
        }

        List<BlockPos> copy = new ArrayList<>(newRoute.size());
        for (BlockPos point : newRoute) {
            if (point == null) {
                clear();
                return false;
            }
            copy.add(point.toImmutable());
        }
        for (int i = 1; i < copy.size(); i++) {
            BlockPos from = copy.get(i - 1);
            BlockPos to = copy.get(i);
            long dx = Math.abs((long) from.getX() - to.getX());
            long dz = Math.abs((long) from.getZ() - to.getZ());
            long distance = dx + dz;
            long dy = Math.abs((long) from.getY() - to.getY());
            if (dy > 1L || distance != 1L) {
                clear();
                return false;
            }
        }

        route = List.copyOf(copy);
        nextIndex = Math.min(1, route.size());
        return true;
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
