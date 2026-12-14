package com.gridlock.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.gridlock.engine.AdaptiveStrategy;
import com.gridlock.engine.FixedTimeStrategy;
import com.gridlock.engine.RoadNetwork;
import com.gridlock.engine.SignalStrategy;
import com.gridlock.engine.SimulationEngine;
import com.gridlock.engine.VehicleGenerator;
import com.gridlock.model.Intersection;
import com.gridlock.model.RoadRecord;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public class ProjectStorage {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    public void save(Path filePath, ProjectData data) throws IOException {
        Objects.requireNonNull(filePath, "filePath must not be null");
        Objects.requireNonNull(data, "data must not be null");
        if (filePath.getParent() != null) {
            Files.createDirectories(filePath.getParent());
        }
        Files.writeString(filePath, toJson(data), StandardCharsets.UTF_8);
    }

    public ProjectData load(Path filePath) throws IOException {
        Objects.requireNonNull(filePath, "filePath must not be null");
        String json = Files.readString(filePath, StandardCharsets.UTF_8);
        return fromJson(json);
    }

    public String toJson(ProjectData data) {
        Objects.requireNonNull(data, "data must not be null");
        return GSON.toJson(data);
    }

    public ProjectData fromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Project JSON must not be empty.");
        }
        try {
            ProjectData data = GSON.fromJson(json, ProjectData.class);
            if (data == null) {
                throw new IllegalArgumentException("Invalid project JSON.");
            }
            validate(data);
            return data;
        } catch (JsonSyntaxException e) {
            throw new IllegalArgumentException("Malformed project JSON: " + e.getMessage(), e);
        }
    }

    public void validate(ProjectData data) {
        if (data.getIntersections() == null || data.getIntersections().isEmpty()) {
            throw new IllegalArgumentException("Project must contain at least one intersection.");
        }
        if (data.getGenerator() == null) {
            throw new IllegalArgumentException("Project must contain vehicle generator settings.");
        }
        ProjectData.GeneratorDto gen = data.getGenerator();
        if (gen.getOrigins() == null || gen.getOrigins().isEmpty()) {
            throw new IllegalArgumentException("Generator must specify at least one origin.");
        }
        if (gen.getDestinations() == null || gen.getDestinations().isEmpty()) {
            throw new IllegalArgumentException("Generator must specify at least one destination.");
        }
    }

    public RoadNetwork buildNetwork(ProjectData data) {
        validate(data);
        RoadNetwork network = new RoadNetwork();
        for (ProjectData.IntersectionDto node : data.getIntersections()) {
            network.addIntersection(new Intersection(node.getId(), node.getX(), node.getY()));
        }
        if (data.getRoads() != null) {
            for (ProjectData.RoadDto road : data.getRoads()) {
                network.addRoad(new RoadRecord(
                        road.getFrom(),
                        road.getTo(),
                        road.getLengthTicks(),
                        road.getCapacity(),
                        road.isBidirectional(),
                        road.isClosed()));
            }
        }
        return network;
    }

    public VehicleGenerator buildGenerator(ProjectData data) {
        validate(data);
        ProjectData.GeneratorDto g = data.getGenerator();
        return new VehicleGenerator(
                g.getOrigins(),
                g.getDestinations(),
                g.getSpawnIntervalTicks(),
                g.getMaxVehicles(),
                g.getSeed());
    }

    public Supplier<SignalStrategy> buildStrategyFactory(ProjectData data) {
        String type = data.getStrategyType() == null ? "FIXED" : data.getStrategyType().trim().toUpperCase();
        return switch (type) {
            case "ADAPTIVE" -> AdaptiveStrategy::new;
            case "FIXED" -> FixedTimeStrategy::new;
            default -> throw new IllegalArgumentException("Unknown strategy type: " + data.getStrategyType());
        };
    }

    public SimulationEngine buildEngine(ProjectData data) {
        return new SimulationEngine(
                buildNetwork(data),
                buildGenerator(data),
                buildStrategyFactory(data));
    }

    public static ProjectData createDefaultDemoProject() {
        List<ProjectData.IntersectionDto> nodes = List.of(
                new ProjectData.IntersectionDto("A", 140, 140),
                new ProjectData.IntersectionDto("B", 360, 140),
                new ProjectData.IntersectionDto("C", 580, 140),
                new ProjectData.IntersectionDto("D", 140, 340),
                new ProjectData.IntersectionDto("E", 360, 340),
                new ProjectData.IntersectionDto("F", 580, 340));

        List<ProjectData.RoadDto> roads = List.of(
                new ProjectData.RoadDto("A", "B", 4, 6, true, false),
                new ProjectData.RoadDto("B", "C", 4, 6, true, false),
                new ProjectData.RoadDto("D", "E", 4, 6, true, false),
                new ProjectData.RoadDto("E", "F", 4, 6, true, false),
                new ProjectData.RoadDto("A", "D", 3, 6, true, false),
                new ProjectData.RoadDto("B", "E", 3, 6, true, false),
                new ProjectData.RoadDto("C", "F", 3, 6, true, false));

        ProjectData.GeneratorDto generator = new ProjectData.GeneratorDto(
                List.of("A", "D"),
                List.of("C", "F"),
                2,
                25,
                42L);

        return new ProjectData("Downtown Grid Demo", "ADAPTIVE", nodes, roads, generator);
    }
}
