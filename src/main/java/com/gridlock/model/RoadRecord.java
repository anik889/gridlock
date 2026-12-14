package com.gridlock.model;

public class RoadRecord {
    public static final int MIN_TRAVEL_TICKS = 1;
    public static final int MAX_TRAVEL_TICKS = 100;
    public static final int MIN_CAPACITY = 1;
    public static final int MAX_CAPACITY = 100;

    private final String from;
    private final String to;
    private int travelTicks;
    private int capacity;
    private boolean twoWay;
    private boolean closed;

    public RoadRecord(String from, String to, int travelTicks, int capacity, boolean twoWay, boolean closed) {
        if (!Intersection.isValidId(from) || !Intersection.isValidId(to)) {
            throw new IllegalArgumentException("Road endpoints must be valid intersection IDs.");
        }
        if (from.equals(to)) {
            throw new IllegalArgumentException("Self-loops are not allowed: " + from);
        }
        this.from = from;
        this.to = to;
        setTravelTicks(travelTicks);
        setCapacity(capacity);
        this.twoWay = twoWay;
        this.closed = closed;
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

    public void setTravelTicks(int travelTicks) {
        if (travelTicks < MIN_TRAVEL_TICKS || travelTicks > MAX_TRAVEL_TICKS) {
            throw new IllegalArgumentException(
                    "travelTicks must be between " + MIN_TRAVEL_TICKS + " and " + MAX_TRAVEL_TICKS + ".");
        }
        this.travelTicks = travelTicks;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        if (capacity < MIN_CAPACITY || capacity > MAX_CAPACITY) {
            throw new IllegalArgumentException(
                    "capacity must be between " + MIN_CAPACITY + " and " + MAX_CAPACITY + ".");
        }
        this.capacity = capacity;
    }

    public boolean isTwoWay() {
        return twoWay;
    }

    public void setTwoWay(boolean twoWay) {
        this.twoWay = twoWay;
    }

    public boolean isClosed() {
        return closed;
    }

    public void setClosed(boolean closed) {
        this.closed = closed;
    }

    public boolean connectsUnordered(String a, String b) {
        return (from.equals(a) && to.equals(b)) || (from.equals(b) && to.equals(a));
    }
}