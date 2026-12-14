package com.gridlock.engine;

import com.gridlock.model.Intersection;
import com.gridlock.model.RoadRecord;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RoutingTest {

    private RoadNetwork buildDemoNetwork() {
        RoadNetwork net = new RoadNetwork();
        net.addIntersection(new Intersection("A", 100, 100));
        net.addIntersection(new Intersection("B", 300, 100));
        net.addIntersection(new Intersection("C", 500, 100));
        net.addIntersection(new Intersection("D", 100, 300));
        net.addIntersection(new Intersection("E", 300, 300));
        net.addIntersection(new Intersection("F", 500, 300));

        net.addRoad(new RoadRecord("A", "B", 4, 6, true, false));
        net.addRoad(new RoadRecord("B", "C", 4, 6, true, false));
        net.addRoad(new RoadRecord("D", "E", 4, 6, true, false));
        net.addRoad(new RoadRecord("E", "F", 4, 6, true, false));
        net.addRoad(new RoadRecord("A", "D", 3, 6, true, false));
        net.addRoad(new RoadRecord("B", "E", 3, 6, true, false));
        net.addRoad(new RoadRecord("C", "F", 3, 6, true, false));
        return net;
    }

    @Test
    void shortestPathAndLexicographicTieBreak() {
        RoadNetwork net = buildDemoNetwork();
        RoutePlanner planner = new RoutePlanner(net);

        // A -> C shortest path is A_B -> B_C (cost 8)
        assertEquals(Optional.of(List.of("A_B", "B_C")), planner.findShortestPath("A", "C"));

        // A -> E has two equal-cost paths of cost 7:
        // [A_B, B_E] vs [A_D, D_E] -> lexicographically "A_B" < "A_D"
        assertEquals(Optional.of(List.of("A_B", "B_E")), planner.findShortestPath("A", "E"));
    }

    @Test
    void closedRoadReroutingAndUTurn() {
        RoadNetwork net = buildDemoNetwork();
        RoutePlanner planner = new RoutePlanner(net);

        // Close B-C; shortest A -> C becomes A_D -> D_E -> E_F -> F_C (cost 14)
        net.setRoadClosed("B", "C", true);
        assertEquals(
                Optional.of(List.of("A_B", "B_E", "E_F", "F_C")),
                planner.findShortestPath("A", "C"));
// U-turn test: vehicle arriving at B wanting C must turn back B_A -> A_D -> D_E -> E_F -> F_C
        net.setRoadClosed("B", "E", true);
        assertEquals(
                Optional.of(List.of("B_A", "A_D", "D_E", "E_F", "F_C")),
                planner.findShortestPath("B", "C"));
        net.setRoadClosed("B", "E", false);
        // Reopen B-C restores direct path
        net.setRoadClosed("C", "B", false);
        assertEquals(Optional.of(List.of("A_B", "B_C")), planner.findShortestPath("A", "C"));
    }

    @Test
    void unreachableDestinationAndValidation() {
        RoadNetwork net = new RoadNetwork();
        net.addIntersection(new Intersection("A", 0, 0));
        net.addIntersection(new Intersection("B", 100, 0));
        net.addIntersection(new Intersection("Z", 200, 0));
        net.addRoad(new RoadRecord("A", "B", 5, 5, false, false));

        RoutePlanner planner = new RoutePlanner(net);

        // One-way A -> B means B -> A is unreachable
        assertEquals(Optional.empty(), planner.findShortestPath("B", "A"));
        // Disconnected node Z is unreachable
        assertEquals(Optional.empty(), planner.findShortestPath("A", "Z"));
        // Origin equals destination is rejected
        assertThrows(IllegalArgumentException.class, () -> planner.findShortestPath("A", "A"));
        // Duplicate unordered road is rejected
        assertThrows(IllegalArgumentException.class,
                () -> net.addRoad(new RoadRecord("B", "A", 3, 5, false, false)));
    }
}
