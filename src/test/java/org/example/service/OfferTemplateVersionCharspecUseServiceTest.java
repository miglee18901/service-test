package org.example.service;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.example.dao.CharacteristicOfVersionDTO;
import org.example.repository.OfferTemplateVersionCharspecUseRepository;
import org.example.utils.DomainAuthenticationFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OfferTemplateVersionCharspecUseServiceTest {
    private final OfferTemplateVersionCharspecUseRepository repository =
            mock(OfferTemplateVersionCharspecUseRepository.class);
    private final OfferTemplateVersionCharspecUseService exporter =
            new OfferTemplateVersionCharspecUseService(repository);

    @BeforeEach
    void authenticate() {
        DomainAuthenticationFixture.authenticate(1);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void exportObjectsUseCharacteristic_overlappingPaths_mergesNodesAndExportsNullNameAsEmpty() throws Exception {
        List<Long> actionIds = Collections.singletonList(1L);
        when(repository.findActionIdsByOfferTemplateVersionIdAndDomainId(10L, 1)).thenReturn(actionIds);
        when(repository.chooseCharacteristic(42L, 1, 10L))
                .thenReturn(new CharacteristicOfVersionDTO(42L, 42L, "Plan", "plan", "Offer"));
        when(repository.findTreeData(42L, 1, actionIds)).thenReturn(Collections.singletonList(
                new Object[]{1L, "Action", 2L, "Component", 3L, "Block", 4L, "Rate", 5L, null}));
        when(repository.findTreeDataFromRateTable(42L, 1, actionIds)).thenReturn(Collections.singletonList(
                new Object[]{1L, "Alternate action name", 2L, "Component", 3L, "Block", 4L, "Rate"}));

        try (HSSFWorkbook workbook = new HSSFWorkbook(exporter.exportObjectsUseCharacteristic(42L, 10L))) {
            Sheet sheet = workbook.getSheet("ListCharacteristic");
            assertEquals(4, sheet.getPhysicalNumberOfRows());
            Row row = sheet.getRow(3);
            assertEquals("Plan", row.getCell(0).getStringCellValue());
            assertEquals("1_Action", row.getCell(4).getStringCellValue());
            assertEquals("2_Component", row.getCell(11).getStringCellValue());
            assertEquals("3_Block", row.getCell(12).getStringCellValue());
            assertEquals("4_Rate", row.getCell(16).getStringCellValue());
            assertEquals("5_", row.getCell(17).getStringCellValue());
        }
    }

    @Test
    void exportObjectsUseCharacteristic_noActions_exportsMetadataWithoutQueryingPaths() throws Exception {
        when(repository.findActionIdsByOfferTemplateVersionIdAndDomainId(10L, 1)).thenReturn(Collections.emptyList());
        when(repository.chooseCharacteristic(42L, 1, 10L))
                .thenReturn(new CharacteristicOfVersionDTO(42L, 42L, "Plan", "plan", "Offer"));

        try (HSSFWorkbook workbook = new HSSFWorkbook(exporter.exportObjectsUseCharacteristic(42L, 10L))) {
            Sheet sheet = workbook.getSheet("ListCharacteristic");
            assertEquals(4, sheet.getPhysicalNumberOfRows());
            assertEquals("Plan", sheet.getRow(3).getCell(0).getStringCellValue());
            assertNull(sheet.getRow(3).getCell(4));
        }
        verify(repository).findActionIdsByOfferTemplateVersionIdAndDomainId(10L, 1);
        verify(repository).chooseCharacteristic(42L, 1, 10L);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void exportObjectsUseCharacteristicWithValue_includesValueAndShiftsActionColumns() throws Exception {
        List<Long> actionIds = Collections.singletonList(1L);
        when(repository.findActionIdsByOfferTemplateVersionIdAndDomainId(10L, 1)).thenReturn(actionIds);
        when(repository.chooseCharacteristic(42L, 1, 10L))
                .thenReturn(new CharacteristicOfVersionDTO(42L, 42L, "Plan", "plan", "Offer", "Premium"));
        when(repository.findActionDynamicFilterRateTable(42L, 1, actionIds)).thenReturn(Collections.singletonList(
                new Object[]{1L, "Action", 6L, "Filter", 7L, "Rate"}));

        try (HSSFWorkbook workbook = new HSSFWorkbook(exporter.exportObjectsUseCharacteristicWithValue(42L, 10L))) {
            Sheet sheet = workbook.getSheet("ListCharacteristic");
            assertEquals("Charspec Value", sheet.getRow(1).getCell(4).getStringCellValue());
            Row row = sheet.getRow(3);
            assertEquals("Premium", row.getCell(4).getStringCellValue());
            assertEquals("1_Action", row.getCell(5).getStringCellValue());
            assertEquals("6_Filter", row.getCell(6).getStringCellValue());
            assertEquals("7_Rate", row.getCell(7).getStringCellValue());
        }
    }

    @Test
    void exportObjectsUseCharacteristic_incompleteProjection_reportsUnexpectedWidth() {
        List<Long> actionIds = Collections.singletonList(1L);
        when(repository.findActionIdsByOfferTemplateVersionIdAndDomainId(10L, 1)).thenReturn(actionIds);
        when(repository.findTreeData(42L, 1, actionIds))
                .thenReturn(Collections.singletonList(new Object[]{1L, "action"}));
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> exporter.exportObjectsUseCharacteristic(42L, 10L));

        assertEquals("Unexpected characteristic export projection width: 2", error.getMessage());
    }
}
