package org.example.client;

import lombok.Data;
import org.example.dao.ProgressInfo.CellSessionInfoActionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** Explicit in-memory substitutes for the unavailable OCS repositories and database loaders. */
@Component
public class MockCellImportGateway {
    private static final Logger log = LoggerFactory.getLogger(MockCellImportGateway.class);
    private final Map<String, CellSessionInfo> sessions = new ConcurrentHashMap<>();
    private final Set<Long> zones;

    public MockCellImportGateway(@Value("${app.cell-import.mock-zone-ids:1,2,3}") String zoneIds) {
        zones = Arrays.stream(zoneIds.split(",")).map(String::trim).filter(value -> !value.isEmpty())
                .map(Long::valueOf).collect(Collectors.toSet());
    }

    public Set<Long> getListZone(Integer insertOption) {
        return new HashSet<>(zones);
    }

    public CellSessionInfo save(CellSessionInfo session) {
        sessions.put(session.getSessionId(), session);
        return session;
    }

    public CellSessionInfo findBySessionId(String sessionId) {
        return sessions.get(sessionId);
    }

    public void removeSession(String sessionId) {
        sessions.remove(sessionId);
    }

    public void loadCellDataFromFile(String filePath, Integer insertOption) throws IOException {
        // Consume the file to exercise the file-loader branch, without executing SQL.
        long count = 0;
        try (BufferedReader reader = Files.newBufferedReader(Paths.get(filePath), StandardCharsets.UTF_8)) {
            while (reader.readLine() != null) {
                count++;
            }
        }
        log.info("MOCK LOAD DATA: option={}, rows={}", insertOption, count);
    }

    public void saveGeoNetZoneBatch(List<GeoNetZone> rows) {
        log.info("MOCK saveGeoNetZoneBatch: rows={}", rows.size());
    }

    public void saveZoneDataBatch(List<ZoneData> rows) {
        log.info("MOCK saveZoneDataBatch: rows={}", rows.size());
    }

    @Data
    public static class CellSessionInfo {
        private String sessionId;
        private String username;
        private Timestamp startTime;
        private Timestamp endTime;
        private int invalidRecord;
        private int totalRecords;
        private String importFile;
        private Integer insertOption;
        private CellSessionInfoActionType actionType;
        private String logFile;
    }

    @Data
    public static class GeoNetZone {
        private Long cellId;
        private String cellId5G;
        private Long homeZoneId;
        private Integer domainId;
    }

    @Data
    public static class ZoneData {
        private String zoneDataValue;
        private Long zoneId;
        private Integer domainId;
    }
}
