package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;
import com.gridlock.model.Vehicle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class GridlockDetector {

    /**
     * Detects whether a circular wait cycle exists among congested roads.
     * A directed wait edge R1 -> R2 exists when R1 has a queued vehicle at its head
     * whose next road R2 is open but at full capacity (!R2.canAcceptEntry()).
     *
     * @return Optional containing the ordered list of road IDs in the detected gridlock cycle,
     *         or Optional.empty() if no cycle exists.
     */
    public Optional<List<String>> detectCycle(RoadNetwork network) {
        Map<String, String> waitNext = new HashMap<>();

        for (DirectedRoad road : network.getDirectedRoads().values()) {
            Vehicle head = road.peekQueue();
            if (head == null) {
                continue;
            }
            String nextRoadId = head.peekNextRoadId();
            if (nextRoadId == null) {
                continue;
            }
            DirectedRoad nextRoad = network.getDirectedRoad(nextRoadId);
            if (nextRoad != null && !nextRoad.isClosed() && !nextRoad.canAcceptEntry()) {
                waitNext.put(road.getId(), nextRoadId);
            }
        }

        // 0 = unvisited, 1 = visiting (in current DFS stack), 2 = visited
        Map<String, Integer> state = new HashMap<>();
        List<String> roadIds = new ArrayList<>(waitNext.keySet());
        Collections.sort(roadIds);

        for (String start : roadIds) {
            if (state.getOrDefault(start, 0) != 0) {
                continue;
            }
            List<String> path = new ArrayList<>();
            Map<String, Integer> indexInPath = new HashMap<>();
            String curr = start;

            while (curr != null && waitNext.containsKey(curr)) {
                int st = state.getOrDefault(curr, 0);
                if (st == 1) {
                    int cycleStart = indexInPath.get(curr);
                    return Optional.of(List.copyOf(path.subList(cycleStart, path.size())));
                }
                if (st == 2) {
                    break;
                }
                state.put(curr, 1);
                indexInPath.put(curr, path.size());
                path.add(curr);
                curr = waitNext.get(curr);
            }

            for (String node : path) {
                state.put(node, 2);
            }
        }

        return Optional.empty();
    }

    public boolean isGridlocked(RoadNetwork network) {
        return detectCycle(network).isPresent();
    }
}