package com.gridlock.engine;

import com.gridlock.model.DirectedRoad;
import com.gridlock.model.SignalState;

import java.util.List;
import java.util.Objects;

public class Signal {
    public static final int YELLOW_TICKS = 2;
    public static final int ALL_RED_TICKS = 1;

    private final String intersectionId;
    private final List<DirectedRoad> approaches;
    private final SignalStrategy strategy;

    private int currentApproachIndex;
    private SignalState state;
    private int ticksInState;
    private int plannedGreenTicks;

    public Signal(String intersectionId, List<DirectedRoad> approaches, SignalStrategy strategy, RoadNetwork network) {
        this.intersectionId = Objects.requireNonNull(intersectionId);
        this.approaches = List.copyOf(Objects.requireNonNull(approaches));
        if (this.approaches.isEmpty()) {
            throw new IllegalArgumentException("Signal requires at least one incoming approach.");
        }
        this.strategy = Objects.requireNonNull(strategy);
        this.currentApproachIndex = 0;
        this.state = SignalState.GREEN;
        this.ticksInState = 0;
        this.plannedGreenTicks = strategy.greenDuration(0, this.approaches, network);
    }

    public void tick(RoadNetwork network) {
        if (approaches.size() == 1) {
            state = SignalState.GREEN;
            ticksInState++;
            return;
        }

        ticksInState++;
        switch (state) {
            case GREEN -> {
                if (strategy.shouldEndGreen(currentApproachIndex, ticksInState, plannedGreenTicks, approaches,
                        network)) {
                    state = SignalState.YELLOW;
                    ticksInState = 0;
                }
            }
            case YELLOW -> {
                if (ticksInState >= YELLOW_TICKS) {
                    state = SignalState.ALL_RED;
                    ticksInState = 0;
                }
            }
            case ALL_RED -> {
                if (ticksInState >= ALL_RED_TICKS) {
                    currentApproachIndex = strategy.nextApproach(currentApproachIndex, approaches, network);
                    state = SignalState.GREEN;
                    ticksInState = 0;
                    plannedGreenTicks = strategy.greenDuration(currentApproachIndex, approaches, network);
                }
            }
        }
    }

    public String getIntersectionId() {
        return intersectionId;
    }

    public SignalState getState() {
        return state;
    }

    public DirectedRoad getActiveApproach() {
        return approaches.get(currentApproachIndex);
    }

    public int getTicksInState() {
        return ticksInState;
    }

    public int getPlannedGreenTicks() {
        return plannedGreenTicks;
    }

    public List<DirectedRoad> getApproaches() {
        return approaches;
    }
}