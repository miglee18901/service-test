package org.example.service;

import org.example.model.ExecutionInfo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExecutionInfoHistoryServiceTest {
    @Test void incrementsHistorySequence() {
        ExecutionInfoHistoryService service = new ExecutionInfoHistoryService();
        long before = service.getMaxExecutionHistory();
        assertEquals(before + 1, service.checkOldExecutionHistory(new ExecutionInfo()));
        assertEquals(before + 1, service.getMaxExecutionHistory());
    }
}
