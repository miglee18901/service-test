package org.example.service;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.example.constants.ReferTypeConstants;
import org.example.model.OfferVersionPolicyCharspecValueUse;
import org.example.model.PolicyCharspec;
import org.example.model.ReferTable;
import org.example.repository.OfferTemplateVersionPolicyCharspecUseRepository;
import org.example.repository.OfferVersionPolicyCharspecValueUseRepository;
import org.example.repository.PolicyCharspecRepository;
import org.example.repository.ReferTableRepository;
import org.example.utils.DomainAuthenticationFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OfferVersionPolicyCharspecUseServiceTest {
    private static final long USE_ID = 1L;
    private static final long CHARSPEC_ID = 1001L;
    private static final long VERSION_ID = 99L;
    private static final int DOMAIN_ID = 1;
    private static final int OBJECT_TYPE = 7;
    private static final long OBJECT_ID = 70L;
    private static final long ACTION_ID = 10L;
    private static final Set<Long> OBJECT_IDS = Collections.singleton(OBJECT_ID);
    private static final Set<Long> ACTION_IDS = Collections.singleton(ACTION_ID);

    @Mock
    private OfferVersionActionService actionService;

    @Mock
    private PolicyCharspecRepository policyRepository;

    @Mock
    private ReferTableRepository referTableRepository;

    @Mock
    private OfferTemplateVersionPolicyCharspecUseRepository offerTemplateVersionPolicyCharspecUseRepository;

    @Mock
    private OfferVersionPolicyCharspecValueUseRepository versionValueUseRepository;

    @InjectMocks
    private OfferVersionPolicyCharspecUseService service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("policyPaths")
    void exportOfferVersionPolicyCharspecUse_supportedObjectType_exportsValueAndPaths(
            String objectType, Projection[] paths) throws Exception {
        stubVersionPolicy(objectType, OBJECT_IDS);
        stubPaths(paths);

        try (InputStream file = service.exportOfferVersionPolicyCharspecUse(USE_ID, VERSION_ID);
             HSSFWorkbook workbook = new HSSFWorkbook(file)) {
            Sheet sheet = workbook.getSheet("ListCharacteristic");
            Row row = sheet.getRow(3);
            assertEquals("Charspec Value", sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals("Policy characteristic", row.getCell(0).getStringCellValue());
            assertEquals("policy_parameter", row.getCell(2).getStringCellValue());
            assertEquals("Policy description", row.getCell(3).getStringCellValue());
            assertEquals("Premium", row.getCell(4).getStringCellValue());
            assertEquals(paths[0].row[0] + "_" + paths[0].row[1], row.getCell(5).getStringCellValue());
            for (Projection path : paths) {
                int end = path.row.length;
                assertEquals(path.row[end - 2] + "_" + path.row[end - 1],
                        row.getCell(path.column + 1).getStringCellValue());
                path.query.apply(verify(offerTemplateVersionPolicyCharspecUseRepository));
            }
        }
    }

    @Test
    void exportOfferVersionPolicyCharspecUse_multipleObjectIds_exportsAllMatchingActions() throws Exception {
        Set<Long> objectIds = new HashSet<>(Arrays.asList(70L, 71L));
        stubVersionPolicy("ACTION", objectIds);
        when(offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromActionByIds(objectIds, DOMAIN_ID))
                .thenReturn(Arrays.asList(new Object[]{70L, "First"}, new Object[]{71L, "Second"}));

        try (InputStream file = service.exportOfferVersionPolicyCharspecUse(USE_ID, VERSION_ID);
             HSSFWorkbook workbook = new HSSFWorkbook(file)) {
            assertEquals("70_First", workbook.getSheetAt(0).getRow(3).getCell(5).getStringCellValue());
            assertEquals("71_Second", workbook.getSheetAt(0).getRow(4).getCell(5).getStringCellValue());
        }
    }

    @Test
    void exportOfferVersionPolicyCharspecUse_missingPolicyCharspec_throwsNotFound() {
        DomainAuthenticationFixture.authenticate(DOMAIN_ID);
        stubVersionPolicyUse();

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.exportOfferVersionPolicyCharspecUse(USE_ID, VERSION_ID));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(policyRepository).findByIdAndDomainId(CHARSPEC_ID, DOMAIN_ID);
        verifyNoInteractions(referTableRepository, offerTemplateVersionPolicyCharspecUseRepository);
    }

    @Test
    void exportOfferVersionPolicyCharspecUse_missingVersionPolicyUse_throwsNotFound() {
        DomainAuthenticationFixture.authenticate(DOMAIN_ID);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.exportOfferVersionPolicyCharspecUse(USE_ID, VERSION_ID));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verifyNoInteractions(policyRepository, referTableRepository, offerTemplateVersionPolicyCharspecUseRepository);
    }

    private void stubVersionPolicy(String objectType, Set<Long> objectIds) {
        DomainAuthenticationFixture.authenticate(DOMAIN_ID);
        stubVersionPolicyUse();
        when(actionService.getActionIds(VERSION_ID, DOMAIN_ID)).thenReturn(ACTION_IDS);
        when(policyRepository.findByIdAndDomainId(CHARSPEC_ID, DOMAIN_ID))
                .thenReturn(new PolicyCharspec(CHARSPEC_ID, "Policy characteristic", OBJECT_TYPE));
        when(referTableRepository.findByReferTypeAndValue(ReferTypeConstants.ObjectType, OBJECT_TYPE))
                .thenReturn(new ReferTable(objectType));
        when(versionValueUseRepository.findAllObjectIdByOfferTemplateVersionPolicyCharspecUse(
                "policy_parameter", CHARSPEC_ID, VERSION_ID, DOMAIN_ID)).thenReturn(objectIds);
    }

    private void stubVersionPolicyUse() {
        when(versionValueUseRepository.findByIdAndDomainId(USE_ID, DOMAIN_ID))
                .thenReturn(new OfferVersionPolicyCharspecValueUse(
                        USE_ID, CHARSPEC_ID, "policy_parameter", "Policy description", "Premium"));
    }

    private static Stream<Arguments> policyPaths() {
        return Stream.of(
                Arguments.of("ACTION", new Projection[]{
                        projection(4, repo -> repo.findTreeDataFromActionByIds(OBJECT_IDS, DOMAIN_ID),
                                OBJECT_ID, "Direct action")}),
                Arguments.of("RESERVE_INFO", new Projection[]{
                        projection(4, repo -> repo.findTreeDataFromActionByReserveInfoIds(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action")}),
                Arguments.of("PRICE_COMPONENT", new Projection[]{
                        projection(11, repo -> repo.findTreeDataFromPriceComponent(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action", OBJECT_ID, "Price component")}),
                Arguments.of("BLOCK", new Projection[]{
                        projection(12, repo -> repo.findTreeDataFromBlock(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action", 20L, "Price component", OBJECT_ID, "Block")}),
                Arguments.of("RATING_FILTER", new Projection[]{
                        projection(13, repo -> repo.findTreeDataFromRatingFilter(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action", 20L, "Price component", 30L, "Block", OBJECT_ID, "Rating filter"),
                        projection(5, repo -> repo.findTreeDataFromRatingFilterInActionDynamicFilter(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action", OBJECT_ID, "Rating filter"),
                        projection(8, repo -> repo.findTreeDataFromRatingFilterInActionPriorityFilter(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action", OBJECT_ID, "Rating filter")}),
                Arguments.of("RATE_TABLE", new Projection[]{
                        projection(16, repo -> repo.findTreeDataFromRateTable(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action", 20L, "Price component", 30L, "Block", OBJECT_ID, "Rate table"),
                        projection(14, repo -> repo.findTreeDataFromRateTableInRatingFilter(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action", 20L, "Price component", 30L, "Block", 40L, "Rating filter", OBJECT_ID, "Rate table"),
                        projection(6, repo -> repo.findTreeDataFromRateTableInActionDynamicFilter(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action", 40L, "Rating filter", OBJECT_ID, "Rate table"),
                        projection(9, repo -> repo.findTreeDataFromRateTableInActionPriorityFilter(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                                ACTION_ID, "Action", 40L, "Rating filter", OBJECT_ID, "Rate table")}),
                Arguments.of("NORMALIZER", normalizerPaths()));
    }

    private static Projection[] normalizerPaths() {
        return new Projection[]{
                projection(17, repo -> repo.findTreeDataFromNormalizer(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                        ACTION_ID, "Action", 20L, "Price component", 30L, "Block", 50L, "Rate table", OBJECT_ID, "Normalizer"),
                projection(17, repo -> repo.findTreeDataFromNormalizerInRatingFilter(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                        ACTION_ID, "Action", 20L, "Price component", 30L, "Block", 40L, "Rating filter",
                        50L, "Rate table", OBJECT_ID, "Normalizer"),
                projection(17, repo -> repo.findTreeDataFromNormalizerInActionDynamicFilter(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                        ACTION_ID, "Action", 40L, "Rating filter", 50L, "Rate table", OBJECT_ID, "Normalizer"),
                projection(17, repo -> repo.findTreeDataFromNormalizerInActionPriorityFilter(OBJECT_IDS, DOMAIN_ID, ACTION_IDS),
                        ACTION_ID, "Action", 40L, "Rating filter", 50L, "Rate table", OBJECT_ID, "Normalizer")
        };
    }

    private void stubPaths(Projection[] paths) {
        for (Projection path : paths) {
            when(path.query.apply(offerTemplateVersionPolicyCharspecUseRepository)).thenReturn(Collections.singletonList(path.row));
        }
    }

    private static Projection projection(int column,
                                         Function<OfferTemplateVersionPolicyCharspecUseRepository, List<Object[]>> query,
                                         Object... row) {
        return new Projection(column, query, row);
    }

    private static final class Projection {
        final int column;
        final Function<OfferTemplateVersionPolicyCharspecUseRepository, List<Object[]>> query;
        final Object[] row;

        Projection(int column, Function<OfferTemplateVersionPolicyCharspecUseRepository, List<Object[]>> query,
                   Object[] row) {
            this.column = column;
            this.query = query;
            this.row = row;
        }
    }
}
