package org.example.controller;

import org.example.config.OfferVersionConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class OfferVersionController {
    @Autowired
    private OfferVersionConfiguration configuration;

    @GetMapping(value = "/offer-versions", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, List<Long>> getOfferVersions() {
        Map<String, List<Long>> response = new LinkedHashMap<>();
        response.put("activeOfferVersionIds", configuration.getActiveOfferVersionIds());
        response.put("testOfferVersionIds", configuration.getTestOfferVersionIds());
        return response;
    }
}
