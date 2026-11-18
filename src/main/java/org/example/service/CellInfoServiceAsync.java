package org.example.service;

import org.example.constants.TerminateMessage;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

@Service
public class CellInfoServiceAsync {
    private static final Logger log = LoggerFactory.getLogger(CellInfoServiceAsync.class);
    private final CellInfoService cellInfoService;

    public CellInfoServiceAsync(CellInfoService cellInfoService) {
        this.cellInfoService = cellInfoService;
    }

    @Async
    public void executeLoadCellData(String sessionId, List<String> fileNames, List<byte[]> fileContents,
                                    Integer insertOption, String principal, Integer domainId) {
        for (int i = 0; i < fileContents.size(); i++) {
            try {
                cellInfoService.executeLoadCellData(sessionId, fileNames.get(i), fileContents.get(i), insertOption, domainId, principal);
            } catch (Exception ex) {
                log.error("Cell import file failed: sessionId={} file={}", sessionId, fileNames.get(i), ex);
                cellInfoService.terminateSessionInfoStatus(sessionId, TerminateMessage.INTERNAL_SERVER_ERROR);
            } finally {
                cellInfoService.completeFile(sessionId, fileNames.get(i));
            }
        }
    }
}
