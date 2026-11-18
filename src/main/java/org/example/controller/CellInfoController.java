package org.example.controller;

import lombok.SneakyThrows;
import org.example.service.CellInfoService;
import org.example.service.CellInfoServiceAsync;
import org.example.utils.OCSUtils;
import org.example.utils.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@RestController
public class CellInfoController {
    private final CellInfoService cellInfoService;
    private final CellInfoServiceAsync cellInfoServiceAsync;

    public CellInfoController(CellInfoService cellInfoService, CellInfoServiceAsync cellInfoServiceAsync) {
        this.cellInfoService = cellInfoService;
        this.cellInfoServiceAsync = cellInfoServiceAsync;
    }

    @PostMapping("/cell_info_imports")
    @SneakyThrows
    public ResponseEntity<?> importCellAndExecutes(@RequestParam("sessionId") String sessionId,
                                                  @RequestParam("files") MultipartFile[] multipartFiles,
                                                  @RequestParam("insertOption") Integer insertOption,
                                                  @RequestParam("numOfThread") Integer numOfThread) {
        String principal = SecurityUtils.getCurrentUserLogin().orElse(null);
        Integer domainId = OCSUtils.getDomain();
        if (numOfThread < 1) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Number of thread invalid!");
        }
        if (multipartFiles.length == 0) {
            return ResponseEntity.badRequest().body("At least one file is required");
        }

        int workerCount = Math.min(numOfThread, multipartFiles.length);
        List<List<byte[]>> contentGroups = new ArrayList<>();
        List<List<String>> nameGroups = new ArrayList<>();

        for (int i = 0; i < workerCount; i++) {
            contentGroups.add(new ArrayList<>());
            nameGroups.add(new ArrayList<>());
        }

        for (int i = 0; i < multipartFiles.length; i++) {
            int groupIndex = i % workerCount;
            contentGroups.get(groupIndex).add(multipartFiles[i].getBytes());
            nameGroups.get(groupIndex).add(multipartFiles[i].getOriginalFilename());
        }

        cellInfoService.startFileProgress(sessionId, multipartFiles.length);
        for (int i = 0; i < workerCount; i++) {
            cellInfoServiceAsync.executeLoadCellData(sessionId, nameGroups.get(i), contentGroups.get(i),
                    insertOption, principal, domainId);
        }

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/progress")
    public ResponseEntity<?> getSessionProgress(@RequestParam("sessionId") String sessionId) {
        return ResponseEntity.ok(cellInfoService.getPercentStatus(sessionId));
    }
}
