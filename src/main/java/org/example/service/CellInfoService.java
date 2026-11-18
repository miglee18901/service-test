package org.example.service;

import org.example.client.MockCellImportGateway;
import org.example.client.MockCellImportGateway.CellSessionInfo;
import org.example.client.MockCellImportGateway.GeoNetZone;
import org.example.client.MockCellImportGateway.ZoneData;
import org.example.constants.TerminateMessage;
import org.example.dao.PercentStatusDto;
import org.example.dao.ProgressInfo;
import org.example.dao.ProgressInfo.CellSessionInfoActionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Visible methods transcribed from the supplied screenshots; unavailable OCS dependencies are mocked.
 */
@Service
public class CellInfoService {
    private static final Logger log = LoggerFactory.getLogger(CellInfoService.class);
    // The original numeric value was not shown. This is a local mock definition.
    public static final int GEO_NET_ZONE_OPTION = 2;
    private final Map<String, ProgressInfo> sessionMap = new ConcurrentHashMap<>();
    private final MockCellImportGateway cellSessionInfoRepository;
    private final MockCellImportGateway cellInfoJdbcTemplate;
    private final MockCellImportGateway geoHomeZoneService;
    private final MockCellImportGateway zoneDataService;
    private final String directoryInput;
    private final String directoryOutput;
    private final boolean localInfileActive;

    public CellInfoService(MockCellImportGateway gateway,
                           @Value("${app.cell-import.input-directory:target/cell-import/input/}") String directoryInput,
                           @Value("${app.cell-import.output-directory:target/cell-import/output/}") String directoryOutput,
                           @Value("${app.cell-import.local-infile-active:false}") boolean localInfileActive) {
        this.cellSessionInfoRepository = gateway;
        this.cellInfoJdbcTemplate = gateway;
        this.geoHomeZoneService = gateway;
        this.zoneDataService = gateway;
        this.directoryInput = withTrailingSeparator(directoryInput);
        this.directoryOutput = withTrailingSeparator(directoryOutput);
        this.localInfileActive = localInfileActive;
    }

    public void startFileProgress(String sessionId, int totalFiles) {
        if (totalFiles < 1) throw new IllegalArgumentException("At least one file is required");
        sessionMap.put(sessionId, new ProgressInfo(0, totalFiles, true, CellSessionInfoActionType.LOAD, true, null));
        log.info("Cell import started: sessionId={} completedFiles=0/{}", sessionId, totalFiles);
    }

    public void completeFile(String sessionId, String fileName) {
        ProgressInfo progress = sessionMap.get(sessionId);
        if (progress == null || progress.processType != CellSessionInfoActionType.LOAD) return;
        synchronized (progress) {
            progress.executedRecords++;
            log.info("Cell import file finished: sessionId={} file={} completedFiles={}/{}", sessionId, fileName, progress.executedRecords, progress.totalRecords);
            if (progress.executedRecords == progress.totalRecords) {
                log.info("Cell import finished: sessionId={} completedFiles={}/{}", sessionId, progress.executedRecords, progress.totalRecords);
            }
        }
    }

    @Transactional
    public void executeLoadCellData(String sessionId, String originalFileName, byte[] fileContent,
                                    Integer insertOption, Integer domainId, String principal) {
        if (principal == null || domainId == null) {
            log.warn("Cell import file skipped: sessionId={} file={} missing principal or domainId", sessionId, originalFileName);
            terminateSessionInfoStatus(sessionId, null);
            return;
        }
        try {
            Set<Long> zoneLst = getListZone(insertOption);
            int invalidRecord = 0;
            int recordNumber;

            Path path = Paths.get(Objects.requireNonNull(originalFileName));
            String multipartFileName = path.getFileName().toString();
            String fileNameInput = multipartFileName + "_" + sessionId + ".txt";
            Path inputDirectoryPath = Paths.get(directoryInput);
            Path fileInputPath = Paths.get(directoryInput + fileNameInput);
            if (!Files.exists(inputDirectoryPath)) {
                Files.createDirectories(inputDirectoryPath);
            }
            Files.createFile(fileInputPath);
            File targetFile = new File(directoryInput + fileNameInput);
            try (OutputStream os = new FileOutputStream(targetFile)) {
                os.write(fileContent);
            }

            recordNumber = countLinesOld(directoryInput + fileNameInput);

            Timestamp currentTimeStamp = Timestamp.valueOf(LocalDateTime.now());

            CellSessionInfo cellSessionInfo = new CellSessionInfo();
            cellSessionInfo.setSessionId(sessionId);
            cellSessionInfo.setUsername(principal);
            cellSessionInfo.setStartTime(currentTimeStamp);
            cellSessionInfo.setInvalidRecord(invalidRecord);
            cellSessionInfo.setTotalRecords(recordNumber);
            cellSessionInfo.setImportFile(fileNameInput);
            cellSessionInfo.setInsertOption(insertOption);
            cellSessionInfo.setActionType(CellSessionInfoActionType.LOAD);

            // Multiple files share the progress sessionId; update this file's saved entity.
            CellSessionInfo currentCellSessionInfo = cellSessionInfoRepository.save(cellSessionInfo);
            StringBuilder sb = new StringBuilder();
            Set<String> uniquePhoneNumbers = new HashSet<>();
            List<String> filteredData = new ArrayList<>();
            try (BufferedReader reader = new BufferedReader(new FileReader(directoryInput + fileNameInput))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    try {
                        if (StringUtils.isEmpty(line.trim())) {
                            continue;
                        }
                        String[] infos = line.trim().split("\\|");
                        String cell = infos[0].trim();
                        if (insertOption.equals(GEO_NET_ZONE_OPTION)) {
                            Long.parseLong(cell);
                        }
                        Long zoneId = Long.valueOf(infos[2].trim());
                        if (zoneLst.contains(zoneId)) {
                            if (!uniquePhoneNumbers.contains(cell)) {
                                uniquePhoneNumbers.add(cell);
                                filteredData.add(generateLineData(cell, zoneId, currentTimeStamp, domainId));
                            }
                        } else {
                            sb.append(line).append("\n");
                            invalidRecord++;
                        }
                    } catch (Exception ex) {
                        sb.append(line).append("\n");
                        invalidRecord++;
                    }
                }
            }
            // check empty data
            if (filteredData.size() == 0 && sb.length() == 0) {
                terminateSessionInfoStatus(sessionId, TerminateMessage.EMPTY_DATA);
                return;
            }
            // load data infile
            // Writing to file
            String fileNameInputTmp = multipartFileName + "_" + sessionId + "_tmp" + ".txt";
            String fileTmpPath = directoryInput + fileNameInputTmp;
            Path tmpInputFile = Paths.get(fileTmpPath);
            Files.createFile(tmpInputFile);
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileTmpPath))) {
                for (String data : filteredData) {
                    writer.write(data);
                    writer.newLine();
                }
            }
            // load data infile
            File f = new File(fileTmpPath);
            log.debug("LOAD DATA LOCAL IN FILE: exist={} canRead={} length={}", f.exists(), f.canRead(), f.length());
            boolean isLoadDataInFile = checkModeLocalInfileActive();
            log.debug("LOAD DATA LOCAL IN FILE MODE INSERT LOCAL INFILE: {}", isLoadDataInFile);
            if (isLoadDataInFile) {
                cellInfoJdbcTemplate.loadCellDataFromFile(fileTmpPath, insertOption);
            } else {
                // try (BufferedReader reader = Files.newBufferedReader(Path.of(fileTmpPath), StandardCharsets.UTF_8)) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(new ByteArrayInputStream(fileContent), StandardCharsets.UTF_8))) {
                    String line = "";
                    if (insertOption.equals(GEO_NET_ZONE_OPTION)) {
                        List<GeoNetZone> geoNetZones = new ArrayList<>();
                        while ((line = reader.readLine()) != null) {
                            String[] arrItems = line.split("\\|");
                            if (arrItems.length >= 3) {
                                log.debug("LOAD DATA LOCAL IN FILEline: {} ;Value: {}, Geo Id: {}", line, arrItems[0], arrItems[2]);
                                GeoNetZone geoNetZone = new GeoNetZone();
                                geoNetZone.setCellId(Long.parseLong(arrItems[0]));
                                geoNetZone.setCellId5G(arrItems[0]);
                                geoNetZone.setHomeZoneId(Long.parseLong(arrItems[2]));
                                geoNetZone.setDomainId(domainId);
                                geoNetZones.add(geoNetZone);
                            }
                        }
                        geoHomeZoneService.saveGeoNetZoneBatch(geoNetZones);
                    } else {
                        List<ZoneData> zoneDatas = new ArrayList<>();
                        while ((line = reader.readLine()) != null) {
                            String[] arrItems = line.split("\\|");
                            if (arrItems.length >= 3) {
                                log.debug("LOAD DATA LOCAL IN FILEline: {} ;Value: {}, Zone Id: {}", line, arrItems[0], arrItems[2]);
                                ZoneData zoneData = new ZoneData();
                                zoneData.setZoneDataValue(arrItems[0]);
                                zoneData.setZoneId(Long.parseLong(arrItems[2]));
                                zoneData.setDomainId(domainId);
                                zoneDatas.add(zoneData);
                            }
                        }
                        zoneDataService.saveZoneDataBatch(zoneDatas);
                    }
                } catch (Exception ex1) {
                    log.error(ex1.getMessage(), ex1);
                }
            }


            if (invalidRecord == 0) {
                log.info("----------------------------- Execute load cell successfully without exception !!! -----------------------------");
            } else {
                sb.append("The total count of failed executed record is: ").append(invalidRecord).append("\n");
                log.info("----------------------------- Begin write log to files !!! -----------------------------");
                String fileNameOutput = "session_id_" + sessionId + "_output.txt";
                Path outputDirectoryPath = Paths.get(directoryOutput);
                Path filePath = Paths.get(directoryOutput + fileNameOutput);
                if (!Files.exists(outputDirectoryPath)) {
                    Files.createDirectories(outputDirectoryPath);
                }
                Files.createFile(filePath);
                Files.write(Paths.get(directoryOutput + fileNameOutput), sb.toString().getBytes(StandardCharsets.UTF_8));
                currentCellSessionInfo.setInvalidRecord(invalidRecord);
                currentCellSessionInfo.setLogFile(fileNameOutput);
            }
            currentCellSessionInfo.setEndTime(Timestamp.valueOf(LocalDateTime.now()));
            cellSessionInfoRepository.save(currentCellSessionInfo);
            // Send request to productCatalog Server| 20260414 Hapt request off
            // productCatalogService.reloadListPolicy(insertOption);// 1- ReloadZone ; 2- ReloadGeoNetZone
        } catch (Exception ex) {
            log.error(ex.getMessage());
            terminateSessionInfoStatus(sessionId, TerminateMessage.INTERNAL_SERVER_ERROR);
        }
    }

    public PercentStatusDto getPercentStatus(String sessionId) {
        ProgressInfo progress = sessionMap.get(sessionId);
        if (progress == null) {
            return new PercentStatusDto(false, 0, null);
        }
        synchronized (progress) {
            if (!progress.active) return new PercentStatusDto(false, 0, progress.message);

            int percent = progress.totalRecords > 0
                    ? (int) Math.min(100L, Math.max(0L, (long) progress.executedRecords * 100 / progress.totalRecords)) : 0;
            boolean completed = progress.totalRecords > 0 && progress.executedRecords >= progress.totalRecords;
            if (completed) {
                progress.aliveStatus = false;
                if (sessionMap.remove(sessionId, progress)) {
                    log.info("Cell import session closed: sessionId={} completedFiles={}/{} aliveStatus={} message={}",
                            sessionId, progress.executedRecords, progress.totalRecords, progress.aliveStatus, progress.message);
                }
            }
            return new PercentStatusDto(progress.aliveStatus, percent, progress.message);
        }
    }

    // Supporting helpers below were not supplied in the screenshots.
    public void terminateSessionInfoStatus(String sessionId, TerminateMessage message) {
        ProgressInfo progress = sessionMap.get(sessionId);
        if (progress != null) {
            synchronized (progress) {
                progress.active = true;
                progress.aliveStatus = false;
                if (message != null) progress.message = message.name();
            }
        }
        log.warn("Cell import file terminated: sessionId={} reason={}", sessionId, message);
    }

    private Set<Long> getListZone(Integer insertOption) {
        return cellSessionInfoRepository.getListZone(insertOption);
    }

    private int countLinesOld(String filePath) throws IOException {
        try (Stream<String> lines = Files.lines(Paths.get(filePath), StandardCharsets.UTF_8)) {
            return Math.toIntExact(lines.count());
        }
    }

    private String generateLineData(String cell, Long zoneId, Timestamp timestamp, Integer domainId) {
        return cell + "|" + timestamp + "|" + zoneId + "|" + domainId;
    }

    private boolean checkModeLocalInfileActive() {
        return localInfileActive;
    }

    private static String withTrailingSeparator(String directory) {
        return directory.endsWith("/") || directory.endsWith("\\") ? directory : directory + File.separator;
    }
}
