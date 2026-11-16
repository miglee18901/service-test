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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Characterizes the screenshot behavior, including its original error/progress semantics. */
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
    void fallbackReadsOriginalBytesWhileIntermediateFileIsFiltered() throws Exception {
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
        assertEquals(4, service.getPercentStatus("s1").getPercent());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void geoNetZoneBranchSetsBothCellFieldsAndZone() {
        load("geo", "123|name|2\n", CellInfoService.GEO_NET_ZONE_OPTION);
        ArgumentCaptor<List<GeoNetZone>> rows = ArgumentCaptor.forClass((Class) List.class);
        verify(gateway).saveGeoNetZoneBatch(rows.capture());
        assertEquals(123L, rows.getValue().get(0).getCellId());
        assertEquals("123", rows.getValue().get(0).getCellId5G());
        assertEquals(2L, rows.getValue().get(0).getHomeZoneId());
        assertEquals(7, rows.getValue().get(0).getDomainId());
        assertEquals(4, service.getPercentStatus("geo").getPercent());
    }

    @Test
    void localInfileBranchUsesFilteredFile() throws Exception {
        service = new CellInfoService(gateway, directory.resolve("input").toString(),
                directory.resolve("output").toString(), true);
        load("local", "100|name|1\n100|duplicate|1\n200|unknown|99\n", 1);
        ArgumentCaptor<String> path = ArgumentCaptor.forClass(String.class);
        verify(gateway).loadCellDataFromFile(path.capture(), eq(1));
        assertEquals(1, Files.readAllLines(java.nio.file.Paths.get(path.getValue())).size());
        verify(gateway, never()).saveZoneDataBatch(anyList());
        assertEquals(4, service.getPercentStatus("local").getPercent());
    }

    @Test
    void batchSaveFailureIsLoggedAndProcessingStillReachesFour() {
        doThrow(new IllegalStateException("mock insert failed")).when(gateway).saveZoneDataBatch(anyList());
        load("caught", "100|name|1\n", 1);
        PercentStatusDto status = service.getPercentStatus("caught");
        assertTrue(status.isAliveStatus());
        assertEquals(4, status.getPercent());
        assertNull(status.getMessage());
        assertNotNull(gateway.findBySessionId("caught").getEndTime());
    }

    @Test
    void localInfileFailureReachesOuterCatchAndTerminates() throws Exception {
        service = new CellInfoService(gateway, directory.resolve("input").toString(),
                directory.resolve("output").toString(), true);
        doThrow(new java.io.IOException("mock local-infile failure")).when(gateway).loadCellDataFromFile(anyString(), anyInt());
        load("failed", "100|name|1\n", 1);
        PercentStatusDto status = service.getPercentStatus("failed");
        assertFalse(status.isAliveStatus());
        assertEquals(2, status.getPercent());
        assertEquals("INTERNAL_SERVER_ERROR", status.getMessage());
        assertNull(gateway.findBySessionId("failed").getEndTime());
    }

    @Test
    void blankInputTerminatesAfterFirstIncrement() {
        load("empty", " \n\n", 1);
        PercentStatusDto status = service.getPercentStatus("empty");
        assertFalse(status.isAliveStatus());
        assertEquals(1, status.getPercent());
        assertEquals("EMPTY_DATA", status.getMessage());
        verify(gateway, never()).saveZoneDataBatch(anyList());
    }

    @Test
    void nullPrincipalSetsFlagsWithoutAddingAnErrorMessage() {
        service.executeLoadCellData("auth", "cells.txt", new byte[]{1}, 1, 7, null);
        PercentStatusDto status = service.getPercentStatus("auth");
        assertFalse(status.isAliveStatus());
        assertEquals(0, status.getPercent());
        assertNull(status.getMessage());
        assertFalse(Files.exists(directory.resolve("input")));
    }

    @Test
    void completedLoadPollingRemovesMapEntryAndThenFallsBackToMetadata() {
        load("poll", "100|name|1\n", 1);
        assertTrue(progressMap().containsKey("poll"));
        assertEquals(4, service.getPercentStatus("poll").getPercent());
        assertFalse(progressMap().containsKey("poll"));
        assertEquals(4, service.getPercentStatus("poll").getPercent());
    }

    @Test
    void metadataFallbackDoesNotCheckEndTime() {
        CellSessionInfo session = new CellSessionInfo();
        session.setSessionId("metadata");
        session.setActionType(CellSessionInfoActionType.LOAD);
        gateway.save(session);
        assertNull(session.getEndTime());
        assertEquals(4, service.getPercentStatus("metadata").getPercent());
        session.setActionType(CellSessionInfoActionType.ROLLBACK);
        assertEquals(100, service.getPercentStatus("metadata").getPercent());
        assertEquals(0, service.getPercentStatus("unknown").getPercent());
    }

    @Test
    void inactiveProgressReturnsNeutralResponse() {
        progressMap().put("inactive", new ProgressInfo(2, 4, false, CellSessionInfoActionType.LOAD, false, "error"));
        PercentStatusDto status = service.getPercentStatus("inactive");
        assertTrue(status.isAliveStatus());
        assertEquals(0, status.getPercent());
        assertNull(status.getMessage());
    }

    @Test
    void loadCounterIsNotClampedAndOnlyExactlyFourIsRemoved() {
        progressMap().put("five", new ProgressInfo(5, 4, true, CellSessionInfoActionType.LOAD, true, null));
        assertEquals(5, service.getPercentStatus("five").getPercent());
        assertTrue(progressMap().containsKey("five"));
    }

    @Test
    void rollbackPercentageAndRemovalMatchScreenshot() {
        ProgressInfo progress = new ProgressInfo(2, 4, true, CellSessionInfoActionType.ROLLBACK, true, null);
        progressMap().put("rollback", progress);
        assertEquals(50, service.getPercentStatus("rollback").getPercent());
        assertTrue(progressMap().containsKey("rollback"));
        progress.executedRecords = 4;
        assertEquals(100, service.getPercentStatus("rollback").getPercent());
        assertFalse(progressMap().containsKey("rollback"));
    }

    @Test
    void rollbackZeroTotalKeepsOriginalArithmeticException() {
        progressMap().put("zero", new ProgressInfo(1, 0, true, CellSessionInfoActionType.ROLLBACK, true, null));
        assertThrows(ArithmeticException.class, () -> service.getPercentStatus("zero"));
    }

    @Test
    void updateCountMutatesSameProgressObject() {
        ProgressInfo progress = new ProgressInfo(0, 4, true, CellSessionInfoActionType.LOAD, true, null);
        progressMap().put("counter", progress);
        ReflectionTestUtils.invokeMethod(service, "updateCountPercentage", 1, "counter");
        assertSame(progress, progressMap().get("counter"));
        assertEquals(1, progress.executedRecords);
        ReflectionTestUtils.invokeMethod(service, "updateCountPercentage", 1, "missing");
        assertFalse(progressMap().containsKey("missing"));
    }

    @Test
    void sameSessionIsResetByEachFileRatherThanAggregated() {
        service.executeLoadCellData("shared", "first.txt", bytes("100|name|1\n"), 1, 7, "operator");
        ProgressInfo first = progressMap().get("shared");
        assertEquals(4, first.executedRecords);
        service.executeLoadCellData("shared", "second.txt", bytes("200|name|2\n"), 1, 7, "operator");
        assertNotSame(first, progressMap().get("shared"));
        assertEquals(4, progressMap().get("shared").executedRecords);
        assertEquals("second.txt_shared.txt", gateway.findBySessionId("shared").getImportFile());
    }

    @SuppressWarnings("unchecked")
    private Map<String, ProgressInfo> progressMap() {
        return (Map<String, ProgressInfo>) ReflectionTestUtils.getField(service, "sessionMap");
    }

    private byte[] bytes(String text) { return text.getBytes(StandardCharsets.UTF_8); }

    private void load(String sessionId, String text, int option) {
        service.executeLoadCellData(sessionId, "cells.txt", bytes(text), option, 7, "operator");
    }
}
