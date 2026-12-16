package com.gridlock;

import java.util.*;

/** Runs the traffic simulation, controls traffic signals, and detects gridlocks. */
public class SimulationEngine {
    public enum SignalMode { FIXED, ADAPTIVE }

    private final TrafficNetwork network;
    private final List<Vehicle> vehicles = new ArrayList<>();
    private final Map<String, Signal> signals = new LinkedHashMap<>();
    private final Random random;
    private int nextVehicleId = 1;
    private int tickCount;
    private int completedVehicles;
    private int totalWaitingTime;
    private SignalMode signalMode = SignalMode.ADAPTIVE;
    private final List<String> recentEvents = new ArrayList<>();
    private String lastChangedRoadId;
    private boolean autoSpawn = true;

    public SimulationEngine() {
        this(new Random());
    }

    public SimulationEngine(Random random) {
        this.random = Objects.requireNonNull(random);
        this.network = new TrafficNetwork();
        resetSignals();
    }

    public TrafficNetwork getNetwork() { return network; }
    public List<Vehicle> getVehicles() { return Collections.unmodifiableList(vehicles); }
    public int getTickCount() { return tickCount; }
    public int getCompletedVehicles() { return completedVehicles; }
    public int getActiveVehicles() { return vehicles.size(); }
    public boolean isAutoSpawn() { return autoSpawn; }
    public void setAutoSpawn(boolean autoSpawn) { this.autoSpawn = autoSpawn; }

    public int getWaitingVehicles() {
        int waiting = 0;
        for (Vehicle vehicle : vehicles) {
            if (!vehicle.isMoving()) waiting++;
        }
        return waiting;
    }

    public SignalMode getSignalMode() { return signalMode; }
    public void setSignalMode(SignalMode mode) { signalMode = mode; }
    public boolean isAdaptiveMode() { return signalMode == SignalMode.ADAPTIVE; }
    public List<String> getRecentEvents() { return Collections.unmodifiableList(recentEvents); }
    public String getLastChangedRoadId() { return lastChangedRoadId; }

    public int getHorizontalWaitingCount(String intersectionId) {
        return getWaitingCount(intersectionId, true);
    }

    public int getVerticalWaitingCount(String intersectionId) {
        return getWaitingCount(intersectionId, false);
    }

    public int getCurrentGreenDuration(String intersectionId) {
        Signal signal = signals.get(intersectionId);
        return signal == null ? 0 : getGreenDuration(intersectionId, signal.horizontalGreen);
    }

    public int getGreenDurationForDirection(String intersectionId, boolean horizontal) {
        return signals.containsKey(intersectionId) ? getGreenDuration(intersectionId, horizontal) : 0;
    }

    public int getTicksRemaining(String intersectionId) {
        Signal signal = signals.get(intersectionId);
        if (signal == null) return 0;
        return Math.max(0, getCurrentGreenDuration(intersectionId) - signal.ticksInPhase);
    }

    public String getGreenDirection(String intersectionId) {
        Signal signal = signals.get(intersectionId);
        return signal == null ? "-" : signal.horizontalGreen ? "HORIZONTAL" : "VERTICAL";
    }

    public void addActivityEvent(String event) {
        addEvent(event);
    }

    private void addEvent(String event) {
        recentEvents.add(0, event);
        while (recentEvents.size() > 12) recentEvents.remove(recentEvents.size() - 1);
    }

    public double getAverageWaitingTime() {
        return completedVehicles == 0 ? 0 : (double) totalWaitingTime / completedVehicles;
    }

    public double getAverageRoadUsage() {
        if (network.getRoads().isEmpty()) return 0;
        int used = 0;
        for (TrafficNetwork.Road road : network.getRoads()) used += road.getVehicleCount();
        return 100.0 * used / network.getRoads().size();
    }

    public String getSignalText(String intersectionId) {
        Signal signal = signals.get(intersectionId);
        if (signal == null) return "-";
        return signal.horizontalGreen ? "HORIZONTAL GREEN" : "VERTICAL GREEN";
    }

    public void registerIntersectionSignal(String intersectionId) {
        signals.putIfAbsent(intersectionId, new Signal());
    }

    public void tick() {
        recentEvents.clear();
        lastChangedRoadId = null;
        tickCount++;
        updateSignals();

        if (autoSpawn && tickCount % 5 == 0 && vehicles.size() < 35) {
            if (addRandomVehicle()) addEvent("A new vehicle entered the network.");
        }

        int movedVehicles = 0;
        int arrivedVehicles = 0;
        for (Vehicle vehicle : new ArrayList<>(vehicles)) {
            if (vehicle.isMoving()) {
                String roadId = vehicle.getCurrentRoadId();
                vehicle.moveOneStep();
                if (vehicle.hasReachedNextStop()) {
                    TrafficNetwork.Road road = network.getRoad(roadId);
                    if (road != null) road.removeVehicle();
                    vehicle.arriveAtNextStop();
                    movedVehicles++;
                    lastChangedRoadId = roadId;
                    addEvent("Vehicle V" + vehicle.getId() + " reached intersection "
                            + vehicle.getCurrentIntersection() + ".");
                }
            }
        }

        for (Vehicle vehicle : new ArrayList<>(vehicles)) {
            if (vehicle.hasReachedDestination()) {
                completedVehicles++;
                totalWaitingTime += vehicle.getWaitingTime();
                vehicles.remove(vehicle);
                arrivedVehicles++;
                addEvent("Vehicle V" + vehicle.getId() + " completed its trip.");
            } else if (!vehicle.isMoving()) {
                if (tryToMove(vehicle)) movedVehicles++;
            }
        }

        List<String> cycle = detectGridlockCycle();
        if (!cycle.isEmpty()) {
            addEvent("GRIDLOCK ALERT: Circular wait detected along " + String.join(" -> ", cycle) + ".");
        }

        addEvent("Tick " + tickCount + " finished: " + movedVehicles
                + " vehicle movement(s), " + arrivedVehicles + " trip(s) completed.");
    }

    public boolean addVehicle(String startId, String destinationId) {
        List<String> route = network.findRoute(startId, destinationId);
        if (route.size() < 2) return false;
        vehicles.add(new Vehicle(nextVehicleId++, startId, destinationId, route));
        return true;
    }

    public boolean addRandomVehicle() {
        List<TrafficNetwork.Intersection> points = new ArrayList<>(network.getIntersections());
        if (points.size() < 2) return false;
        TrafficNetwork.Intersection start = points.get(random.nextInt(points.size()));
        TrafficNetwork.Intersection destination = points.get(random.nextInt(points.size()));
        while (destination.getId().equals(start.getId())) {
            destination = points.get(random.nextInt(points.size()));
        }
        return addVehicle(start.getId(), destination.getId());
    }

    /**
     * Detects whether a circular wait cycle exists among congested roads where
     * vehicles waiting at intersections are blocked by full outgoing roads.
     */
    public List<String> detectGridlockCycle() {
        Map<String, String> waitGraph = new LinkedHashMap<>();
        for (Vehicle v : vehicles) {
            if (v.isMoving()) continue;
            String nextStop = v.getNextStop();
            if (nextStop == null) continue;
            TrafficNetwork.Road nextRoad = network.getRoad(v.getCurrentIntersection(), nextStop);
            if (nextRoad != null && !nextRoad.isClosed() && !nextRoad.canAcceptVehicle()) {
                waitGraph.putIfAbsent(v.getCurrentIntersection(), nextStop);
            }
        }

        Set<String> visited = new HashSet<>();
        for (String start : waitGraph.keySet()) {
            if (visited.contains(start)) continue;
            List<String> path = new ArrayList<>();
            Map<String, Integer> pos = new HashMap<>();
            String curr = start;
            while (curr != null && waitGraph.containsKey(curr)) {
                if (pos.containsKey(curr)) {
                    List<String> cycle = new ArrayList<>(path.subList(pos.get(curr), path.size()));
                    cycle.add(curr);
                    return cycle;
                }
                if (visited.contains(curr)) break;
                visited.add(curr);
                pos.put(curr, path.size());
                path.add(curr);
                curr = waitGraph.get(curr);
            }
        }
        return List.of();
    }

    private boolean tryToMove(Vehicle vehicle) {
        String nextStop = vehicle.getNextStop();
        if (nextStop == null) return false;

        TrafficNetwork.Road road = network.getRoad(vehicle.getCurrentIntersection(), nextStop);
        if (road == null || road.isClosed()) {
            addEvent("Vehicle V" + vehicle.getId() + " is finding an open route from "
                    + vehicle.getCurrentIntersection() + ".");
            List<String> newRoute = network.findRoute(vehicle.getCurrentIntersection(), vehicle.getDestination());
            if (newRoute.size() < 2) {
                vehicle.waitOneStep();
                return false;
            }
            vehicle.updateRoute(newRoute);
            nextStop = vehicle.getNextStop();
            road = network.getRoad(vehicle.getCurrentIntersection(), nextStop);
        }

        if (road == null || !road.canAcceptVehicle() || !isGreenForRoad(road)) {
            if (road != null && road.canAcceptVehicle() && !isGreenForRoad(road)) {
                addEvent("Vehicle V" + vehicle.getId() + " waits at " + vehicle.getCurrentIntersection()
                        + ": signal is red for this road.");
            } else if (road != null && !road.canAcceptVehicle()) {
                addEvent("Vehicle V" + vehicle.getId() + " waits: road " + road.getId() + " is full.");
            }
            vehicle.waitOneStep();
            return false;
        }

        road.addVehicle();
        vehicle.startMoving(road.getId(), road.getTo(), road.getTravelTime());
        lastChangedRoadId = road.getId();
        addEvent("Vehicle V" + vehicle.getId() + " entered road " + road.getFrom() + " -> " + road.getTo() + ".");
        return true;
    }

    private boolean isGreenForRoad(TrafficNetwork.Road road) {
        Signal signal = signals.get(road.getFrom());
        TrafficNetwork.Intersection from = network.getIntersection(road.getFrom());
        TrafficNetwork.Intersection to = network.getIntersection(road.getTo());
        if (signal == null || from == null || to == null) return true;
        boolean horizontalRoad = Math.abs(to.getX() - from.getX()) >= Math.abs(to.getY() - from.getY());
        return signal.horizontalGreen == horizontalRoad;
    }

    private void updateSignals() {
        for (String intersectionId : signals.keySet()) {
            Signal signal = signals.get(intersectionId);
            signal.ticksInPhase++;
            if (signal.ticksInPhase >= getGreenDuration(intersectionId, signal.horizontalGreen)) {
                signal.horizontalGreen = !signal.horizontalGreen;
                signal.ticksInPhase = 0;
                addEvent("Intersection " + intersectionId + " changed to "
                        + (signal.horizontalGreen ? "HORIZONTAL" : "VERTICAL") + " green.");
            }
        }
    }

    private int getGreenDuration(String intersectionId, boolean horizontal) {
        if (signalMode == SignalMode.FIXED) return 8;
        int waiting = getWaitingCount(intersectionId, horizontal);
        return Math.min(14, 5 + waiting * 2);
    }

    private int getWaitingCount(String intersectionId, boolean horizontal) {
        int waiting = 0;
        TrafficNetwork.Intersection from = network.getIntersection(intersectionId);
        if (from == null) return 0;
        for (Vehicle vehicle : vehicles) {
            if (!vehicle.isMoving() && vehicle.getCurrentIntersection().equals(intersectionId)) {
                String nextStop = vehicle.getNextStop();
                TrafficNetwork.Intersection to = nextStop == null ? null : network.getIntersection(nextStop);
                if (to != null) {
                    boolean isHorizontal = Math.abs(to.getX() - from.getX()) >= Math.abs(to.getY() - from.getY());
                    if (isHorizontal == horizontal) waiting++;
                }
            }
        }
        return waiting;
    }

    private void resetSignals() {
        signals.clear();
        for (TrafficNetwork.Intersection point : network.getIntersections()) {
            signals.put(point.getId(), new Signal());
        }
    }

    public void reset() {
        vehicles.clear();
        network.createDefaultNetwork();
        tickCount = 0;
        completedVehicles = 0;
        totalWaitingTime = 0;
        nextVehicleId = 1;
        signalMode = SignalMode.ADAPTIVE;
        recentEvents.clear();
        lastChangedRoadId = null;
        resetSignals();
    }

    public void toggleRoadClosure(String roadId) {
        TrafficNetwork.Road road = network.getRoad(roadId);
        if (road == null) return;
        boolean newState = !road.isClosed();
        road.setClosed(newState);
        TrafficNetwork.Road reverseRoad = network.getRoad(road.getTo(), road.getFrom());
        if (reverseRoad != null) reverseRoad.setClosed(newState);
    }

    private static class Signal {
        private boolean horizontalGreen = true;
        private int ticksInPhase;
    }
}
