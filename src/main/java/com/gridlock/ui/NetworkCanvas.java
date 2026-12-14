package com.gridlock.ui;

import com.gridlock.engine.RoadNetwork;
import com.gridlock.engine.Signal;
import com.gridlock.engine.SimulationEngine;
import com.gridlock.model.DirectedRoad;
import com.gridlock.model.Intersection;
import com.gridlock.model.SignalState;
import com.gridlock.model.Vehicle;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class NetworkCanvas extends Canvas {
    public enum InteractionMode {
        SELECT,
        ADD_NODE,
        ADD_ROAD
    }

    private static final double NODE_RADIUS = 18.0;
    private static final double LANE_OFFSET = 7.0;

    private SimulationEngine engine;
    private InteractionMode mode = InteractionMode.SELECT;
    private String selectedRoadId;
    private String selectedIntersectionId;
    private String pendingRoadStartNodeId;

    private Consumer<String> onRoadSelected;
    private Consumer<String> onIntersectionSelected;
    private BiConsumer<Double, Double> onAddNodeRequested;
    private BiConsumer<String, String> onAddRoadRequested;

    public NetworkCanvas(double width, double height) {
        super(width, height);
        setOnMouseClicked(e -> handleClick(e.getX(), e.getY()));
    }

    public void setEngine(SimulationEngine engine) {
        this.engine = engine;
        this.selectedRoadId = null;
        this.selectedIntersectionId = null;
        this.pendingRoadStartNodeId = null;
        redraw();
    }

    public void setMode(InteractionMode mode) {
        this.mode = mode;
        this.pendingRoadStartNodeId = null;
        redraw();
    }

    public InteractionMode getMode() {
        return mode;
    }

    public void setOnRoadSelected(Consumer<String> onRoadSelected) {
        this.onRoadSelected = onRoadSelected;
    }

    public void setOnIntersectionSelected(Consumer<String> onIntersectionSelected) {
        this.onIntersectionSelected = onIntersectionSelected;
    }

    public void setOnAddNodeRequested(BiConsumer<Double, Double> onAddNodeRequested) {
        this.onAddNodeRequested = onAddNodeRequested;
    }

    public void setOnAddRoadRequested(BiConsumer<String, String> onAddRoadRequested) {
        this.onAddRoadRequested = onAddRoadRequested;
    }

    public String getSelectedRoadId() {
        return selectedRoadId;
    }

    public String getSelectedIntersectionId() {
        return selectedIntersectionId;
    }

    public void redraw() {
        GraphicsContext gc = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();

        gc.setFill(Color.web("#0f172a"));
        gc.fillRect(0, 0, w, h);

        drawGridBackground(gc, w, h);

        if (engine == null) {
            return;
        }

        RoadNetwork network = engine.getNetwork();

        for (DirectedRoad road : network.getDirectedRoads().values()) {
            Intersection from = network.getIntersection(road.getFrom());
            Intersection to = network.getIntersection(road.getTo());
            if (from != null && to != null) {
                drawDirectedRoad(gc, road, from, to);
            }
        }

        for (Intersection node : network.getIntersections().values()) {
            drawIntersection(gc, node);
        }

        if (mode == InteractionMode.ADD_NODE) {
            drawModeBanner(gc, "CLICK ANYWHERE ON CANVAS TO PLACE NEW INTERSECTION");
        } else if (mode == InteractionMode.ADD_ROAD) {
            String msg = pendingRoadStartNodeId == null
                    ? "CLICK SOURCE INTERSECTION FOR NEW ROAD"
                    : "SOURCE: " + pendingRoadStartNodeId + " -> CLICK DESTINATION INTERSECTION";
            drawModeBanner(gc, msg);
        }
    }

    private void drawModeBanner(GraphicsContext gc, String text) {
        gc.setFill(Color.web("#1d4ed8"));
        gc.fillRoundRect(14, 12, 430, 26, 8, 8);
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Monospace", FontWeight.BOLD, 11));
        gc.fillText(text, 24, 29);
    }

    private void drawGridBackground(GraphicsContext gc, double w, double h) {
        gc.setStroke(Color.web("#1e293b"));
        gc.setLineWidth(1.0);
        for (double x = 0; x < w; x += 40) {
            gc.strokeLine(x, 0, x, h);
        }
        for (double y = 0; y < h; y += 40) {
            gc.strokeLine(0, y, w, y);
        }
    }

    private void drawDirectedRoad(GraphicsContext gc, DirectedRoad road, Intersection from, Intersection to) {
        double dx = to.getX() - from.getX();
        double dy = to.getY() - from.getY();
        double len = Math.hypot(dx, dy);
        if (len < 1e-6) {
            return;
        }

        double ux = dx / len;
        double uy = dy / len;
        double px = -uy * LANE_OFFSET;
        double py = ux * LANE_OFFSET;

        double x1 = from.getX() + ux * (NODE_RADIUS + 2) + px;
        double y1 = from.getY() + uy * (NODE_RADIUS + 2) + py;
        double x2 = to.getX() - ux * (NODE_RADIUS + 4) + px;
        double y2 = to.getY() - uy * (NODE_RADIUS + 4) + py;

        boolean isSelected = road.getId().equals(selectedRoadId);
        double ratio = road.getCapacity() > 0 ? (double) road.getOccupancy() / road.getCapacity() : 0.0;

        Color strokeColor;
        if (road.isClosed()) {
            strokeColor = Color.web("#ef4444");
        } else if (ratio >= 0.85) {
            strokeColor = Color.web("#f97316");
        } else if (ratio >= 0.5) {
            strokeColor = Color.web("#eab308");
        } else {
            strokeColor = Color.web("#38bdf8");
        }

        gc.save();
        if (road.isClosed()) {
            gc.setLineDashes(6, 6);
        }
        gc.setStroke(isSelected ? Color.WHITE : strokeColor);
        gc.setLineWidth(isSelected ? 4.5 : 3.0);
        gc.strokeLine(x1, y1, x2, y2);
        gc.restore();

        // Arrowhead
        double arrowSize = 8.0;
        double angle = Math.atan2(y2 - y1, x2 - x1);
        double ax1 = x2 - arrowSize * Math.cos(angle - Math.PI / 6);
        double ay1 = y2 - arrowSize * Math.sin(angle - Math.PI / 6);
        double ax2 = x2 - arrowSize * Math.cos(angle + Math.PI / 6);
        double ay2 = y2 - arrowSize * Math.sin(angle + Math.PI / 6);

        gc.setFill(isSelected ? Color.WHITE : strokeColor);
        gc.fillPolygon(new double[]{x2, ax1, ax2}, new double[]{y2, ay1, ay2}, 3);

        // Draw moving vehicles as glowing white/cyan dots along segment progress
        List<Vehicle> moving = road.getMovingVehicles();
        int roadLen = Math.max(1, road.getLengthTicks());
        for (int i = 0; i < moving.size(); i++) {
            Vehicle v = moving.get(i);
            double progress = 1.0 - ((double) v.getRemainingTicks() / roadLen);
            progress = Math.max(0.08, Math.min(0.92, progress - i * 0.04));
            double vx = x1 + (x2 - x1) * progress;
            double vy = y1 + (y2 - y1) * progress;

            gc.setFill(Color.web("#f8fafc"));
            gc.fillOval(vx - 3.5, vy - 3.5, 7, 7);
            gc.setStroke(Color.web("#0284c7"));
            gc.setLineWidth(1.2);
            gc.strokeOval(vx - 3.5, vy - 3.5, 7, 7);
        }

        // Occupancy & queue badge
        double mx = (x1 + x2) / 2.0 + px * 1.5;
        double my = (y1 + y2) / 2.0 + py * 1.5;
        gc.setFont(Font.font("Monospace", FontWeight.BOLD, 10));
        gc.setFill(road.isClosed() ? Color.web("#fca5a5") : Color.web("#cbd5e1"));
        String tag = road.isClosed()
                ? road.getId() + " [CLOSED]"
                : road.getOccupancy() + "/" + road.getCapacity() + " (Q:" + road.getQueueLength() + ")";
        gc.fillText(tag, mx - 18, my);
    }

    private void drawIntersection(GraphicsContext gc, Intersection node) {
        double x = node.getX();
        double y = node.getY();

        Signal signal = engine.getSignals().get(node.getId());
        Color ringColor = Color.web("#64748b");
        if (signal != null) {
            SignalState st = signal.getState();
            ringColor = switch (st) {
                case GREEN -> Color.web("#22c55e");
                case YELLOW -> Color.web("#facc15");
                case ALL_RED -> Color.web("#ef4444");
            };
        }

        boolean isSelected = node.getId().equals(selectedIntersectionId)
                || node.getId().equals(pendingRoadStartNodeId);
        gc.setFill(Color.web("#1e293b"));
        gc.fillOval(x - NODE_RADIUS, y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);

        gc.setStroke(isSelected ? Color.WHITE : ringColor);
        gc.setLineWidth(isSelected ? 4.0 : 3.0);
        gc.strokeOval(x - NODE_RADIUS, y - NODE_RADIUS, NODE_RADIUS * 2, NODE_RADIUS * 2);

        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("SansSerif", FontWeight.BOLD, 13));
        gc.fillText(node.getId(), x - 5, y + 5);
    }

    private void handleClick(double mx, double my) {
        if (engine == null) {
            return;
        }
        RoadNetwork network = engine.getNetwork();

        if (mode == InteractionMode.ADD_NODE) {
            if (onAddNodeRequested != null) {
                onAddNodeRequested.accept(mx, my);
            }
            return;
        }

        // Check intersection hit
        String hitNodeId = null;
        for (Intersection node : network.getIntersections().values()) {
            if (Math.hypot(mx - node.getX(), my - node.getY()) <= NODE_RADIUS + 4) {
                hitNodeId = node.getId();
                break;
            }
        }

        if (mode == InteractionMode.ADD_ROAD) {
            if (hitNodeId != null) {
                if (pendingRoadStartNodeId == null) {
                    pendingRoadStartNodeId = hitNodeId;
                    redraw();
                } else if (!pendingRoadStartNodeId.equals(hitNodeId)) {
                    String from = pendingRoadStartNodeId;
                    pendingRoadStartNodeId = null;
                    if (onAddRoadRequested != null) {
                        onAddRoadRequested.accept(from, hitNodeId);
                    }
                }
            }
            return;
        }

        if (hitNodeId != null) {
            selectedIntersectionId = hitNodeId;
            selectedRoadId = null;
            if (onIntersectionSelected != null) {
                onIntersectionSelected.accept(hitNodeId);
            }
            redraw();
            return;
        }

        // Check closest directed road within 14px
        String closestRoad = null;
        double bestDist = 14.0;
        for (DirectedRoad road : network.getDirectedRoads().values()) {
            Intersection from = network.getIntersection(road.getFrom());
            Intersection to = network.getIntersection(road.getTo());
            if (from == null || to == null) {
                continue;
            }
            double dx = to.getX() - from.getX();
            double dy = to.getY() - from.getY();
            double len = Math.hypot(dx, dy);
            if (len < 1e-6) {
                continue;
            }
            double px = (-dy / len) * LANE_OFFSET;
            double py = (dx / len) * LANE_OFFSET;

            double d = pointToSegmentDistance(
                    mx, my,
                    from.getX() + px, from.getY() + py,
                    to.getX() + px, to.getY() + py);
            if (d < bestDist) {
                bestDist = d;
                closestRoad = road.getId();
            }
        }

        if (closestRoad != null) {
            selectedRoadId = closestRoad;
            selectedIntersectionId = null;
            if (onRoadSelected != null) {
                onRoadSelected.accept(closestRoad);
            }
            redraw();
        }
    }

    private double pointToSegmentDistance(double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lenSq = dx * dx + dy * dy;
        if (lenSq == 0) {
            return Math.hypot(px - x1, py - y1);
        }
        double t = Math.max(0, Math.min(1, ((px - x1) * dx + (py - y1) * dy) / lenSq));
        return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
    }
}