package org.example.controller;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.example.client.MockOfferTemplateVersionCharspecUseRepository;
import org.example.dao.CharacteristicOfVersionDTO;
import org.example.service.OfferTemplateVersionCharspecUseService;
import org.junit.jupiter.api.BeforeEach;
import org.example.utils.DomainAuthenticationFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.example.utils.ExcelTestAssertions.assertNoOverlappingMerges;
import static org.example.utils.ExcelTestAssertions.mergedRanges;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class OfferTemplateVersionCharspecUseControllerTest {
    private MockOfferTemplateVersionCharspecUseRepository repository;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        DomainAuthenticationFixture.authenticate(1);
        repository = spy(new MockOfferTemplateVersionCharspecUseRepository());
        OfferTemplateVersionCharspecUseService service = new OfferTemplateVersionCharspecUseService(repository);
        mvc = MockMvcBuilders.standaloneSetup(controllerWithService(service)).build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void exportObjectCharspecUses_actionWithThreeBranches_exportsHierarchyWithoutStandalonePcBlockQueries() throws Exception {
        MvcResult response = mvc.perform(get("/42/export").param("offerTemplateVersionId", "99"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.ms-excel"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=ObjectsUseCharspec.xls"))
                .andReturn();
        try (HSSFWorkbook workbook = new HSSFWorkbook(new ByteArrayInputStream(response.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("ListCharacteristic", sheet.getSheetName());
            assertEquals("List Characteristic ", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("MOCK characteristic 42", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals("enabled", sheet.getRow(3).getCell(1).getStringCellValue());
            assertEquals("characteristic_42", sheet.getRow(3).getCell(2).getStringCellValue());
            assertEquals("MOCK version 99", sheet.getRow(3).getCell(3).getStringCellValue());
            assertEquals("Action", sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals(19, sheet.getPhysicalNumberOfRows());
            Row first = sheet.getRow(3);
            assertEquals("2043_PCRK.MK100.MIFT09", first.getCell(4).getStringCellValue());
            assertEquals("701_MOCK Dynamic filter", first.getCell(5).getStringCellValue());
            assertEquals("5210_MOCK Dynamic rate", first.getCell(6).getStringCellValue());
            assertEquals("1870_Charspecis1", first.getCell(7).getStringCellValue());
            assertEquals("701_MOCK Priority filter", first.getCell(8).getStringCellValue());
            assertEquals("5220_MOCK Priority rate", first.getCell(9).getStringCellValue());
            assertEquals("1870_Charspecis1", first.getCell(10).getStringCellValue());
            assertEquals("3964_price component nhieu block 6", first.getCell(11).getStringCellValue());
            assertEquals("6389_Block multi 1", first.getCell(12).getStringCellValue());
            assertEquals("703_MOCK Block filter", first.getCell(13).getStringCellValue());
            assertEquals("5230_MOCK Block filter rate", first.getCell(14).getStringCellValue());
            assertEquals("1870_Charspecis1", first.getCell(15).getStringCellValue());
            assertEquals("4995_Rate Table test 11", first.getCell(16).getStringCellValue());
            assertEquals("1870_Charspecis1", first.getCell(17).getStringCellValue());
            assertEquals("1871_MOCK Dynamic normalizer 2", sheet.getRow(4).getCell(7).getStringCellValue());
            assertEquals("5212_MOCK Dynamic rate 2", sheet.getRow(5).getCell(6).getStringCellValue());
            assertEquals("2938_action test", sheet.getRow(6).getCell(4).getStringCellValue());
            assertEquals("2971_new action", sheet.getRow(13).getCell(4).getStringCellValue());
            assertEquals("3948_Price component test group", sheet.getRow(13).getCell(11).getStringCellValue());
            assertEquals("3980_new PC", sheet.getRow(14).getCell(11).getStringCellValue());
            assertEquals("3001_MOCK Action only Dynamic", sheet.getRow(17).getCell(4).getStringCellValue());
            assertNull(sheet.getRow(17).getCell(11));
            assertEquals("3002_MOCK Action only Block Filter", sheet.getRow(18).getCell(4).getStringCellValue());
            assertEquals("5231_MOCK Rate linked by filter", sheet.getRow(18).getCell(14).getStringCellValue());
            assertNull(sheet.getRow(18).getCell(16));
            List<String> merged = mergedRanges(sheet)
                    .map(region -> region.formatAsString()).collect(Collectors.toList());
            assertTrue(merged.containsAll(Arrays.asList("A4:A19", "B4:B19", "C4:C19", "D4:D19",
                    "E4:E6", "F4:F6", "G4:G5", "E14:E15")));
            assertNoOverlappingMerges(sheet);
        }
        String samplePath = System.getProperty("export.sample.path");
        if (samplePath != null) {
            java.nio.file.Files.write(java.nio.file.Paths.get(samplePath), response.getResponse().getContentAsByteArray());
        }
        org.mockito.InOrder order = inOrder(repository);
        List<Long> actionIds = Arrays.asList(2043L, 2938L, 2951L, 2956L, 2957L, 2958L, 2969L, 2970L, 2971L,
                2973L, 2988L, 3001L, 3002L);
        order.verify(repository).findActionIdsByOfferTemplateVersionIdAndDomainId(99L, 1);
        order.verify(repository).chooseCharacteristic(42L, 1, 99L);
        order.verify(repository).findTreeData(42L, 1, actionIds);
        order.verify(repository).findTreeDataFromRateTable(42L, 1, actionIds);
        order.verify(repository).findActionDynamicFilterRateTableNormalizer(42L, 1, actionIds);
        order.verify(repository).findActionDynamicFilterRateTable(42L, 1, actionIds);
        order.verify(repository).findActionPriorityFilterRateTableNormalizer(42L, 1, actionIds);
        order.verify(repository).findActionPriorityFilterRateTable(42L, 1, actionIds);
        order.verify(repository).findActionPriceComponentBlockFilterRateTableNormalizer(42L, 1, actionIds);
        order.verify(repository).findActionPriceComponentBlockFilterRateTable(42L, 1, actionIds);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void exportObjectCharspecUsesWithValue_characteristicWithValue_addsValueColumnAndShiftsTreeBranches() throws Exception {
        MvcResult response = mvc.perform(get("/43/export-with-value").param("offerTemplateVersionId", "99"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.ms-excel"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=ObjectsUseCharspec.xls"))
                .andReturn();
        byte[] file = response.getResponse().getContentAsByteArray();
        try (HSSFWorkbook workbook = new HSSFWorkbook(new ByteArrayInputStream(file))) {
            Sheet sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(1);
            assertEquals("Description", header.getCell(3).getStringCellValue());
            assertEquals("Charspec Value", header.getCell(4).getStringCellValue());
            assertEquals("Action", header.getCell(5).getStringCellValue());
            assertEquals("Normalizer", sheet.getRow(2).getCell(18).getStringCellValue());
            assertEquals(25 * 256, sheet.getColumnWidth(4));
            assertEquals(30 * 256, sheet.getColumnWidth(5));
            Row first = sheet.getRow(3);
            assertEquals("MOCK version 99", first.getCell(3).getStringCellValue());
            assertEquals("MOCK charspec value", first.getCell(4).getStringCellValue());
            assertEquals("2043_PCRK.MK100.MIFT09", first.getCell(5).getStringCellValue());
            assertEquals("701_MOCK Dynamic filter", first.getCell(6).getStringCellValue());
            assertEquals("701_MOCK Priority filter", first.getCell(9).getStringCellValue());
            assertEquals("3964_price component nhieu block 6", first.getCell(12).getStringCellValue());
            assertEquals("6389_Block multi 1", first.getCell(13).getStringCellValue());
            assertEquals("703_MOCK Block filter", first.getCell(14).getStringCellValue());
            assertEquals("4995_Rate Table test 11", first.getCell(17).getStringCellValue());
            assertEquals("1870_Charspecis1", first.getCell(18).getStringCellValue());
            List<String> merged = mergedRanges(sheet)
                    .map(region -> region.formatAsString()).collect(Collectors.toList());
            assertTrue(merged.containsAll(Arrays.asList("A1:S1", "E2:E3", "F2:F3", "G2:I2", "J2:L2",
                    "O2:Q2", "R2:S2", "E4:E19", "F4:F6")));
            assertNoOverlappingMerges(sheet);
        }
        String samplePath = System.getProperty("export.value.sample.path");
        if (samplePath != null) {
            java.nio.file.Files.write(java.nio.file.Paths.get(samplePath), file);
        }
    }

    @Test
    void exportObjectCharspecUsesWithValue_missingValue_keepsValueColumn() throws Exception {
        for (String value : Arrays.asList(null, "")) {
            doReturn(new CharacteristicOfVersionDTO(1L, 43L,
                    "Name", null, "Description", value)).when(repository).chooseCharacteristic(43L, 1, 99L);
            MvcResult response = mvc.perform(get("/43/export-with-value").param("offerTemplateVersionId", "99"))
                    .andExpect(status().isOk()).andReturn();
            try (HSSFWorkbook workbook = new HSSFWorkbook(new ByteArrayInputStream(response.getResponse().getContentAsByteArray()))) {
                Sheet sheet = workbook.getSheetAt(0);
                assertEquals("Charspec Value", sheet.getRow(1).getCell(4).getStringCellValue());
                assertEquals("", sheet.getRow(3).getCell(4).getStringCellValue());
                assertEquals("2043_PCRK.MK100.MIFT09", sheet.getRow(3).getCell(5).getStringCellValue());
            }
        }
    }

    @Test
    void exportObjectCharspecUses_characteristicWithValue_omitsValueColumn() throws Exception {
        MvcResult response = mvc.perform(get("/43/export").param("offerTemplateVersionId", "99"))
                .andExpect(status().isOk()).andReturn();
        try (HSSFWorkbook workbook = new HSSFWorkbook(new ByteArrayInputStream(response.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("Action", sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals("2043_PCRK.MK100.MIFT09", sheet.getRow(3).getCell(4).getStringCellValue());
            assertEquals(18, sheet.getRow(2).getLastCellNum());
        }
    }

    @Test
    void exportObjectCharspecUses_invalidPathOrVersion_returnsBadRequestWithoutExport() throws Exception {
        mvc.perform(get("/42/export")).andExpect(status().isBadRequest());
        mvc.perform(get("/42/export").param("offerTemplateVersionId", "abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/abc/export").param("offerTemplateVersionId", "99")).andExpect(status().isBadRequest());
        mvc.perform(get("/42/export-with-value")).andExpect(status().isBadRequest());
        mvc.perform(get("/42/export-with-value").param("offerTemplateVersionId", "abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/abc/export-with-value").param("offerTemplateVersionId", "99")).andExpect(status().isBadRequest());
        verifyNoInteractions(repository);
    }

    @Test
    void exportObjectCharspecUses_emptyActionTree_exportsThreeRequestedBranches() throws Exception {
        doReturn(Collections.emptyList()).when(repository).findTreeData(eq(42L), eq(1), anyList());
        doReturn(Collections.emptyList()).when(repository).findTreeDataFromRateTable(eq(42L), eq(1), anyList());
        MvcResult response = mvc.perform(get("/42/export").param("offerTemplateVersionId", "99"))
                .andExpect(status().isOk()).andReturn();
        try (HSSFWorkbook workbook = new HSSFWorkbook(new ByteArrayInputStream(response.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals(8, sheet.getPhysicalNumberOfRows());
            assertEquals("2043_PCRK.MK100.MIFT09", sheet.getRow(3).getCell(4).getStringCellValue());
            assertEquals("701_MOCK Dynamic filter", sheet.getRow(3).getCell(5).getStringCellValue());
            assertEquals("701_MOCK Priority filter", sheet.getRow(3).getCell(8).getStringCellValue());
            assertEquals("703_MOCK Block filter", sheet.getRow(3).getCell(13).getStringCellValue());
            assertNoOverlappingMerges(sheet);
        }
    }

    @Test
    void exportObjectCharspecUses_versionWithDirectRates_exportsOnlyItsActionsAndLeavesNormalizerCellsBlank()
            throws Exception {
        MvcResult response = mvc.perform(get("/42/export").param("offerTemplateVersionId", "100"))
                .andExpect(status().isOk()).andReturn();
        try (HSSFWorkbook workbook = new HSSFWorkbook(new ByteArrayInputStream(response.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals(7, sheet.getPhysicalNumberOfRows());
            assertEquals("2043_PCRK.MK100.MIFT09", sheet.getRow(3).getCell(4).getStringCellValue());
            Row directRates = sheet.getRow(6);
            assertEquals("3003_MOCK Action with direct rates", directRates.getCell(4).getStringCellValue());
            assertEquals("5241_MOCK Direct dynamic rate", directRates.getCell(6).getStringCellValue());
            assertEquals("5242_MOCK Direct priority rate", directRates.getCell(9).getStringCellValue());
            assertEquals("5243_MOCK Direct block filter rate", directRates.getCell(14).getStringCellValue());
            assertEquals("5240_MOCK Direct block rate", directRates.getCell(16).getStringCellValue());
            for (int normalizerColumn : new int[]{7, 10, 15, 17}) {
                assertNull(directRates.getCell(normalizerColumn));
            }
            assertNoOverlappingMerges(sheet);
        }
    }

    @Test
    void exportObjectCharspecUses_versionWithoutActions_skipsPathQueries() throws Exception {
        MvcResult response = mvc.perform(get("/42/export").param("offerTemplateVersionId", "101"))
                .andExpect(status().isOk()).andReturn();
        try (HSSFWorkbook workbook = new HSSFWorkbook(new ByteArrayInputStream(response.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals(4, sheet.getPhysicalNumberOfRows());
            assertEquals("MOCK characteristic 42", sheet.getRow(3).getCell(0).getStringCellValue());
            assertNull(sheet.getRow(3).getCell(4));
        }
        verify(repository).findActionIdsByOfferTemplateVersionIdAndDomainId(101L, 1);
        verify(repository).chooseCharacteristic(42L, 1, 101L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void exportObjectCharspecUses_exporterFailure_propagatesException() throws Exception {
        OfferTemplateVersionCharspecUseService service = mock(OfferTemplateVersionCharspecUseService.class);
        when(service.exportObjectsUseCharacteristic(42L, 99L)).thenThrow(new IOException("write failed"));
        IOException error = assertThrows(IOException.class, () ->
                controllerWithService(service).exportObjectCharspecUses(42L, 99L));
        assertEquals("write failed", error.getMessage());
    }

    private OfferTemplateVersionCharspecUseController controllerWithService(OfferTemplateVersionCharspecUseService service) {
        OfferTemplateVersionCharspecUseController controller = new OfferTemplateVersionCharspecUseController();
        ReflectionTestUtils.setField(controller, "offerTemplateVersionCharspecUseService", service);
        return controller;
    }
}
