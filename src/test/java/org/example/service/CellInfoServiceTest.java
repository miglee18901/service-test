package org.example.service;

import org.example.client.MockCellImportGateway;
import org.example.client.MockCellImportGateway.CellSessionInfo;
import org.example.client.MockCellImportGateway.GeoNetZone;
import org.example.client.MockCellImportGateway.ZoneData;
import org.example.dao.PercentStatusDto;
import org.example.dao.ProgressInfo;
import org.example.dao.ProgressInfo.CellSessionInfoActionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Verifies import behavior and progress based exclusively on finished files. */
class CellInfoServiceTest {
    @TempDir Path directory;
    private MockCellImportGateway gateway;
    private CellInfoService service;

    @BeforeEach
    void setup() {
        gateway = spy(new MockCellImportGateway("1,2,3"));
        service = new CellInfoService(gateway, directory.resolve("input").toString(),
                directory.resolve("output").toString(), false);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void executeLoadCellData_fallbackMode_readsOriginalBytesAndWritesFilteredFile() throws Exception {
        load("s1", "100|name|1\n100|duplicate|1\n200|unknown|99\nbroken\n\n300|name|2\n", 1);
        ArgumentCaptor<List<ZoneData>> rows = ArgumentCaptor.forClass((Class) List.class);
        verify(gateway).saveZoneDataBatch(rows.capture());
        assertEquals(4, rows.getValue().size());
        assertEquals("100", rows.getValue().get(1).getZoneDataValue());
        assertEquals(99L, rows.getValue().get(2).getZoneId());
        assertEquals(2, Files.readAllLines(directory.resolve("input/cells.txt_s1_tmp.txt")).size());
        assertEquals(2, gateway.findBySessionId("s1").getInvalidRecord());
        assertEquals(6, gateway.findBySessionId("s1").getTotalRecords());
        assertNotNull(gateway.findBySessionId("s1").getEndTime());
        String log = new String(Files.readAllBytes(directory.resolve("output/session_id_s1_output.txt")), StandardCharsets.UTF_8);
        assertTrue(log.contains("200|unknown|99\nbroken\n"));
        assertTrue(log.contains("failed executed record is: 2"));
        assertEquals(100, service.getPercentStatus("s1").getPercent());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void executeLoadCellData_geoNetZoneInput_setsCellFieldsAndZone() {
        load("geo", "123|name|2\n", CellInfoService.GEO_NET_ZONE_OPTION);
        ArgumentCaptor<List<GeoNetZone>> rows = ArgumentCaptor.forClass((Class) List.class);
        verify(gateway).saveGeoNetZoneBatch(rows.capture());
        assertEquals(123L, rows.getValue().get(0).getCellId());
        assertEquals("123", rows.getValue().get(0).getCellId5G());
        assertEquals(2L, rows.getValue().get(0).getHomeZoneId());
        assertEquals(7, rows.getValue().get(0).getDomainId());
        assertEquals(100, service.getPercentStatus("geo").getPercent());
    }

    @Test
    void executeLoadCellData_localInfileMode_importsFilteredFile() throws Exception {
        service = new CellInfoService(gateway, directory.resolve("input").toString(),
                directory.resolve("output").toString(), true);
        load("local", "100|name|1\n100|duplicate|1\n200|unknown|99\n", 1);
        ArgumentCaptor<String> path = ArgumentCaptor.forClass(String.class);
        verify(gateway).loadCellDataFromFile(path.capture(), eq(1));
        assertEquals(1, Files.readAllLines(java.nio.file.Paths.get(path.getValue())).size());
        verify(gateway, never()).saveZoneDataBatch(anyList());
        assertEquals(100, service.getPercentStatus("local").getPercent());
    }

    @Test
    void executeLoadCellData_batchSaveFailure_countsFinishedFile() {
        doThrow(new IllegalStateException("mock insert failed")).when(gateway).saveZoneDataBatch(anyList());
        load("caught", "100|name|1\n", 1);
        PercentStatusDto status = service.getPercentStatus("caught");
        assertFalse(status.isAliveStatus());
        assertEquals(100, status.getPercent());
        assertNull(status.getMessage());
        assertNotNull(gateway.findBySessionId("caught").getEndTime());
    }

    @Test
    void executeLoadCellData_localInfileFailure_countsFinishedFile() throws Exception {
        service = new CellInfoService(gateway, directory.resolve("input").toString(),
                directory.resolve("output").toString(), true);
        doThrow(new java.io.IOException("mock local-infile failure")).when(gateway).loadCellDataFromFile(anyString(), anyInt());
        load("failed", "100|name|1\n", 1);
        PercentStatusDto status = service.getPercentStatus("failed");
        assertFalse(status.isAliveStatus());
        assertEquals(100, status.getPercent());
        assertEquals("INTERNAL_SERVER_ERROR", status.getMessage());
        assertNull(gateway.findBySessionId("failed").getEndTime());
    }

    @Test
    void executeLoadCellData_blankInput_countsFinishedFile() {
        load("empty", " \n\n", 1);
        PercentStatusDto status = service.getPercentStatus("empty");
        assertFalse(status.isAliveStatus());
        assertEquals(100, status.getPercent());
        assertEquals("EMPTY_DATA", status.getMessage());
        verify(gateway, never()).saveZoneDataBatch(anyList());
    }

    @Test
    void executeLoadCellData_nullPrincipal_countsFinishedFileWithoutWritingInput() {
        service.startFileProgress("auth", 1);
        new CellInfoServiceAsync(service).executeLoadCellData("auth", java.util.Collections.singletonList("cells.txt"),
                java.util.Collections.singletonList(new byte[]{1}), 1, null, 7);
        PercentStatusDto status = service.getPercentStatus("auth");
        assertFalse(status.isAliveStatus());
        assertEquals(100, status.getPercent());
        assertNull(status.getMessage());
        assertFalse(Files.exists(directory.resolve("input")));
    }

    @Test
    void getPercentStatus_completedLoad_returnsFinalResultAndClosesSession() {
        load("poll", "100|name|1\n", 1);
        assertTrue(progressMap().containsKey("poll"));
        PercentStatusDto completed = service.getPercentStatus("poll");
        assertEquals(100, completed.getPercent());
        assertFalse(completed.isAliveStatus());
        assertNull(completed.getMessage());
        assertFalse(progressMap().containsKey("poll"));
        PercentStatusDto closed = service.getPercentStatus("poll");
        assertEquals(0, closed.getPercent());
        assertFalse(closed.isAliveStatus());
        verify(gateway, never()).findBySessionId("poll");
    }

    @Test
    void getPercentStatus_metadataWithoutFileCounters_returnsZeroPercent() {
        CellSessionInfo session = new CellSessionInfo();
        session.setSessionId("metadata");
        session.setActionType(CellSessionInfoActionType.LOAD);
        gateway.save(session);
        assertNull(session.getEndTime());
        assertEquals(0, service.getPercentStatus("metadata").getPercent());
        session.setEndTime(new java.sql.Timestamp(System.currentTimeMillis()));
        assertEquals(0, service.getPercentStatus("metadata").getPercent());
        assertEquals(0, service.getPercentStatus("unknown").getPercent());
    }

    @Test
    void getPercentStatus_inactiveProgress_returnsInactiveStatusWithMessage() {
        progressMap().put("inactive", new ProgressInfo(2, 4, false, CellSessionInfoActionType.LOAD, false, "error"));
        PercentStatusDto status = service.getPercentStatus("inactive");
        assertFalse(status.isAliveStatus());
        assertEquals(0, status.getPercent());
        assertEquals("error", status.getMessage());
    }

    @Test
    void getPercentStatus_fourOfTenFilesFinished_returnsFortyPercentAndKeepsSession() {
        service.startFileProgress("ten", 10);
        assertTrue(service.getPercentStatus("ten").isAliveStatus());
        for (int i = 0; i < 4; i++) service.completeFile("ten", "file-" + i);
        PercentStatusDto running = service.getPercentStatus("ten");
        assertEquals(40, running.getPercent());
        assertTrue(running.isAliveStatus());
        assertEquals(40, service.getPercentStatus("ten").getPercent());
        assertTrue(progressMap().containsKey("ten"));
    }

    @Test
    void getPercentStatus_rollbackProgress_returnsPercentageAndRemovesCompletedSession() {
        ProgressInfo progress = new ProgressInfo(2, 4, true, CellSessionInfoActionType.ROLLBACK, true, null);
        progressMap().put("rollback", progress);
        assertEquals(50, service.getPercentStatus("rollback").getPercent());
        assertTrue(progressMap().containsKey("rollback"));
        progress.executedRecords = 4;
        PercentStatusDto completed = service.getPercentStatus("rollback");
        assertEquals(100, completed.getPercent());
        assertFalse(completed.isAliveStatus());
        assertFalse(progressMap().containsKey("rollback"));
    }

    @Test
    void getPercentStatus_zeroTotal_returnsZeroPercent() {
        progressMap().put("zero", new ProgressInfo(1, 0, true, CellSessionInfoActionType.ROLLBACK, true, null));
        assertEquals(0, service.getPercentStatus("zero").getPercent());
    }

    @Test
    void executeLoadCellData_directCallWithoutProgress_leavesProgressUninitialized() {
        service.executeLoadCellData("direct", "file.txt", bytes("100|name|1\n"), 1, 7, "operator");
        assertFalse(progressMap().containsKey("direct"));
        assertEquals(0, service.getPercentStatus("direct").getPercent());
    }

    @Test
    void executeLoadCellData_directCallWithProgress_preservesFileCounters() {
        service.startFileProgress("shared", 2);
        ProgressInfo progress = progressMap().get("shared");
        service.executeLoadCellData("shared", "first.txt", bytes("100|name|1\n"), 1, 7, "operator");
        assertEquals(0, progress.executedRecords);
        service.completeFile("shared", "first.txt");
        assertEquals(50, service.getPercentStatus("shared").getPercent());
        service.executeLoadCellData("shared", "second.txt", bytes("200|name|2\n"), 1, 7, "operator");
        assertSame(progress, progressMap().get("shared"));
        assertEquals(1, progress.executedRecords);
        assertEquals(2, progress.totalRecords);
        service.completeFile("shared", "second.txt");
        assertEquals(100, service.getPercentStatus("shared").getPercent());
        assertEquals("second.txt_shared.txt", gateway.findBySessionId("shared").getImportFile());
    }

    @Test
    void executeLoadCellData_mixedFileOutcomes_countsEmptyAndFailedFilesAsFinished() {
        service.startFileProgress("upload", 3);
        ProgressInfo progress = progressMap().get("upload");
        assertEquals(3, progress.totalRecords);
        assertEquals(0, service.getPercentStatus("upload").getPercent());
        CellInfoServiceAsync worker = new CellInfoServiceAsync(service);
        worker.executeLoadCellData("upload", java.util.Arrays.asList("a.txt", "empty.txt"),
                java.util.Arrays.asList(bytes("100|name|1\n"), bytes("\n")), 1, "operator", 7);
        assertEquals(66, service.getPercentStatus("upload").getPercent());
        assertFalse(service.getPercentStatus("upload").isAliveStatus());
        assertEquals("EMPTY_DATA", service.getPercentStatus("upload").getMessage());
        assertSame(progress, progressMap().get("upload"));
        assertEquals(2, progress.executedRecords);
        // A failed file still counts as finished, even if its inner loader only logs the error.
        doThrow(new IllegalStateException("insert failed")).when(gateway).saveZoneDataBatch(anyList());
        worker.executeLoadCellData("upload", java.util.Collections.singletonList("failed.txt"),
                java.util.Collections.singletonList(bytes("200|name|1\n")), 1, "operator", 7);
        PercentStatusDto result = service.getPercentStatus("upload");
        assertEquals(100, result.getPercent());
        assertFalse(progressMap().containsKey("upload"));
        assertEquals(3, progress.executedRecords);
        assertFalse(result.isAliveStatus());
        assertEquals("EMPTY_DATA", result.getMessage());
        assertEquals(0, service.getPercentStatus("upload").getPercent());
    }

    @Test
    void getPercentStatus_successfulFileAfterFailure_returnsPreservedErrorBeforeClosing() {
        service.startFileProgress("mixed", 2);
        CellInfoServiceAsync worker = new CellInfoServiceAsync(service);
        worker.executeLoadCellData("mixed", java.util.Collections.singletonList("empty.txt"),
                java.util.Collections.singletonList(bytes("\n")), 1, "operator", 7);
        assertEquals(50, service.getPercentStatus("mixed").getPercent());
        assertFalse(service.getPercentStatus("mixed").isAliveStatus());
        assertEquals("EMPTY_DATA", service.getPercentStatus("mixed").getMessage());
        worker.executeLoadCellData("mixed", java.util.Collections.singletonList("good.txt"),
                java.util.Collections.singletonList(bytes("100|name|1\n")), 1, "operator", 7);
        PercentStatusDto status = service.getPercentStatus("mixed");
        assertEquals(100, status.getPercent());
        assertFalse(status.isAliveStatus());
        assertEquals("EMPTY_DATA", status.getMessage());
        assertFalse(progressMap().containsKey("mixed"));
        assertEquals(0, service.getPercentStatus("mixed").getPercent());
    }

    @Test
    void executeLoadCellData_nullDomain_reportsFailureWithoutMessageAndCountsCompletion() {
        service.startFileProgress("domain", 1);
        new CellInfoServiceAsync(service).executeLoadCellData("domain", java.util.Collections.singletonList("cells.txt"),
                java.util.Collections.singletonList(bytes("100|name|1\n")), 1, "operator", null);
        PercentStatusDto status = service.getPercentStatus("domain");
        assertEquals(100, status.getPercent());
        assertFalse(status.isAliveStatus());
        assertNull(status.getMessage());
        assertFalse(Files.exists(directory.resolve("input")));
    }

    @Test
    void executeLoadCellData_transactionFailure_reportsErrorAndContinuesProcessing() {
        CellInfoService proxy = spy(service);
        proxy.startFileProgress("transaction", 2);
        doThrow(new IllegalStateException("commit failed")).when(proxy)
                .executeLoadCellData(eq("transaction"), eq("bad.txt"), any(), eq(1), eq(7), eq("operator"));
        new CellInfoServiceAsync(proxy).executeLoadCellData("transaction", java.util.Arrays.asList("bad.txt", "good.txt"),
                java.util.Arrays.asList(bytes("100|name|1\n"), bytes("200|name|1\n")), 1, "operator", 7);
        PercentStatusDto status = proxy.getPercentStatus("transaction");
        assertEquals(100, status.getPercent());
        assertFalse(status.isAliveStatus());
        assertEquals("INTERNAL_SERVER_ERROR", status.getMessage());
        verify(proxy).executeLoadCellData(eq("transaction"), eq("good.txt"), any(), eq(1), eq(7), eq("operator"));
    }

    @Test
    void executeLoadCellData_serviceCallInProgress_waitsForReturnBeforeCountingFile() {
        service.startFileProgress("waiting", 1);
        doAnswer(call -> {
            assertEquals(0, service.getPercentStatus("waiting").getPercent());
            return null;
        }).when(gateway).saveZoneDataBatch(anyList());
        new CellInfoServiceAsync(service).executeLoadCellData("waiting", java.util.Collections.singletonList("a.txt"),
                java.util.Collections.singletonList(bytes("100|name|1\n")), 1, "operator", 7);
        assertEquals(100, service.getPercentStatus("waiting").getPercent());
    }

    @Test
    void executeLoadCellData_tenFilesInSharedSession_updatesMetadataForEachFile() {
        // Real JPA throws here when several per-file rows have the same sessionId.
        doThrow(new javax.persistence.NonUniqueResultException("query returned 10 rows"))
                .when(gateway).findBySessionId("multi");
        service.startFileProgress("multi", 10);
        List<String> names = new ArrayList<>();
        List<byte[]> contents = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            names.add("data_" + i + ".txt");
            contents.add(bytes((100 + i) + "|name|1\n"));
        }
        new CellInfoServiceAsync(service).executeLoadCellData("multi", names, contents, 1, "operator", 7);

        PercentStatusDto status = service.getPercentStatus("multi");
        assertEquals(100, status.getPercent());
        assertFalse(status.isAliveStatus());
        assertNull(status.getMessage());
        verify(gateway, never()).findBySessionId("multi");
        ArgumentCaptor<CellSessionInfo> saved = ArgumentCaptor.forClass(CellSessionInfo.class);
        verify(gateway, times(20)).save(saved.capture());
        for (int i = 0; i < 10; i++) {
            CellSessionInfo metadata = saved.getAllValues().get(i * 2);
            assertSame(metadata, saved.getAllValues().get(i * 2 + 1));
            assertEquals(names.get(i) + "_multi.txt", metadata.getImportFile());
            assertNotNull(metadata.getEndTime());
            if (i > 0) assertNotSame(saved.getAllValues().get((i - 1) * 2), metadata);
        }
    }

    @Test
    void completeFile_concurrentWorkers_countsEveryFileAndLogsOrderedTotals() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(CellInfoService.class);
        ListAppender<ILoggingEvent> logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
        ExecutorService workers = Executors.newFixedThreadPool(4);
        try {
            service.startFileProgress("parallel", 60);
            service.startFileProgress("other", 2);
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 60; i++) {
                final int file = i;
                futures.add(workers.submit(() -> service.completeFile("parallel", "file-" + file)));
            }
            for (Future<?> future : futures) future.get(5, TimeUnit.SECONDS);
            assertEquals(100, service.getPercentStatus("parallel").getPercent());
            assertFalse(progressMap().containsKey("parallel"));
            assertEquals(0, service.getPercentStatus("parallel").getPercent());
            assertEquals(0, service.getPercentStatus("other").getPercent());
            List<String> fileLogs = new ArrayList<>();
            for (ILoggingEvent event : logs.list) {
                if (event.getFormattedMessage().startsWith("Cell import file finished:")) {
                    fileLogs.add(event.getFormattedMessage());
                }
            }
            assertEquals(60, fileLogs.size());
            for (int i = 0; i < 60; i++) {
                assertTrue(fileLogs.get(i).endsWith("completedFiles=" + (i + 1) + "/60"));
            }
            assertTrue(logs.list.stream().anyMatch(event -> event.getFormattedMessage().equals(
                    "Cell import finished: sessionId=parallel completedFiles=60/60")));
        } finally {
            workers.shutdownNow();
            logger.detachAppender(logs);
            logs.stop();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, ProgressInfo> progressMap() {
        return (Map<String, ProgressInfo>) ReflectionTestUtils.getField(service, "sessionMap");
    }

    private byte[] bytes(String text) { return text.getBytes(StandardCharsets.UTF_8); }

    private void load(String sessionId, String text, int option) {
        service.startFileProgress(sessionId, 1);
        new CellInfoServiceAsync(service).executeLoadCellData(sessionId, java.util.Collections.singletonList("cells.txt"),
                java.util.Collections.singletonList(bytes(text)), option, "operator", 7);
    }
}
