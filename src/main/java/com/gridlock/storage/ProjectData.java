package com.gridlock.storage;

import java.util.ArrayList;
import java.util.List;

public class ProjectData {
    private String name;
    private String strategyType; // "FIXED" or "ADAPTIVE"
    private List<IntersectionDto> intersections = new ArrayList<>();
    private List<RoadDto> roads = new ArrayList<>();
    private GeneratorDto generator;

    public ProjectData() {
    }

    public ProjectData(
            String name,
            String strategyType,
            List<IntersectionDto> intersections,
            List<RoadDto> roads,
            GeneratorDto generator) {
        this.name = name;
        this.strategyType = strategyType;
        this.intersections = intersections != null ? new ArrayList<>(intersections) : new ArrayList<>();
        this.roads = roads != null ? new ArrayList<>(roads) : new ArrayList<>();
        this.generator = generator;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getStrategyType() {
        return strategyType;
    }

    public void setStrategyType(String strategyType) {
        this.strategyType = strategyType;
    }

    public List<IntersectionDto> getIntersections() {
        return intersections;
    }

    public void setIntersections(List<IntersectionDto> intersections) {
        this.intersections = intersections;
    }

    public List<RoadDto> getRoads() {
        return roads;
    }

    public void setRoads(List<RoadDto> roads) {
        this.roads = roads;
    }

    public GeneratorDto getGenerator() {
        return generator;
    }

    public void setGenerator(GeneratorDto generator) {
        this.generator = generator;
    }

    public static class IntersectionDto {
        private String id;
        private double x;
        private double y;

        public IntersectionDto() {
        }

        public IntersectionDto(String id, double x, double y) {
            this.id = id;
            this.x = x;
            this.y = y;
        }

        public String getId() {
            return id;
        }

        public double getX() {
            return x;
        }

        public double getY() {
            return y;
        }
    }

    public static class RoadDto {
        private String from;
        private String to;
        private int lengthTicks;
        private int capacity;
        private boolean bidirectional;
        private boolean closed;

        public RoadDto() {
        }

        public RoadDto(String from, String to, int lengthTicks, int capacity, boolean bidirectional, boolean closed) {
            this.from = from;
            this.to = to;
            this.lengthTicks = lengthTicks;
            this.capacity = capacity;
            this.bidirectional = bidirectional;
            this.closed = closed;
        }

        public String getFrom() {
            return from;
        }

        public String getTo() {
            return to;
        }

        public int getLengthTicks() {
            return lengthTicks;
        }

        public int getCapacity() {
            return capacity;
        }

        public boolean isBidirectional() {
            return bidirectional;
        }

        public boolean isClosed() {
            return closed;
        }
    }

    public static class GeneratorDto {
        private List<String> origins = new ArrayList<>();
        private List<String> destinations = new ArrayList<>();
        private int spawnIntervalTicks;
        private int maxVehicles;
        private long seed;

        public GeneratorDto() {
        }

        public GeneratorDto(
                List<String> origins,
                List<String> destinations,
                int spawnIntervalTicks,
                int maxVehicles,
                long seed) {
            this.origins = origins != null ? new ArrayList<>(origins) : new ArrayList<>();
            this.destinations = destinations != null ? new ArrayList<>(destinations) : new ArrayList<>();
            this.spawnIntervalTicks = spawnIntervalTicks;
            this.maxVehicles = maxVehicles;
            this.seed = seed;
        }

        public List<String> getOrigins() {
            return origins;
        }

        public List<String> getDestinations() {
            return destinations;
        }

        public int getSpawnIntervalTicks() {
            return spawnIntervalTicks;
        }

        public int getMaxVehicles() {
            return maxVehicles;
        }

        public long getSeed() {
            return seed;
        }
    }
}