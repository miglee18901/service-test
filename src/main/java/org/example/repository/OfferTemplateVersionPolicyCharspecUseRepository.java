package org.example.repository;

import org.example.model.OfferTemplateVersionPolicyCharspecUse;

public interface OfferTemplateVersionPolicyCharspecUseRepository
        extends OfferTemplateVersionPolicyCharspecProjectionRepository {
    OfferTemplateVersionPolicyCharspecUse findByIdAndDomainId(Long id, Integer domainId);
}
