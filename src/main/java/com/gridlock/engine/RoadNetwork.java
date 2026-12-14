package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;
import com.gridlock.model.Intersection;
import com.gridlock.model.RoadRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

public class RoadNetwork {
    public static final int MAX_INTERSECTIONS = 30;

    private final Map<String, Intersection> intersections = new TreeMap<>();
    private final List<RoadRecord> roadRecords = new ArrayList<>();
    private final Map<String, DirectedRoad> directedRoads = new TreeMap<>();
    private final Map<String, List<DirectedRoad>> outgoingByNode = new HashMap<>();
    private final Map<String, List<DirectedRoad>> incomingByNode = new HashMap<>();

    public void addIntersection(Intersection intersection) {
        Objects.requireNonNull(intersection, "intersection must not be null");
        if (intersections.size() >= MAX_INTERSECTIONS) {
            throw new IllegalArgumentException("Maximum of " + MAX_INTERSECTIONS + " intersections allowed.");
        }
        if (intersections.containsKey(intersection.getId())) {
            throw new IllegalArgumentException("Duplicate intersection ID: " + intersection.getId());
        }
        intersections.put(intersection.getId(), intersection);
        outgoingByNode.put(intersection.getId(), new ArrayList<>());
        incomingByNode.put(intersection.getId(), new ArrayList<>());
    }

    public void addRoad(RoadRecord record) {
        Objects.requireNonNull(record, "record must not be null");
        if (!intersections.containsKey(record.getFrom()) || !intersections.containsKey(record.getTo())) {
            throw new IllegalArgumentException(
                    "Both endpoints must exist in the network: " + record.getFrom() + ", " + record.getTo());
        }
        for (RoadRecord existing : roadRecords) {
            if (existing.connectsUnordered(record.getFrom(), record.getTo())) {
                throw new IllegalArgumentException(
                        "Duplicate road between " + record.getFrom() + " and " + record.getTo());
            }
        }
        roadRecords.add(record);
        registerDirectedRoad(new DirectedRoad(
                record.getFrom(), record.getTo(), record.getTravelTicks(), record.getCapacity(), record.isClosed()));
        if (record.isTwoWay()) {
            registerDirectedRoad(new DirectedRoad(
                    record.getTo(), record.getFrom(), record.getTravelTicks(), record.getCapacity(),
                    record.isClosed()));
        }
    }

    private void registerDirectedRoad(DirectedRoad road) {
        directedRoads.put(road.getId(), road);
        List<DirectedRoad> out = outgoingByNode.get(road.getFrom());
        out.add(road);
        out.sort(Comparator.comparing(DirectedRoad::getId));

        List<DirectedRoad> in = incomingByNode.get(road.getTo());
        in.add(road);
        in.sort(Comparator.comparing(DirectedRoad::getId));
    }

    public void setRoadClosed(String nodeA, String nodeB, boolean closed) {
        RoadRecord target = findRoadRecord(nodeA, nodeB)
                .orElseThrow(() -> new IllegalArgumentException("No road between " + nodeA + " and " + nodeB));
        target.setClosed(closed);

        DirectedRoad forward = directedRoads.get(DirectedRoad.buildId(target.getFrom(), target.getTo()));
        if (forward != null) {
            forward.setClosed(closed);
        }
        DirectedRoad reverse = directedRoads.get(DirectedRoad.buildId(target.getTo(), target.getFrom()));
        if (reverse != null) {
            reverse.setClosed(closed);
        }
    }

    public Optional<RoadRecord> findRoadRecord(String nodeA, String nodeB) {
        for (RoadRecord record : roadRecords) {
            if (record.connectsUnordered(nodeA, nodeB)) {
                return Optional.of(record);
            }
        }
        return Optional.empty();
    }

    public boolean hasIntersection(String id) {
        return intersections.containsKey(id);
    }

    public Intersection getIntersection(String id) {
        return intersections.get(id);
    }

    public Map<String, Intersection> getIntersections() {
        return Collections.unmodifiableMap(intersections);
    }

    public List<RoadRecord> getRoadRecords() {
        return Collections.unmodifiableList(roadRecords);
    }

    public DirectedRoad getDirectedRoad(String roadId) {
        return directedRoads.get(roadId);
    }

    public Map<String, DirectedRoad> getDirectedRoads() {
        return Collections.unmodifiableMap(directedRoads);
    }

    public List<DirectedRoad> getOutgoingRoads(String intersectionId) {
        List<DirectedRoad> list = outgoingByNode.get(intersectionId);
        return list == null ? List.of() : Collections.unmodifiableList(list);
    }

    public List<DirectedRoad> getIncomingRoads(String intersectionId) {
        List<DirectedRoad> list = incomingByNode.get(intersectionId);
        return list == null ? List.of() : Collections.unmodifiableList(list);
    }

    public static RoadNetwork fromBlueprint(List<Intersection> nodes, List<RoadRecord> records) {
        RoadNetwork network = new RoadNetwork();
        for (Intersection node : nodes) {
            network.addIntersection(new Intersection(node.getId(), node.getX(), node.getY()));
        }
        for (RoadRecord r : records) {
            network.addRoad(new RoadRecord(
                    r.getFrom(), r.getTo(), r.getTravelTicks(), r.getCapacity(), r.isTwoWay(), r.isClosed()));
        }
        return network;
    }
}