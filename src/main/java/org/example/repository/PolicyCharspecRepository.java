package org.example.repository;

import org.example.model.PolicyCharspec;

public interface PolicyCharspecRepository {
    PolicyCharspec findByIdAndDomainId(Long id, Integer domainId);
}
