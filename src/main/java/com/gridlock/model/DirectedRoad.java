package com.gridlock.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

public class DirectedRoad {
    private final String id;
    private final String from;
    private final String to;
    private final int travelTicks;
    private final int capacity;
    private boolean closed;

    private final List<Vehicle> movingVehicles;
    private final Deque<Vehicle> queuedVehicles;

    public DirectedRoad(String from, String to, int travelTicks, int capacity, boolean closed) {
        if (!Intersection.isValidId(from) || !Intersection.isValidId(to)) {
            throw new IllegalArgumentException("Endpoints must be valid intersection IDs.");
        }
        if (from.equals(to)) {
            throw new IllegalArgumentException("Self-loops are not allowed.");
        }
        if (travelTicks < RoadRecord.MIN_TRAVEL_TICKS || travelTicks > RoadRecord.MAX_TRAVEL_TICKS) {
            throw new IllegalArgumentException("Invalid travelTicks: " + travelTicks);
        }
        if (capacity < RoadRecord.MIN_CAPACITY || capacity > RoadRecord.MAX_CAPACITY) {
            throw new IllegalArgumentException("Invalid capacity: " + capacity);
        }
        this.id = buildId(from, to);
        this.from = from;
        this.to = to;
        this.travelTicks = travelTicks;
        this.capacity = capacity;
        this.closed = closed;
        this.movingVehicles = new ArrayList<>();
        this.queuedVehicles = new ArrayDeque<>();
    }

    public static String buildId(String from, String to) {
        return from + "_" + to;
    }

    public String getId() {
        return id;
    }

    public String getFrom() {
        return from;
    }

    public String getTo() {
        return to;
    }

    public int getTravelTicks() {
        return travelTicks;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isClosed() {
        return closed;
    }

    public void setClosed(boolean closed) {
        this.closed = closed;
    }

    public int getOccupancy() {
        return movingVehicles.size() + queuedVehicles.size();
    }

    public int getFreeSpace() {
        return capacity - getOccupancy();
    }

    public boolean hasFreeSpace() {
        return getOccupancy() < capacity;
    }

    public boolean canAcceptEntry() {
        return !closed && hasFreeSpace();
    }

    public boolean enter(Vehicle vehicle) {
        Objects.requireNonNull(vehicle, "vehicle must not be null");
        if (!canAcceptEntry()) {
            return false;
        }
        movingVehicles.add(vehicle);
        vehicle.setCurrentRoadId(id);
        vehicle.setCurrentNodeId(null);
        vehicle.setRemainingTicks(travelTicks);
        vehicle.setState(VehicleState.MOVING);
        return true;
    }

    public void moveToQueue(Vehicle vehicle) {
        Objects.requireNonNull(vehicle, "vehicle must not be null");
        if (!movingVehicles.remove(vehicle)) {
            throw new IllegalStateException("Vehicle " + vehicle.getId() + " is not moving on road " + id);
        }
        queuedVehicles.addLast(vehicle);
        vehicle.setCurrentNodeId(to);
        vehicle.setState(VehicleState.QUEUED);
    }

    public void removeMovingVehicle(Vehicle vehicle) {
        if (!movingVehicles.remove(vehicle)) {
            throw new IllegalStateException("Vehicle " + vehicle.getId() + " is not moving on road " + id);
        }
        vehicle.setCurrentRoadId(null);
    }

    public Vehicle peekQueue() {
        return queuedVehicles.peekFirst();
    }

    public Vehicle pollQueue() {
        Vehicle head = queuedVehicles.pollFirst();
        if (head != null) {
            head.setCurrentRoadId(null);
        }
        return head;
    }

    public boolean removeQueuedVehicle(Vehicle vehicle) {
        boolean removed = queuedVehicles.remove(vehicle);
        if (removed) {
            vehicle.setCurrentRoadId(null);
        }
        return removed;
    }

    public int getQueueLength() {
        return queuedVehicles.size();
    }

    public int getMovingCount() {
        return movingVehicles.size();
    }

    public List<Vehicle> getMovingVehicles() {
        return List.copyOf(movingVehicles);
    }

    public List<Vehicle> getQueuedVehicles() {
        return List.copyOf(queuedVehicles);
    }

    public double getOccupancyRatio() {
        return (double) getOccupancy() / capacity;
    }
}