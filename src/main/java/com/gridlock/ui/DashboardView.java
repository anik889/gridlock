package com.gridlock.ui;

import com.gridlock.engine.SimulationEngine;
import com.gridlock.engine.Statistics;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

public class DashboardView extends VBox {
    private final Label clockLabel = createMetricLabel("Tick: 0");
    private final Label generatedLabel = createMetricLabel("Generated: 0");
    private final Label movingLabel = createMetricLabel("Moving: 0");
    private final Label queuedLabel = createMetricLabel("Queued: 0");
    private final Label pendingLabel = createMetricLabel("Pending: 0");
    private final Label completedLabel = createMetricLabel("Completed: 0");
    private final Label blockedLabel = createMetricLabel("Blocked: 0");
    private final Label statusLabel = new Label("Status: Ready");

    public DashboardView() {
        setSpacing(6);
        setPadding(new Insets(10, 14, 10, 14));
        setStyle("-fx-background-color: #1e293b; -fx-border-color: #334155; -fx-border-width: 0 0 1 0;");

        HBox metricsRow = new HBox(18,
                clockLabel, generatedLabel, movingLabel,
                queuedLabel, pendingLabel, completedLabel, blockedLabel);

        statusLabel.setStyle("-fx-text-fill: #38bdf8; -fx-font-weight: bold; -fx-font-size: 12px;");
        getChildren().addAll(metricsRow, statusLabel);
    }

    private static Label createMetricLabel(String text) {
        Label lbl = new Label(text);
        lbl.setStyle("-fx-text-fill: #f8fafc; -fx-font-family: 'Monospace'; -fx-font-size: 12px; -fx-font-weight: bold;");
        return lbl;
    }

    public void refresh(SimulationEngine engine) {
        if (engine == null) {
            return;
        }
        clockLabel.setText("Tick: " + engine.getClock());
        Statistics.TickSnapshot snap = engine.getStatistics().getLatest();
        if (snap != null) {
            generatedLabel.setText("Generated: " + snap.generated());
            movingLabel.setText("Moving: " + snap.moving());
            queuedLabel.setText("Queued: " + snap.queued());
            pendingLabel.setText("Pending: " + snap.pending());
            completedLabel.setText("Completed: " + snap.completed());
            blockedLabel.setText("Blocked: " + snap.blocked());
        } else {
            generatedLabel.setText("Generated: 0");
            movingLabel.setText("Moving: 0");
            queuedLabel.setText("Queued: 0");
            pendingLabel.setText("Pending: 0");
            completedLabel.setText("Completed: 0");
            blockedLabel.setText("Blocked: 0");
        }

        if (engine.isEnded()) {
            String reason = engine.getEndReason() != null ? engine.getEndReason() : "Ended";
            boolean gridlocked = reason.startsWith("Gridlock");
            statusLabel.setStyle(gridlocked
                    ? "-fx-text-fill: #ef4444; -fx-font-weight: bold; -fx-font-size: 12px;"
                    : "-fx-text-fill: #22c55e; -fx-font-weight: bold; -fx-font-size: 12px;");
            statusLabel.setText("Status: " + reason);
        } else {
            statusLabel.setStyle("-fx-text-fill: #38bdf8; -fx-font-weight: bold; -fx-font-size: 12px;");
            statusLabel.setText("Status: Running (Click any road to close/reopen, or intersection to inspect signal)");
        }
    }
}