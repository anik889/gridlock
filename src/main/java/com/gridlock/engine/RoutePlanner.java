package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;

public class RoutePlanner {
    private final RoadNetwork network;

    public RoutePlanner(RoadNetwork network) {
        this.network = Objects.requireNonNull(network, "network must not be null");
    }

    public Optional<List<String>> findShortestPath(String origin, String destination) {
        if (origin == null || destination == null || origin.equals(destination)) {
            throw new IllegalArgumentException("Origin and destination must be non-null and distinct.");
        }
        if (!network.hasIntersection(origin) || !network.hasIntersection(destination)) {
            return Optional.empty();
        }

        Map<String, PathState> best = new HashMap<>();
        PriorityQueue<PathState> queue = new PriorityQueue<>(
                Comparator.comparingInt((PathState p) -> p.cost)
                        .thenComparing(p -> p.roadIds, RoutePlanner::compareRoadLists));

        PathState start = new PathState(origin, 0, List.of());
        best.put(origin, start);
        queue.add(start);

        while (!queue.isEmpty()) {
            PathState current = queue.poll();
            PathState recorded = best.get(current.node);
            if (recorded != null && compareStates(current, recorded) > 0) {
                continue;
            }
            if (current.node.equals(destination)) {
                return Optional.of(current.roadIds);
            }

            for (DirectedRoad edge : network.getOutgoingRoads(current.node)) {
                if (edge.isClosed()) {
                    continue;
                }
                int nextCost = current.cost + edge.getTravelTicks();
                List<String> nextRoads = new ArrayList<>(current.roadIds.size() + 1);
                nextRoads.addAll(current.roadIds);
                nextRoads.add(edge.getId());
                List<String> immutableRoads = List.copyOf(nextRoads);

                PathState candidate = new PathState(edge.getTo(), nextCost, immutableRoads);
                PathState existing = best.get(edge.getTo());
                if (existing == null || compareStates(candidate, existing) < 0) {
                    best.put(edge.getTo(), candidate);
                    queue.add(candidate);
                }
            }
        }
        return Optional.empty();
    }

    private static int compareStates(PathState a, PathState b) {
        int costCmp = Integer.compare(a.cost, b.cost);
        return costCmp != 0 ? costCmp : compareRoadLists(a.roadIds, b.roadIds);
    }

    private static int compareRoadLists(List<String> a, List<String> b) {
        int limit = Math.min(a.size(), b.size());
        for (int i = 0; i < limit; i++) {
            int cmp = a.get(i).compareTo(b.get(i));
            if (cmp != 0) {
                return cmp;
            }
        }
        return Integer.compare(a.size(), b.size());
    }

    private record PathState(String node, int cost, List<String> roadIds) {
    }
}