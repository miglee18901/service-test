package org.example.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExecutionProgressManagerTest {
    private final ExecutionProgressManager manager = ExecutionProgressManager.getInstance();
    @AfterEach void clean() { manager.clear(); }
    @Test void registersTrimsIncrementsAndRemovesTracker() {
        BatchProgressTracker<String> tracker = new BatchProgressTracker<>(2);
        manager.register(" run ", tracker);
        assertSame(tracker, manager.get("run"));
        manager.increment("run");
        assertEquals(1, tracker.getProcessed().get());
        manager.remove(" run ");
        assertNull(manager.get("run"));
    }
    @Test void ignoresNullInputsAndClears() {
        manager.register(null, new BatchProgressTracker<>(1));
        manager.register("x", null);
        manager.increment("missing");
        assertNull(manager.get(null));
        manager.register("x", new BatchProgressTracker<>(1));
        manager.clear();
        assertNull(manager.get("x"));
    }
}
