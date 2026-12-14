package com.gridlock.engine;

import com.gridlock.model.Vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

public class VehicleGenerator {
    private final List<String> origins;
    private final List<String> destinations;
    private final int interval;
    private final int totalVehicles;
    private final long seed;
    private final Random random;

    private int createdCount;

    public VehicleGenerator(List<String> origins, List<String> destinations, int interval, int totalVehicles,
            long seed) {
        Objects.requireNonNull(origins, "origins must not be null");
        Objects.requireNonNull(destinations, "destinations must not be null");
        if (origins.isEmpty() || destinations.isEmpty()) {
            throw new IllegalArgumentException("Origins and destinations must not be empty.");
        }
        if (interval < 1) {
            throw new IllegalArgumentException("Generation interval must be at least 1.");
        }
        if (totalVehicles < 0) {
            throw new IllegalArgumentException("Total vehicles cannot be negative.");
        }
        if (!hasValidPair(origins, destinations)) {
            throw new IllegalArgumentException("At least one valid (origin != destination) pair is required.");
        }
        this.origins = List.copyOf(origins);
        this.destinations = List.copyOf(destinations);
        this.interval = interval;
        this.totalVehicles = totalVehicles;
        this.seed = seed;
        this.random = new Random(seed);
    }

    public static boolean hasValidPair(List<String> origins, List<String> destinations) {
        for (String o : origins) {
            for (String d : destinations) {
                if (!o.equals(d)) {
                    return true;
                }
            }
        }
        return false;
    }

    public Optional<Vehicle> generateIfDue(int currentTick) {
        if (createdCount >= totalVehicles || currentTick < 1) {
            return Optional.empty();
        }
        if ((currentTick - 1) % interval != 0) {
            return Optional.empty();
        }

        List<String[]> validPairs = new ArrayList<>();
        for (String o : origins) {
            for (String d : destinations) {
                if (!o.equals(d)) {
                    validPairs.add(new String[] { o, d });
                }
            }
        }

        String origin;
        String destination;
        while (true) {
            String candidateOrigin = origins.get(random.nextInt(origins.size()));
            String candidateDest = destinations.get(random.nextInt(destinations.size()));
            if (!candidateOrigin.equals(candidateDest)) {
                origin = candidateOrigin;
                destination = candidateDest;
                break;
            }
        }

        createdCount++;
        return Optional.of(new Vehicle(createdCount, origin, destination, currentTick));
    }

    public int getCreatedCount() {
        return createdCount;
    }

    public int getTotalVehicles() {
        return totalVehicles;
    }

    public boolean isFinished() {
        return createdCount >= totalVehicles;
    }

    public long getSeed() {
        return seed;
    }
}