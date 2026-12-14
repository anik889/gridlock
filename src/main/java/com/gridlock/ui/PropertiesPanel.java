package com.gridlock.ui;

import com.gridlock.engine.Signal;
import com.gridlock.engine.SimulationEngine;
import com.gridlock.model.DirectedRoad;
import com.gridlock.model.Intersection;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class PropertiesPanel extends VBox {
    private final Label titleLabel = new Label("Inspector");
    private final Label detailLabel = new Label("Click a road or intersection on the map.");
    private final Button toggleCloseButton = new Button("Toggle Road Closure");

    private SimulationEngine engine;
    private String selectedRoadId;
    private Runnable onNetworkMutated;

    public PropertiesPanel() {
        setPrefWidth(260);
        setSpacing(10);
        setPadding(new Insets(14));
        setStyle("-fx-background-color: #1e293b; -fx-border-color: #334155; -fx-border-width: 0 0 0 1;");

        titleLabel.setStyle("-fx-text-fill: #f8fafc; -fx-font-size: 14px; -fx-font-weight: bold;");
        detailLabel.setStyle("-fx-text-fill: #cbd5e1; -fx-font-family: 'Monospace'; -fx-font-size: 12px;");
        detailLabel.setWrapText(true);

        toggleCloseButton.setMaxWidth(Double.MAX_VALUE);
        toggleCloseButton.setDisable(true);
        toggleCloseButton.setStyle("-fx-background-color: #ef4444; -fx-text-fill: white; -fx-font-weight: bold;");
        toggleCloseButton.setOnAction(e -> toggleSelectedRoadClosure());

        getChildren().addAll(titleLabel, detailLabel, toggleCloseButton);
    }

    public void setEngine(SimulationEngine engine) {
        this.engine = engine;
        this.selectedRoadId = null;
        toggleCloseButton.setDisable(true);
        detailLabel.setText("Click a road or intersection on the map.");
    }

    public void setOnNetworkMutated(Runnable onNetworkMutated) {
        this.onNetworkMutated = onNetworkMutated;
    }

    public void showRoad(String roadId) {
        this.selectedRoadId = roadId;
        if (engine == null || roadId == null) {
            return;
        }
        DirectedRoad road = engine.getNetwork().getDirectedRoad(roadId);
        if (road == null) {
            return;
        }
        titleLabel.setText("Road: " + road.getId());
        detailLabel.setText(String.format(
                "From: %s -> To: %s%nLength: %d ticks%nCapacity: %d%nOccupancy: %d%nQueued: %d%nStatus: %s",
                road.getFrom(),
                road.getTo(),
                road.getLengthTicks(),
                road.getCapacity(),
                road.getOccupancy(),
                road.getQueueLength(),
                road.isClosed() ? "CLOSED" : "OPEN"));

        toggleCloseButton.setDisable(false);
        toggleCloseButton.setText(road.isClosed() ? "Reopen Road (" + road.getId() + ")" : "Close Road (" + road.getId() + ")");
        toggleCloseButton.setStyle(road.isClosed()
                ? "-fx-background-color: #22c55e; -fx-text-fill: white; -fx-font-weight: bold;"
                : "-fx-background-color: #ef4444; -fx-text-fill: white; -fx-font-weight: bold;");
    }

    public void showIntersection(String intersectionId) {
        this.selectedRoadId = null;
        toggleCloseButton.setDisable(true);
        if (engine == null || intersectionId == null) {
            return;
        }
        Intersection node = engine.getNetwork().getIntersection(intersectionId);
        Signal signal = engine.getSignals().get(intersectionId);
        if (node == null) {
            return;
        }

        titleLabel.setText("Intersection: " + node.getId());
        if (signal != null) {
            detailLabel.setText(String.format(
                    "Coordinates: (%.0f, %.0f)%nSignal State: %s%nActive Green: %s%nTicks in State: %d / %d",
                    node.getX(),
                    node.getY(),
                    signal.getState(),
                    signal.getActiveApproach().getId(),
                    signal.getTicksInState(),
                    signal.getPlannedGreenTicks()));
        } else {
            detailLabel.setText(String.format("Coordinates: (%.0f, %.0f)%nNo active signal.", node.getX(), node.getY()));
        }
    }

    private void toggleSelectedRoadClosure() {
        if (engine == null || selectedRoadId == null) {
            return;
        }
        DirectedRoad road = engine.getNetwork().getDirectedRoad(selectedRoadId);
        if (road == null) {
            return;
        }
        boolean nextState = !road.isClosed();
        engine.setRoadClosed(road.getFrom(), road.getTo(), nextState);
        showRoad(selectedRoadId);
        if (onNetworkMutated != null) {
            onNetworkMutated.run();
        }
    }
}