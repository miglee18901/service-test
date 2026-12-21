package org.example.repository;

import org.example.dao.CharacteristicOfVersionDTO;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Native queries based on the supplied screenshots, with the Block Filter rate join corrected.
 * Not a standalone Spring Data bean: the original managed entity/repository hierarchy is unavailable.
 * The local mock implements this contract without executing SQL. A real JPA repository can extend it.
 */
public interface OfferTemplateVersionCharspecUseRepository {
    // The local mock implements these lookups. A JPA implementation needs the original schema mappings.
    List<Long> findActionIdsByOfferTemplateVersionIdAndDomainId(Long offerTemplateVersionId, Integer domainId);

    CharacteristicOfVersionDTO chooseCharacteristic(Long charSpecId, Integer domainId, Long offerTemplateVersionId);

    List<Object[]> findTreeDataFromRateTable(Long charSpecId, Integer domainId, List<Long> actionIds);

    List<Object[]> findActionDynamicFilterRateTable(Long charSpecId, Integer domainId, List<Long> actionIds);

    List<Object[]> findActionPriorityFilterRateTable(Long charSpecId, Integer domainId, List<Long> actionIds);

    List<Object[]> findActionPriceComponentBlockFilterRateTable(Long charSpecId, Integer domainId, List<Long> actionIds);

    @Query(value = "SELECT " +
            "apcm.action_id, " +
            "a.action_name, " +
            "apcm.price_component_id, " +
            "pc.price_component_name, " +
            "pcbm.block_id, " +
            "b.block_name, " +
            "brtm.rate_table_id, " +
            "rt.rate_table_name, " +
            "rtc.normalizer_id, " +
            "nor.normalizer_name " +
            "FROM action_price_component_map apcm " +
            "JOIN action a " +
            "ON a.action_id = apcm.action_id " +
            "JOIN price_component_block_map pcbm " +
            "ON pcbm.price_component_id = apcm.price_component_id " +
            "JOIN price_component pc " +
            "ON pcbm.price_component_id = pc.price_component_id " +
            "JOIN block_rate_table_map brtm " +
            "ON brtm.block_id = pcbm.block_id " +
            "JOIN block b " +
            "ON brtm.block_id = b.block_id " +
            "JOIN rate_table_columns rtc " +
            "ON rtc.rate_table_id = brtm.rate_table_id " +
            "JOIN rate_table rt " +
            "ON rt.rate_table_id = brtm.rate_table_id " +
            "JOIN normalizer_charspec_map ncm " +
            "ON ncm.normalizer_id = rtc.normalizer_id " +
            "JOIN normalizer nor " +
            "ON nor.normalizer_id = rtc.normalizer_id " +
            "WHERE ncm.char_spec_id = :charSpecId and " +
            "ncm.domain_id = :domainId " +
            "AND apcm.action_id IN (:actionIds) " +
            "ORDER BY " +
            "apcm.action_id, " +
            "apcm.price_component_id, " +
            "pcbm.block_id, " +
            "brtm.rate_table_id, " +
            "rtc.normalizer_id",
            nativeQuery = true)
    List<Object[]> findTreeData(
            @Param("charSpecId") Long charSpecId,
            @Param("domainId") Integer domainId,
            @Param("actionIds") List<Long> actionIds);

    @Query(value = "SELECT DISTINCT " +
            "a.ACTION_ID, " +
            "a.ACTION_NAME, " +
            "rf.RATING_FILTER_ID, " +
            "rf.RATING_FILTER_NAME, " +
            "rt.RATE_TABLE_ID, " +
            "rt.RATE_TABLE_NAME, " +
            "rtc.NORMALIZER_ID, " +
            "nor.NORMALIZER_NAME " +
            "FROM action a " +
            "JOIN rating_filter rf " +
            "ON a.DYNAMIC_RESERVE_FILTER_ID = rf.RATING_FILTER_ID " +
            "JOIN rating_filter_rate_table_map rfrtm " +
            "ON rf.RATING_FILTER_ID = rfrtm.RATING_FILTER_ID " +
            "JOIN rate_table rt " +
            "ON rt.RATE_TABLE_ID = rfrtm.RATE_TABLE_ID " +
            "JOIN rate_table_columns rtc " +
            "ON rtc.RATE_TABLE_ID = rt.RATE_TABLE_ID " +
            "JOIN normalizer_charspec_map ncm " +
            "ON ncm.NORMALIZER_ID = rtc.NORMALIZER_ID " +
            "JOIN normalizer nor " +
            "ON nor.NORMALIZER_ID = rtc.NORMALIZER_ID " +
            "WHERE ncm.CHAR_SPEC_ID = :charspecId " +
            "AND ncm.DOMAIN_ID = :domainId " +
            "AND a.ACTION_ID IN (:actionIds) " +
            "ORDER BY " +
            "a.ACTION_ID, " +
            "rf.RATING_FILTER_ID, " +
            "rt.RATE_TABLE_ID, " +
            "rtc.NORMALIZER_ID",
            nativeQuery = true)
    List<Object[]> findActionDynamicFilterRateTableNormalizer(
            @Param("charspecId") Long charspecId,
            @Param("domainId") Integer domainId,
            @Param("actionIds") List<Long> actionIds);

    @Query(value = "SELECT DISTINCT " +
            "a.ACTION_ID, " +
            "a.ACTION_NAME, " +
            "rf.RATING_FILTER_ID, " +
            "rf.RATING_FILTER_NAME, " +
            "rt.RATE_TABLE_ID, " +
            "rt.RATE_TABLE_NAME, " +
            "rtc.NORMALIZER_ID, " +
            "nor.NORMALIZER_NAME " +
            "FROM action a " +
            "JOIN rating_filter rf " +
            "ON a.PRIORITY_FILTER_ID = rf.RATING_FILTER_ID " +
            "JOIN rating_filter_rate_table_map rfrtm " +
            "ON rf.RATING_FILTER_ID = rfrtm.RATING_FILTER_ID " +
            "JOIN rate_table rt " +
            "ON rt.RATE_TABLE_ID = rfrtm.RATE_TABLE_ID " +
            "JOIN rate_table_columns rtc " +
            "ON rtc.RATE_TABLE_ID = rt.RATE_TABLE_ID " +
            "JOIN normalizer_charspec_map ncm " +
            "ON ncm.NORMALIZER_ID = rtc.NORMALIZER_ID " +
            "JOIN normalizer nor " +
            "ON nor.NORMALIZER_ID = rtc.NORMALIZER_ID " +
            "WHERE ncm.CHAR_SPEC_ID = :charspecId " +
            "AND ncm.DOMAIN_ID = :domainId " +
            "AND a.ACTION_ID IN (:actionIds) " +
            "ORDER BY " +
            "a.ACTION_ID, " +
            "rf.RATING_FILTER_ID, " +
            "rt.RATE_TABLE_ID, " +
            "rtc.NORMALIZER_ID",
            nativeQuery = true)
    List<Object[]> findActionPriorityFilterRateTableNormalizer(
            @Param("charspecId") Long charspecId,
            @Param("domainId") Integer domainId,
            @Param("actionIds") List<Long> actionIds);

    @Query(value = "SELECT DISTINCT apcm.ACTION_ID, a.ACTION_NAME, apcm.PRICE_COMPONENT_ID, pc.PRICE_COMPONENT_NAME, pcbm.BLOCK_ID, " +
            "b.BLOCK_NAME, " +
            "rf.RATING_FILTER_ID, " +
            "rf.RATING_FILTER_NAME, " +
            "rt.RATE_TABLE_ID, " +
            "rt.RATE_TABLE_NAME, " +
            "nor.NORMALIZER_ID, " +
            "nor.NORMALIZER_NAME " +
            "FROM action_price_component_map apcm " +
            "JOIN action a " +
            "ON a.ACTION_ID = apcm.ACTION_ID " +
            "JOIN price_component_block_map pcbm " +
            "ON pcbm.PRICE_COMPONENT_ID = apcm.PRICE_COMPONENT_ID " +
            "JOIN price_component pc " +
            "ON pc.PRICE_COMPONENT_ID = pcbm.PRICE_COMPONENT_ID " +
            "JOIN block b " +
            "ON b.BLOCK_ID = pcbm.BLOCK_ID " +
            "JOIN rating_filter rf " +
            "ON rf.RATING_FILTER_ID = b.BLOCK_FILTER_ID " +
            "JOIN rating_filter_rate_table_map rfrtm " +
            "ON rfrtm.RATING_FILTER_ID = rf.RATING_FILTER_ID " +
            "JOIN rate_table rt " +
            "ON rt.RATE_TABLE_ID = rfrtm.RATE_TABLE_ID " +
            "JOIN rate_table_columns rtc " +
            "ON rtc.RATE_TABLE_ID = rt.RATE_TABLE_ID " +
            "JOIN normalizer_charspec_map ncm " +
            "ON ncm.NORMALIZER_ID = rtc.NORMALIZER_ID " +
            "JOIN normalizer nor " +
            "ON nor.NORMALIZER_ID = rtc.NORMALIZER_ID " +
            "WHERE ncm.CHAR_SPEC_ID = :charspecId " +
            "AND ncm.DOMAIN_ID = :domainId " +
            "AND apcm.ACTION_ID IN (:actionIds) " +
            "ORDER BY " +
            "apcm.ACTION_ID, " +
            "apcm.PRICE_COMPONENT_ID, " +
            "pcbm.BLOCK_ID, " +
            "rf.RATING_FILTER_ID, " +
            "rt.RATE_TABLE_ID, " +
            "nor.NORMALIZER_ID", nativeQuery = true)
    List<Object[]> findActionPriceComponentBlockFilterRateTableNormalizer(
            @Param("charspecId") Long charspecId,
            @Param("domainId") Integer domainId,
            @Param("actionIds") List<Long> actionIds);
}
