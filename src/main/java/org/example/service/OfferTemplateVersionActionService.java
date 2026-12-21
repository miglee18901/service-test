package org.example.service;

import org.example.repository.OfferTemplateVersionCharspecUseRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class OfferTemplateVersionActionService {
    private final OfferTemplateVersionCharspecUseRepository repository;

    public OfferTemplateVersionActionService(OfferTemplateVersionCharspecUseRepository repository) {
        this.repository = repository;
    }

    public List<Long> getActionIds(Long offerTemplateVersionId, Integer domainId) {
        return repository.findActionIdsByOfferTemplateVersionIdAndDomainId(offerTemplateVersionId, domainId);
    }
}
