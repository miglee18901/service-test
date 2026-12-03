package org.example.client;

import org.example.dao.CharacteristicOfVersionDTO;
import org.example.repository.OfferTemplateVersionCharspecUseRepository;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Arrays;
import java.util.List;

/**
 * Explicit synthetic data for the repository methods visible in the screenshots.
 * Four native queries/projections are defined in the parent contract, but this bean never executes SQL.
 * The demo paths use the same column counts and ordering as the four SQL projections.
 */
@Component
public class MockOfferTemplateVersionCharspecUseRepository implements OfferTemplateVersionCharspecUseRepository {
    public CharacteristicOfVersionDTO chooseCharacteristic(Long charSpecId, Integer domainId, Long versionId) {
        String charspecValue = Long.valueOf(43L).equals(charSpecId) ? "MOCK charspec value" : null;
        return new CharacteristicOfVersionDTO(charSpecId, domainId, versionId, "MOCK characteristic " + charSpecId,
                "enabled", "characteristic_" + charSpecId, "MOCK version " + versionId, charspecValue);
    }

    @Override
    public List<Object[]> findTreeData(Long id, Integer domain) {
        // MOCK fixed demo paths: Action -> PC -> Block -> Rate Table -> Normalize.
        // Each pair is [numeric ID, display name]; IDs/names do not come from an OCS database.
        return Arrays.asList(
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
                path(2988, "Action 10_test_0402", 3947, "PC 123", 6389, "Block multi 1", 4995, "Rate Table test 11"));
    }

    @Override
    public List<Object[]> findActionDynamicFilterRateTableNormalizer(Long id, Integer domain) {
        // SELECT: Action, Rating Filter, Rate Table, Normalizer.
        return Arrays.asList(
                new Object[]{2043L, "PCRK.MK100.MIFT09", 701L, "MOCK Dynamic filter",
                        5210L, "MOCK Dynamic rate", 1870L, "Charspecis1"},
                new Object[]{2043L, "PCRK.MK100.MIFT09", 701L, "MOCK Dynamic filter",
                        5210L, "MOCK Dynamic rate", 1871L, "MOCK Dynamic normalizer 2"},
                new Object[]{2043L, "PCRK.MK100.MIFT09", 701L, "MOCK Dynamic filter",
                        5212L, "MOCK Dynamic rate 2", 1872L, "MOCK Dynamic normalizer 3"},
                new Object[]{3001L, "MOCK Action only Dynamic", 710L, "MOCK Dynamic filter without PC",
                        5211L, "MOCK Dynamic-only rate", 1870L, "Charspecis1"});
    }

    @Override
    public List<Object[]> findActionPriorityFilterRateTableNormalizer(Long id, Integer domain) {
        return Collections.singletonList(new Object[]{2043L, "PCRK.MK100.MIFT09", 701L, "MOCK Priority filter",
                5220L, "MOCK Priority rate", 1870L, "Charspecis1"});
    }

    @Override
    public List<Object[]> findActionPriceComponentBlockFilterRateTableNormalizer(Long id, Integer domain) {
        // SELECT: Action, PC, Block, Rating Filter, Rate Table, Normalizer.
        return Arrays.asList(
                new Object[]{2043L, "PCRK.MK100.MIFT09", 3964L, "price component nhieu block 6",
                        6389L, "Block multi 1", 703L, "MOCK Block filter",
                        5230L, "MOCK Block filter rate", 1870L, "Charspecis1"},
                new Object[]{3002L, "MOCK Action only Block Filter", 4102L, "MOCK PC for Block Filter",
                        6502L, "MOCK Block without direct rate", 713L, "MOCK Block Filter only",
                        5231L, "MOCK Rate linked by filter", 1870L, "Charspecis1"});
    }

    public List<Object[]> findPriceComponentBlockFilterRateTableNormalizer(Long id, Integer domain) {
        return rows("price-component-block-filter", id, domain);
    }

    public List<Object[]> findBlockFilterRateTableNormalizer(Long id, Integer domain) {
        return rows("block-filter", id, domain);
    }

    public List<Object[]> findRatingFilterRateTableNormalizer(Long id, Integer domain) {
        return rows("rating-filter", id, domain);
    }

    // MOCK row schema: [numeric ID, name]. The real SQL projection/column arrays are unknown.
    private List<Object[]> rows(String source, Long charSpecId, Integer domainId) {
        return Collections.singletonList(new Object[]{charSpecId, "MOCK " + source + " [domain=" + domainId + "]"});
    }

    private Object[] path(long actionId, String action, long pcId, String pc, long blockId, String block,
                          long rateId, String rate) {
        return new Object[]{actionId, action, pcId, pc,
                blockId, block, rateId, rate, 1870L, "Charspecis1"};
    }
}
