package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;
import com.gridlock.model.Intersection;
import com.gridlock.model.RoadRecord;
import com.gridlock.model.SignalState;
import com.gridlock.model.Vehicle;
import com.gridlock.model.VehicleState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FixedSimulationTest {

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
    void goldenTestAllOpenFixed() {
        RoadNetwork net = buildDemoNetwork();
        VehicleGenerator gen = new VehicleGenerator(List.of("A"), List.of("C"), 1, 1, 42L);
        SimulationEngine engine = new SimulationEngine(net, gen, FixedTimeStrategy::new);

        while (!engine.isEnded()) {
            engine.tick();
        }

        assertEquals(9, engine.getClock());
        Vehicle v = engine.getVehicles().get(0);
        assertEquals(VehicleState.COMPLETED, v.getState());
        assertEquals(9, v.getCompletionTick());
        assertEquals(8, v.getDrivingTicks());
        assertEquals(0, v.getWaitingTicks());
        assertEquals(v.getCompletionTick() - v.getCreationTick(), v.getDrivingTicks() + v.getWaitingTicks());
    }

    @Test
    void goldenTestBCClosedFromStartFixed() {
        RoadNetwork net = buildDemoNetwork();
        net.setRoadClosed("B", "C", true);
        VehicleGenerator gen = new VehicleGenerator(List.of("A"), List.of("C"), 1, 1, 42L);
        SimulationEngine engine = new SimulationEngine(net, gen, FixedTimeStrategy::new);

        while (!engine.isEnded()) {
            engine.tick();
        }

        assertEquals(16, engine.getClock());
        Vehicle v = engine.getVehicles().get(0);
        assertEquals(VehicleState.COMPLETED, v.getState());
        assertEquals(17, v.getCompletionTick());
        assertEquals(14, v.getDrivingTicks());
        assertEquals(2, v.getWaitingTicks());
        assertEquals(v.getCompletionTick() - v.getCreationTick(), v.getDrivingTicks() + v.getWaitingTicks());
    }

    @Test
    void signalStateDurationsExact() {
        RoadNetwork net = new RoadNetwork();
        net.addIntersection(new Intersection("A", 0, 0));
        net.addIntersection(new Intersection("B", 100, 0));
        net.addIntersection(new Intersection("C", 200, 0));
        net.addRoad(new RoadRecord("A", "B", 2, 5, false, false));
        net.addRoad(new RoadRecord("C", "B", 2, 5, false, false));

        Signal signal = new Signal("B", net.getIncomingRoads("B"), new FixedTimeStrategy(), net);
        assertEquals("A_B", signal.getActiveApproach().getId());
        assertEquals(SignalState.GREEN, signal.getState());

        // Ticks 1..9 stay GREEN; tick 10 transitions to YELLOW
        for (int t = 1; t <= 9; t++) {
            signal.tick(net);
            assertEquals(SignalState.GREEN, signal.getState());
        }
        signal.tick(net);
        assertEquals(SignalState.YELLOW, signal.getState());

        // 2 ticks in YELLOW -> ALL_RED
        signal.tick(net);
        assertEquals(SignalState.YELLOW, signal.getState());
        signal.tick(net);
        assertEquals(SignalState.ALL_RED, signal.getState());

        // 1 tick in ALL_RED -> next approach GREEN
        signal.tick(net);
        assertEquals(SignalState.GREEN, signal.getState());
        assertEquals("C_B", signal.getActiveApproach().getId());
    }

    @Test
    void conservationCapacityAndDeterminism() {
        RoadNetwork net1 = buildDemoNetwork();
        VehicleGenerator gen1 = new VehicleGenerator(List.of("A", "D"), List.of("C", "F"), 2, 40, 99L);
        SimulationEngine engine1 = new SimulationEngine(net1, gen1, FixedTimeStrategy::new);

        while (!engine1.isEnded()) {
            engine1.tick();
            Statistics.TickSnapshot snap = engine1.getStatistics().getLatest();
            assertEquals(snap.generated(),
                    snap.completed() + snap.moving() + snap.queued() + snap.pending() + snap.blocked());
            for (DirectedRoad r : net1.getDirectedRoads().values()) {
                assertTrue(r.getOccupancy() <= r.getCapacity());
            }
        }

        for (Vehicle v : engine1.getVehicles()) {
            if (v.getState() == VehicleState.COMPLETED) {
                assertEquals(v.getCompletionTick() - v.getCreationTick(), v.getDrivingTicks() + v.getWaitingTicks());
            }
        }

        // Run a second identical engine and verify bit-identical results
        RoadNetwork net2 = buildDemoNetwork();
        VehicleGenerator gen2 = new VehicleGenerator(List.of("A", "D"), List.of("C", "F"), 2, 40, 99L);
        SimulationEngine engine2 = new SimulationEngine(net2, gen2, FixedTimeStrategy::new);
        while (!engine2.isEnded()) {
            engine2.tick();
        }

        assertEquals(engine1.getClock(), engine2.getClock());
        assertEquals(engine1.getStatistics().getLatest(), engine2.getStatistics().getLatest());
    }
}