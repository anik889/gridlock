package com.gridlock;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SimulationEngineTest {

    @Test
    void dijkstraFindsShortestRouteAndAvoidsClosedRoads() {
        TrafficNetwork net = new TrafficNetwork();
        // Default A -> B (3) -> C (3) has total cost 6
        assertEquals(List.of("A", "B", "C"), net.findRoute("A", "C"));

        // Close B -> C; shortest open route becomes A -> B -> F -> C (3 + 5 + 4 = 12)
        net.getRoad("B", "C").setClosed(true);
        assertEquals(List.of("A", "B", "F", "C"), net.findRoute("A", "C"));
    }

    @Test
    void adaptiveSignalScalesGreenTimeWithQueueSize() {
        SimulationEngine engine = new SimulationEngine(new Random(42L));
        engine.setAutoSpawn(false);
        engine.setSignalMode(SimulationEngine.SignalMode.ADAPTIVE);

        // No waiting vehicles -> baseline 5 ticks
        assertEquals(5, engine.getGreenDurationForDirection("A", true));

        // Add 2 vehicles starting at A heading horizontally to B
        assertTrue(engine.addVehicle("A", "B"));
        assertTrue(engine.addVehicle("A", "C"));
        assertEquals(2, engine.getHorizontalWaitingCount("A"));
        assertEquals(9, engine.getGreenDurationForDirection("A", true));

        // Fixed mode ignores queues and returns 8 ticks
        engine.setSignalMode(SimulationEngine.SignalMode.FIXED);
        assertEquals(8, engine.getGreenDurationForDirection("A", true));
    }

    @Test
    void vehiclesRerouteAndCompleteTripsWhenRoadClosesMidSimulation() {
        SimulationEngine engine = new SimulationEngine(new Random(7L));
        engine.setAutoSpawn(false);
        assertTrue(engine.addVehicle("A", "C"));

        // Step once so vehicle enters A-B
        engine.tick();
        assertEquals(1, engine.getActiveVehicles());

        // Close B-C in both directions while vehicle is in transit
        engine.toggleRoadClosure("B-C");
        assertTrue(engine.getNetwork().getRoad("B", "C").isClosed());
        assertTrue(engine.getNetwork().getRoad("C", "B").isClosed());

        for (int i = 0; i < 40 && engine.getCompletedVehicles() == 0; i++) {
            engine.tick();
        }
        assertEquals(1, engine.getCompletedVehicles());
        assertEquals(0, engine.getActiveVehicles());
    }

    @Test
    void gridlockDetectorIdentifiesCircularWaitLoop() {
        SimulationEngine engine = new SimulationEngine(new Random(1L));
        engine.setAutoSpawn(false);
        TrafficNetwork net = engine.getNetwork();
        net.clearAll();

        net.addIntersection("A", 100, 100);
        net.addIntersection("B", 300, 100);
        net.addIntersection("C", 300, 300);
        net.addIntersection("D", 100, 300);

        // Capacity 1 one-way ring A -> B -> C -> D -> A
        net.addRoad("A", "B", 5, 1);
        net.addRoad("B", "C", 5, 1);
        net.addRoad("C", "D", 5, 1);
        net.addRoad("D", "A", 5, 1);

        // Place 4 vehicles moving on each edge so every road is at full capacity (1/1)
        assertTrue(engine.addVehicle("A", "C"));
        assertTrue(engine.addVehicle("B", "D"));
        assertTrue(engine.addVehicle("C", "A"));
        assertTrue(engine.addVehicle("D", "B"));
        engine.tick(); // A->B and C->D enter (horizontal green)

        // Advance until vertical turns green and B->C, D->A also enter
        for (int t = 0; t < 10; t++) {
            engine.tick();
        }

        // Now add 4 waiting vehicles blocked by the full outgoing roads
        assertTrue(engine.addVehicle("A", "B"));
        assertTrue(engine.addVehicle("B", "C"));
        assertTrue(engine.addVehicle("C", "D"));
        assertTrue(engine.addVehicle("D", "A"));

        List<String> cycle = engine.detectGridlockCycle();
        assertFalse(cycle.isEmpty());
        assertEquals(cycle.get(0), cycle.get(cycle.size() - 1));
    }
}
