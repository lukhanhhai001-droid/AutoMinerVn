package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.BiPredicate;

/**
 * Bounded horizontal route planner for a single walking level.
 *
 * The caller supplies a predicate that must reject blocked, hazardous, or
 * otherwise unsafe feet positions. This class only plans coordinates; it does
 * not move the player or interact with a server.
 */
public final class SafePathPlanner {
    public static final int MAX_VISITED_NODES = 50_000;

    // Fixed order makes routes deterministic between runs.
    private static final int[][] DIRECTIONS = {
        {1, 0}, {-1, 0}, {0, 1}, {0, -1}
    };

    private SafePathPlanner() {}

    /**
     * Finds a shortest four-direction horizontal path at start Y.
     * Returned path includes both start and goal. Empty means invalid,
     * unreachable, or beyond the search safety limit.
     */
    public static Optional<List<BlockPos>> findPath(
        AreaSelection area,
        BlockPos start,
        BlockPos goal,
        Predicate<BlockPos> isSafe
    ) {
        return findPath(area, start, goal, isSafe, (from, to) -> true);
    }

    /**
     * Finds a path while validating each individual transition as well as
     * each destination tile. The step predicate can reject edges that are
     * not traversable even when both endpoint tiles are individually safe.
     */
    public static Optional<List<BlockPos>> findPath(
        AreaSelection area,
        BlockPos start,
        BlockPos goal,
        Predicate<BlockPos> isSafe,
        BiPredicate<BlockPos, BlockPos> canStep
    ) {
        if (area == null || !area.isComplete() || start == null || goal == null
                || isSafe == null || canStep == null) {
            return Optional.empty();
        }
        if (start.getY() != goal.getY() || !area.contains(start) || !area.contains(goal)) {
            return Optional.empty();
        }

        BlockPos origin = start.toImmutable();
        BlockPos destination = goal.toImmutable();
        if (!isSafe.test(origin) || !isSafe.test(destination)) return Optional.empty();
        if (origin.equals(destination)) return Optional.of(List.of(origin));

        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Map<BlockPos, BlockPos> previous = new HashMap<>();
        queue.add(origin);
        previous.put(origin, null);

        while (!queue.isEmpty() && previous.size() <= MAX_VISITED_NODES) {
            BlockPos current = queue.removeFirst();
            for (int[] direction : DIRECTIONS) {
                // BlockPos.add uses int arithmetic; reject a step that would
                // wrap across the world's coordinate integer boundary.
                long nextX = (long) current.getX() + direction[0];
                long nextZ = (long) current.getZ() + direction[1];
                if (nextX < Integer.MIN_VALUE || nextX > Integer.MAX_VALUE
                        || nextZ < Integer.MIN_VALUE || nextZ > Integer.MAX_VALUE) continue;
                BlockPos next = new BlockPos((int) nextX, current.getY(), (int) nextZ);
                if (!area.contains(next) || previous.containsKey(next)
                        || !isSafe.test(next) || !canStep.test(current, next)) continue;

                // Never exceed the configured search budget, even when
                // the current node has several unvisited neighbors.
                if (previous.size() >= MAX_VISITED_NODES) {
                    return Optional.empty();
                }
                previous.put(next, current);
                if (next.equals(destination)) {
                    return Optional.of(reconstruct(previous, destination));
                }
                queue.addLast(next);
            }
        }
        return Optional.empty();
    }

    private static List<BlockPos> reconstruct(Map<BlockPos, BlockPos> previous, BlockPos goal) {
        List<BlockPos> path = new ArrayList<>();
        BlockPos cursor = goal;
        while (cursor != null) {
            path.add(cursor);
            cursor = previous.get(cursor);
        }
        Collections.reverse(path);
        return List.copyOf(path);
    }
}
