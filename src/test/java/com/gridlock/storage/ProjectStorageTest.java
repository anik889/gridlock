package com.gridlock.storage;

import com.gridlock.engine.SimulationEngine;
import com.gridlock.model.VehicleState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ProjectStorageTest {

    @TempDir
    Path tempDir;

    @Test
    void saveAndLoadRoundTripProducesWorkingSimulation() throws IOException {
        ProjectStorage storage = new ProjectStorage();
        ProjectData original = ProjectStorage.createDefaultDemoProject();
        Path file = tempDir.resolve("demo-grid.json");

        storage.save(file, original);
        ProjectData loaded = storage.load(file);

        assertEquals(original.getName(), loaded.getName());
        assertEquals(original.getStrategyType(), loaded.getStrategyType());
        assertEquals(original.getIntersections().size(), loaded.getIntersections().size());
        assertEquals(original.getRoads().size(), loaded.getRoads().size());
        assertEquals(original.getGenerator().getSeed(), loaded.getGenerator().getSeed());

        SimulationEngine engine = storage.buildEngine(loaded);
        while (!engine.isEnded()) {
            engine.tick();
        }
        assertFalse(engine.getVehicles().isEmpty());
        assertTrue(engine.getVehicles().stream().allMatch(v -> v.getState() == VehicleState.COMPLETED));
    }

    @Test
    void rejectsInvalidJsonAndMissingIntersections() {
        ProjectStorage storage = new ProjectStorage();

        assertThrows(IllegalArgumentException.class, () -> storage.fromJson(""));
        assertThrows(IllegalArgumentException.class, () -> storage.fromJson("{not-valid-json"));
        assertThrows(IllegalArgumentException.class,
                () -> storage.fromJson("{\"name\":\"Empty\",\"intersections\":[]}"));
    }
}