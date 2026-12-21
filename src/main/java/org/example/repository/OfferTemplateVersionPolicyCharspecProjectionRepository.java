package org.example.repository;

import java.util.List;
import java.util.Set;

public interface OfferTemplateVersionPolicyCharspecProjectionRepository {
    // Each row is a path of alternating numeric IDs and display names, starting with the action.
    List<Object[]> findTreeDataFromActionByIds(Set<Long> objectIds, Integer domainId);
    List<Object[]> findTreeDataFromActionByReserveInfoIds(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromPriceComponent(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromBlock(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromRatingFilter(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromRatingFilterInActionDynamicFilter(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromRatingFilterInActionPriorityFilter(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromRateTable(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromRateTableInRatingFilter(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromRateTableInActionDynamicFilter(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromRateTableInActionPriorityFilter(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromNormalizer(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromNormalizerInRatingFilter(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromNormalizerInActionDynamicFilter(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);
    List<Object[]> findTreeDataFromNormalizerInActionPriorityFilter(Set<Long> objectIds, Integer domainId, Set<Long> actionIds);

}
