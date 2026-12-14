package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;
import com.gridlock.model.Intersection;
import com.gridlock.model.RoadRecord;
import com.gridlock.model.SignalState;
import com.gridlock.model.Vehicle;
import com.gridlock.model.VehicleState;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class Phase4SimulationTest {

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
    void adaptiveStrategyCutsEmptyGreenEarly() {
        RoadNetwork net = new RoadNetwork();
        net.addIntersection(new Intersection("A", 0, 0));
        net.addIntersection(new Intersection("B", 100, 0));
        net.addIntersection(new Intersection("C", 200, 0));
        net.addRoad(new RoadRecord("A", "B", 2, 5, false, false));
        net.addRoad(new RoadRecord("C", "B", 2, 5, false, false));

        // Put a queued vehicle on C_B while A_B (initial green) is empty
        DirectedRoad cb = net.getDirectedRoad("C_B");
        Vehicle v = new Vehicle("V1", "C", "B", 0);
        v.setRemainingRoute(List.of("C_B"));
        cb.enter(v);
        cb.moveToQueue(v);

        Signal signal = new Signal("B", net.getIncomingRoads("B"), new AdaptiveStrategy(), net);
        assertEquals("A_B", signal.getActiveApproach().getId());

        // After MIN_GREEN (4) ticks, AdaptiveStrategy should transition A_B to YELLOW early
        for (int t = 1; t < AdaptiveStrategy.MIN_GREEN; t++) {
            signal.tick(net);
            assertEquals(SignalState.GREEN, signal.getState());
        }
        signal.tick(net);
        assertEquals(SignalState.YELLOW, signal.getState());
    }

    @Test
    void runtimeClosureReroutesInTransitVehicles() {
        RoadNetwork net = buildDemoNetwork();
        VehicleGenerator gen = new VehicleGenerator(List.of("A"), List.of("C"), 1, 1, 42L);
        SimulationEngine engine = new SimulationEngine(net, gen, AdaptiveStrategy::new);

        // Advance 2 ticks: vehicle is now MOVING along A_B (originally planned via B_C)
        engine.tick();
        engine.tick();
        Vehicle v = engine.getVehicles().get(0);
        assertEquals("A_B", v.getCurrentRoadId());
        assertEquals(List.of("B_C"), v.getRemainingRoute());

        // Close B-C mid-simulation -> vehicle should immediately replan via B_E -> E_F -> F_C
        engine.setRoadClosed("B", "C", true);
        assertEquals(List.of("B_E", "E_F", "F_C"), v.getRemainingRoute());

        while (!engine.isEnded()) {
            engine.tick();
        }
        assertEquals(VehicleState.COMPLETED, v.getState());
    }

    @Test
    void gridlockDetectorFindsCircularWaitCycle() {
        // 4-node square loop A -> B -> C -> D -> A, capacity 1 on each road
        RoadNetwork net = new RoadNetwork();
        net.addIntersection(new Intersection("A", 0, 0));
        net.addIntersection(new Intersection("B", 100, 0));
        net.addIntersection(new Intersection("C", 100, 100));
        net.addIntersection(new Intersection("D", 0, 100));

        net.addRoad(new RoadRecord("A", "B", 1, 1, false, false));
        net.addRoad(new RoadRecord("B", "C", 1, 1, false, false));
        net.addRoad(new RoadRecord("C", "D", 1, 1, false, false));
        net.addRoad(new RoadRecord("D", "A", 1, 1, false, false));

        String[][] setup = {
                {"V1", "A_B", "B_C"},
                {"V2", "B_C", "C_D"},
                {"V3", "C_D", "D_A"},
                {"V4", "D_A", "A_B"}
        };

        for (String[] row : setup) {
            DirectedRoad road = net.getDirectedRoad(row[1]);
            Vehicle v = new Vehicle(row[0], road.getFrom(), "Z", 0);
            v.setRemainingRoute(List.of(row[1], row[2]));
            assertTrue(road.enter(v));
            v.pollNextRoadId();
            road.moveToQueue(v);
        }

        GridlockDetector detector = new GridlockDetector();
        Optional<List<String>> cycle = detector.detectCycle(net);
        assertTrue(cycle.isPresent());
        assertEquals(List.of("A_B", "B_C", "C_D", "D_A"), cycle.get());
    }
}