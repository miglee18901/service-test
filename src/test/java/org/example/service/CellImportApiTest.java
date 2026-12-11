package org.example.service;

import org.example.controller.CellInfoController;
import org.example.dao.PercentStatusDto;
import org.example.constants.TerminateMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CellImportApiTest {
    private CellInfoService service;
    private CellInfoServiceAsync async;
    private CellInfoController controller;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        service = mock(CellInfoService.class);
        async = mock(CellInfoServiceAsync.class);
        controller = new CellInfoController(service, async);
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("operator", "unused", Collections.emptyList()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void importCellAndExecutes_tenFilesAndThreeWorkers_dispatchesThreeGroupsWithSameSession() throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart("/cell_info_imports");
        for (int i = 0; i < 10; i++) request.file(file(i));
        mvc.perform(request.param("sessionId", "same-session").param("insertOption", "1").param("numOfThread", "3"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        ArgumentCaptor<List<String>> names = ArgumentCaptor.forClass((Class) List.class);
        ArgumentCaptor<List<byte[]>> contents = ArgumentCaptor.forClass((Class) List.class);
        verify(async, times(3)).executeLoadCellData(eq("same-session"), names.capture(), contents.capture(),
                eq(1), eq("operator"), eq(1));
        InOrder dispatchOrder = inOrder(service, async);
        dispatchOrder.verify(service).startFileProgress("same-session", 10);
        dispatchOrder.verify(async, times(3)).executeLoadCellData(eq("same-session"), anyList(), anyList(),
                eq(1), eq("operator"), eq(1));
        assertEquals(Arrays.asList("f0.txt", "f3.txt", "f6.txt", "f9.txt"), names.getAllValues().get(0));
        assertEquals(Arrays.asList("f1.txt", "f4.txt", "f7.txt"), names.getAllValues().get(1));
        assertEquals(Arrays.asList("f2.txt", "f5.txt", "f8.txt"), names.getAllValues().get(2));
        assertArrayEquals(file(9).getBytes(), contents.getAllValues().get(0).get(3));
    }

    @Test
    void importCellAndExecutes_invalidThreadCount_rejectsRequestWithoutDispatch() throws Exception {
        mvc.perform(multipart("/cell_info_imports").file(file(1)).param("sessionId", "bad")
                        .param("insertOption", "1").param("numOfThread", "0"))
                .andExpect(status().isBadRequest()).andExpect(content().string("Number of thread invalid!"));
        verifyNoInteractions(async);
        verifyNoInteractions(service);
    }

    @Test
    void importCellAndExecutes_moreWorkersThanFiles_capsWorkersAtFileCount() throws Exception {
        mvc.perform(multipart("/cell_info_imports").file(file(0)).file(file(1)).param("sessionId", "two")
                        .param("insertOption", "1").param("numOfThread", "100"))
                .andExpect(status().isNoContent());
        verify(async, times(2)).executeLoadCellData(eq("two"), anyList(), anyList(), eq(1), eq("operator"), eq(1));
    }

    @Test
    void getSessionProgress_sessionId_delegatesToServiceAndReturnsProgress() throws Exception {
        when(service.getPercentStatus("poll")).thenReturn(new PercentStatusDto(true, 2, null));
        mvc.perform(get("/progress").param("sessionId", "poll"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.aliveStatus").value(true))
                .andExpect(jsonPath("$.percent").value(2));
        verify(service).getPercentStatus("poll");
        mvc.perform(get("/progress")).andExpect(status().isBadRequest());
    }

    @Test
    void importCellAndExecutes_unreadableFile_throwsBeforeDispatch() {
        MockMultipartFile unreadable = new MockMultipartFile("files", "bad.txt", "text/plain", new byte[]{1}) {
            @Override public byte[] getBytes() throws IOException { throw new IOException("read failed"); }
        };
        assertThrows(IOException.class, () -> controller.importCellAndExecutes("read",
                new MultipartFile[]{file(0), unreadable}, 1, 2));
        verifyNoInteractions(async);
        verifyNoInteractions(service);
    }

    @Test
    void executeLoadCellData_filesInOneWorker_callsServiceSequentiallyWithSameSession() {
        CellInfoServiceAsync wrapper = new CellInfoServiceAsync(service);
        byte[] first = {1};
        byte[] second = {2};
        wrapper.executeLoadCellData("shared", Arrays.asList("a.txt", "b.txt"), Arrays.asList(first, second), 2, "operator", 7);
        InOrder order = inOrder(service);
        order.verify(service).executeLoadCellData("shared", "a.txt", first, 2, 7, "operator");
        order.verify(service).completeFile("shared", "a.txt");
        order.verify(service).executeLoadCellData("shared", "b.txt", second, 2, 7, "operator");
        order.verify(service).completeFile("shared", "b.txt");
        order.verifyNoMoreInteractions();
    }

    @Test
    void executeLoadCellData_serviceException_countsFailedFileAndContinues() {
        doThrow(new IllegalStateException("failure")).when(service)
                .executeLoadCellData(eq("shared"), eq("a.txt"), any(), eq(1), eq(7), eq("operator"));
        new CellInfoServiceAsync(service).executeLoadCellData(
                "shared", Arrays.asList("a.txt", "b.txt"), Arrays.asList(new byte[]{1}, new byte[]{2}), 1, "operator", 7);
        InOrder order = inOrder(service);
        order.verify(service).executeLoadCellData(eq("shared"), eq("a.txt"), any(), eq(1), eq(7), eq("operator"));
        order.verify(service).terminateSessionInfoStatus("shared", TerminateMessage.INTERNAL_SERVER_ERROR);
        order.verify(service).completeFile("shared", "a.txt");
        order.verify(service).executeLoadCellData(eq("shared"), eq("b.txt"), any(), eq(1), eq(7), eq("operator"));
        order.verify(service).completeFile("shared", "b.txt");
        order.verifyNoMoreInteractions();
    }

    @Test
    void importCellAndExecutes_threeWorkerGroups_returnsBeforeProcessingFinishes() throws Exception {
        CountDownLatch started = new CountDownLatch(3);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch completed = new CountDownLatch(10);
        Map<String, List<String>> order = new ConcurrentHashMap<>();
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        doAnswer(call -> {
            order.computeIfAbsent(Thread.currentThread().getName(), ignored -> Collections.synchronizedList(new ArrayList<>()))
                    .add(call.getArgument(1));
            peak.accumulateAndGet(active.incrementAndGet(), Math::max);
            started.countDown();
            try {
                if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Test release timed out");
            } finally {
                active.decrementAndGet();
                completed.countDown();
            }
            return null;
        }).when(service).executeLoadCellData(eq("parallel"), anyString(), any(), eq(1), eq(1), eq("operator"));
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(CellInfoService.class, () -> service);
            context.register(TestConfig.class, CellInfoServiceAsync.class, CellInfoController.class);
            context.refresh();
            MockMvc actual = MockMvcBuilders.standaloneSetup(context.getBean(CellInfoController.class)).build();
            MockMultipartHttpServletRequestBuilder request = multipart("/cell_info_imports");
            for (int i = 0; i < 10; i++) request.file(file(i));
            try {
                actual.perform(request.param("sessionId", "parallel").param("insertOption", "1").param("numOfThread", "3"))
                        .andExpect(status().isNoContent());
                assertTrue(started.await(5, TimeUnit.SECONDS));
                assertEquals(3, active.get());
            } finally {
                release.countDown();
            }
            assertTrue(completed.await(5, TimeUnit.SECONDS));
            assertEquals(3, peak.get());
            assertEquals(new HashSet<>(Arrays.asList(Arrays.asList("f0.txt", "f3.txt", "f6.txt", "f9.txt"),
                    Arrays.asList("f1.txt", "f4.txt", "f7.txt"), Arrays.asList("f2.txt", "f5.txt", "f8.txt"))),
                    new HashSet<>(order.values()));
        }
    }

    private MockMultipartFile file(int index) {
        return new MockMultipartFile("files", "f" + index + ".txt", "text/plain", (index + "|name|1\n").getBytes(StandardCharsets.UTF_8));
    }

    @Configuration
    @EnableAsync
    static class TestConfig {
        @Bean("taskExecutor")
        ThreadPoolTaskExecutor taskExecutor() {
            ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
            executor.setCorePoolSize(3);
            executor.setMaxPoolSize(3);
            executor.setQueueCapacity(10);
            executor.setWaitForTasksToCompleteOnShutdown(true);
            executor.setAwaitTerminationSeconds(5);
            return executor;
        }
    }
}
