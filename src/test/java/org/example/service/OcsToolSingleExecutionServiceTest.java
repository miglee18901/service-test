package org.example.service;

import org.example.client.MockBatchExecutionClient;
import org.example.config.ApplicationProperties;
import org.example.constants.HttpRequestConstants;
import org.example.dao.BatchProgressResponse;
import org.example.dao.OcsVcCommandDTO;
import org.example.dao.OcsVcServerDTO;
import org.example.dao.SingleExecutionRequest;
import org.example.dao.SingleExecutionResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.validation.Validation;
import javax.validation.Validator;
import javax.validation.ValidatorFactory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OcsToolSingleExecutionServiceTest {
    private static final String RUN_ID = "single-run";
    private static final String USERNAME = "operator";
    private static final String SERVER_HOST = "http://mock-ocs";

    private final ExecutionProgressManager progressManager = ExecutionProgressManager.getInstance();
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();
    private final MockBatchExecutionClient client = mock(MockBatchExecutionClient.class);
    private final OcsToolSingleExecutionService service = new OcsToolSingleExecutionService(
            client, validatorFactory.getValidator(), new ApplicationProperties());

    @AfterEach
    void tearDown() {
        progressManager.remove(RUN_ID);
        validatorFactory.close();
    }

    @Test
    void executeSingle_success_publishesRunningAndCompletedProgress() {
        SingleExecutionRequest request = request();
        when(client.checkToken(request.getAuthServer())).thenAnswer(invocation -> {
            BatchProgressResponse<?> progress = progressManager.get(RUN_ID).toProgressResponse();
            assertEquals("RUNNING", progress.getStatus());
            assertEquals(50.0, progress.getPercent());
            assertNull(progress.getResult());
            return true;
        });

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertEquals(HttpRequestConstants.ErrorCode.Success, response.getRetn());
        assertEquals("Success", response.getDescription());
        assertEquals("{\"code\":\"SUCCESS\"}", response.getResponseData());
        assertEquals(SERVER_HOST, response.getServerAddress());
        assertTrue(response.getResponseTime() >= response.getRequestTime());
        assertEquals(response.getResponseTime() - response.getRequestTime(), response.getProcessTime());
        verify(client).checkToken(request.getAuthServer());
        assertEquals(4, progressManager.get(RUN_ID).getProcessed().get());
        assertCompleted(response);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void executeSingle_missingRunId_rejectsRequestWithoutCheckingToken(String runId) {
        SingleExecutionRequest request = request();
        request.setRunId(runId);

        assertFailure("RUN_ID_REQUIRED", service.executeSingle(request, USERNAME));

        verifyNoInteractions(client);
        if (runId != null) {
            assertNull(progressManager.get(runId));
        }
    }

    @Test
    void executeSingle_nullRequest_returnsRunIdRequired() {
        assertFailure("RUN_ID_REQUIRED", service.executeSingle(null, USERNAME));
        verifyNoInteractions(client);
    }

    @Test
    void executeSingle_invalidRequest_reportsFirstViolationAndCompletesProgress() {
        SingleExecutionRequest request = request();
        request.getCommand().setName("");
        request.setServer(null);

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertEquals(HttpRequestConstants.ErrorCode.Fail, response.getRetn());
        assertTrue(response.getDescription().startsWith("command.name: "));
        verifyNoInteractions(client);
        assertCompleted(response);
    }

    @Test
    void executeSingle_validatorThrows_returnsFailureAndCompletesProgress() {
        SingleExecutionRequest request = request();
        Validator validator = mock(Validator.class);
        when(validator.validate(request)).thenThrow(new IllegalStateException("validation unavailable"));
        OcsToolSingleExecutionService serviceWithFailingValidator =
                new OcsToolSingleExecutionService(client, validator, new ApplicationProperties());

        SingleExecutionResponse response = serviceWithFailingValidator.executeSingle(request, USERNAME);

        assertFailure("SINGLE_EXECUTE_FAILED", response);
        verifyNoInteractions(client);
        assertCompleted(response);
    }

    @Test
    void executeSingle_tokenUnavailable_returnsFailureAfterOneCheck() {
        SingleExecutionRequest request = request();
        when(client.checkToken(request.getAuthServer())).thenReturn(false);

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertFailure("GET_TOKEN_FAIL", response);
        assertNull(response.getResponseData());
        verify(client).checkToken(request.getAuthServer());
        assertCompleted(response);
    }

    @Test
    void executeSingle_invalidCommandXml_returnsCommandCodeError() {
        SingleExecutionRequest request = request();
        request.getCommand().setCode("<request><method>POST</method></request>");
        when(client.checkToken(request.getAuthServer())).thenReturn(true);

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertFailure("COMMAND_CODE_NOT_VALID", response);
        assertCompleted(response);
    }

    @Test
    void executeSingle_invalidServerHost_returnsServerError() {
        SingleExecutionRequest request = request();
        request.getServer().setHost("invalid-host");
        when(client.checkToken(request.getAuthServer())).thenReturn(true);

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertFailure("CANNOT_DETECT_SERVER", response);
        assertCompleted(response);
    }

    @Test
    void executeSingle_resultCodeMismatch_preservesHttpSuccessAndResponseBody() {
        SingleExecutionRequest request = request();
        request.getMockParameter().setMockSuccess(false);
        when(client.checkToken(request.getAuthServer())).thenReturn(true);

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertEquals(HttpRequestConstants.ErrorCode.Success, response.getRetn());
        assertEquals("SINGLE_EXECUTE_FAILED", response.getDescription());
        assertEquals("{\"code\":\"FAIL\"}", response.getResponseData());
        assertCompleted(response);
    }

    @ParameterizedTest
    @CsvSource({
            "true, GET_TOKEN_FAIL_LIMIT",
            "false, GET_TOKEN_FAIL"
    })
    void executeSingle_unauthorized_refreshesTokenOnce(boolean refreshAvailable, String description) {
        SingleExecutionRequest request = request();
        request.getMockParameter().setMockHttpStatus(401);
        when(client.checkToken(request.getAuthServer())).thenReturn(true, refreshAvailable);

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertFailure(description, response);
        verify(client, times(2)).checkToken(request.getAuthServer());
        assertCompleted(response);
    }

    @Test
    void executeSingle_unauthorized_retriesCommandAfterTokenRefresh() {
        SingleExecutionRequest request = request();
        request.getMockParameter().setMockHttpStatus(401);
        when(client.checkToken(request.getAuthServer())).thenReturn(true).thenAnswer(invocation -> {
            request.getMockParameter().setMockHttpStatus(200);
            return true;
        });

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertEquals(HttpRequestConstants.ErrorCode.Success, response.getRetn());
        assertEquals("Success", response.getDescription());
        assertEquals("{\"code\":\"SUCCESS\"}", response.getResponseData());
        verify(client, times(2)).checkToken(request.getAuthServer());
        assertCompleted(response);
    }

    @Test
    void executeSingle_nonOkHttpResponse_preservesResponseBody() {
        SingleExecutionRequest request = request();
        request.getMockParameter().setMockHttpStatus(500);
        when(client.checkToken(request.getAuthServer())).thenReturn(true);

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertFailure("GET_TOKEN_FAIL", response);
        assertEquals("{\"code\":\"SUCCESS\"}", response.getResponseData());
        verify(client).checkToken(request.getAuthServer());
        assertCompleted(response);
    }

    @Test
    void executeSingle_transportException_returnsFailureAndCompletesProgress() {
        SingleExecutionRequest request = request();
        request.getMockParameter().setMockException(true);
        when(client.checkToken(request.getAuthServer())).thenReturn(true);

        SingleExecutionResponse response = service.executeSingle(request, USERNAME);

        assertFailure("SINGLE_EXECUTE_FAILED", response);
        assertCompleted(response);
    }

    private void assertFailure(String description, SingleExecutionResponse response) {
        assertEquals(HttpRequestConstants.ErrorCode.Fail, response.getRetn());
        assertEquals(description, response.getDescription());
    }

    private void assertCompleted(SingleExecutionResponse response) {
        BatchProgressResponse<?> progress = progressManager.get(RUN_ID).toProgressResponse();
        assertEquals("COMPLETED", progress.getStatus());
        assertEquals(100.0, progress.getPercent());
        assertSame(response, progress.getResult());
    }

    private SingleExecutionRequest request() {
        SingleExecutionRequest request = new SingleExecutionRequest();
        request.setRunId(" " + RUN_ID + " ");
        OcsVcServerDTO server = new OcsVcServerDTO();
        server.setId(1L);
        server.setName("Mock OCS");
        server.setHost(SERVER_HOST);
        request.setServer(server);
        OcsVcCommandDTO command = new OcsVcCommandDTO();
        command.setId(10L);
        command.setName("Mock command");
        request.setCommand(command);
        return request;
    }
}
