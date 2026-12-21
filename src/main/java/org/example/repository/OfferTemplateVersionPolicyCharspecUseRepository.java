package org.example.repository;

import org.example.model.OfferTemplateVersionPolicyCharspecUse;

public interface OfferTemplateVersionPolicyCharspecUseRepository {
    OfferTemplateVersionPolicyCharspecUse findByIdAndDomainId(Long id, Integer domainId);
}
