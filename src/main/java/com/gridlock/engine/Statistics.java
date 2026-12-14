package com.gridlock.engine;

import com.gridlock.model.Vehicle;
import com.gridlock.model.VehicleState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Statistics {
    public record TickSnapshot(
            int tick,
            int generated,
            int completed,
            int moving,
            int queued,
            int pending,
            int blocked,
            double averageTravelTime,
            double averageWaitingTime) {
    }

    private final List<TickSnapshot> history = new ArrayList<>();

    public void record(int tick, List<Vehicle> vehicles) {
        int generated = vehicles.size();
        int completed = 0;
        int moving = 0;
        int queued = 0;
        int pending = 0;
        int blocked = 0;

        long completedTravelSum = 0;
        long totalWaitingSum = 0;

        for (Vehicle v : vehicles) {
            totalWaitingSum += v.getWaitingTicks();
            switch (v.getState()) {
                case COMPLETED -> {
                    completed++;
                    completedTravelSum += (v.getCompletionTick() - v.getCreationTick());
                }
                case MOVING -> moving++;
                case QUEUED -> queued++;
                case PENDING -> pending++;
                case BLOCKED -> blocked++;
            }
        }

        double avgTravel = completed == 0 ? 0.0 : (double) completedTravelSum / completed;
        double avgWait = generated == 0 ? 0.0 : (double) totalWaitingSum / generated;

        history.add(new TickSnapshot(
                tick, generated, completed, moving, queued, pending, blocked, avgTravel, avgWait));
    }

    public TickSnapshot getLatest() {
        if (history.isEmpty()) {
            return new TickSnapshot(0, 0, 0, 0, 0, 0, 0, 0.0, 0.0);
        }
        return history.get(history.size() - 1);
    }

    public List<TickSnapshot> getHistory() {
        return Collections.unmodifiableList(history);
    }
}