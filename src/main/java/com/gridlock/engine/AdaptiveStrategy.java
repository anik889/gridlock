package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;

import java.util.List;

public class AdaptiveStrategy extends SignalStrategy {
    public static final int MIN_GREEN = 4;
    public static final int MAX_GREEN = 20;
    public static final int BASE_GREEN = 4;
    public static final int TICKS_PER_VEHICLE = 2;

    @Override
    public int greenDuration(int currentIndex, List<DirectedRoad> approaches, RoadNetwork network) {
        if (approaches.isEmpty()) {
            return MIN_GREEN;
        }
        int queue = approaches.get(currentIndex).getQueueLength();
        int computed = BASE_GREEN + queue * TICKS_PER_VEHICLE;
        return Math.max(MIN_GREEN, Math.min(MAX_GREEN, computed));
    }

    @Override
    public boolean shouldEndGreen(
            int currentIndex, int elapsedGreenTicks, int plannedGreenTicks,
            List<DirectedRoad> approaches, RoadNetwork network) {
        if (elapsedGreenTicks >= plannedGreenTicks) {
            return true;
        }
        if (elapsedGreenTicks < MIN_GREEN) {
            return false;
        }
        // Cut green short if the active approach has no vehicle that can move
        // while another approach has a movable vehicle waiting.
        DirectedRoad current = approaches.get(currentIndex);
        if (!isMovable(current, network)) {
            for (int i = 0; i < approaches.size(); i++) {
                if (i != currentIndex && isMovable(approaches.get(i), network)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public int nextApproach(int currentIndex, List<DirectedRoad> approaches, RoadNetwork network) {
        int n = approaches.size();
        if (n <= 1) {
            return 0;
        }

        int bestIndex = (currentIndex + 1) % n;
        int bestScore = -1;

        for (int offset = 1; offset <= n; offset++) {
            int candidate = (currentIndex + offset) % n;
            DirectedRoad road = approaches.get(candidate);
            int queue = road.getQueueLength();
            // Prioritize approaches with movable vehicles; fall back to raw queue length
            int score = isMovable(road, network) ? (queue * 10 + 1) : queue;
            if (score > bestScore) {
                bestScore = score;
                bestIndex = candidate;
            }
        }
        return bestIndex;
    }
}