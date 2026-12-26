package org.example.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.controller.BaseResponse;
import org.example.dao.ExecuteVimProperties;
import org.example.dao.UserDetails;
import org.example.model.ExecutionInfo;
import org.example.repository.ExecutionInfoRepository;
import org.example.task.ExecutionUploadTask;
import org.springframework.core.task.TaskExecutor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Service
public class ExecutionInfoService {
    private final ExecutionInfoRepository executionInfoRepository;
    private final ExecutionInfoHistoryService executionInfoHistoryService;
    private final ExecutionUserLogService executionUserLogService;
    private final RestTemplate restTemplate;
    private final String urlApiExecution;
    private final ObjectMapper objectMapper;
    private final TaskExecutor taskExecutor;
    private final ExecuteVimProperties executeVimProperties;
    private final TransactionTemplate transactionTemplate;
    private final int handleTestCaseMin10 = 10;
    private final long timeout = 300000L;
    private final long timeSleep = 1000L;

    public ExecutionInfoService(
            ExecutionInfoRepository executionInfoRepository,
            ExecutionInfoHistoryService executionInfoHistoryService,
            ExecutionUserLogService executionUserLogService,
            RestTemplate restTemplate,
            @Value("${app.execution-api.url}") String urlApiExecution,
            ObjectMapper objectMapper,
            @Qualifier("taskExecutor") TaskExecutor taskExecutor,
            ExecuteVimProperties executeVimProperties,
            PlatformTransactionManager transactionManager) {
        this.executionInfoRepository = executionInfoRepository;
        this.executionInfoHistoryService = executionInfoHistoryService;
        this.executionUserLogService = executionUserLogService;
        this.restTemplate = restTemplate;
        this.urlApiExecution = urlApiExecution;
        this.objectMapper = objectMapper;
        this.taskExecutor = taskExecutor;
        this.executeVimProperties = executeVimProperties;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public BaseResponse listExecutionVim() {
        return new BaseResponse(200, "Get list execute vim success", executeVimProperties.getOptions());
    }

    public BaseResponse start(Long executionInfoId, UserDetails userDetails) {
        // The remote API updates the same row, so commit the local writes before calling it.
        BaseResponse preparation = Objects.requireNonNull(
                transactionTemplate.execute(status -> prepareStart(executionInfoId)),
                "Start preparation must return a response");
        if (preparation.getStatus() != HttpStatus.OK.value()) {
            return preparation;
        }

        Map<String, Object> responseAPI;
        ResponseEntity<String> response;
        try {
            HttpHeaders httpHeaders = new HttpHeaders();
            httpHeaders.set("Content-Type", "application/json");

            HttpEntity<String> entity = new HttpEntity<>(null, httpHeaders);
            response = restTemplate.exchange(urlApiExecution + "/" + executionInfoId, HttpMethod.POST, entity, String.class);

            responseAPI = objectMapper.readValue(response.getBody(), new TypeReference<Map<String, Object>>() {
            });
        } catch (JsonProcessingException exception) {
            throw new RuntimeException("Call API error, please try again!");
        }

        if (response.getStatusCode() == HttpStatus.OK) {
            Object responseId = responseAPI.get("id");
            if (responseId != null && Long.parseLong(responseId.toString()) > 0) {
                ExecutionInfo executionInfo = executionInfoRepository.findOne(Long.parseLong(responseId.toString()));
                if (executionInfo == null) {
                    return new BaseResponse(HttpStatus.CONFLICT.value(), "Start fail !", null);
                }
                executionUserLogService.log(executionInfo, ExecutionInfoAction.START, userDetails.getUsername());
                ExecutionUploadTask task = new ExecutionUploadTask(executionInfo, executionInfoRepository, handleTestCaseMin10, timeout, timeSleep);
                taskExecutor.execute(task);

                return preparation;
            } else {
                return new BaseResponse(HttpStatus.CONFLICT.value(), "Start fail !", null);
            }
        }
        return new BaseResponse(HttpStatus.OK.value(), "Call API error, please try again!", null);
    }

    private BaseResponse prepareStart(Long executionInfoId) {
        ExecutionInfo execution = executionInfoRepository.findOne(executionInfoId);
        if (execution == null) {
            return new BaseResponse(HttpStatus.CONFLICT.value(), "Execution Info not exists", null);
        }
        if (execution.getExecutionElements() == null || execution.getExecutionElements().isEmpty()) {
            return new BaseResponse(HttpStatus.CONFLICT.value(), "You must add at least 1 execution element", null);
        }
        if (Integer.valueOf(1).equals(execution.getState())) {
            return new BaseResponse(HttpStatus.CONFLICT.value(), "You can't start this execution", null);
        }

        Long historyId = executionInfoHistoryService.checkOldExecutionHistory(execution);
        executionInfoRepository.updateStartExecutionTime(execution.getId());

        Map<String, String> result = new LinkedHashMap<>();
        result.put("executionInfoHistoryId", String.valueOf(historyId));
        result.put("maxExecutionHistory", String.valueOf(executionInfoHistoryService.getMaxExecutionHistory()));
        return new BaseResponse(HttpStatus.OK.value(), "Start successfully !", result);
    }
}
