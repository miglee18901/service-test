package org.example.repository;

import org.example.model.Action;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ActionRepository {
    @Query("SELECT obj.id FROM Action obj WHERE obj.hasMultiValueCharspec = true")
    List<Long> findIdsHasMultiValueCharspec();

    List<Action> findAllByDomainId(Integer domainId);
}
