package com.gridlock.ui;

import com.gridlock.engine.SimulationEngine;
import com.gridlock.storage.ProjectData;
import com.gridlock.storage.ProjectStorage;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.Duration;

import java.io.File;
import java.util.List;

public class MainWindow extends BorderPane {
    private final ProjectStorage storage = new ProjectStorage();
    private ProjectData currentProject;
    private SimulationEngine engine;

    private final DashboardView dashboardView = new DashboardView();
    private final NetworkCanvas networkCanvas = new NetworkCanvas(740, 500);
    private final PropertiesPanel propertiesPanel = new PropertiesPanel();

    private final Button playPauseBtn = new Button("Play");
    private final Button stepBtn = new Button("Step +1");
    private final Button resetBtn = new Button("Reset");
    private final ComboBox<String> strategyBox = new ComboBox<>();
    private final Slider speedSlider = new Slider(1, 20, 5);

    private final ToggleButton selectModeBtn = new ToggleButton("Select");
    private final ToggleButton addNodeModeBtn = new ToggleButton("+ Node");
    private final ToggleButton addRoadModeBtn = new ToggleButton("+ Road");

    private final Button demoPresetBtn = new Button("Demo Grid");
    private final Button gridlockPresetBtn = new Button("Gridlock Loop");
    private final Button saveBtn = new Button("Save JSON");
    private final Button loadBtn = new Button("Load JSON");

    private Timeline timeline;
    private boolean playing;

    public MainWindow() {
        currentProject = ProjectStorage.createDefaultDemoProject();
        setupToolbar();
        setupTimeline();

        VBox topContainer = new VBox(buildPrimaryToolbar(), buildEditorToolbar(), dashboardView);
        setTop(topContainer);
        setCenter(networkCanvas);
        setRight(propertiesPanel);

        networkCanvas.setOnRoadSelected(propertiesPanel::showRoad);
        networkCanvas.setOnIntersectionSelected(propertiesPanel::showIntersection);
        networkCanvas.setOnAddNodeRequested(this::handleAddNode);
        networkCanvas.setOnAddRoadRequested(this::handleAddRoad);
        propertiesPanel.setOnNetworkMutated(this::refreshAll);

        reloadEngineFromProject();
    }

    private HBox buildPrimaryToolbar() {
        HBox bar = new HBox(10);
        bar.setPadding(new Insets(8, 14, 6, 14));
        bar.setStyle("-fx-background-color: #0f172a;");

        Label strategyLbl = new Label("Strategy:");
        strategyLbl.setStyle("-fx-text-fill: #cbd5e1; -fx-font-weight: bold;");

        Label speedLbl = new Label("Ticks/s:");
        speedLbl.setStyle("-fx-text-fill: #cbd5e1; -fx-font-weight: bold;");
        speedSlider.setPrefWidth(100);

        bar.getChildren().addAll(
                playPauseBtn, stepBtn, resetBtn,
                strategyLbl, strategyBox,
                speedLbl, speedSlider,
                saveBtn, loadBtn);
        return bar;
    }

    private HBox buildEditorToolbar() {
        HBox bar = new HBox(10);
        bar.setPadding(new Insets(4, 14, 8, 14));
        bar.setStyle("-fx-background-color: #0f172a; -fx-border-color: #334155; -fx-border-width: 0 0 1 0;");

        Label modeLbl = new Label("Editor:");
        modeLbl.setStyle("-fx-text-fill: #94a3b8; -fx-font-weight: bold;");

        Label presetLbl = new Label("Presets:");
        presetLbl.setStyle("-fx-text-fill: #94a3b8; -fx-font-weight: bold;");

        bar.getChildren().addAll(
                modeLbl, selectModeBtn, addNodeModeBtn, addRoadModeBtn,
                presetLbl, demoPresetBtn, gridlockPresetBtn);
        return bar;
    }

    private void setupToolbar() {
        ToggleGroup modeGroup = new ToggleGroup();
        selectModeBtn.setToggleGroup(modeGroup);
        addNodeModeBtn.setToggleGroup(modeGroup);
        addRoadModeBtn.setToggleGroup(modeGroup);
        selectModeBtn.setSelected(true);

        selectModeBtn.setOnAction(e -> networkCanvas.setMode(NetworkCanvas.InteractionMode.SELECT));
        addNodeModeBtn.setOnAction(e -> networkCanvas.setMode(NetworkCanvas.InteractionMode.ADD_NODE));
        addRoadModeBtn.setOnAction(e -> networkCanvas.setMode(NetworkCanvas.InteractionMode.ADD_ROAD));

        strategyBox.getItems().addAll("ADAPTIVE", "FIXED");
        strategyBox.setValue("ADAPTIVE");
        strategyBox.setOnAction(e -> {
            if (currentProject != null) {
                currentProject.setStrategyType(strategyBox.getValue());
                reloadEngineFromProject();
            }
        });

        playPauseBtn.setStyle("-fx-background-color: #2563eb; -fx-text-fill: white; -fx-font-weight: bold;");
        playPauseBtn.setOnAction(e -> togglePlayPause());

        stepBtn.setOnAction(e -> stepOnce());
        resetBtn.setOnAction(e -> reloadEngineFromProject());

        speedSlider.valueProperty().addListener((obs, oldVal, newVal) -> updateTimelineRate(newVal.doubleValue()));

        demoPresetBtn.setOnAction(e -> {
            currentProject = ProjectStorage.createDefaultDemoProject();
            strategyBox.setValue(currentProject.getStrategyType());
            reloadEngineFromProject();
        });

        gridlockPresetBtn.setOnAction(e -> {
            currentProject = createGridlockStressProject();
            strategyBox.setValue(currentProject.getStrategyType());
            reloadEngineFromProject();
        });

        saveBtn.setOnAction(e -> handleSaveJson());
        loadBtn.setOnAction(e -> handleLoadJson());
    }

    private void handleAddNode(double x, double y) {
        String nextId = nextAvailableNodeId();
        currentProject.getIntersections().add(new ProjectData.IntersectionDto(nextId, Math.round(x), Math.round(y)));
        selectModeBtn.setSelected(true);
        networkCanvas.setMode(NetworkCanvas.InteractionMode.SELECT);
        reloadEngineFromProject();
    }

    private void handleAddRoad(String fromId, String toId) {
        boolean exists = currentProject.getRoads().stream().anyMatch(r ->
                (r.getFrom().equals(fromId) && r.getTo().equals(toId))
                        || (r.getFrom().equals(toId) && r.getTo().equals(fromId)));
        if (!exists) {
            currentProject.getRoads().add(new ProjectData.RoadDto(fromId, toId, 4, 6, true, false));
        }
        selectModeBtn.setSelected(true);
        networkCanvas.setMode(NetworkCanvas.InteractionMode.SELECT);
        reloadEngineFromProject();
    }

    private String nextAvailableNodeId() {
        for (char c = 'A'; c <= 'Z'; c++) {
            String candidate = String.valueOf(c);
            boolean used = currentProject.getIntersections().stream().anyMatch(n -> n.getId().equals(candidate));
            if (!used) {
                return candidate;
            }
        }
        return "N" + (currentProject.getIntersections().size() + 1);
    }

    private ProjectData createGridlockStressProject() {
        List<ProjectData.IntersectionDto> nodes = List.of(
                new ProjectData.IntersectionDto("A", 220, 140),
                new ProjectData.IntersectionDto("B", 480, 140),
                new ProjectData.IntersectionDto("C", 480, 360),
                new ProjectData.IntersectionDto("D", 220, 360));

        List<ProjectData.RoadDto> roads = List.of(
                new ProjectData.RoadDto("A", "B", 2, 2, false, false),
                new ProjectData.RoadDto("B", "C", 2, 2, false, false),
                new ProjectData.RoadDto("C", "D", 2, 2, false, false),
                new ProjectData.RoadDto("D", "A", 2, 2, false, false));

        ProjectData.GeneratorDto generator = new ProjectData.GeneratorDto(
                List.of("A", "B", "C", "D"),
                List.of("C", "D", "A", "B"),
                1,
                16,
                7L);

        return new ProjectData("4-Way Circular Gridlock Loop", "FIXED", nodes, roads, generator);
    }

    private void setupTimeline() {
        timeline = new Timeline(new KeyFrame(Duration.millis(200), e -> stepOnce()));
        timeline.setCycleCount(Timeline.INDEFINITE);
    }

    private void updateTimelineRate(double ticksPerSecond) {
        boolean wasRunning = playing;
        timeline.stop();
        double millis = Math.max(25.0, 1000.0 / ticksPerSecond);
        timeline = new Timeline(new KeyFrame(Duration.millis(millis), e -> stepOnce()));
        timeline.setCycleCount(Timeline.INDEFINITE);
        if (wasRunning) {
            timeline.play();
        }
    }

    private void togglePlayPause() {
        if (engine == null) {
            return;
        }
        if (playing) {
            pause();
        } else {
            if (engine.isEnded()) {
                reloadEngineFromProject();
            }
            playing = true;
            playPauseBtn.setText("Pause");
            timeline.play();
        }
    }

    private void pause() {
        playing = false;
        playPauseBtn.setText("Play");
        timeline.stop();
    }

    private void stepOnce() {
        if (engine == null) {
            return;
        }
        if (!engine.isEnded()) {
            engine.tick();
        }
        if (engine.isEnded() && playing) {
            pause();
        }
        refreshAll();
    }

    private void reloadEngineFromProject() {
        pause();
        engine = storage.buildEngine(currentProject);
        networkCanvas.setEngine(engine);
        propertiesPanel.setEngine(engine);
        refreshAll();
    }

    private void refreshAll() {
        networkCanvas.redraw();
        dashboardView.refresh(engine);
        if (networkCanvas.getSelectedRoadId() != null) {
            propertiesPanel.showRoad(networkCanvas.getSelectedRoadId());
        } else if (networkCanvas.getSelectedIntersectionId() != null) {
            propertiesPanel.showIntersection(networkCanvas.getSelectedIntersectionId());
        }
    }

    private void handleSaveJson() {
        pause();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Gridlock Project");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON Files", "*.json"));
        chooser.setInitialFileName("gridlock-project.json");
        Window owner = getScene() != null ? getScene().getWindow() : null;
        File file = chooser.showSaveDialog(owner);
        if (file != null) {
            try {
                storage.save(file.toPath(), currentProject);
            } catch (Exception ex) {
                showError("Save Failed", ex.getMessage());
            }
        }
    }

    private void handleLoadJson() {
        pause();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Load Gridlock Project");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSON Files", "*.json"));
        Window owner = getScene() != null ? getScene().getWindow() : null;
        File file = chooser.showOpenDialog(owner);
        if (file != null) {
            try {
                currentProject = storage.load(file.toPath());
                if (currentProject.getStrategyType() != null) {
                    strategyBox.setValue(currentProject.getStrategyType().toUpperCase());
                }
                reloadEngineFromProject();
            } catch (Exception ex) {
                showError("Load Failed", ex.getMessage());
            }
        }
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}