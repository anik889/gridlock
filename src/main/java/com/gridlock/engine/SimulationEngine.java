package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;
import com.gridlock.model.SignalState;
import com.gridlock.model.Vehicle;
import com.gridlock.model.VehicleState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

public class SimulationEngine {
    public static final int MAX_TICKS = 100_000;

    private final RoadNetwork network;
    private final RoutePlanner routePlanner;
    private final VehicleGenerator generator;
    private final GridlockDetector gridlockDetector = new GridlockDetector();
    private final Map<String, Signal> signals = new TreeMap<>();
    private final List<Vehicle> vehicles = new ArrayList<>();
    private final Statistics statistics = new Statistics();

    private int clock;
    private boolean ended;
    private String endReason;
    private List<String> gridlockCycle = List.of();

    public SimulationEngine(
            RoadNetwork network,
            VehicleGenerator generator,
            Supplier<SignalStrategy> strategyFactory) {
        this.network = Objects.requireNonNull(network, "network must not be null");
        this.routePlanner = new RoutePlanner(network);
        this.generator = Objects.requireNonNull(generator, "generator must not be null");
        Objects.requireNonNull(strategyFactory, "strategyFactory must not be null");

        for (String nodeId : network.getIntersections().keySet()) {
            List<DirectedRoad> incoming = network.getIncomingRoads(nodeId);
            if (!incoming.isEmpty()) {
                signals.put(nodeId, new Signal(nodeId, incoming, strategyFactory.get(), network));
            }
        }
    }

    /**
     * Closes or reopens a road at runtime and dynamically reroutes affected vehicles.
     */
    public void setRoadClosed(String fromNodeId, String toNodeId, boolean closed) {
        network.setRoadClosed(fromNodeId, toNodeId, closed);
        rerouteAffectedVehicles(closed);
    }

    public void rerouteAffectedVehicles(boolean onlyIfRouteInvalid) {
        for (Vehicle v : vehicles) {
            VehicleState state = v.getState();
            if (state == VehicleState.COMPLETED) {
                continue;
            }

            if (onlyIfRouteInvalid && !hasClosedRoadInRemainingRoute(v)) {
                continue;
            }

            String replanFrom = switch (state) {
                case PENDING, BLOCKED -> v.getCurrentNodeId();
                case QUEUED, MOVING -> {
                    DirectedRoad curr = network.getDirectedRoad(v.getCurrentRoadId());
                    yield curr != null ? curr.getTo() : v.getCurrentNodeId();
                }
                case COMPLETED -> null;
            };

            if (replanFrom == null || replanFrom.equals(v.getDestination())) {
                continue;
            }

            Optional<List<String>> newRoute = routePlanner.findShortestPath(replanFrom, v.getDestination());
            if (newRoute.isPresent()) {
                v.setRemainingRoute(newRoute.get());
                if (state == VehicleState.BLOCKED) {
                    v.setState(VehicleState.PENDING);
                }
            } else {
                v.setRemainingRoute(List.of());
                if (state == VehicleState.PENDING) {
                    v.setState(VehicleState.BLOCKED);
                }
            }
        }
    }

    private boolean hasClosedRoadInRemainingRoute(Vehicle v) {
        for (String roadId : v.getRemainingRoute()) {
            DirectedRoad r = network.getDirectedRoad(roadId);
            if (r == null || r.isClosed()) {
                return true;
            }
        }
        return false;
    }

    public void tick() {
        if (ended) {
            return;
        }

        // 1. clock++
        clock++;

        // 2. For every MOVING vehicle, decrease remaining ticks and increase driving ticks.
        List<Vehicle> arrivedVehicles = new ArrayList<>();
        for (DirectedRoad road : network.getDirectedRoads().values()) {
            for (Vehicle v : road.getMovingVehicles()) {
                v.decrementRemainingTicks();
                v.incrementDrivingTicks();
                if (v.getRemainingTicks() == 0) {
                    arrivedVehicles.add(v);
                }
            }
        }

        // 3. Those reaching 0 become COMPLETED, QUEUED, or BLOCKED.
        for (Vehicle v : arrivedVehicles) {
            DirectedRoad currentRoad = network.getDirectedRoad(v.getCurrentRoadId());
            String arrivedNode = currentRoad.getTo();
            v.setCurrentNodeId(arrivedNode);

            if (arrivedNode.equals(v.getDestination())) {
                currentRoad.removeMovingVehicle(v);
                v.setState(VehicleState.COMPLETED);
                v.setCompletionTick(clock);
            } else if (v.hasRemainingRoute()) {
                currentRoad.moveToQueue(v);
            } else {
                // Attempt emergency reroute if remaining route was cleared mid-run
                Optional<List<String>> recovery = routePlanner.findShortestPath(arrivedNode, v.getDestination());
                if (recovery.isPresent()) {
                    v.setRemainingRoute(recovery.get());
                    currentRoad.moveToQueue(v);
                } else {
                    currentRoad.removeMovingVehicle(v);
                    v.setState(VehicleState.BLOCKED);
                }
            }
        }

        // 4. Generate a vehicle if due.
        generator.generateIfDue(clock).ifPresent(v -> {
            Optional<List<String>> route = routePlanner.findShortestPath(v.getOrigin(), v.getDestination());
            if (route.isPresent()) {
                v.setRemainingRoute(route.get());
                v.setState(VehicleState.PENDING);
            } else {
                v.setState(VehicleState.BLOCKED);
            }
            vehicles.add(v);
        });

        // 5. Update all signals.
        for (Signal signal : signals.values()) {
            signal.tick(network);
        }

        // 6. Release at most one queued vehicle per green approach if next road is open and has space.
        Map<String, Integer> freeSpaceSnapshot = new HashMap<>();
        for (DirectedRoad road : network.getDirectedRoads().values()) {
            freeSpaceSnapshot.put(road.getId(), road.getFreeSpace());
        }

        Set<String> roadsEnteredByQueuedThisTick = new HashSet<>();
        for (Signal signal : signals.values()) {
            if (signal.getState() != SignalState.GREEN) {
                continue;
            }
            DirectedRoad approach = signal.getActiveApproach();
            Vehicle head = approach.peekQueue();
            if (head == null) {
                continue;
            }
            String nextRoadId = head.peekNextRoadId();
            if (nextRoadId == null) {
                continue;
            }
            DirectedRoad nextRoad = network.getDirectedRoad(nextRoadId);
            int available = freeSpaceSnapshot.getOrDefault(nextRoadId, 0);
            if (nextRoad != null && !nextRoad.isClosed() && available > 0) {
                approach.pollQueue();
                head.pollNextRoadId();
                if (!nextRoad.enter(head)) {
                    throw new IllegalStateException("Failed to enter road with snapshotted space: " + nextRoadId);
                }
                freeSpaceSnapshot.put(nextRoadId, available - 1);
                roadsEnteredByQueuedThisTick.add(nextRoadId);
            }
        }

        // 7. Insert PENDING vehicles in ID order: at most one per directed road per tick.
        Set<String> roadsEnteredByPendingThisTick = new HashSet<>();
        for (Vehicle v : vehicles) {
            if (v.getState() != VehicleState.PENDING) {
                continue;
            }
            String nextRoadId = v.peekNextRoadId();
            if (nextRoadId == null) {
                continue;
            }
            if (roadsEnteredByQueuedThisTick.contains(nextRoadId)
                    || roadsEnteredByPendingThisTick.contains(nextRoadId)) {
                continue;
            }
            DirectedRoad nextRoad = network.getDirectedRoad(nextRoadId);
            if (nextRoad != null && nextRoad.canAcceptEntry()) {
                v.pollNextRoadId();
                nextRoad.enter(v);
                roadsEnteredByPendingThisTick.add(nextRoadId);
            }
        }

        // 8. Add 1 waiting tick to every PENDING, QUEUED and BLOCKED vehicle.
        for (Vehicle v : vehicles) {
            VehicleState s = v.getState();
            if (s == VehicleState.PENDING || s == VehicleState.QUEUED || s == VehicleState.BLOCKED) {
                v.incrementWaitingTicks();
            }
        }

        // 9. Record statistics and check end conditions.
        statistics.record(clock, vehicles);
        evaluateEndConditions();
    }

    private void evaluateEndConditions() {
        Optional<List<String>> cycle = gridlockDetector.detectCycle(network);
        if (cycle.isPresent()) {
            gridlockCycle = cycle.get();
            ended = true;
            endReason = "Gridlock detected: " + String.join(" -> ", gridlockCycle);
            return;
        }

        if (generator.isFinished()) {
            boolean allDoneOrBlocked = true;
            boolean anyCompleted = false;
            for (Vehicle v : vehicles) {
                if (v.getState() == VehicleState.COMPLETED) {
                    anyCompleted = true;
                } else if (v.getState() != VehicleState.BLOCKED) {
                    allDoneOrBlocked = false;
                    break;
                }
            }
            if (allDoneOrBlocked) {
                ended = true;
                endReason = anyCompleted && vehicles.stream().allMatch(v -> v.getState() == VehicleState.COMPLETED)
                        ? "All vehicles completed"
                        : "All remaining vehicles blocked";
                return;
            }
        }
        if (clock >= MAX_TICKS) {
            ended = true;
            endReason = "Safety tick limit reached";
        }
    }

    public int getClock() {
        return clock;
    }

    public boolean isEnded() {
        return ended;
    }

    public String getEndReason() {
        return endReason;
    }

    public List<String> getGridlockCycle() {
        return gridlockCycle;
    }

    public RoadNetwork getNetwork() {
        return network;
    }

    public Map<String, Signal> getSignals() {
        return Collections.unmodifiableMap(signals);
    }

    public List<Vehicle> getVehicles() {
        return Collections.unmodifiableList(vehicles);
    }

    public Statistics getStatistics() {
        return statistics;
    }
}