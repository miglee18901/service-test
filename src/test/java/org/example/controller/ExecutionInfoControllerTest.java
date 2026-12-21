package org.example.controller;

import org.example.dao.UserDetails;
import org.example.model.ExecutionInfo;
import org.example.repository.ExecutionInfoRepository;
import org.example.service.BatchExecutionService;
import org.example.service.ExecutionInfoService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExecutionInfoControllerTest {
    @Test
    void executeBatch_unauthorizedServiceResponse_returnsUnauthorized() throws Exception {
        BatchExecutionService batch = mock(BatchExecutionService.class);
        org.example.dao.BatchExecutionResponse response = new org.example.dao.BatchExecutionResponse();
        response.setStatus(401);
        response.setRetn("NOT_AUTHEN");
        when(batch.executeBatch(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("operator")))
                .thenReturn(response);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ExecutionInfoController(
                mock(ExecutionInfoRepository.class), mock(ExecutionInfoService.class), batch)).build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/executionInfo/execute-batch")
                        .header("X-User", "operator").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.retn").value("NOT_AUTHEN"));
    }

    @Test
    void listExecuteVim_configuredOptions_returnsOptions() throws Exception {
        ExecutionInfoService service = mock(ExecutionInfoService.class);
        when(service.listExecutionVim()).thenReturn(new BaseResponse(200, "Get list execute vim success", Arrays.asList("vim-a", "vim-b")));
        ExecutionInfoController controller = new ExecutionInfoController(
                mock(ExecutionInfoRepository.class), service, mock(BatchExecutionService.class));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(get("/executionInfo/execute-vim")
                        .contentType("application/json;charset=utf-8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.message").value("Get list execute vim success"))
                .andExpect(jsonPath("$.data[0]").value("vim-a"))
                .andExpect(jsonPath("$.data[1]").value("vim-b"));
    }

    @Test
    void getBatchProgress_byKey_returnsProgress() throws Exception {
        BatchExecutionService batch = mock(BatchExecutionService.class);
        org.example.dao.BatchProgressResponse<Void> progress = new org.example.dao.BatchProgressResponse<>(50, "RUNNING");
        when(batch.getProgress("operator_10")).thenAnswer(invocation -> progress);

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ExecutionInfoController(
                mock(ExecutionInfoRepository.class), mock(ExecutionInfoService.class), batch)).build();

        mvc.perform(get("/executionInfo/execute-batch/progress")
                        .param("key", "operator_10")
                        .contentType("application/json;charset=utf-8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.percent").value(50));
    }

    @Test
    void getBatchProgress_byCommandIdAndHeader_resolvesKey() throws Exception {
        BatchExecutionService batch = mock(BatchExecutionService.class);
        org.example.dao.BatchProgressResponse<Void> progress = new org.example.dao.BatchProgressResponse<>(100, "COMPLETED");
        when(batch.getProgress("custom_user_20")).thenAnswer(invocation -> progress);

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ExecutionInfoController(
                mock(ExecutionInfoRepository.class), mock(ExecutionInfoService.class), batch)).build();

        mvc.perform(get("/executionInfo/execute-batch/progress")
                        .param("commandId", "20")
                        .header("X-User", "custom_user")
                        .contentType("application/json;charset=utf-8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.percent").value(100));
    }

    @Test
    void executionInfoController_validRequests_delegatesRequests() {
        ExecutionInfoRepository repository = mock(ExecutionInfoRepository.class);
        ExecutionInfoService startService = mock(ExecutionInfoService.class);
        ExecutionInfoController controller = new ExecutionInfoController(repository, startService,
                mock(BatchExecutionService.class));
        Page<ExecutionInfo> page = Page.empty();
        BaseResponse started = new BaseResponse(200, "ok", Collections.emptyMap());
        when(repository.findAll(any(PageRequest.class))).thenReturn(page);
        when(startService.start(eq(1L), any(UserDetails.class))).thenReturn(started);
        when(startService.listExecutionVim()).thenReturn(new BaseResponse(200, "Get list execute vim success", Collections.singletonList("vim-a")));

        assertEquals(page, controller.findAll(PageRequest.of(0, 10)));
        assertEquals(started, controller.start(1L, "tester"));
        assertEquals(Collections.singletonList("vim-a"), ((BaseResponse) controller.listExecuteVim().getBody()).getData());
        verify(startService).start(eq(1L), argThat(user -> "tester".equals(user.getUsername())));
    }
}
