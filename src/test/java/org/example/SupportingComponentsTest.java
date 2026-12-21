package org.example;

import org.example.dao.StartExecutionRequest;
import org.example.model.ExecutionElement;
import org.example.model.ExecutionInfo;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SupportingComponentsTest {
    @Test
    void executionModels_assignedValues_exposesValues() {
        Date now = new Date();
        ExecutionInfo info = new ExecutionInfo();
        info.setId(1L);
        info.setName("name");
        info.setDescription("description");
        info.setState(2);
        info.setExecutionLevel(3);
        info.setUser("user");
        info.setExecutionTime(now);
        info.setDomainId(4);
        info.setExecutionName("execution");
        info.setTimeExecute("10");
        info.setUserExecute("runner");
        info.setCurrentState(5);
        info.setCreateTime(now);
        info.setStartExecutionTime(now);
        info.setCompletedTime(now);
        info.setEnvInfo("env");
        info.setPosIndex(6);
        info.setCategoryId(7L);
        info.setIsNumberTest(false);
        info.setExecutionElements(Collections.emptyList());

        assertEquals(1L, info.getId());
        assertEquals("name", info.getName());
        assertEquals("description", info.getDescription());
        assertEquals(2, info.getState());
        assertEquals(3, info.getExecutionLevel());
        assertEquals("user", info.getUser());
        assertEquals(now, info.getExecutionTime());
        assertEquals(4, info.getDomainId());
        assertEquals("execution", info.getExecutionName());
        assertEquals("10", info.getTimeExecute());
        assertEquals("runner", info.getUserExecute());
        assertEquals(5, info.getCurrentState());
        assertEquals(now, info.getCreateTime());
        assertEquals(now, info.getStartExecutionTime());
        assertEquals(now, info.getCompletedTime());
        assertEquals("env", info.getEnvInfo());
        assertEquals(6, info.getPosIndex());
        assertEquals(7L, info.getCategoryId());
        assertFalse(info.getIsNumberTest());
        assertTrue(info.getExecutionElements().isEmpty());

        ExecutionElement element = new ExecutionElement();
        element.setId(8L);
        element.setName("element");
        element.setExecutionInfo(info);
        assertEquals(8L, element.getId());
        assertEquals("element", element.getName());
        assertEquals(info, element.getExecutionInfo());

        StartExecutionRequest request = new StartExecutionRequest();
        request.setHandleTestCaseMin(5);
        request.setTimeout(100L);
        request.setTimeSleep(10L);
        assertEquals(5, request.getHandleTestCaseMin());
        assertEquals(100L, request.getTimeout());
        assertEquals(10L, request.getTimeSleep());
    }
}
