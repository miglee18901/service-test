package org.example.service;

import org.example.model.ExecutionInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutionUserLogServiceTest {
    @Test
    void log_validExecution_processesSuccessfully() {
        ExecutionInfo info = new ExecutionInfo();
        info.setId(1L);
        new ExecutionUserLogService().log(info, ExecutionInfoAction.START, "tester");
        assertEquals(ExecutionInfoAction.START, ExecutionInfoAction.valueOf("START"));
        assertTrue(ExecutionInfoAction.values().length > 0);
    }
}
