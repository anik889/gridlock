package com.gridlock.model;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

public class Vehicle {
    private final int id;
    private final String origin;
    private final String destination;
    private final int creationTick;

    private VehicleState state;
    private final Deque<String> remainingRoute;
    private String currentRoadId;
    private String currentNodeId;
    private int remainingTicks;
    private int completionTick;
    private int drivingTicks;
    private int waitingTicks;

    public Vehicle(int id, String origin, String destination, int creationTick) {
        if (id <= 0) {
            throw new IllegalArgumentException("Vehicle ID must be positive.");
        }
        if (!Intersection.isValidId(origin) || !Intersection.isValidId(destination)) {
            throw new IllegalArgumentException("Origin and destination must be valid intersection IDs.");
        }
        if (origin.equals(destination)) {
            throw new IllegalArgumentException("Origin and destination must differ.");
        }
        this.id = id;
        this.origin = origin;
        this.destination = destination;
        this.creationTick = creationTick;
        this.state = VehicleState.PENDING;
        this.remainingRoute = new ArrayDeque<>();
        this.currentNodeId = origin;
        this.completionTick = -1;
    }

    public int getId() {
        return id;
    }

    public String getOrigin() {
        return origin;
    }

    public String getDestination() {
        return destination;
    }

    public int getCreationTick() {
        return creationTick;
    }

    public VehicleState getState() {
        return state;
    }

    public void setState(VehicleState state) {
        this.state = Objects.requireNonNull(state, "state must not be null");
    }

    public List<String> getRemainingRoute() {
        return List.copyOf(remainingRoute);
    }

    public void setRemainingRoute(List<String> route) {
        remainingRoute.clear();
        if (route != null) {
            remainingRoute.addAll(route);
        }
    }

    public String peekNextRoadId() {
        return remainingRoute.peekFirst();
    }

    public String pollNextRoadId() {
        return remainingRoute.pollFirst();
    }

    public boolean hasRemainingRoute() {
        return !remainingRoute.isEmpty();
    }

    public String getCurrentRoadId() {
        return currentRoadId;
    }

    public void setCurrentRoadId(String currentRoadId) {
        this.currentRoadId = currentRoadId;
    }

    public String getCurrentNodeId() {
        return currentNodeId;
    }

    public void setCurrentNodeId(String currentNodeId) {
        this.currentNodeId = currentNodeId;
    }

    public int getRemainingTicks() {
        return remainingTicks;
    }

    public void setRemainingTicks(int remainingTicks) {
        if (remainingTicks < 0) {
            throw new IllegalArgumentException("remainingTicks cannot be negative.");
        }
        this.remainingTicks = remainingTicks;
    }

    public void decrementRemainingTicks() {
        if (remainingTicks <= 0) {
            throw new IllegalStateException("Cannot decrement remainingTicks below 0.");
        }
        remainingTicks--;
    }

    public int getCompletionTick() {
        return completionTick;
    }

    public void setCompletionTick(int completionTick) {
        this.completionTick = completionTick;
    }

    public int getDrivingTicks() {
        return drivingTicks;
    }

    public void incrementDrivingTicks() {
        drivingTicks++;
    }

    public int getWaitingTicks() {
        return waitingTicks;
    }

    public void incrementWaitingTicks() {
        waitingTicks++;
    }
}
