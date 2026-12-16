package com.gridlock;

import javafx.animation.AnimationTimer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.util.List;

/** Main JavaFX screen for GRIDLOCK. */
public class MainWindow extends BorderPane {
    private static final double MAP_WIDTH = 900;
    private static final double MAP_HEIGHT = 560;

    private enum MapTool { INSPECT, ADD_INTERSECTION, ADD_ROAD }

    private final SimulationEngine engine = new SimulationEngine();
    private final Canvas canvas = new Canvas(MAP_WIDTH, MAP_HEIGHT);
    private final Label tickLabel = new Label("0");
    private final Label activeLabel = new Label("0");
    private final Label waitingLabel = new Label("0");
    private final Label completedLabel = new Label("0");
    private final Label avgWaitLabel = new Label("0.0 ticks");
    private final Label modeLabel = new Label("ADAPTIVE");
    private final Label modeDescription = new Label();
    private final Label actionLabel = new Label("Ready. Press Start or Step to begin.");
    private final Label selectedRoadLabel = new Label("No road selected");
    private final VBox signalDetailsBox = new VBox(6);
    private final VBox activityBox = new VBox(6);
    private final Button runButton = new Button("Start simulation");
    private final Button modeButton = new Button("Switch to fixed time");
    private final Button closeRoadButton = new Button("Close selected road");

    private final ToggleButton inspectToolBtn = new ToggleButton("Inspect");
    private final ToggleButton addNodeToolBtn = new ToggleButton("+ Intersection");
    private final ToggleButton addRoadToolBtn = new ToggleButton("+ Road");

    private MapTool currentTool = MapTool.INSPECT;
    private String pendingRoadStartId;
    private String selectedRoadId;
    private boolean running;
    private long lastUpdate;
    private final AnimationTimer timer;

    public MainWindow() {
        setStyle("-fx-background-color: #0b1220;");
        setTop(createToolbar());
        setCenter(createMapArea());
        setRight(createSidePanel());
        setBottom(createStatusBar());

        timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (running && now - lastUpdate >= 350_000_000L) {
                    engine.tick();
                    lastUpdate = now;
                    List<String> cycle = engine.detectGridlockCycle();
                    if (!cycle.isEmpty()) {
                        actionLabel.setText("GRIDLOCK DETECTED  •  Circular wait: " + String.join(" -> ", cycle));
                    } else {
                        actionLabel.setText("RUNNING  •  Simulation advanced to tick " + engine.getTickCount());
                    }
                    updateDashboard();
                    drawMap();
                }
            }
        };
        updateDashboard();
        drawMap();
    }

    private HBox createToolbar() {
        Label title = new Label("GRIDLOCK");
        title.setFont(Font.font("Arial", FontWeight.EXTRA_BOLD, 24));
        title.setTextFill(Color.WHITE);
        Label subtitle = new Label("ADAPTIVE TRAFFIC NETWORK SIMULATOR");
        subtitle.setTextFill(Color.web("#8fa3bd"));
        subtitle.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        VBox brand = new VBox(3, title, subtitle);

        ToggleGroup toolGroup = new ToggleGroup();
        inspectToolBtn.setToggleGroup(toolGroup);
        addNodeToolBtn.setToggleGroup(toolGroup);
        addRoadToolBtn.setToggleGroup(toolGroup);
        inspectToolBtn.setSelected(true);
        styleToggle(inspectToolBtn);
        styleToggle(addNodeToolBtn);
        styleToggle(addRoadToolBtn);

        inspectToolBtn.setOnAction(e -> {
            currentTool = MapTool.INSPECT;
            pendingRoadStartId = null;
            actionLabel.setText("INSPECT MODE  •  Click any road on the map to inspect or close/reopen it.");
            drawMap();
        });
        addNodeToolBtn.setOnAction(e -> {
            currentTool = MapTool.ADD_INTERSECTION;
            pendingRoadStartId = null;
            actionLabel.setText("ADD INTERSECTION  •  Click anywhere on the map to place a new intersection.");
            drawMap();
        });
        addRoadToolBtn.setOnAction(e -> {
            currentTool = MapTool.ADD_ROAD;
            pendingRoadStartId = null;
            actionLabel.setText("ADD ROAD  •  Click the first intersection, then click the second intersection.");
            drawMap();
        });

        styleButton(runButton, "#2563eb");
        runButton.setOnAction(event -> toggleSimulation());

        Button stepButton = new Button("Step +1 tick");
        styleButton(stepButton, "#334155");
        stepButton.setTooltip(new javafx.scene.control.Tooltip("Advance the simulation by exactly one tick."));
        stepButton.setOnAction(event -> {
            if (running) {
                actionLabel.setText("Pause the simulation before using Step.");
                return;
            }
            engine.tick();
            actionLabel.setText("STEP COMPLETE  •  Tick " + engine.getTickCount()
                    + " processed. See the activity log for actual vehicle and signal changes.");
            updateDashboard();
            drawMap();
        });

        Button addVehicleButton = new Button("+ Add vehicle");
        styleButton(addVehicleButton, "#0f766e");
        addVehicleButton.setTooltip(new javafx.scene.control.Tooltip("Add one visible vehicle to the network."));
        addVehicleButton.setOnAction(event -> {
            boolean added = engine.addRandomVehicle();
            if (added) {
                Vehicle vehicle = engine.getVehicles().get(engine.getVehicles().size() - 1);
                actionLabel.setText("VEHICLE ADDED  •  Vehicle V" + vehicle.getId()
                        + " is waiting at intersection " + vehicle.getCurrentIntersection() + ".");
                engine.addActivityEvent("Vehicle V" + vehicle.getId() + " added at intersection "
                        + vehicle.getCurrentIntersection() + "; destination " + vehicle.getDestination() + ".");
            } else {
                actionLabel.setText("Could not add a vehicle: no available route was found.");
            }
            updateDashboard();
            drawMap();
        });

        styleButton(modeButton, "#7c3aed");
        modeButton.setOnAction(event -> {
            SimulationEngine.SignalMode nextMode = engine.isAdaptiveMode()
                    ? SimulationEngine.SignalMode.FIXED : SimulationEngine.SignalMode.ADAPTIVE;
            engine.setSignalMode(nextMode);
            engine.addActivityEvent(nextMode == SimulationEngine.SignalMode.ADAPTIVE
                    ? "Adaptive signals enabled: green time now responds to waiting queues."
                    : "Fixed-time signals enabled: each direction receives 8 green ticks.");
            actionLabel.setText(nextMode == SimulationEngine.SignalMode.ADAPTIVE
                    ? "SIGNAL MODE  •  Adaptive: green time changes with waiting traffic."
                    : "SIGNAL MODE  •  Fixed: each direction receives 8 ticks of green time.");
            updateDashboard();
            drawMap();
        });

        Button resetButton = new Button("Reset");
        styleButton(resetButton, "#7f1d1d");
        resetButton.setOnAction(event -> {
            stopSimulation();
            engine.reset();
            selectedRoadId = null;
            pendingRoadStartId = null;
            currentTool = MapTool.INSPECT;
            inspectToolBtn.setSelected(true);
            actionLabel.setText("Simulation reset. Add vehicles or press Start.");
            updateDashboard();
            drawMap();
        });

        HBox buttons = new HBox(7,
                inspectToolBtn, addNodeToolBtn, addRoadToolBtn,
                runButton, stepButton, addVehicleButton, modeButton, resetButton);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        HBox bar = new HBox(18, brand, buttons);
        bar.setPadding(new Insets(14, 18, 14, 18));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color: #111c2e; -fx-border-color: #26364d; -fx-border-width: 0 0 1 0;");
        HBox.setHgrow(buttons, Priority.ALWAYS);
        return bar;
    }

    private StackPane createMapArea() {
        StackPane mapPane = new StackPane(canvas);
        mapPane.setPadding(new Insets(18));
        mapPane.setStyle("-fx-background-color: #0b1220;");
        canvas.widthProperty().bind(mapPane.widthProperty().subtract(36));
        canvas.heightProperty().bind(mapPane.heightProperty().subtract(36));
        canvas.widthProperty().addListener((obs, oldValue, newValue) -> drawMap());
        canvas.heightProperty().addListener((obs, oldValue, newValue) -> drawMap());
        canvas.setOnMouseClicked(event -> handleCanvasClick(event.getX(), event.getY()));
        return mapPane;
    }

    private HBox createStatusBar() {
        actionLabel.setTextFill(Color.web("#cbd5e1"));
        actionLabel.setFont(Font.font("Arial", FontWeight.BOLD, 11));
        HBox statusBar = new HBox(actionLabel);
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.setPadding(new Insets(11, 20, 11, 20));
        statusBar.setStyle("-fx-background-color: #111c2e; -fx-border-color: #26364d; -fx-border-width: 1 0 0 0;");
        return statusBar;
    }

    private ScrollPane createSidePanel() {
        VBox panel = new VBox(12);
        panel.setPrefWidth(255);
        panel.setPadding(new Insets(20, 18, 18, 18));
        panel.setStyle("-fx-background-color: #111c2e; -fx-border-color: #26364d; -fx-border-width: 0 0 0 1;");

        panel.getChildren().add(sectionTitle("LIVE SIMULATION"));
        panel.getChildren().addAll(metricCard("SIMULATION TICK", tickLabel),
                metricCard("ACTIVE VEHICLES", activeLabel),
                metricCard("WAITING VEHICLES", waitingLabel),
                metricCard("COMPLETED TRIPS", completedLabel),
                metricCard("AVG WAIT / TRIP", avgWaitLabel));

        panel.getChildren().add(sectionTitle("TRAFFIC SIGNALS"));
        modeLabel.setTextFill(Color.web("#c4b5fd"));
        modeLabel.setFont(Font.font("Arial", FontWeight.EXTRA_BOLD, 15));
        modeDescription.setTextFill(Color.web("#a6b5ca"));
        modeDescription.setWrapText(true);
        modeDescription.setFont(Font.font("Arial", 11));
        panel.getChildren().addAll(modeLabel, modeDescription);
        Label signalHint = new Label("Live signal decisions by intersection");
        signalHint.setTextFill(Color.web("#8fa3bd"));
        signalHint.setFont(Font.font("Arial", 10));
        panel.getChildren().add(signalHint);
        signalDetailsBox.setPadding(new Insets(8));
        signalDetailsBox.setStyle("-fx-background-color: #0d1929; -fx-background-radius: 7;");
        panel.getChildren().add(signalDetailsBox);

        panel.getChildren().add(sectionTitle("LAST SIMULATION CHANGES"));
        activityBox.setPadding(new Insets(8));
        activityBox.setStyle("-fx-background-color: #0d1929; -fx-background-radius: 7;");
        panel.getChildren().add(activityBox);

        panel.getChildren().add(sectionTitle("MAP LEGEND"));
        panel.getChildren().addAll(legendRow("#38bdf8", "Open road"),
                legendRow("#f59e0b", "Busy road"),
                legendRow("#ef4444", "Closed road"),
                legendRow("#f8fafc", "Moving vehicle"),
                legendRow("#34d399", "Green signal"));

        panel.getChildren().add(sectionTitle("SELECTED ROAD"));
        selectedRoadLabel.setWrapText(true);
        selectedRoadLabel.setTextFill(Color.web("#dbe5f2"));
        closeRoadButton.setMaxWidth(Double.MAX_VALUE);
        closeRoadButton.setDisable(true);
        styleButton(closeRoadButton, "#b91c1c");
        closeRoadButton.setOnAction(event -> {
            if (selectedRoadId != null) {
                engine.toggleRoadClosure(selectedRoadId);
                updateDashboard();
                drawMap();
            }
        });
        panel.getChildren().addAll(selectedRoadLabel, closeRoadButton);

        Label tip = new Label("Use Inspect to click roads and toggle closures, or use + Intersection and + Road to expand the map.");
        tip.setWrapText(true);
        tip.setTextFill(Color.web("#71839c"));
        tip.setFont(Font.font("Arial", 10));
        panel.getChildren().add(tip);
        ScrollPane scrollPane = new ScrollPane(panel);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setStyle("-fx-background: #111c2e; -fx-background-color: #111c2e; -fx-border-color: #26364d; -fx-border-width: 0 0 0 1;");
        scrollPane.setPrefViewportWidth(285);
        return scrollPane;
    }

    private VBox metricCard(String name, Label value) {
        Label heading = new Label(name);
        heading.setTextFill(Color.web("#8fa3bd"));
        heading.setFont(Font.font("Arial", FontWeight.BOLD, 9));
        value.setTextFill(Color.WHITE);
        value.setFont(Font.font("Arial", FontWeight.EXTRA_BOLD, 20));
        VBox card = new VBox(4, heading, value);
        card.setPadding(new Insets(9, 12, 9, 12));
        card.setStyle("-fx-background-color: #17263a; -fx-background-radius: 8; -fx-border-color: #263b55; -fx-border-radius: 8;");
        return card;
    }

    private HBox legendRow(String color, String description) {
        Label dot = new Label("●");
        dot.setTextFill(Color.web(color));
        Label text = new Label(description);
        text.setTextFill(Color.web("#a6b5ca"));
        text.setFont(Font.font("Arial", 11));
        return new HBox(9, dot, text);
    }

    private Label sectionTitle(String text) {
        Label label = new Label(text);
        label.setTextFill(Color.web("#38bdf8"));
        label.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        return label;
    }

    private void toggleSimulation() {
        running = !running;
        runButton.setText(running ? "Pause simulation" : "Start simulation");
        if (running) {
            lastUpdate = 0;
            actionLabel.setText("RUNNING  •  Vehicles move automatically; new vehicles appear every 5 ticks.");
            timer.start();
        } else {
            actionLabel.setText("PAUSED  •  Press Start to continue or Step +1 tick to advance once.");
            timer.stop();
        }
    }

    private void stopSimulation() {
        running = false;
        runButton.setText("Start simulation");
        timer.stop();
    }

    private void updateDashboard() {
        tickLabel.setText(String.valueOf(engine.getTickCount()));
        activeLabel.setText(String.valueOf(engine.getActiveVehicles()));
        waitingLabel.setText(String.valueOf(engine.getWaitingVehicles()));
        completedLabel.setText(String.valueOf(engine.getCompletedVehicles()));
        avgWaitLabel.setText(String.format("%.1f ticks", engine.getAverageWaitingTime()));
        modeLabel.setText(engine.isAdaptiveMode() ? "ADAPTIVE MODE" : "FIXED-TIME MODE");
        modeDescription.setText(engine.isAdaptiveMode()
                ? "Adaptive: each intersection counts its H/V queues. Green time = 5 + 2 ticks per waiting vehicle (maximum 14)."
                : "Fixed: horizontal and vertical directions each receive 8 green ticks, regardless of queues.");
        modeButton.setText(engine.isAdaptiveMode() ? "Switch to fixed time" : "Switch to adaptive");
        updateSignalDetails();
        updateActivityLog();
        updateRoadDetails();
    }

    private void updateSignalDetails() {
        signalDetailsBox.getChildren().clear();
        for (TrafficNetwork.Intersection intersection : engine.getNetwork().getIntersections()) {
            String id = intersection.getId();
            int horizontalWaiting = engine.getHorizontalWaitingCount(id);
            int verticalWaiting = engine.getVerticalWaitingCount(id);
            String greenDirection = engine.getGreenDirection(id);
            int horizontalGreenTime = engine.getGreenDurationForDirection(id, true);
            int verticalGreenTime = engine.getGreenDurationForDirection(id, false);
            int ticksLeft = engine.getTicksRemaining(id);
            String text = id + "   H queue: " + horizontalWaiting + "   V queue: " + verticalWaiting
                    + "\nH green: " + horizontalGreenTime + " ticks   |   V green: " + verticalGreenTime + " ticks"
                    + "\nNOW: " + greenDirection + " GREEN  •  " + ticksLeft + " ticks left";
            Label row = new Label(text);
            row.setTextFill(Color.web("#dbeafe"));
            row.setFont(Font.font("Arial", FontWeight.BOLD, 10));
            row.setWrapText(true);
            row.setMaxWidth(Double.MAX_VALUE);
            row.setStyle("-fx-background-color: #17263a; -fx-background-radius: 5; -fx-padding: 7;");
            signalDetailsBox.getChildren().add(row);
        }
    }

    private void updateActivityLog() {
        activityBox.getChildren().clear();
        if (engine.getRecentEvents().isEmpty()) {
            Label empty = new Label("No changes yet. Add a vehicle, then press Step +1 tick.");
            empty.setTextFill(Color.web("#8fa3bd"));
            empty.setFont(Font.font("Arial", 10));
            empty.setWrapText(true);
            activityBox.getChildren().add(empty);
            return;
        }
        for (String event : engine.getRecentEvents()) {
            Label item = new Label("• " + event);
            item.setTextFill(Color.web("#cbd5e1"));
            item.setFont(Font.font("Arial", 10));
            item.setWrapText(true);
            item.setMaxWidth(Double.MAX_VALUE);
            activityBox.getChildren().add(item);
        }
    }

    private void updateRoadDetails() {
        TrafficNetwork.Road road = selectedRoadId == null ? null : engine.getNetwork().getRoad(selectedRoadId);
        if (road == null) {
            selectedRoadLabel.setText("No road selected");
            closeRoadButton.setText("Close selected road");
            closeRoadButton.setDisable(true);
            return;
        }
        selectedRoadLabel.setText(road.getFrom() + "  ->  " + road.getTo()
                + "\nVehicles: " + road.getVehicleCount() + "/" + road.getCapacity()
                + "\nTravel time: " + road.getTravelTime() + " ticks"
                + "\nStatus: " + (road.isClosed() ? "CLOSED" : "OPEN"));
        closeRoadButton.setDisable(false);
        closeRoadButton.setText(road.isClosed() ? "Reopen road" : "Close road");
    }

    private void handleCanvasClick(double mouseX, double mouseY) {
        double scaleX = canvas.getWidth() / MAP_WIDTH;
        double scaleY = canvas.getHeight() / MAP_HEIGHT;

        if (currentTool == MapTool.ADD_INTERSECTION) {
            String nextId = nextAvailableNodeId();
            double logicalX = Math.max(45, Math.min(MAP_WIDTH - 45, mouseX / scaleX));
            double logicalY = Math.max(45, Math.min(MAP_HEIGHT - 45, mouseY / scaleY));
            engine.getNetwork().addIntersection(nextId, logicalX, logicalY);
            engine.registerIntersectionSignal(nextId);
            engine.addActivityEvent("Added intersection " + nextId + ".");
            actionLabel.setText("INTERSECTION ADDED  •  Created intersection " + nextId + ".");
            currentTool = MapTool.INSPECT;
            inspectToolBtn.setSelected(true);
            updateDashboard();
            drawMap();
            return;
        }

        if (currentTool == MapTool.ADD_ROAD) {
            String clickedNode = findIntersectionAt(mouseX, mouseY, scaleX, scaleY);
            if (clickedNode == null) {
                actionLabel.setText("ADD ROAD  •  Click directly on an intersection circle.");
                return;
            }
            if (pendingRoadStartId == null) {
                pendingRoadStartId = clickedNode;
                actionLabel.setText("ADD ROAD  •  Start: " + clickedNode + " -> now click destination intersection.");
                drawMap();
            } else if (!pendingRoadStartId.equals(clickedNode)) {
                try {
                    engine.getNetwork().addTwoWayRoad(pendingRoadStartId, clickedNode, 4, 7);
                    engine.addActivityEvent("Added two-way road " + pendingRoadStartId + " <-> " + clickedNode + ".");
                    actionLabel.setText("ROAD ADDED  •  Connected " + pendingRoadStartId + " <-> " + clickedNode + ".");
                } catch (IllegalArgumentException ex) {
                    actionLabel.setText("ROAD SKIPPED  •  " + ex.getMessage());
                }
                pendingRoadStartId = null;
                currentTool = MapTool.INSPECT;
                inspectToolBtn.setSelected(true);
                updateDashboard();
                drawMap();
            }
            return;
        }

        selectRoad(mouseX, mouseY);
    }

    private String findIntersectionAt(double mouseX, double mouseY, double scaleX, double scaleY) {
        for (TrafficNetwork.Intersection point : engine.getNetwork().getIntersections()) {
            double x = point.getX() * scaleX;
            double y = point.getY() * scaleY;
            if (Math.hypot(mouseX - x, mouseY - y) <= 24) {
                return point.getId();
            }
        }
        return null;
    }

    private String nextAvailableNodeId() {
        for (char c = 'A'; c <= 'Z'; c++) {
            String id = String.valueOf(c);
            if (engine.getNetwork().getIntersection(id) == null) return id;
        }
        int n = 1;
        while (engine.getNetwork().getIntersection("N" + n) != null) n++;
        return "N" + n;
    }

    private void selectRoad(double mouseX, double mouseY) {
        double scaleX = canvas.getWidth() / MAP_WIDTH;
        double scaleY = canvas.getHeight() / MAP_HEIGHT;
        double bestDistance = 14;
        String bestRoadId = null;
        for (TrafficNetwork.Road road : engine.getNetwork().getRoads()) {
            TrafficNetwork.Intersection from = engine.getNetwork().getIntersection(road.getFrom());
            TrafficNetwork.Intersection to = engine.getNetwork().getIntersection(road.getTo());
            double x1 = from.getX() * scaleX;
            double y1 = from.getY() * scaleY;
            double x2 = to.getX() * scaleX;
            double y2 = to.getY() * scaleY;
            double distance = distanceToLine(mouseX, mouseY, x1, y1, x2, y2);
            if (distance < bestDistance) {
                bestDistance = distance;
                bestRoadId = road.getId();
            }
        }
        if (bestRoadId != null) {
            selectedRoadId = bestRoadId;
            updateRoadDetails();
            drawMap();
        }
    }

    private double distanceToLine(double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared == 0) return Math.hypot(px - x1, py - y1);
        double position = Math.max(0, Math.min(1, ((px - x1) * dx + (py - y1) * dy) / lengthSquared));
        return Math.hypot(px - (x1 + position * dx), py - (y1 + position * dy));
    }

    private void drawMap() {
        if (canvas.getWidth() <= 0 || canvas.getHeight() <= 0) return;
        GraphicsContext gc = canvas.getGraphicsContext2D();
        double scaleX = canvas.getWidth() / MAP_WIDTH;
        double scaleY = canvas.getHeight() / MAP_HEIGHT;
        gc.setFill(Color.web("#0d1929"));
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        drawGrid(gc);

        for (TrafficNetwork.Road road : engine.getNetwork().getRoads()) {
            TrafficNetwork.Intersection from = engine.getNetwork().getIntersection(road.getFrom());
            TrafficNetwork.Intersection to = engine.getNetwork().getIntersection(road.getTo());
            double x1 = from.getX() * scaleX;
            double y1 = from.getY() * scaleY;
            double x2 = to.getX() * scaleX;
            double y2 = to.getY() * scaleY;
            boolean selected = road.getId().equals(selectedRoadId);
            Color roadColor = road.isClosed() ? Color.web("#ef4444")
                    : road.getVehicleCount() >= road.getCapacity() ? Color.web("#f59e0b")
                    : Color.web("#38bdf8");
            gc.setStroke(Color.web("#26384d"));
            gc.setLineWidth(13);
            gc.strokeLine(x1, y1, x2, y2);
            if (road.getId().equals(engine.getLastChangedRoadId())) {
                gc.setStroke(Color.web("#facc15", 0.75));
                gc.setLineWidth(9);
                gc.strokeLine(x1, y1, x2, y2);
            }
            gc.setStroke(selected ? Color.WHITE : roadColor);
            gc.setLineWidth(selected ? 5 : 3);
            gc.strokeLine(x1, y1, x2, y2);

            if (road.getFrom().compareTo(road.getTo()) < 0) {
                gc.setFill(Color.web("#d3dfed"));
                gc.setFont(Font.font("Arial", FontWeight.BOLD, 10));
                gc.fillText(road.getVehicleCount() + "/" + road.getCapacity(),
                        (x1 + x2) / 2 + 7, (y1 + y2) / 2 - 8);
            }
        }

        drawVehicles(gc, scaleX, scaleY);
        drawIntersections(gc, scaleX, scaleY);

        gc.setFill(Color.web("#8296b1"));
        gc.setFont(Font.font("Arial", 10));
        gc.fillText("H / V = horizontal and vertical signals     Small cars = vehicles", 18, canvas.getHeight() - 15);
    }

    private void drawVehicles(GraphicsContext gc, double scaleX, double scaleY) {
        Color[] vehicleColors = {Color.web("#f8fafc"), Color.web("#fbbf24"), Color.web("#fb7185"), Color.web("#a78bfa"), Color.web("#4ade80")};
        for (Vehicle vehicle : engine.getVehicles()) {
            Color carColor = vehicleColors[vehicle.getId() % vehicleColors.length];
            if (vehicle.isMoving()) {
                TrafficNetwork.Road road = engine.getNetwork().getRoad(vehicle.getCurrentRoadId());
                if (road == null) continue;
                TrafficNetwork.Intersection from = engine.getNetwork().getIntersection(road.getFrom());
                TrafficNetwork.Intersection to = engine.getNetwork().getIntersection(road.getTo());
                double progress = 1.0 - (double) vehicle.getRemainingTime() / road.getTravelTime();
                double x = (from.getX() + (to.getX() - from.getX()) * progress) * scaleX;
                double y = (from.getY() + (to.getY() - from.getY()) * progress) * scaleY;
                double angle = Math.toDegrees(Math.atan2((to.getY() - from.getY()) * scaleY,
                        (to.getX() - from.getX()) * scaleX));
                drawCar(gc, x, y, angle, carColor);
            } else {
                TrafficNetwork.Intersection point = engine.getNetwork().getIntersection(vehicle.getCurrentIntersection());
                if (point == null) continue;
                int samePlaceIndex = 0;
                for (Vehicle other : engine.getVehicles()) {
                    if (other.getId() >= vehicle.getId() && !other.isMoving()
                            && other.getCurrentIntersection().equals(vehicle.getCurrentIntersection())) {
                        samePlaceIndex++;
                    }
                }
                int position = samePlaceIndex - 1;
                double x = point.getX() * scaleX + 29 + (position % 4) * 13;
                double y = point.getY() * scaleY + 18 + (position / 4) * 12;
                drawCar(gc, x, y, 0, carColor);
            }
        }
    }

    private void drawCar(GraphicsContext gc, double x, double y, double angle, Color color) {
        gc.save();
        gc.translate(x, y);
        gc.rotate(angle);
        gc.setFill(Color.color(0, 0, 0, 0.45));
        gc.fillRoundRect(-7, -4, 17, 11, 5, 5);
        gc.setFill(color);
        gc.fillRoundRect(-8, -5, 16, 10, 4, 4);
        gc.setFill(Color.web("#334155"));
        gc.fillRoundRect(-4, -3, 7, 6, 2, 2);
        gc.restore();
    }

    private void drawIntersections(GraphicsContext gc, double scaleX, double scaleY) {
        for (TrafficNetwork.Intersection point : engine.getNetwork().getIntersections()) {
            double x = point.getX() * scaleX;
            double y = point.getY() * scaleY;
            boolean isPendingStart = point.getId().equals(pendingRoadStartId);
            gc.setFill(Color.color(0.02, 0.06, 0.12, 0.65));
            gc.fillOval(x - 23, y - 23, 46, 46);
            gc.setFill(Color.web("#1e334c"));
            gc.fillOval(x - 18, y - 18, 36, 36);
            gc.setStroke(isPendingStart ? Color.web("#facc15") : Color.web("#d7e4f3"));
            gc.setLineWidth(isPendingStart ? 3 : 2);
            gc.strokeOval(x - 18, y - 18, 36, 36);
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font("Arial", FontWeight.EXTRA_BOLD, 13));
            gc.fillText(point.getId(), x - 4, y + 5);

            boolean horizontalGreen = engine.getSignalText(point.getId()).startsWith("HORIZONTAL");
            drawSignalLamp(gc, x - 19, y - 29, horizontalGreen);
            drawSignalLamp(gc, x + 11, y - 29, !horizontalGreen);
            gc.setFill(Color.web("#9fb2c9"));
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 8));
            gc.fillText("H", x - 22, y - 34);
            gc.fillText("V", x + 8, y - 34);
        }
    }

    private void drawSignalLamp(GraphicsContext gc, double x, double y, boolean green) {
        gc.setFill(green ? Color.web("#22c55e") : Color.web("#ef4444"));
        gc.fillOval(x, y, 8, 8);
        gc.setStroke(Color.web("#0b1220"));
        gc.setLineWidth(1);
        gc.strokeOval(x, y, 8, 8);
    }

    private void drawGrid(GraphicsContext gc) {
        gc.setStroke(Color.web("#18283b"));
        gc.setLineWidth(1);
        for (double x = 0; x < canvas.getWidth(); x += 40) gc.strokeLine(x, 0, x, canvas.getHeight());
        for (double y = 0; y < canvas.getHeight(); y += 40) gc.strokeLine(0, y, canvas.getWidth(), y);
    }

    private void styleButton(Button button, String color) {
        button.setStyle("-fx-background-color: " + color + "; -fx-text-fill: white;"
                + " -fx-font-weight: bold; -fx-background-radius: 7; -fx-padding: 8 11 8 11;"
                + " -fx-cursor: hand;");
    }

    private void styleToggle(ToggleButton button) {
        button.setStyle("-fx-background-color: #1e293b; -fx-text-fill: #e2e8f0;"
                + " -fx-font-weight: bold; -fx-background-radius: 7; -fx-padding: 8 10 8 10;"
                + " -fx-cursor: hand;");
    }
}
