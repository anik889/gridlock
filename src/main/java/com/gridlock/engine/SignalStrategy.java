package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;

import java.util.List;

public abstract class SignalStrategy {
    public abstract int greenDuration(int currentIndex, List<DirectedRoad> approaches, RoadNetwork network);

    public abstract boolean shouldEndGreen(
            int currentIndex, int elapsedGreenTicks, int plannedGreenTicks,
            List<DirectedRoad> approaches, RoadNetwork network);

    public abstract int nextApproach(int currentIndex, List<DirectedRoad> approaches, RoadNetwork network);

    protected boolean isMovable(DirectedRoad approach, RoadNetwork network) {
        if (approach.getQueueLength() == 0) {
            return false;
        }
        String nextRoadId = approach.peekQueue().peekNextRoadId();
        if (nextRoadId == null) {
            return false;
        }
        DirectedRoad nextRoad = network.getDirectedRoad(nextRoadId);
        return nextRoad != null && nextRoad.canAcceptEntry();
    }
}