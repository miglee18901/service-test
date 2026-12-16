package org.example.service;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.example.dao.Tree;
import org.example.dao.CharacteristicOfVersionDTO;
import org.example.utils.ExcelUtils;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class CharacteristicExcelExporterTest {
    private final CharacteristicOfVersionDTO characteristic = new CharacteristicOfVersionDTO(42L, 1, 99L,
            "Tên đặc tính", "Giá trị mặc định", "apiName", "Mô tả");

    @Test
    void exportGeoNetZoneDataTest_characteristicWithMetadata_writesHeadersStylesAndWidths() throws Exception {
        try (ByteArrayInputStream input = export(Collections.emptyList()); HSSFWorkbook workbook = new HSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals(4, sheet.getPhysicalNumberOfRows());
            assertEquals("ListCharacteristic", sheet.getSheetName());
            assertEquals("List Characteristic ", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Name", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("Dynamic Reserve", sheet.getRow(1).getCell(5).getStringCellValue());
            assertEquals("Priority Filter", sheet.getRow(1).getCell(8).getStringCellValue());
            assertEquals("Price Component", sheet.getRow(1).getCell(11).getStringCellValue());
            assertEquals("Rating Filter", sheet.getRow(2).getCell(5).getStringCellValue());
            assertEquals("Normalizer", sheet.getRow(2).getCell(17).getStringCellValue());
            assertEquals(12, sheet.getNumMergedRegions());
            assertTrue(mergedRanges(sheet).anyMatch(region -> "A1:R1".equals(region.formatAsString())));
            assertTrue(mergedRanges(sheet).anyMatch(region -> "F2:H2".equals(region.formatAsString())));
            assertTrue(mergedRanges(sheet).anyMatch(region -> "A2:A3".equals(region.formatAsString())));
            assertEquals(3, sheet.getPaneInformation().getHorizontalSplitPosition());
            assertEquals(15 * 256, sheet.getColumnWidth(0));
            assertEquals(22 * 256, sheet.getColumnWidth(11));
            assertEquals(20 * 256, sheet.getColumnWidth(17));
            assertEquals(25, sheet.getRow(1).getHeightInPoints());
            assertEquals(22, sheet.getRow(2).getHeightInPoints());
            CellStyle style = sheet.getRow(1).getCell(0).getCellStyle();
            assertEquals(IndexedColors.PALE_BLUE.getIndex(), style.getFillForegroundColor());
            assertEquals(CellStyle.ALIGN_CENTER, style.getAlignment());
            assertEquals(CellStyle.BORDER_THIN, style.getBorderBottom());
            Font font = workbook.getFontAt(style.getFontIndex());
            assertEquals("Times New Roman", font.getFontName());
            assertEquals(11, font.getFontHeightInPoints());
            assertTrue(font.getBold());
            assertEquals(IndexedColors.WHITE.getIndex(), font.getColor());
            assertEquals("Tên đặc tính", sheet.getRow(3).getCell(0).getStringCellValue());
            assertEquals("Giá trị mặc định", sheet.getRow(3).getCell(1).getStringCellValue());
            assertEquals("apiName", sheet.getRow(3).getCell(2).getStringCellValue());
            assertEquals("Mô tả", sheet.getRow(3).getCell(3).getStringCellValue());
        }
    }

    @Test
    void exportGeoNetZoneDataTest_treesWithDifferentPositionIndexes_placesTreesInMatchingColumns() throws Exception {
        List<Tree> trees = Arrays.asList(node("eight", 8), node("six", 6), node("four", 4), node("two", 2), node("action", 12));
        try (ByteArrayInputStream input = export(trees); HSSFWorkbook workbook = new HSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            int[] columns = {5, 7, 8, 9, 4};
            for (int i = 0; i < trees.size(); i++) {
                Cell cell = sheet.getRow(3 + i).getCell(columns[i]);
                assertEquals("1_" + trees.get(i).getName(), cell.getStringCellValue());
                assertEquals(13, workbook.getFontAt(cell.getCellStyle().getFontIndex()).getFontHeightInPoints());
            }
        }
    }

    @Test
    void exportGeoNetZoneDataWithCharspecValue_characteristicWithValue_addsColumnComparedWithStandardExport() throws Exception {
        CharacteristicOfVersionDTO dto = new CharacteristicOfVersionDTO(42L, 1, 99L,
                "Name", null, null, "Description", "value");
        List<Tree> trees = Collections.singletonList(node("action", 12));
        try (ByteArrayInputStream input = ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataTest(dto,
                trees, "ListCharacteristic", "Title"); HSSFWorkbook workbook = new HSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("Action", sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals("1_action", sheet.getRow(3).getCell(4).getStringCellValue());
            assertNoOverlappingMerges(sheet);
        }
        try (ByteArrayInputStream input = ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataWithCharspecValue(dto,
                trees, "ListCharacteristic", "Title", Collections.emptyMap());
             HSSFWorkbook workbook = new HSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("Charspec Value", sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals("value", sheet.getRow(3).getCell(4).getStringCellValue());
            assertEquals("1_action", sheet.getRow(3).getCell(5).getStringCellValue());
            assertNoOverlappingMerges(sheet);
        }
    }

    @Test
    void exportGeoNetZoneDataWithCharspecValue_nullOrEmptyValue_keepsValueColumn() throws Exception {
        for (String value : Arrays.asList(null, "")) {
            CharacteristicOfVersionDTO dto = new CharacteristicOfVersionDTO(42L, 1, 99L,
                    "Name", null, null, "Description", value);
            try (ByteArrayInputStream input = ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataWithCharspecValue(dto,
                    Collections.singletonList(node("action", 12)), "ListCharacteristic", "Title", Collections.emptyMap());
                 HSSFWorkbook workbook = new HSSFWorkbook(input)) {
                Sheet sheet = workbook.getSheetAt(0);
                assertEquals("Charspec Value", sheet.getRow(1).getCell(4).getStringCellValue());
                assertEquals("", sheet.getRow(3).getCell(4).getStringCellValue());
                assertEquals("1_action", sheet.getRow(3).getCell(5).getStringCellValue());
            }
        }
    }

    @Test
    void exportGeoNetZoneDataTest_nullMetadataAndFormulaLikeNodeText_writesBlankMetadataAndLiteralText() throws Exception {
        CharacteristicOfVersionDTO dto = new CharacteristicOfVersionDTO(42L, 1, 99L, "Tên đặc tính");
        try (ByteArrayInputStream input = ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataTest(dto,
                Collections.emptyList(), "ListCharacteristic", "List Characteristic ");
             HSSFWorkbook workbook = new HSSFWorkbook(input)) {
            Row row = workbook.getSheetAt(0).getRow(3);
            assertEquals("", row.getCell(1).getStringCellValue());
            assertEquals("", row.getCell(2).getStringCellValue());
            assertEquals("", row.getCell(3).getStringCellValue());
        }
        try (ByteArrayInputStream input = export(Collections.singletonList(node("=1+1", 2)));
             HSSFWorkbook workbook = new HSSFWorkbook(input)) {
            Cell cell = workbook.getSheetAt(0).getRow(3).getCell(9);
            assertEquals(Cell.CELL_TYPE_STRING, cell.getCellType());
            assertEquals("1_=1+1", cell.getStringCellValue());
        }
    }

    @Test
    void exportGeoNetZoneDataTest_nestedTree_writesSeparateRowsAndMergesParentCells() throws Exception {
        Tree root = node("root", 8);
        root.setTemplates(Arrays.asList(node("a", 8), node("b", 8)));
        try (ByteArrayInputStream input = export(Arrays.asList(root, node("next", 8))); HSSFWorkbook workbook = new HSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("1_root", sheet.getRow(3).getCell(5).getStringCellValue());
            assertEquals("1_a", sheet.getRow(4).getCell(6).getStringCellValue());
            assertEquals("1_b", sheet.getRow(5).getCell(6).getStringCellValue());
            assertEquals("1_next", sheet.getRow(6).getCell(5).getStringCellValue());
            assertTrue(mergedRanges(sheet).anyMatch(region -> "F4:F6".equals(region.formatAsString())));
            assertEquals(CellStyle.BORDER_THIN, sheet.getRow(5).getCell(5).getCellStyle().getBorderLeft());
            assertNoOverlappingMerges(sheet);
        }
    }

    @Test
    void exportGeoNetZoneDataTest_categoryNodes_placesChildrenWithoutExtraRowsOrColumns() throws Exception {
        Tree category = node("hidden wrapper", 8);
        category.setTreeType("categories");
        category.setTemplates(Arrays.asList(node("a", 8), node("b", 8)));
        try (ByteArrayInputStream input = export(Arrays.asList(category, node("next", 8)));
             HSSFWorkbook workbook = new HSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals(6, sheet.getPhysicalNumberOfRows());
            assertEquals("1_a", sheet.getRow(3).getCell(5).getStringCellValue());
            assertEquals("1_b", sheet.getRow(4).getCell(5).getStringCellValue());
            assertEquals("1_next", sheet.getRow(5).getCell(5).getStringCellValue());
            assertNull(sheet.getRow(3).getCell(6));
            assertNoOverlappingMerges(sheet);
        }
    }

    @Test
    void mergeEmptyCells_mixedEmptyAndPopulatedCells_mergesOnlyUnoccupiedRanges() throws Exception {
        try (HSSFWorkbook workbook = new HSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            sheet.createRow(3).createCell(5).setCellValue("first");
            sheet.createRow(4).createCell(5).setCellValue("  ");
            sheet.createRow(6).createCell(5).setCellValue(0);
            sheet.createRow(7).createCell(5, Cell.CELL_TYPE_BLANK);
            sheet.createRow(9).createCell(5).setCellValue("tail");
            for (int pass = 0; pass < 2; pass++) {
                org.springframework.test.util.ReflectionTestUtils.invokeMethod(ExcelUtils.ExcelUtilsForTask.class,
                        "mergeEmptyCells", sheet, 3, 12, 5);
            }
            assertEquals(3, sheet.getNumMergedRegions());
            assertTrue(mergedRanges(sheet).anyMatch(region -> "F5:F6".equals(region.formatAsString())));
            assertTrue(mergedRanges(sheet).anyMatch(region -> "F8:F9".equals(region.formatAsString())));
            assertTrue(mergedRanges(sheet).anyMatch(region -> "F11:F13".equals(region.formatAsString())));
            assertEquals(0, sheet.getRow(6).getCell(5).getNumericCellValue());
            assertEquals("tail", sheet.getRow(9).getCell(5).getStringCellValue());
            assertNoOverlappingMerges(sheet);
        }
    }

    static Stream<CellRangeAddress> mergedRanges(Sheet sheet) {
        return IntStream.range(0, sheet.getNumMergedRegions()).mapToObj(sheet::getMergedRegion);
    }

    static void assertNoOverlappingMerges(Sheet sheet) {
        for (int i = 0; i < sheet.getNumMergedRegions(); i++) {
            CellRangeAddress first = sheet.getMergedRegion(i);
            for (int j = i + 1; j < sheet.getNumMergedRegions(); j++) {
                CellRangeAddress second = sheet.getMergedRegion(j);
                boolean overlap = first.getFirstRow() <= second.getLastRow()
                        && second.getFirstRow() <= first.getLastRow()
                        && first.getFirstColumn() <= second.getLastColumn()
                        && second.getFirstColumn() <= first.getLastColumn();
                assertFalse(overlap, () -> first.formatAsString() + " overlaps " + second.formatAsString());
            }
        }
    }

    private Tree node(String name, int posIndex) {
        Tree tree = new Tree();
        tree.setId(1L);
        tree.setTreeType("action");
        tree.setName(name);
        tree.setPosIndex(posIndex);
        return tree;
    }

    private ByteArrayInputStream export(List<Tree> trees) throws IOException {
        return ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataTest(characteristic, trees,
                "ListCharacteristic", "List Characteristic ");
    }
}
