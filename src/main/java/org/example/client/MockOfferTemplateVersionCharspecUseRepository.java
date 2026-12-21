package org.example.client;

import org.example.dao.CharacteristicOfVersionDTO;
import org.example.repository.OfferTemplateVersionCharspecUseRepository;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Synthetic version membership and export projections for the local demo.
 */
@Component
public class MockOfferTemplateVersionCharspecUseRepository implements OfferTemplateVersionCharspecUseRepository {
    @Override
    public List<Long> findActionIdsByOfferTemplateVersionIdAndDomainId(Long versionId, Integer domainId) {
        if (!Integer.valueOf(1).equals(domainId)) {
            return Collections.emptyList();
        }
        if (Long.valueOf(99L).equals(versionId)) {
            return Arrays.asList(2043L, 2938L, 2951L, 2956L, 2957L, 2958L, 2969L, 2970L, 2971L, 2973L,
                    2988L, 3001L, 3002L);
        }
        if (Long.valueOf(100L).equals(versionId)) {
            return Arrays.asList(2043L, 3003L);
        }
        return Collections.emptyList();
    }

    @Override
    public CharacteristicOfVersionDTO chooseCharacteristic(Long charSpecId, Integer domainId, Long versionId) {
        String charspecValue = Long.valueOf(43L).equals(charSpecId) ? "MOCK charspec value" : null;
        return new CharacteristicOfVersionDTO(charSpecId, charSpecId, "MOCK characteristic " + charSpecId,
                "enabled", null, "characteristic_" + charSpecId, "MOCK version " + versionId, charspecValue);
    }

    @Override
    public List<Object[]> findTreeData(Long id, Integer domain, List<Long> actionIds) {
        // MOCK fixed demo paths: Action -> PC -> Block -> Rate Table -> Normalize.
        // Each pair is [numeric ID, display name]; IDs/names do not come from an OCS database.
        return filterByActionIds(actionIds, Arrays.asList(
                path(2043, "PCRK.MK100.MIFT09", 3964, "price component nhieu block 6", 6389, "Block multi 1", 4995, "Rate Table test 11"),
                path(2938, "action test", 3956, "Pc nhieu block", 6389, "Block multi 1", 4995, "Rate Table test 11"),
                path(2951, "action 1_clone", 3966, "price component nhieu block 6_clone", 6389, "Block multi 1", 4995, "Rate Table test 11"),
                path(2956, "Dev Action 9999", 3970, "Dev PC Prepaid SMS International_clone", 6458, "Block multi 1_clone", 4995, "Rate Table test 11"),
                path(2957, "Dev Action 0000", 3970, "Dev PC Prepaid SMS International_clone", 6458, "Block multi 1_clone", 4995, "Rate Table test 11"),
                path(2958, "action group block", 3964, "price component nhieu block 6", 6389, "Block multi 1", 4995, "Rate Table test 11"),
                path(2969, "test alias", 3979, "test alias pc111", 6475, "Dev Block 1", 5105, "Dev Rate Table"),
                path(2970, "action test group offer", 3949, "Price component test group 1", 6475, "Dev Block 1", 5105, "Dev Rate Table"),
                path(2971, "new action", 3948, "Price component test group", 6389, "Block multi 1", 4995, "Rate Table test 11"),
                path(2971, "new action", 3980, "new PC", 6475, "Dev Block 1", 5105, "Dev Rate Table"),
                path(2973, "action type multi", 3957, "price component nhieu block", 6389, "Block multi 1", 4995, "Rate Table test 11"),
                path(2988, "Action 10_test_0402", 3947, "PC 123", 6389, "Block multi 1", 4995, "Rate Table test 11")));
    }

    @Override
    public List<Object[]> findTreeDataFromRateTable(Long id, Integer domain, List<Long> actionIds) {
        return filterByActionIds(actionIds, Arrays.asList(
                new Object[]{2043L, "PCRK.MK100.MIFT09", 3964L, "price component nhieu block 6",
                        6389L, "Block multi 1", 4995L, "Rate Table test 11"},
                new Object[]{3003L, "MOCK Action with direct rates", 4103L, "MOCK PC",
                        6503L, "MOCK Block", 5240L, "MOCK Direct block rate"}));
    }

    @Override
    public List<Object[]> findActionDynamicFilterRateTableNormalizer(Long id, Integer domain, List<Long> actionIds) {
        // SELECT: Action, Rating Filter, Rate Table, Normalizer.
        return filterByActionIds(actionIds, Arrays.asList(
                new Object[]{2043L, "PCRK.MK100.MIFT09", 701L, "MOCK Dynamic filter",
                        5210L, "MOCK Dynamic rate", 1870L, "Charspecis1"},
                new Object[]{2043L, "PCRK.MK100.MIFT09", 701L, "MOCK Dynamic filter",
                        5210L, "MOCK Dynamic rate", 1871L, "MOCK Dynamic normalizer 2"},
                new Object[]{2043L, "PCRK.MK100.MIFT09", 701L, "MOCK Dynamic filter",
                        5212L, "MOCK Dynamic rate 2", 1872L, "MOCK Dynamic normalizer 3"},
                new Object[]{3001L, "MOCK Action only Dynamic", 710L, "MOCK Dynamic filter without PC",
                        5211L, "MOCK Dynamic-only rate", 1870L, "Charspecis1"}));
    }

    @Override
    public List<Object[]> findActionDynamicFilterRateTable(Long id, Integer domain, List<Long> actionIds) {
        return filterByActionIds(actionIds, Arrays.asList(
                new Object[]{2043L, "PCRK.MK100.MIFT09", 701L, "MOCK Dynamic filter", 5210L, "MOCK Dynamic rate"},
                new Object[]{3003L, "MOCK Action with direct rates", 714L, "MOCK Dynamic filter", 5241L, "MOCK Direct dynamic rate"}));
    }

    @Override
    public List<Object[]> findActionPriorityFilterRateTableNormalizer(Long id, Integer domain, List<Long> actionIds) {
        return filterByActionIds(actionIds, Collections.singletonList(new Object[]{2043L, "PCRK.MK100.MIFT09",
                701L, "MOCK Priority filter", 5220L, "MOCK Priority rate", 1870L, "Charspecis1"}));
    }

    @Override
    public List<Object[]> findActionPriorityFilterRateTable(Long id, Integer domain, List<Long> actionIds) {
        return filterByActionIds(actionIds, Arrays.asList(
                new Object[]{2043L, "PCRK.MK100.MIFT09", 701L, "MOCK Priority filter", 5220L, "MOCK Priority rate"},
                new Object[]{3003L, "MOCK Action with direct rates", 715L, "MOCK Priority filter", 5242L, "MOCK Direct priority rate"}));
    }

    @Override
    public List<Object[]> findActionPriceComponentBlockFilterRateTableNormalizer(Long id, Integer domain, List<Long> actionIds) {
        // SELECT: Action, PC, Block, Rating Filter, Rate Table, Normalizer.
        return filterByActionIds(actionIds, Arrays.asList(
                new Object[]{2043L, "PCRK.MK100.MIFT09", 3964L, "price component nhieu block 6",
                        6389L, "Block multi 1", 703L, "MOCK Block filter",
                        5230L, "MOCK Block filter rate", 1870L, "Charspecis1"},
                new Object[]{3002L, "MOCK Action only Block Filter", 4102L, "MOCK PC for Block Filter",
                        6502L, "MOCK Block without direct rate", 713L, "MOCK Block Filter only",
                        5231L, "MOCK Rate linked by filter", 1870L, "Charspecis1"}));
    }

    @Override
    public List<Object[]> findActionPriceComponentBlockFilterRateTable(Long id, Integer domain, List<Long> actionIds) {
        return filterByActionIds(actionIds, Arrays.asList(
                new Object[]{2043L, "PCRK.MK100.MIFT09", 3964L, "price component nhieu block 6",
                        6389L, "Block multi 1", 703L, "MOCK Block filter", 5230L, "MOCK Block filter rate"},
                new Object[]{3003L, "MOCK Action with direct rates", 4103L, "MOCK PC", 6503L, "MOCK Block",
                        716L, "MOCK Block filter", 5243L, "MOCK Direct block filter rate"}));
    }

    private List<Object[]> filterByActionIds(List<Long> actionIds, List<Object[]> rows) {
        return rows.stream().filter(row -> actionIds.contains(row[0])).collect(Collectors.toList());
    }

    private Object[] path(long actionId, String action, long pcId, String pc, long blockId, String block,
                          long rateId, String rate) {
        return new Object[]{actionId, action, pcId, pc,
                blockId, block, rateId, rate, 1870L, "Charspecis1"};
    }
}
