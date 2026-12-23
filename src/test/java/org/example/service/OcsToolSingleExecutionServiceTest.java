package org.example.service;

import org.example.config.ApplicationProperties;
import org.example.dao.BatchProgressResponse;
import org.example.dao.OcsVcCommandDTO;
import org.example.dao.OcsVcServerDTO;
import org.example.dao.SingleExecutionRequest;
import org.example.dao.SingleExecutionResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.validation.Validation;
import javax.validation.ValidatorFactory;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class OcsToolSingleExecutionServiceTest {
    private static final String RUN_ID = "single-run";
    private final ExecutionProgressManager progressManager = ExecutionProgressManager.getInstance();
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();
    private final OcsToolSingleExecutionService service = createService(validatorFactory.getValidator());

    @AfterEach
    void tearDown() {
        progressManager.remove(RUN_ID);
        OcsToolSingleExecutionService.clearCachedAccessToken();
        validatorFactory.close();
    }

    @Test
    void executeSingle_registersProgressAndCompletesWithResult() {
        SingleExecutionRequest request = request();
        SingleExecutionResponse response = service.executeSingle(request, "operator");

        BatchProgressResponse<?> progress = progressManager.get(RUN_ID).toProgressResponse();
        assertEquals("COMPLETED", progress.getStatus());
        assertEquals(100, progress.getPercent());
        assertSame(response, progress.getResult());
    }

    @Test
    void executeSingle_failureStillCompletesProgress() {
        SingleExecutionRequest request = request();
        request.setServer(null);

        SingleExecutionResponse response = service.executeSingle(request, "operator");

        BatchProgressResponse<?> progress = progressManager.get(RUN_ID).toProgressResponse();
        assertEquals("COMPLETED", progress.getStatus());
        assertEquals(100, progress.getPercent());
        assertSame(response, progress.getResult());
    }

    @Test
    void executeSingle_invalidRequestIdDoesNotRegisterProgress() {
        SingleExecutionRequest request = request();
        request.setRunId("  ");

        service.executeSingle(request, "operator");

        assertNull(progressManager.get(RUN_ID));
    }

    private SingleExecutionRequest request() {
        SingleExecutionRequest request = new SingleExecutionRequest();
        request.setRunId(" " + RUN_ID + " ");
        OcsVcServerDTO server = new OcsVcServerDTO();
        server.setId(1L);
        server.setName("Mock OCS");
        server.setHost("http://mock-ocs");
        request.setServer(server);
        OcsVcCommandDTO command = new OcsVcCommandDTO();
        command.setId(10L);
        command.setName("Mock command");
        request.setCommand(command);
        return request;
    }

    private OcsToolSingleExecutionService createService(javax.validation.Validator validator) {
        OcsToolSingleExecutionService instance = new OcsToolSingleExecutionService();
        ReflectionTestUtils.setField(instance, "validator", validator);
        ReflectionTestUtils.setField(instance, "properties", new ApplicationProperties());
        return instance;
    }
}
