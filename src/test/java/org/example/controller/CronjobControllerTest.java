package org.example.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.dao.*;
import org.example.service.CronjobExecutionService;
import org.example.service.CronjobService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CronjobControllerTest {
    @Mock
    private CronjobService cronjobService;
    @Mock
    private CronjobExecutionService executionService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private CronjobController controller;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.initMocks(this);
        controller = new CronjobController(cronjobService, executionService);
    }

    @Test
    void create_validRequest_returnsCreatedResponse() {
        CronjobRequest request = request();
        CronjobResponse expected = response();
        when(cronjobService.create(request)).thenReturn(expected);

        BaseResponse result = controller.create(request);

        assertEquals(HttpStatus.OK.value(), result.getStatus());
        assertEquals("Created successfully", result.getMessage());
        assertEquals(expected, result.getData());
    }

    @Test
    void findById_existingCronjob_returnsResponse() {
        CronjobResponse expected = response();
        when(cronjobService.findById(9L)).thenReturn(expected);

        BaseResponse result = controller.findById(9L);

        assertEquals("Success", result.getMessage());
        assertEquals(expected, result.getData());
    }

    @Test
    void search_nameAndCronValue_bindsFiltersAndReturnsPage() throws Exception {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("name"));
        Page<CronjobResponse> expected = new PageImpl<>(Collections.singletonList(response()));
        when(cronjobService.search("daily", "0 */5", pageable)).thenReturn(expected);

        MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build()
                .perform(get("/cronjobs")
                        .param("name", "daily")
                        .param("cronValue", "0 */5")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        verify(cronjobService).search("daily", "0 */5", pageable);
    }

    @Test
    void delete_existingCronjob_returnsSuccess() {
        BaseResponse result = controller.delete(9L);

        assertEquals(HttpStatus.OK.value(), result.getStatus());
        assertEquals("Deleted successfully", result.getMessage());
        assertEquals(null, result.getData());
        verify(cronjobService).delete(9L);
    }

    @Test
    void update_cronjobIdInPath_passesIdToService() throws Exception {
        CronjobRequest request = new CronjobRequest();
        request.setName("Daily");
        request.setCronValue("0 */5 * * * *");
        when(cronjobService.update(eq(9L), any()))
                .thenReturn(new CronjobResponse(
                        9L, "Daily", "0 */5 * * * *"));

        mockMvc().perform(put("/cronjobs/{id}", 9L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(9));

        verify(cronjobService).update(eq(9L), any());
    }

    @Test
    void batchStatus_statusOnly_passesCronjobIdAndStatusToService() throws Exception {
        BatchChangeStatusRequest request = new BatchChangeStatusRequest();
        request.setStatus(false);
        when(executionService.changeAllStatuses(eq(7L), any()))
                .thenReturn(Collections.emptyList());

        mockMvc().perform(patch("/cronjobs/{cronjobId}/executions/status", 7L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        org.mockito.ArgumentCaptor<BatchChangeStatusRequest> captor =
                org.mockito.ArgumentCaptor.forClass(BatchChangeStatusRequest.class);
        verify(executionService).changeAllStatuses(eq(7L), captor.capture());
        assertEquals(Boolean.FALSE, captor.getValue().getStatus());
    }

    @Test
    void batchStatus_missingStatus_returnsBadRequest() throws Exception {
        mockMvc().perform(patch("/cronjobs/{cronjobId}/executions/status", 7L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        org.mockito.Mockito.verifyNoInteractions(executionService);
    }

    @Test
    void batchStatus_nullStatus_returnsBadRequest() throws Exception {
        mockMvc().perform(patch("/cronjobs/{cronjobId}/executions/status", 7L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":null}"))
                .andExpect(status().isBadRequest());

        org.mockito.Mockito.verifyNoInteractions(executionService);
    }

    @Test
    void search_negativePage_rejectsRequest() {
        Pageable pageable = mock(Pageable.class);
        when(pageable.getPageNumber()).thenReturn(-1);
        CronjobController controller = new CronjobController(cronjobService, executionService);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, pageable));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertEquals("Page must be >= 0 and size must be between 1 and 100", exception.getReason());
    }

    @Test
    void search_zeroPageSize_rejectsRequest() {
        Pageable pageable = mock(Pageable.class);
        when(pageable.getPageNumber()).thenReturn(0);
        when(pageable.getPageSize()).thenReturn(0);
        CronjobController controller = new CronjobController(cronjobService, executionService);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, pageable));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertEquals("Page must be >= 0 and size must be between 1 and 100", exception.getReason());
    }

    @Test
    void search_pageSizeOverMaximum_rejectsRequest() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, PageRequest.of(0, 101)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void search_unsupportedSort_rejectsRequest() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, PageRequest.of(0, 10, Sort.by("unsupported"))));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertEquals("Unsupported sort property: unsupported", exception.getReason());
    }

    @Test
    void cronjobController_validRequests_delegatesOperations() {
        CronjobRequest request = new CronjobRequest();
        CronjobResponse response = new CronjobResponse(1L, "job", "0 * * * * *");
        Page<CronjobResponse> page = new PageImpl<>(Collections.singletonList(response));
        when(cronjobService.create(request)).thenReturn(response);
        when(cronjobService.findById(1L)).thenReturn(response);
        when(cronjobService.search(eq("job"), eq("0 */5"), any())).thenReturn(page);
        when(cronjobService.update(1L, request)).thenReturn(response);
        when(executionService.changeAllStatuses(eq(1L), any())).thenReturn(Collections.emptyList());

        assertEquals(response, controller.create(request).getData());
        assertEquals(response, controller.findById(1L).getData());
        assertEquals(page, controller.search("job", "0 */5", PageRequest.of(0, 10, Sort.by("name"))).getData());
        assertEquals(response, controller.update(1L, request).getData());
        assertEquals(HttpStatus.OK.value(), controller.delete(1L).getStatus());
        assertNotNull(controller.changeAllStatuses(1L, new BatchChangeStatusRequest()).getData());
        verify(cronjobService).delete(1L);
    }

    @Test
    void cronjobController_invalidPagingOrSort_rejectsRequest() {
        assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, PageRequest.of(0, 101)));
        assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, PageRequest.of(0, 10, Sort.by("invalid"))));
    }

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(
                controller).build();
    }

    private CronjobRequest request() {
        CronjobRequest request = new CronjobRequest();
        request.setName("Daily");
        request.setCronValue("0 */5 * * * *");
        return request;
    }

    private CronjobResponse response() {
        return new CronjobResponse(9L, "Daily", "0 */5 * * * *");
    }
}
