package com.gridlock.model;
import java.util.Objects;

public class Intersection {
    private final String id;
    private double x;
    private double y;

    public Intersection(String id, double x, double y) {
        if (!isValidId(id)) {
            throw new IllegalArgumentException("Intersection ID must be non-empty alphanumeric: " + id);
        }
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException("Intersection coordinates must be finite numbers.");
        }
        this.id = id;
        this.x = x;
        this.y = y;
    }

    public static boolean isValidId(String id) {
        return id != null && !id.isEmpty() && id.matches("[A-Za-z0-9]+");
    }

    public String getId() {
        return id;
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        if (!Double.isFinite(x)) {
            throw new IllegalArgumentException("x coordinate must be finite.");
        }
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        if (!Double.isFinite(y)) {
            throw new IllegalArgumentException("y coordinate must be finite.");
        }
        this.y = y;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Intersection that)) return false;
        return id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return id;
    }
}
