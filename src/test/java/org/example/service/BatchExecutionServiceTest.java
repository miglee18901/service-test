package org.example.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.client.MockBatchExecutionClient;
import org.example.config.ApplicationProperties;
import org.example.constants.HttpRequestConstants;
import org.example.constants.ServiceConstants;
import org.example.dao.*;
import org.example.task.MultiRestCallable;
import org.example.utils.OcsToolUtil;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import javax.validation.Validation;
import javax.validation.ValidatorFactory;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class BatchExecutionServiceTest {
    @TempDir Path directory;
    private ValidatorFactory validators;
    private ApplicationProperties properties;
    private OcsToolBatchExecutionService ocsService;
    private BatchExecutionService service;

    @BeforeEach
    void setUp() {
        ThreadExecuteManager.shutdown();
        validators = Validation.buildDefaultValidatorFactory();
        properties = new ApplicationProperties();
        properties.getExecuteConfig().setMaxThread(3);
        ocsService = createService(directory.toString());
        service = new BatchExecutionService(ocsService);
    }

    @AfterEach
    void tearDown() {
        ocsService.shutdown();
        validators.close();
    }

    @Test
    void executeBatch_validBatch_partitionsRequestsAndClearsTracking() throws Exception {
        BatchExecutionRequest request = request(8);
        request.setNumOfThread(100);
        BatchExecutionResponse response = service.executeBatch(request, "operator");
        assertEquals(200, response.getStatus());
        assertEquals(HttpRequestConstants.ErrorCode.Success, response.getRetn());
        assertEquals(8, response.getTotalSent());
        assertEquals(8, response.getTotalSuccess());
        assertEquals(0, response.getTotalError());
        Set<String> input = response.getListSuccessResponse().stream()
                .map(ExecuteResponse::getInputData).collect(Collectors.toSet());
        assertEquals(8, input.size());
        assertTrue(Files.readAllBytes(Paths.get(response.getResponseLogFile())).length > 0);
        assertTrue(response.getEndTime() >= response.getStartTime());
        assertEquals(response.getEndTime() - response.getStartTime(), response.getProcessTime());
        assertTrackingCleared();
    }

    @Test
    void executeBatch_mixedHttpAndResultFailures_keepsSuccessReturnCode() {
        BatchExecutionRequest request = request(4);
        request.getListBatchParam().get(1).setMockSuccess(false);
        request.getListBatchParam().get(2).setMockHttpStatus(401);
        request.getListBatchParam().get(3).setMockHttpStatus(500);
        BatchExecutionResponse response = service.executeBatch(request, "operator");
        assertEquals(200, response.getStatus());
        assertEquals(HttpRequestConstants.ErrorCode.Success, response.getRetn());
        assertEquals(HttpRequestConstants.Description.BATCH_EXECUTE_NOT_SUCCESS_ALL, response.getDescription());
        assertEquals(4, response.getTotalSent());
        assertEquals(1, response.getTotalSuccess());
        assertEquals(3, response.getTotalError());
        assertTrue(response.getListFailResponse().stream()
                .anyMatch(r -> ServiceConstants.ExecuteStatus.NOT_AUTHEN.equals(r.getStatus())));
        assertTrackingCleared();
    }

    @Test
    void executeBatch_tokenFailure_leavesTrackingEmptyAndAllowsRetry() {
        BatchExecutionRequest request = request(1);
        request.getAuthServer().setTokenAvailable(false);
        BatchExecutionResponse response = service.executeBatch(request, "operator");
        assertEquals(401, response.getStatus());
        assertEquals("-2", response.getRetn());
        assertEquals("GET_TOKEN_FAILED", response.getDescription());
        assertEquals(0, response.getStartTime());
        assertTrackingCleared();
        request.getAuthServer().setTokenAvailable(true);
        assertEquals(200, service.executeBatch(request, "operator").getStatus());
    }

    @Test
    void executeBatch_invalidRequests_rejectsRequests() {
        assertEquals(400, service.executeBatch(null, "operator").getStatus());
        assertEquals(400, service.executeBatch(request(0), "operator").getStatus());
        BatchExecutionRequest request = request(1);
        request.setNumOfThread(0);
        assertEquals(400, service.executeBatch(request, "operator").getStatus());
        request = request(1);
        request.getListBatchParam().set(0, null);
        assertEquals(400, service.executeBatch(request, "operator").getStatus());
        assertThrows(IllegalArgumentException.class, () -> ocsService.executeBatch(null));
    }

    @Test
    void executeBatch_emptyOrMismatchedParameterMaps_skipsRequests() {
        BatchExecutionRequest request = request(2);
        request.getListBatchParam().get(0).setParamMap(Collections.emptyMap());
        request.getListBatchParam().get(1).getParamMap().put("extra", "value");
        BatchExecutionResponse response = service.executeBatch(request, "operator");
        assertEquals(500, response.getStatus());
        assertEquals(0, response.getTotalSent());
        assertEquals(0, response.getTotalError());
        assertEquals("BATCH_EXECUTE_CANNOT_SENT_REQUEST", response.getDescription());
        assertNull(response.getResponseLogFile());
        assertTrackingCleared();
    }

    @Test
    void call_validCommands_recordsThroughputAndFinishesWithClonedParameters() throws Exception {
        BatchExecutionRequest request = request(2);
        ExecuteObj execution = executeObj(request);
        TpsEntity tps = execution.getTpsEntity();
        ExecuteObj completed = new MultiRestCallable("mock_thread_1", execution).call();
        assertSame(execution, completed);
        assertEquals(2, completed.getTotalMsg());
        assertEquals(2, completed.getSuccessList().size());
        assertEquals(2, tps.getaCountSent().get());
        assertTrue(tps.getLastCheckTime().get() > 0);
        assertEquals(ServiceConstants.BatchFinishStatus.FINISH, completed.getFinishStatus());
        assertTrue(completed.getEndTime() >= completed.getStartTime());
        assertNull(request.getCommand().getListParameter().get(0).getValueString());
    }

    @Test
    void executeBatch_invalidServerOrTransportException_recordsFailureDetails() {
        BatchExecutionRequest request = request(1);
        request.getServer().setHost("invalid-host");
        BatchExecutionResponse response = service.executeBatch(request, "operator");
        assertEquals(ServiceConstants.ExecuteStatus.NOT_FOUND_SERVER,
                response.getListFailResponse().get(0).getStatus());
        request = request(1);
        request.getListBatchParam().get(0).setMockException(true);
        response = service.executeBatch(request, "operator");
        assertEquals("EXCEPTION_IN_EXECUTE_BATCH", response.getListFailResponse().get(0).getResponse());
        assertTrackingCleared();
    }

    @Test
    void call_invalidCommandXml_recordsFailureAndResetsSentCount() throws Exception {
        BatchExecutionRequest request = request(1);
        request.getCommand().setCode("<request>");
        ExecuteObj completed = new MultiRestCallable("bad_xml", executeObj(request)).call();
        assertEquals(0, completed.getTotalMsg());
        assertEquals(1, completed.getTotalError());
        assertEquals(1, completed.getFailList().size());
        assertEquals(ServiceConstants.ExecuteStatus.FINISH_FAIL_STATUS, completed.getStatus());
        assertEquals("FINISH", completed.getFinishStatus());
    }

    @Test
    void executeBatch_userWithActiveBatch_returnsConflict() {
        ThreadExecuteManager manager = ThreadExecuteManager.getInstance();
        assertSame(manager, ThreadExecuteManager.getInstance());
        assertNull(manager.addThreads("missing", Collections.emptyList()));
        manager.getMapUserToListExecute().put("operator_10", Collections.emptyList());
        assertTrue(manager.checkUserIsRunningBatch("operator"));
        assertFalse(manager.checkUserIsRunningBatch("another"));
        assertEquals(409, service.executeBatch(request(1), "operator").getStatus());
        manager.getMapUserToListExecute().clear();
    }

    @Test
    void executeBatch_logWriteFailure_returnsFailureAndClearsTracking() throws Exception {
        Path file = Files.createTempFile(directory, "file", ".txt");
        OcsToolBatchExecutionService failing = createService(file.toString());
        BatchExecutionResponse response = new BatchExecutionService(failing).executeBatch(request(1), "operator");
        assertEquals(500, response.getStatus());
        assertEquals("-1", response.getRetn());
        assertTrackingCleared();
    }

    private OcsToolBatchExecutionService createService(String logDirectory) {
        OcsToolBatchExecutionService instance = new OcsToolBatchExecutionService();
        ReflectionTestUtils.setField(instance, "applicationProperties", properties);
        ReflectionTestUtils.setField(instance, "client", new MockBatchExecutionClient());
        ReflectionTestUtils.setField(instance, "validator", validators.getValidator());
        ReflectionTestUtils.setField(instance, "objectMapper", new ObjectMapper());
        ReflectionTestUtils.setField(instance, "logDirectory", logDirectory);
        return instance;
    }

    @Test
    void convertXmlToCommandRequest_xmlWithEscapedParameters_preservesValuesAndHeaders() {
        OcsVcParameterDTO parameter = new OcsVcParameterDTO();
        parameter.setName("msisdn");
        parameter.setValueString("a&b<c>");
        String xml = "<request><path>/mock</path><method>POST</method><body>${msisdn}</body>"
                + "<header name=\"X-Mock\">yes</header></request>";
        CommandRequest command = OcsToolUtil.convertXmlToCommandRequest(
                OcsToolUtil.parseParameter(xml, Collections.singletonList(parameter)));
        assertEquals("a&b<c>", command.getBody());
        assertEquals("yes", command.getHeader().get("X-Mock"));
        assertTrue(OcsToolUtil.checkResultCode("{\"code\":\"SUCCESS\"}", "SUCCESS"));
        assertFalse(OcsToolUtil.checkResultCode("{\"code\":\"FAIL\"}", "SUCCESS"));
    }

    @Test
    void executeBatch_validBatch_retainsCompletedProgress() {
        BatchExecutionRequest request = request(6);
        BatchExecutionResponse response = service.executeBatch(request, "operator");
        assertEquals(200, response.getStatus());

        BatchProgressResponse<?> progress = service.getProgress(request.getRunId());
        assertNotNull(progress);
        assertEquals("COMPLETED", progress.getStatus());
        assertEquals(100, progress.getPercent());
        BatchExecutionResponse result = assertInstanceOf(BatchExecutionResponse.class, progress.getResult());
        assertEquals(6, result.getTotalSent());
        assertEquals(6, result.getTotalSuccess());
        assertTrackingCleared();
    }

    @Test
    void getProgress_unknownKey_returnsNotFoundStatus() {
        BatchProgressResponse progress = service.getProgress("non_existent_key");
        assertNotNull(progress);
        assertEquals("NOT_FOUND", progress.getStatus());
        assertEquals(0, progress.getPercent());
    }

    @Test
    void executeSingle_validRequest_exposesResultThroughProgressApi() {
        OcsToolSingleExecutionService singleService = new OcsToolSingleExecutionService();
        ReflectionTestUtils.setField(singleService, "validator", validators.getValidator());
        ReflectionTestUtils.setField(singleService, "properties", properties);
        BatchExecutionService adapter = new BatchExecutionService(ocsService, singleService);
        BatchExecutionRequest batch = request(1);
        SingleExecutionRequest request = new SingleExecutionRequest();
        request.setRunId(batch.getRunId());
        request.setServer(batch.getServer());
        request.setCommand(batch.getCommand());

        SingleExecutionResponse result = adapter.executeSingle(request, "operator");

        assertEquals(HttpRequestConstants.ErrorCode.Success, result.getRetn());
        assertEquals("Success", result.getDescription());
        BatchProgressResponse<?> progress = adapter.getProgress(request.getRunId());
        assertEquals("COMPLETED", progress.getStatus());
        assertEquals(100, progress.getPercent());
        assertSame(result, progress.getResult());
        assertEquals("NOT_FOUND", adapter.getProgress(request.getRunId()).getStatus());
    }

    @Test
    void getProgress_runningBatch_keepsTrackerAvailableUntilCompletion() {
        String runId = UUID.randomUUID().toString();
        BatchProgressTracker<BatchExecutionResponse> tracker = new BatchProgressTracker<>(2);
        tracker.increment();
        ExecutionProgressManager.getInstance().register(runId, tracker);

        BatchProgressResponse<?> progress = service.getProgress(runId);

        assertEquals("RUNNING", progress.getStatus());
        assertEquals(50, progress.getPercent());
        assertNull(progress.getResult());
        assertSame(tracker, ExecutionProgressManager.getInstance().get(runId));
    }

    @Test
    void executeBatch_blankUsernameOrRunId_returnsBadRequest() {
        BatchExecutionRequest request = request(1);

        BatchExecutionResponse missingUsername = service.executeBatch(request, " ");
        assertEquals(400, missingUsername.getStatus());
        assertEquals("Username is required", missingUsername.getDescription());

        request.setRunId(" ");
        BatchExecutionResponse missingRunId = service.executeBatch(request, "operator");
        assertEquals(400, missingRunId.getStatus());
        assertEquals("Run ID is required", missingRunId.getDescription());
        assertTrackingCleared();
    }

    private void assertTrackingCleared() {
        ThreadExecuteManager manager = ThreadExecuteManager.getInstance();
        assertTrue(manager.getMapExecuteKeyToResponse().isEmpty());
        assertTrue(manager.getMapServerParamSet().isEmpty());
        assertTrue(manager.getMapUserToListExecute().isEmpty());
    }

    private ExecuteObj executeObj(BatchExecutionRequest request) {
        ExecuteObj execution = new ExecuteObj();
        execution.setExecuteKey("operator_10");
        execution.setServer(request.getServer());
        execution.setCommand(request.getCommand());
        execution.setListParameter(request.getCommand().getListParameter());
        execution.setListBatchParam(request.getListBatchParam());
        execution.setAuthToken("mock-access-token");
        execution.setTpsEntity(new TpsEntity());
        execution.setConnectionTimeout(300000);
        execution.setReadTimeout(300000);
        return execution;
    }

    private BatchExecutionRequest request(int size) {
        BatchExecutionRequest request = new BatchExecutionRequest();
        request.setRunId(UUID.randomUUID().toString());
        OcsVcServerDTO server = new OcsVcServerDTO();
        server.setId(1L);
        server.setName("Mock OCS");
        server.setHost("http://mock-ocs");
        server.setTps(100000);
        request.setServer(server);
        OcsVcCommandDTO command = new OcsVcCommandDTO();
        command.setId(10L);
        command.setName("Mock command");
        command.setCode("<request><path>/mock-command</path><method>POST</method><body>${msisdn}</body></request>");
        OcsVcParameterDTO parameter = new OcsVcParameterDTO();
        parameter.setName("msisdn");
        command.setListParameter(Collections.singletonList(parameter));
        request.setCommand(command);
        request.setAuthServer(new BatchExecutionRequest.AuthServer());
        request.setNumOfThread(3);
        for (int i = 0; i < size; i++) {
            BatchParameter batch = new BatchParameter();
            batch.getParamMap().put("msisdn", "1000" + i);
            request.getListBatchParam().add(batch);
        }
        return request;
    }
}
