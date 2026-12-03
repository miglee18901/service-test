package org.example.controller;

import org.example.service.OfferTemplateVersionCharspecUseService;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;

@RestController
public class OfferTemplateVersionCharspecUseController {
    // These values were not visible in the screenshots; this is the local filename.
    private static final String FILE_EXPORT = "ObjectsUseCharspec";
    private static final String EXTENSION = ".xls";
    private final OfferTemplateVersionCharspecUseService offerTemplateVersionCharspecUseService;

    public OfferTemplateVersionCharspecUseController(OfferTemplateVersionCharspecUseService service) {
        this.offerTemplateVersionCharspecUseService = service;
    }

    @GetMapping("/{charSpecId}/export")
    public ResponseEntity<Resource> exportObjectCharspecUses(@PathVariable Long charSpecId,
            @RequestParam(value = "offerTemplateVersionId") Long offerTemplateVersionId) throws IOException {
        return excelAttachment(offerTemplateVersionCharspecUseService.exportObjectsUseCharacteristic(
                charSpecId, offerTemplateVersionId));
    }

    @GetMapping("/{charSpecId}/export-with-value")
    public ResponseEntity<Resource> exportObjectCharspecUsesWithValue(@PathVariable Long charSpecId,
            @RequestParam(value = "offerTemplateVersionId") Long offerTemplateVersionId) throws IOException {
        return excelAttachment(offerTemplateVersionCharspecUseService.exportObjectsUseCharacteristicWithValue(
                charSpecId, offerTemplateVersionId));
    }

    private ResponseEntity<Resource> excelAttachment(InputStream input) {
        String filename = FILE_EXPORT + EXTENSION;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
                .contentType(MediaType.parseMediaType("application/vnd.ms-excel"))
                .body(new InputStreamResource(input));
    }
}
