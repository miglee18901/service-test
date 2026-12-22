package org.example.service;

import org.example.repository.OfferTemplateVersionCharspecUseRepository;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

@Service
public class OfferVersionActionService {
    private final OfferTemplateVersionCharspecUseRepository repository;

    public OfferVersionActionService(OfferTemplateVersionCharspecUseRepository repository) {
        this.repository = repository;
    }

    public Set<Long> getActionIds(Long offerVersionId, Integer domainId) {
        return new HashSet<>(repository.findActionIdsByOfferTemplateVersionIdAndDomainId(offerVersionId, domainId));
    }
}
