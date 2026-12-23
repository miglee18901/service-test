package org.example.service;

import org.example.model.ExecutionInfo;
import org.example.model.ExecutionInfoHistory;
import org.example.repository.ExecutionInfoHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExecutionInfoHistoryServiceTest {
    private ExecutionInfoHistoryRepository repository;
    private ExecutionInfoHistoryService service;

    @BeforeEach
    void setUp() {
        repository = mock(ExecutionInfoHistoryRepository.class);
        service = new ExecutionInfoHistoryService(repository);
    }

    @Test
    void checkOldExecutionHistory_whenStateIsPositive_savesSnapshotWithOriginalId() {
        ExecutionInfo executionInfo = new ExecutionInfo();
        executionInfo.setId(5L);
        executionInfo.setName("Execution");
        executionInfo.setState(1);
        when(repository.save(any(ExecutionInfoHistory.class))).thenAnswer(invocation -> {
            ExecutionInfoHistory history = invocation.getArgument(0);
            history.setId(12L);
            return history;
        });

        Long historyId = service.checkOldExecutionHistory(executionInfo);

        assertEquals(12L, historyId);
        ArgumentCaptor<ExecutionInfoHistory> historyCaptor = ArgumentCaptor.forClass(ExecutionInfoHistory.class);
        verify(repository).save(historyCaptor.capture());
        assertEquals(5L, historyCaptor.getValue().getExecutionInfoId());
        assertEquals("Execution", historyCaptor.getValue().getName());
    }

    @Test
    void checkOldExecutionHistory_whenStateIsNotPositive_doesNotSaveSnapshot() {
        ExecutionInfo executionInfo = new ExecutionInfo();
        executionInfo.setState(0);

        assertNull(service.checkOldExecutionHistory(executionInfo));
        verify(repository, never()).save(any(ExecutionInfoHistory.class));
    }

    @Test
    void getMaxExecutionHistory_returnsMaxHistoryId() {
        when(repository.findMaxHistoryId()).thenReturn(12L);

        assertEquals(12L, service.getMaxExecutionHistory());
    }
}
