package org.example.service;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.example.constants.ReferTypeConstants;
import org.example.model.OfferTemplateVersionPolicyCharspecUse;
import org.example.model.PolicyCharspec;
import org.example.model.ReferTable;
import org.example.repository.OfferTemplateVersionPolicyCharspecProjectionRepository;
import org.example.repository.OfferTemplateVersionPolicyCharspecUseRepository;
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
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OfferTemplateVersionPolicyCharspecUseServiceTest {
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
    private OfferTemplateVersionActionService actionService;

    @Mock
    private OfferTemplateVersionPolicyCharspecUseRepository useRepository;

    @Mock
    private PolicyCharspecRepository policyRepository;

    @Mock
    private ReferTableRepository referTableRepository;

    @Mock
    private OfferTemplateVersionPolicyCharspecProjectionRepository projectionRepository;

    @InjectMocks
    private OfferTemplateVersionPolicyCharspecUseService service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("policyPaths")
    void exportOfferTemplateVersionPolicyCharspecUse_supportedObjectType_writesEveryPathToItsExcelColumn(
            String objectType, Projection[] paths) throws Exception {
        DomainAuthenticationFixture.authenticate(DOMAIN_ID);
        stubPolicy(objectType);
        when(actionService.getActionIds(VERSION_ID, DOMAIN_ID)).thenReturn(Collections.singletonList(ACTION_ID));
        stubPaths(paths);

        try (InputStream file = service.exportOfferTemplateVersionPolicyCharspecUse(USE_ID, VERSION_ID);
             HSSFWorkbook workbook = new HSSFWorkbook(file)) {
            Sheet sheet = workbook.getSheet("ListCharacteristic");
            assertEquals(4, sheet.getPhysicalNumberOfRows());
            Row row = sheet.getRow(3);
            assertEquals("Policy characteristic", row.getCell(0).getStringCellValue());
            assertEquals("policy_parameter", row.getCell(2).getStringCellValue());
            assertEquals("Policy description", row.getCell(3).getStringCellValue());
            assertEquals(paths[0].row[0] + "_" + paths[0].row[1], row.getCell(4).getStringCellValue());

            for (Projection path : paths) {
                int end = path.row.length;
                assertEquals(path.row[end - 2] + "_" + path.row[end - 1],
                        row.getCell(path.column).getStringCellValue());
                path.query.apply(verify(projectionRepository));
            }
        }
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

    @Test
    void exportOfferTemplateVersionPolicyCharspecUse_nonActionObjectWithNoVersionActions_writesOnlyMetadata()
            throws Exception {
        DomainAuthenticationFixture.authenticate(DOMAIN_ID);
        stubPolicy("NORMALIZER");
        when(actionService.getActionIds(VERSION_ID, DOMAIN_ID)).thenReturn(Collections.emptyList());
        Set<Long> emptyActionIds = Collections.emptySet();

        try (InputStream file = service.exportOfferTemplateVersionPolicyCharspecUse(USE_ID, VERSION_ID);
             HSSFWorkbook workbook = new HSSFWorkbook(file)) {
            Row row = workbook.getSheetAt(0).getRow(3);
            assertEquals("Policy characteristic", row.getCell(0).getStringCellValue());
            assertNull(row.getCell(4));
        }
        verify(projectionRepository).findTreeDataFromNormalizer(OBJECT_IDS, DOMAIN_ID, emptyActionIds);
        verify(projectionRepository).findTreeDataFromNormalizerInRatingFilter(OBJECT_IDS, DOMAIN_ID, emptyActionIds);
        verify(projectionRepository).findTreeDataFromNormalizerInActionDynamicFilter(OBJECT_IDS, DOMAIN_ID, emptyActionIds);
        verify(projectionRepository).findTreeDataFromNormalizerInActionPriorityFilter(OBJECT_IDS, DOMAIN_ID, emptyActionIds);
    }

    @Test
    void exportOfferTemplateVersionPolicyCharspecUse_normalizer_usesTheSameNormalizerColumnForAllPaths()
            throws Exception {
        DomainAuthenticationFixture.authenticate(DOMAIN_ID);
        stubPolicy("NORMALIZER");
        when(actionService.getActionIds(VERSION_ID, DOMAIN_ID)).thenReturn(Collections.singletonList(ACTION_ID));
        stubPaths(normalizerPaths());

        try (InputStream file = service.exportOfferTemplateVersionPolicyCharspecUse(USE_ID, VERSION_ID);
             HSSFWorkbook workbook = new HSSFWorkbook(file)) {
            Row row = workbook.getSheetAt(0).getRow(3);
            for (int column : new int[]{6, 9, 14, 16}) {
                assertEquals("50_Rate table", row.getCell(column).getStringCellValue());
            }
            for (int column : new int[]{7, 10, 15}) {
                assertNull(row.getCell(column));
            }
            assertEquals("70_Normalizer", row.getCell(17).getStringCellValue());
        }
    }

    @Test
    void exportOfferTemplateVersionPolicyCharspecUse_directActionWithNoVersionActions_stillWritesTheRequestedAction()
            throws Exception {
        DomainAuthenticationFixture.authenticate(DOMAIN_ID);
        stubPolicy("ACTION");
        when(actionService.getActionIds(VERSION_ID, DOMAIN_ID)).thenReturn(Collections.emptyList());
        when(projectionRepository.findTreeDataFromActionByIds(OBJECT_IDS, DOMAIN_ID))
                .thenReturn(Collections.singletonList(new Object[]{OBJECT_ID, "Direct action"}));

        try (InputStream file = service.exportOfferTemplateVersionPolicyCharspecUse(USE_ID, VERSION_ID);
             HSSFWorkbook workbook = new HSSFWorkbook(file)) {
            assertEquals("70_Direct action", workbook.getSheetAt(0).getRow(3).getCell(4).getStringCellValue());
        }
        verify(projectionRepository).findTreeDataFromActionByIds(OBJECT_IDS, DOMAIN_ID);
    }

    @Test
    void exportOfferTemplateVersionPolicyCharspecUse_policyMissingFromCurrentDomain_throwsNotFound() {
        DomainAuthenticationFixture.authenticate(2);
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.exportOfferTemplateVersionPolicyCharspecUse(USE_ID, VERSION_ID));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(useRepository).findByIdAndDomainId(USE_ID, 2);
        verifyNoInteractions(policyRepository, referTableRepository, projectionRepository);
    }

    @Test
    void exportOfferTemplateVersionPolicyCharspecUse_linkedPolicyCharspecMissing_throwsNotFound() {
        DomainAuthenticationFixture.authenticate(DOMAIN_ID);
        stubPolicyUse();

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.exportOfferTemplateVersionPolicyCharspecUse(USE_ID, VERSION_ID));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(policyRepository).findByIdAndDomainId(CHARSPEC_ID, DOMAIN_ID);
        verifyNoInteractions(referTableRepository, projectionRepository);
    }

    private void stubPolicy(String objectType) {
        stubPolicyUse();
        when(policyRepository.findByIdAndDomainId(CHARSPEC_ID, DOMAIN_ID))
                .thenReturn(new PolicyCharspec(CHARSPEC_ID, "Policy characteristic", OBJECT_TYPE));
        when(referTableRepository.findByReferTypeAndValue(ReferTypeConstants.ObjectType, OBJECT_TYPE))
                .thenReturn(new ReferTable(objectType));
    }

    private void stubPolicyUse() {
        when(useRepository.findByIdAndDomainId(USE_ID, DOMAIN_ID))
                .thenReturn(new OfferTemplateVersionPolicyCharspecUse(
                        USE_ID, CHARSPEC_ID, OBJECT_ID, "policy_parameter", "Policy description"));
    }

    private void stubPaths(Projection[] paths) {
        for (Projection path : paths) {
            when(path.query.apply(projectionRepository)).thenReturn(Collections.singletonList(path.row));
        }
    }

    private static Projection projection(int column,
                                         Function<OfferTemplateVersionPolicyCharspecProjectionRepository, List<Object[]>> query,
                                         Object... row) {
        return new Projection(column, query, row);
    }

    private static final class Projection {
        final int column;
        final Function<OfferTemplateVersionPolicyCharspecProjectionRepository, List<Object[]>> query;
        final Object[] row;

        Projection(int column, Function<OfferTemplateVersionPolicyCharspecProjectionRepository, List<Object[]>> query,
                   Object[] row) {
            this.column = column;
            this.query = query;
            this.row = row;
        }
    }
}
