package org.example.service;

import org.example.model.ExecutionInfo;
import org.example.model.ExecutionInfoHistory;
import org.example.repository.ExecutionInfoHistoryRepository;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExecutionInfoHistoryService {
    private final ExecutionInfoHistoryRepository executionInfoHistoryRepository;

    public ExecutionInfoHistoryService(ExecutionInfoHistoryRepository executionInfoHistoryRepository) {
        this.executionInfoHistoryRepository = executionInfoHistoryRepository;
    }

    @Transactional
    public Long checkOldExecutionHistory(ExecutionInfo executionInfo) {
        if (executionInfo.getState() == null || executionInfo.getState() <= 0) {
            return null;
        }

        ExecutionInfoHistory history = new ExecutionInfoHistory();
        BeanUtils.copyProperties(executionInfo, history, "id", "executionElements");
        history.setId(null);
        history.setExecutionInfoId(executionInfo.getId());
        return executionInfoHistoryRepository.save(history).getId();
    }

    @Transactional(readOnly = true)
    public long getMaxExecutionHistory() {
        Long maxHistoryId = executionInfoHistoryRepository.findMaxHistoryId();
        return maxHistoryId == null ? 0L : maxHistoryId;
    }
}
