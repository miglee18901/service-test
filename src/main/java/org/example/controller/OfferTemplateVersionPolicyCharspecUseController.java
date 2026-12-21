package org.example.controller;

import org.example.service.OfferTemplateVersionPolicyCharspecUseService;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequestMapping("/offer-template-version-policy-charspec-use")
public class OfferTemplateVersionPolicyCharspecUseController {
    private final OfferTemplateVersionPolicyCharspecUseService policyCharspecUseService;

    public OfferTemplateVersionPolicyCharspecUseController(OfferTemplateVersionPolicyCharspecUseService service) {
        this.policyCharspecUseService = service;
    }

    @GetMapping("/{policyCharspecUseId}/export")
    public ResponseEntity<Resource> exportOfferTemplateVersionPolicyCharspecUse(
            @PathVariable Long policyCharspecUseId,
            @RequestParam(value = "offerTemplateVersionId") Long offerTemplateVersionId) throws IOException {
        String filename = "offerTemplateVersionPolicyCharspecUse.xls";
        InputStreamResource file = new InputStreamResource(policyCharspecUseService
                .exportOfferTemplateVersionPolicyCharspecUse(policyCharspecUseId, offerTemplateVersionId));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
                .contentType(MediaType.parseMediaType("application/vnd.ms-excel"))
                .body(file);
    }
}
