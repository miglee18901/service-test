package org.example.repository;

import org.example.model.OfferVersionPolicyCharspecValueUse;

import java.util.Set;

public interface OfferVersionPolicyCharspecValueUseRepository {
    OfferVersionPolicyCharspecValueUse findByIdAndDomainId(Long id, Integer domainId);

    Set<Long> findAllObjectIdByOfferTemplateVersionPolicyCharspecUse(
            String apiParameterName, Long charspecId, Long offerVersionId, Integer domainId);
}
