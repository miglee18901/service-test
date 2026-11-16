package org.example.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CellInfoServiceAsync {
    private final CellInfoService cellInfoService;

    public CellInfoServiceAsync(CellInfoService cellInfoService) {
        this.cellInfoService = cellInfoService;
    }

    @Async
    public void executeLoadCellData(String sessionId, List<String> fileNames, List<byte[]> fileContents,
                                    Integer insertOption, String principal, Integer domainId) {
        for (int i = 0; i < fileContents.size(); i++) {
            cellInfoService.executeLoadCellData(sessionId, fileNames.get(i), fileContents.get(i),
                    insertOption, domainId, principal);
        }
    }
}
