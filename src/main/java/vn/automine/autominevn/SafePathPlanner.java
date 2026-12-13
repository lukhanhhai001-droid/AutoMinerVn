package vn.automine.autominevn;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Comparator;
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
    // Each edge moves exactly one cardinal horizontal block. For each
    // direction, allow level travel, a one-block rise, or a one-block drop.
    // Diagonal edges are deliberately excluded because RouteFollower and
    // vanilla walking both require cardinal waypoints.
    private static final int[][] DIRECTIONS = {
        {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0},
        {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1},
        {0, 1, 1}, {0, 1, -1}, {0, -1, 1}, {0, -1, -1}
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
        return findPathWithinBounds(start, goal,
            area.minX(), area.maxX(), area.minZ(), area.maxZ(),
            feet -> area.contains(feet) && isSafe.test(feet),
            (from, to) -> area.contains(from) && area.contains(to) && canStep.test(from, to));
    }

    /**
     * Finds a bounded route with cardinal horizontal steps and at most one
     * block of elevation change per step. Used to approach targets on lower layers.
     */
    public static Optional<List<BlockPos>> findPathWithinBounds(
        BlockPos start, BlockPos goal,
        int minX, int maxX, int minZ, int maxZ,
        Predicate<BlockPos> isSafe,
        BiPredicate<BlockPos, BlockPos> canStep
    ) {
        if (start == null || goal == null || isSafe == null || canStep == null
                || start.getX() < minX || start.getX() > maxX
                || start.getZ() < minZ || start.getZ() > maxZ
                || goal.getX() < minX || goal.getX() > maxX
                || goal.getZ() < minZ || goal.getZ() > maxZ) {
            return Optional.empty();
        }
        // Keep the vertical search corridor wide enough to route over a ridge
        // or descend into a shallow excavation. The node budget remains the
        // hard CPU/memory guard, so this does not create an unbounded search.
        int minY = (int)Math.max(Integer.MIN_VALUE,
            (long)Math.min(start.getY(), goal.getY()) - 16L);
        int maxY = (int)Math.min(Integer.MAX_VALUE,
            (long)Math.max(start.getY(), goal.getY()) + 16L);
        BlockPos origin = start.toImmutable();
        BlockPos destination = goal.toImmutable();
        if (!isSafe.test(origin) || !isSafe.test(destination)) return Optional.empty();
        if (origin.equals(destination)) return Optional.of(List.of(origin));

        // A* explores toward the goal instead of expanding a broad BFS
        // wavefront. This makes long approaches much quicker while preserving
        // the same bounded node budget and live safety checks.
        PriorityQueue<PathNode> open = new PriorityQueue<>(
            Comparator.comparingInt(PathNode::estimate)
                .thenComparingInt(PathNode::cost)
                .thenComparingLong(PathNode::order));
        Map<BlockPos, BlockPos> previous = new HashMap<>();
        Map<BlockPos, Integer> costs = new HashMap<>();
        long order = 0L;
        open.add(new PathNode(origin, 0, manhattan(origin, destination), order++));
        previous.put(origin, null);
        costs.put(origin, 0);

        while (!open.isEmpty() && costs.size() <= MAX_VISITED_NODES) {
            PathNode entry = open.poll();
            BlockPos current = entry.position();
            if (entry.cost() != costs.getOrDefault(current, Integer.MAX_VALUE)) continue;
            if (current.equals(destination)) {
                return Optional.of(reconstruct(previous, destination));
            }

            for (int[] direction : DIRECTIONS) {
                long nextX = (long) current.getX() + direction[0];
                long nextZ = (long) current.getZ() + direction[1];
                int nextY = current.getY() + direction[2];
                if (nextX < Integer.MIN_VALUE || nextX > Integer.MAX_VALUE
                        || nextZ < Integer.MIN_VALUE || nextZ > Integer.MAX_VALUE) continue;
                BlockPos next = new BlockPos((int) nextX, nextY, (int) nextZ);
                if (nextX < minX || nextX > maxX || nextZ < minZ || nextZ > maxZ
                        || nextY < minY || nextY > maxY
                        || !isSafe.test(next) || !canStep.test(current, next)) continue;

                int nextCost = entry.cost() + 1;
                if (nextCost >= costs.getOrDefault(next, Integer.MAX_VALUE)) continue;
                if (!costs.containsKey(next) && costs.size() >= MAX_VISITED_NODES) {
                    return Optional.empty();
                }
                costs.put(next, nextCost);
                previous.put(next, current);
                open.add(new PathNode(next, nextCost,
                    nextCost + manhattan(next, destination), order++));
            }
        }
        return Optional.empty();
    }

    private static int manhattan(BlockPos a, BlockPos b) {
        // Each route edge moves one horizontal block and may change Y by
        // one at the same time. max(horizontal, vertical) is therefore an
        // admissible lower bound; summing all three axes overestimates and
        // can make A* choose a needlessly poor route around slopes.
        long horizontal = Math.abs((long)a.getX() - b.getX())
            + Math.abs((long)a.getZ() - b.getZ());
        long vertical = Math.abs((long)a.getY() - b.getY());
        return (int)Math.min(Integer.MAX_VALUE / 4L, Math.max(horizontal, vertical));
    }

    private record PathNode(BlockPos position, int cost, int estimate, long order) {}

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
