package com.gridlock;

import java.util.*;

/** Stores intersections and roads and finds routes through the network. */
public class TrafficNetwork {
    private final Map<String, Intersection> intersections = new LinkedHashMap<>();
    private final Map<String, Road> roads = new LinkedHashMap<>();

    public TrafficNetwork() {
        createDefaultNetwork();
    }

    public void createDefaultNetwork() {
        intersections.clear();
        roads.clear();

        addIntersection("A", 130, 130);
        addIntersection("B", 390, 130);
        addIntersection("C", 650, 130);
        addIntersection("D", 130, 390);
        addIntersection("E", 390, 390);
        addIntersection("F", 650, 390);

        addTwoWayRoad("A", "B", 3, 8);
        addTwoWayRoad("B", "C", 3, 8);
        addTwoWayRoad("D", "E", 3, 8);
        addTwoWayRoad("E", "F", 3, 8);
        addTwoWayRoad("A", "D", 4, 7);
        addTwoWayRoad("B", "E", 4, 7);
        addTwoWayRoad("C", "F", 4, 7);
        addTwoWayRoad("A", "E", 5, 6);
        addTwoWayRoad("B", "F", 5, 6);
        addTwoWayRoad("D", "B", 5, 6);
    }

    public void clearAll() {
        intersections.clear();
        roads.clear();
    }

    public void addIntersection(String id, double x, double y) {
        if (id == null || id.isBlank() || intersections.containsKey(id)) {
            throw new IllegalArgumentException("Enter a unique intersection name.");
        }
        intersections.put(id, new Intersection(id, x, y));
    }

    public void addTwoWayRoad(String first, String second, int travelTime, int capacity) {
        addRoad(first, second, travelTime, capacity);
        addRoad(second, first, travelTime, capacity);
    }

    public void addRoad(String from, String to, int travelTime, int capacity) {
        if (!intersections.containsKey(from) || !intersections.containsKey(to)) {
            throw new IllegalArgumentException("Both intersections must exist.");
        }
        if (from.equals(to)) {
            throw new IllegalArgumentException("Self-loop roads are not allowed.");
        }
        String id = roadId(from, to);
        if (roads.containsKey(id)) {
            throw new IllegalArgumentException("That road already exists.");
        }
        roads.put(id, new Road(from, to, travelTime, capacity));
    }

    public static String roadId(String from, String to) {
        return from + "-" + to;
    }

    public Intersection getIntersection(String id) {
        return intersections.get(id);
    }

    public Road getRoad(String from, String to) {
        return roads.get(roadId(from, to));
    }

    public Road getRoad(String id) {
        return roads.get(id);
    }

    public Collection<Intersection> getIntersections() {
        return Collections.unmodifiableCollection(intersections.values());
    }

    public Collection<Road> getRoads() {
        return Collections.unmodifiableCollection(roads.values());
    }

    public List<String> findRoute(String start, String destination) {
        if (!intersections.containsKey(start) || !intersections.containsKey(destination)) {
            return List.of();
        }
        if (start.equals(destination)) {
            return List.of(start);
        }

        Map<String, Integer> distance = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        PriorityQueue<RouteStep> queue = new PriorityQueue<>(Comparator.comparingInt(RouteStep::cost));
        for (String id : intersections.keySet()) {
            distance.put(id, Integer.MAX_VALUE);
        }
        distance.put(start, 0);
        queue.add(new RouteStep(start, 0));

        while (!queue.isEmpty()) {
            RouteStep step = queue.poll();
            if (step.cost() != distance.get(step.intersectionId())) {
                continue;
            }
            if (step.intersectionId().equals(destination)) {
                break;
            }

            for (Road road : roads.values()) {
                if (!road.getFrom().equals(step.intersectionId()) || road.isClosed()) {
                    continue;
                }
                int roadCost = road.getTravelTime() + road.getVehicleCount() * 2;
                int newCost = step.cost() + roadCost;
                if (newCost < distance.get(road.getTo())) {
                    distance.put(road.getTo(), newCost);
                    previous.put(road.getTo(), step.intersectionId());
                    queue.add(new RouteStep(road.getTo(), newCost));
                }
            }
        }

        if (!previous.containsKey(destination)) {
            return List.of();
        }
        LinkedList<String> route = new LinkedList<>();
        String current = destination;
        while (current != null) {
            route.addFirst(current);
            current = previous.get(current);
        }
        return route;
    }

    private record RouteStep(String intersectionId, int cost) { }

    public static class Intersection {
        private final String id;
        private final double x;
        private final double y;

        private Intersection(String id, double x, double y) {
            this.id = id;
            this.x = x;
            this.y = y;
        }

        public String getId() { return id; }
        public double getX() { return x; }
        public double getY() { return y; }
    }

    public static class Road {
        private final String from;
        private final String to;
        private final int travelTime;
        private final int capacity;
        private int vehicleCount;
        private boolean closed;

        private Road(String from, String to, int travelTime, int capacity) {
            if (travelTime < 1 || capacity < 1) {
                throw new IllegalArgumentException("Travel time and capacity must be positive.");
            }
            this.from = from;
            this.to = to;
            this.travelTime = travelTime;
            this.capacity = capacity;
        }

        public String getId() { return roadId(from, to); }
        public String getFrom() { return from; }
        public String getTo() { return to; }
        public int getTravelTime() { return travelTime; }
        public int getCapacity() { return capacity; }
        public int getVehicleCount() { return vehicleCount; }
        public int getFreeSpace() { return capacity - vehicleCount; }
        public boolean isClosed() { return closed; }
        public void setClosed(boolean closed) { this.closed = closed; }
        public boolean canAcceptVehicle() { return !closed && vehicleCount < capacity; }
        public void addVehicle() { if (canAcceptVehicle()) vehicleCount++; }
        public void removeVehicle() { if (vehicleCount > 0) vehicleCount--; }
    }
}
