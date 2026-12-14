package com.gridlock.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DomainModelTest {

    @Test
    void intersectionValidationAndCoordinates() {
        Intersection a = new Intersection("A1", 100.0, 200.0);
        assertEquals("A1", a.getId());
        assertEquals(100.0, a.getX());
        assertEquals(200.0, a.getY());

        a.setX(150.0);
        a.setY(250.0);
        assertEquals(150.0, a.getX());
        assertEquals(250.0, a.getY());

        assertThrows(IllegalArgumentException.class, () -> new Intersection("", 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Intersection("A_1", 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Intersection("A-1", 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Intersection(null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Intersection("A", Double.NaN, 0));
    }

    @Test
    void roadRecordValidation() {
        RoadRecord record = new RoadRecord("A", "B", 4, 6, true, false);
        assertEquals("A", record.getFrom());
        assertEquals("B", record.getTo());
        assertEquals(4, record.getTravelTicks());
        assertEquals(6, record.getCapacity());
        assertTrue(record.isTwoWay());
        assertFalse(record.isClosed());
        assertTrue(record.connectsUnordered("B", "A"));

        assertThrows(IllegalArgumentException.class, () -> new RoadRecord("A", "A", 4, 6, true, false));
        assertThrows(IllegalArgumentException.class, () -> new RoadRecord("A", "B", 0, 6, true, false));
        assertThrows(IllegalArgumentException.class, () -> new RoadRecord("A", "B", 101, 6, true, false));
        assertThrows(IllegalArgumentException.class, () -> new RoadRecord("A", "B", 4, 0, true, false));
        assertThrows(IllegalArgumentException.class, () -> new RoadRecord("A", "B", 4, 101, true, false));
    }

    @Test
    void directedRoadCapacityQueueAndClosureEnforcement() {
        DirectedRoad road = new DirectedRoad("A", "B", 3, 2, false);
        assertEquals("A_B", road.getId());
        assertEquals(2, road.getFreeSpace());

        Vehicle v1 = new Vehicle(1, "A", "C", 1);
        Vehicle v2 = new Vehicle(2, "A", "C", 2);
        Vehicle v3 = new Vehicle(3, "A", "C", 3);

        assertTrue(road.enter(v1));
        assertEquals(VehicleState.MOVING, v1.getState());
        assertEquals(3, v1.getRemainingTicks());
        assertEquals("A_B", v1.getCurrentRoadId());
        assertEquals(1, road.getOccupancy());

        // Moving v1 to queue still uses 1 unit of road capacity
        road.moveToQueue(v1);
        assertEquals(VehicleState.QUEUED, v1.getState());
        assertEquals("B", v1.getCurrentNodeId());
        assertEquals(1, road.getOccupancy());
        assertEquals(1, road.getQueueLength());
        assertEquals(0, road.getMovingCount());

        // Second vehicle fills capacity (1 queued + 1 moving = 2)
        assertTrue(road.enter(v2));
        assertEquals(2, road.getOccupancy());
        assertFalse(road.hasFreeSpace());

        // Third vehicle rejected when full
        assertFalse(road.enter(v3));
        assertEquals(VehicleState.PENDING, v3.getState());

        // FIFO queue release frees capacity
        assertSame(v1, road.pollQueue());
        assertNull(v1.getCurrentRoadId());
        assertEquals(1, road.getOccupancy());

        // Closed road rejects new vehicles even with free space
        road.setClosed(true);
        assertFalse(road.enter(v3));
    }

    @Test
    void vehicleRouteAndTickTracking() {
        Vehicle v = new Vehicle(1, "A", "D", 1);
        v.setRemainingRoute(List.of("A_B", "B_C", "C_D"));
        assertTrue(v.hasRemainingRoute());
        assertEquals("A_B", v.peekNextRoadId());
        assertEquals("A_B", v.pollNextRoadId());
        assertEquals(List.of("B_C", "C_D"), v.getRemainingRoute());

        v.setRemainingTicks(2);
        v.decrementRemainingTicks();
        v.incrementDrivingTicks();
        v.incrementWaitingTicks();
        assertEquals(1, v.getRemainingTicks());
        assertEquals(1, v.getDrivingTicks());
        assertEquals(1, v.getWaitingTicks());
    }
}