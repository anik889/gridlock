package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;

import java.util.List;

public class FixedTimeStrategy extends SignalStrategy {
    public static final int FIXED_GREEN_TICKS = 10;

    @Override
    public int greenDuration(int currentIndex, List<DirectedRoad> approaches, RoadNetwork network) {
        return FIXED_GREEN_TICKS;
    }

    @Override
    public boolean shouldEndGreen(
            int currentIndex, int elapsedGreenTicks, int plannedGreenTicks,
            List<DirectedRoad> approaches, RoadNetwork network) {
        return elapsedGreenTicks >= plannedGreenTicks;
    }

    @Override
    public int nextApproach(int currentIndex, List<DirectedRoad> approaches, RoadNetwork network) {
        return (currentIndex + 1) % approaches.size();
    }
}