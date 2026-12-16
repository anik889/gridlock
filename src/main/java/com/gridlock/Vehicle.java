package com.gridlock;

import java.util.List;

/** Represents one vehicle travelling between two intersections. */
public class Vehicle {
    public enum State { WAITING, MOVING }

    private final int id;
    private final String destination;
    private List<String> route;
    private int routePosition;
    private String currentIntersection;
    private String nextIntersection;
    private String currentRoadId;
    private int remainingTime;
    private int waitingTime;
    private State state = State.WAITING;

    public Vehicle(int id, String start, String destination, List<String> route) {
        this.id = id;
        this.currentIntersection = start;
        this.destination = destination;
        this.route = List.copyOf(route);
    }

    public int getId() { return id; }
    public String getDestination() { return destination; }
    public String getCurrentIntersection() { return currentIntersection; }
    public String getNextIntersection() { return nextIntersection; }
    public String getCurrentRoadId() { return currentRoadId; }
    public int getRemainingTime() { return remainingTime; }
    public int getWaitingTime() { return waitingTime; }
    public State getState() { return state; }
    public boolean isMoving() { return state == State.MOVING; }

    public String getNextStop() {
        return routePosition + 1 < route.size() ? route.get(routePosition + 1) : null;
    }

    public void startMoving(String roadId, String nextStop, int travelTime) {
        currentRoadId = roadId;
        nextIntersection = nextStop;
        remainingTime = travelTime;
        state = State.MOVING;
    }

    public void moveOneStep() {
        if (remainingTime > 0) remainingTime--;
    }

    public boolean hasReachedNextStop() {
        return state == State.MOVING && remainingTime == 0;
    }

    public void arriveAtNextStop() {
        currentIntersection = nextIntersection;
        nextIntersection = null;
        currentRoadId = null;
        routePosition++;
        state = State.WAITING;
    }

    public void waitOneStep() { waitingTime++; }

    public boolean hasReachedDestination() {
        return currentIntersection.equals(destination) && state == State.WAITING;
    }

    public void updateRoute(List<String> newRoute) {
        route = List.copyOf(newRoute);
        routePosition = 0;
    }
}
