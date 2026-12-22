package org.example.client;

import org.example.constants.ReferTypeConstants;
import org.example.model.OfferTemplateVersionPolicyCharspecUse;
import org.example.model.OfferVersionPolicyCharspecValueUse;
import org.example.model.PolicyCharspec;
import org.example.model.ReferTable;
import org.example.repository.OfferTemplateVersionPolicyCharspecUseRepository;
import org.example.repository.OfferVersionPolicyCharspecValueUseRepository;
import org.example.repository.PolicyCharspecRepository;
import org.example.repository.ReferTableRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Local demo data for the policy export. Each object can be downloaded with offer version 99. */
@Configuration(proxyBeanMethods = false)
public class MockOfferTemplateVersionPolicyCharspecUseRepository
        implements OfferTemplateVersionPolicyCharspecUseRepository {
    private static final Long ACTION_ID = 2043L;
    private static final Long RESERVE_INFO_ID = 9001L;
    private static final Long COMPONENT_ID = 3964L;
    private static final Long BLOCK_ID = 6389L;
    private static final Long FILTER_ID = 703L;
    private static final Long RATE_ID = 4995L;
    private static final Long NORMALIZER_ID = 1870L;

    private static final Object[] NORMAL_PATH = {
            ACTION_ID, "Policy action", COMPONENT_ID, "Policy price component", BLOCK_ID, "Policy block",
            RATE_ID, "Policy rate table", NORMALIZER_ID, "Policy normalizer"
    };
    private static final Object[] BLOCK_FILTER_PATH = {
            ACTION_ID, "Policy action", COMPONENT_ID, "Policy price component", BLOCK_ID, "Policy block",
            FILTER_ID, "Policy rating filter", RATE_ID, "Policy rate table", NORMALIZER_ID, "Policy normalizer"
    };
    private static final Object[] ACTION_FILTER_PATH = {
            ACTION_ID, "Policy action", FILTER_ID, "Policy rating filter",
            RATE_ID, "Policy rate table", NORMALIZER_ID, "Policy normalizer"
    };

    private enum DemoObjectType {
        ACTION(ACTION_ID), RESERVE_INFO(RESERVE_INFO_ID), PRICE_COMPONENT(COMPONENT_ID), BLOCK(BLOCK_ID),
        RATING_FILTER(FILTER_ID), RATE_TABLE(RATE_ID), NORMALIZER(NORMALIZER_ID);

        private final Long objectId;

        DemoObjectType(Long objectId) {
            this.objectId = objectId;
        }

        static DemoObjectType fromCode(long code) {
            DemoObjectType[] objectTypes = values();
            return code >= 1 && code <= objectTypes.length ? objectTypes[(int) code - 1] : null;
        }
    }

    @Override
    public OfferTemplateVersionPolicyCharspecUse findByIdAndDomainId(Long id, Integer domainId) {
        if (!Integer.valueOf(1).equals(domainId)) {
            return null;
        }
        DemoObjectType objectType = DemoObjectType.fromCode(id);
        if (objectType == null) {
            return null;
        }
        return new OfferTemplateVersionPolicyCharspecUse(
                id, 1000L + id, objectType.objectId, "policy_" + id, objectType.name());
    }

    @Bean
    public OfferVersionPolicyCharspecValueUseRepository offerVersionPolicyCharspecValueUseRepository() {
        return new OfferVersionPolicyCharspecValueUseRepository() {
            @Override
            public OfferVersionPolicyCharspecValueUse findByIdAndDomainId(Long id, Integer domainId) {
                OfferTemplateVersionPolicyCharspecUse use =
                        MockOfferTemplateVersionPolicyCharspecUseRepository.this.findByIdAndDomainId(id, domainId);
                return use == null ? null : new OfferVersionPolicyCharspecValueUse(
                        use.getId(), use.getCharspecId(), use.getApiParameterName(), use.getDescription(), "MOCK policy value");
            }

            @Override
            public Set<Long> findAllObjectIdByOfferTemplateVersionPolicyCharspecUse(
                    String apiParameterName, Long charspecId, Long offerVersionId, Integer domainId) {
                OfferTemplateVersionPolicyCharspecUse use =
                        MockOfferTemplateVersionPolicyCharspecUseRepository.this.findByIdAndDomainId(charspecId - 1000L, domainId);
                if (use == null || !use.getApiParameterName().equals(apiParameterName) || !Long.valueOf(99L).equals(offerVersionId)) {
                    return Collections.emptySet();
                }
                return Collections.singleton(use.getObjectId());
            }
        };
    }

    @Bean
    public PolicyCharspecRepository policyCharspecRepository() {
        return (id, domainId) -> {
            if (!Integer.valueOf(1).equals(domainId)) {
                return null;
            }
            long useId = id - 1000L;
            DemoObjectType objectType = DemoObjectType.fromCode(useId);
            return objectType == null ? null : new PolicyCharspec(id, "MOCK policy characteristic " + useId, (int) useId);
        };
    }

    @Bean
    public ReferTableRepository referTableRepository() {
        return (referType, value) -> {
            if (!ReferTypeConstants.ObjectType.equals(referType)) {
                return null;
            }
            DemoObjectType objectType = DemoObjectType.fromCode(value);
            return objectType == null ? null : new ReferTable(objectType.name());
        };
    }

    @Override
    public List<Object[]> findTreeDataFromActionByIds(Set<Long> objectIds, Integer domainId) {
        return project(NORMAL_PATH, 1, objectIds, domainId, objectIds);
    }

    @Override
    public List<Object[]> findTreeDataFromActionByReserveInfoIds(Set<Long> objectIds, Integer domainId,
                                                               Set<Long> actionIds) {
        if (!objectIds.contains(RESERVE_INFO_ID)) {
            return Collections.emptyList();
        }
        return project(NORMAL_PATH, 1, Collections.singleton(ACTION_ID), domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromPriceComponent(Set<Long> objectIds, Integer domainId,
                                                       Set<Long> actionIds) {
        return project(NORMAL_PATH, 2, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromBlock(Set<Long> objectIds, Integer domainId,
                                              Set<Long> actionIds) {
        return project(NORMAL_PATH, 3, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromRatingFilter(Set<Long> objectIds, Integer domainId,
                                                     Set<Long> actionIds) {
        return project(BLOCK_FILTER_PATH, 4, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromRatingFilterInActionDynamicFilter(Set<Long> objectIds, Integer domainId,
                                                                          Set<Long> actionIds) {
        return project(ACTION_FILTER_PATH, 2, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromRatingFilterInActionPriorityFilter(Set<Long> objectIds, Integer domainId,
                                                                           Set<Long> actionIds) {
        return project(ACTION_FILTER_PATH, 2, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromRateTable(Set<Long> objectIds, Integer domainId,
                                                  Set<Long> actionIds) {
        return project(NORMAL_PATH, 4, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromRateTableInRatingFilter(Set<Long> objectIds, Integer domainId,
                                                                Set<Long> actionIds) {
        return project(BLOCK_FILTER_PATH, 5, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromRateTableInActionDynamicFilter(Set<Long> objectIds, Integer domainId,
                                                                       Set<Long> actionIds) {
        return project(ACTION_FILTER_PATH, 3, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromRateTableInActionPriorityFilter(Set<Long> objectIds, Integer domainId,
                                                                        Set<Long> actionIds) {
        return project(ACTION_FILTER_PATH, 3, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromNormalizer(Set<Long> objectIds, Integer domainId,
                                                   Set<Long> actionIds) {
        return project(NORMAL_PATH, 5, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromNormalizerInRatingFilter(Set<Long> objectIds, Integer domainId,
                                                                 Set<Long> actionIds) {
        return project(BLOCK_FILTER_PATH, 6, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromNormalizerInActionDynamicFilter(Set<Long> objectIds, Integer domainId,
                                                                        Set<Long> actionIds) {
        return project(ACTION_FILTER_PATH, 4, objectIds, domainId, actionIds);
    }

    @Override
    public List<Object[]> findTreeDataFromNormalizerInActionPriorityFilter(Set<Long> objectIds, Integer domainId,
                                                                         Set<Long> actionIds) {
        return project(ACTION_FILTER_PATH, 4, objectIds, domainId, actionIds);
    }

    private List<Object[]> project(Object[] path, int levels, Set<Long> objectIds,
                                   Integer domainId, Set<Long> actionIds) {
        int width = levels * 2;
        if (!Integer.valueOf(1).equals(domainId) || !actionIds.contains(path[0]) || !objectIds.contains(path[width - 2])) {
            return Collections.emptyList();
        }
        return Collections.singletonList(Arrays.copyOf(path, width));
    }
}
