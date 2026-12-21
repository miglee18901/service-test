package org.example.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.dao.*;
import org.example.service.CronjobExecutionService;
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
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CronjobExecutionControllerTest {
    @Mock
    private CronjobExecutionService service;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private CronjobExecutionController controller;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.initMocks(this);
        controller = new CronjobExecutionController(service);
    }

    @Test
    void create_validRequest_returnsCreatedResponse() {
        CronjobExecutionRequest request = request();
        CronjobExecutionResponse expected = response(true);
        when(service.create(request)).thenReturn(expected);

        BaseResponse result = controller.create(request);

        assertEquals(HttpStatus.OK.value(), result.getStatus());
        assertEquals("Created successfully", result.getMessage());
        assertEquals(expected, result.getData());
    }

    @Test
    void findById_existingMapping_returnsResponse() {
        CronjobExecutionResponse expected = response(true);
        when(service.findById(15L)).thenReturn(expected);

        BaseResponse result = controller.findById(15L);

        assertEquals("Success", result.getMessage());
        assertEquals(expected, result.getData());
    }

    @Test
    void search_validFiltersAndPageable_returnsPage() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("status"));
        Page<CronjobExecutionResponse> expected =
                new PageImpl<>(Collections.singletonList(response(true)));
        when(service.search(1L, 10L, null, true, pageable)).thenReturn(expected);

        BaseResponse result = controller.search(1L, 10L, null, true, pageable);

        assertEquals(expected, result.getData());
        verify(service).search(1L, 10L, null, true, pageable);
    }

    @Test
    void search_executionFields_bindsFiltersAndMapsSortAliases() throws Exception {
        Pageable pageable = PageRequest.of(0, 10, Sort.by(
                Sort.Order.desc("executionInfo.executionName"), Sort.Order.asc("executionInfo.id")));
        when(service.search(1L, 10L, "nightly", true, pageable))
                .thenReturn(new PageImpl<>(Collections.singletonList(response(true)), pageable, 1));

        MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build()
                .perform(get("/cronjob-executions")
                        .param("cronjobId", "1")
                        .param("executionInfoId", "10")
                        .param("executionInfoName", "nightly")
                        .param("status", "true")
                        .param("size", "10")
                        .param("sort", "executionInfoName,desc", "executionInfoId,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].executionInfoId").value(10));

        verify(service).search(1L, 10L, "nightly", true, pageable);
    }

    @Test
    void delete_existingMapping_returnsSuccess() {
        BaseResponse result = controller.delete(15L);

        assertEquals(HttpStatus.OK.value(), result.getStatus());
        assertEquals("Deleted successfully", result.getMessage());
        assertEquals(null, result.getData());
        verify(service).delete(15L);
    }

    @Test
    void update_mappingIdInPath_passesIdToService() throws Exception {
        CronjobExecutionRequest request = new CronjobExecutionRequest();
        request.setCronjobId(1L);
        request.setExecutionInfoId(10L);
        request.setStatus(true);
        when(service.update(eq(15L), any())).thenReturn(response(true));

        mockMvc().perform(put("/cronjob-executions/{id}", 15L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(15));

        verify(service).update(eq(15L), any());
    }

    @Test
    void changeStatus_mappingIdInPath_passesIdToService() throws Exception {
        ChangeStatusRequest request = new ChangeStatusRequest();
        request.setExpectedStatus(false);
        request.setStatus(true);
        when(service.changeStatus(eq(15L), any())).thenReturn(response(false));

        mockMvc().perform(patch("/cronjob-executions/{id}/status", 15L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(false));

        verify(service).changeStatus(eq(15L), argThat(actual ->
                Boolean.TRUE.equals(actual.getStatus())
                        && Boolean.FALSE.equals(actual.getExpectedStatus())));
    }

    @Test
    void search_negativePage_rejectsRequest() {
        Pageable pageable = mock(Pageable.class);
        when(pageable.getPageNumber()).thenReturn(-1);
        CronjobExecutionController controller = new CronjobExecutionController(service);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, null, null, pageable));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertEquals("Page must be >= 0 and size must be between 1 and 100", exception.getReason());
    }

    @Test
    void search_zeroPageSize_rejectsRequest() {
        Pageable pageable = mock(Pageable.class);
        when(pageable.getPageNumber()).thenReturn(0);
        when(pageable.getPageSize()).thenReturn(0);
        CronjobExecutionController controller = new CronjobExecutionController(service);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, null, null, pageable));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertEquals("Page must be >= 0 and size must be between 1 and 100", exception.getReason());
    }

    @Test
    void search_pageSizeOverMaximum_rejectsRequest() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, null, null, PageRequest.of(0, 101)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
    }

    @Test
    void search_unsupportedSort_rejectsRequest() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, null, null,
                        PageRequest.of(0, 10, Sort.by("unsupported"))));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertEquals("Unsupported sort property: unsupported", exception.getReason());
    }

    @Test
    void executionController_validRequests_delegatesOperations() {
        CronjobExecutionRequest request = new CronjobExecutionRequest();
        CronjobExecutionResponse response = mock(CronjobExecutionResponse.class);
        Page<CronjobExecutionResponse> page = new PageImpl<>(Collections.singletonList(response));
        when(service.create(request)).thenReturn(response);
        when(service.findById(1L)).thenReturn(response);
        when(service.search(eq(2L), eq(3L), eq("run"), eq(true), any())).thenReturn(page);
        when(service.update(1L, request)).thenReturn(response);
        when(service.changeStatus(eq(1L), any())).thenReturn(response);

        assertEquals(response, controller.create(request).getData());
        assertEquals(response, controller.findById(1L).getData());
        assertEquals(page, controller.search(2L, 3L, "run", true,
                PageRequest.of(0, 10, Sort.by("status"))).getData());
        assertEquals(response, controller.update(1L, request).getData());
        assertEquals(HttpStatus.OK.value(), controller.delete(1L).getStatus());
        assertEquals(response, controller.changeStatus(1L, new ChangeStatusRequest()).getData());
        verify(service).delete(1L);
    }

    @Test
    void executionController_invalidPagingOrSort_rejectsRequest() {
        assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, null, null, PageRequest.of(0, 101)));
        assertThrows(ResponseStatusException.class,
                () -> controller.search(null, null, null, null, PageRequest.of(0, 10, Sort.by("invalid"))));
    }

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(
                controller).build();
    }

    private CronjobExecutionRequest request() {
        CronjobExecutionRequest request = new CronjobExecutionRequest();
        request.setCronjobId(1L);
        request.setExecutionInfoId(10L);
        request.setStatus(true);
        return request;
    }

    private CronjobExecutionResponse response(boolean status) {
        return new CronjobExecutionResponse(
                15L, 1L, "Daily", 10L, "Execution", status);
    }
}
