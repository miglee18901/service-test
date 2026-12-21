package org.example.utils;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.example.dao.CharacteristicOfVersionDTO;
import org.example.dao.Tree;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.HashMap;
import java.util.Map;

public final class ExcelUtils {
    // MOCK value: ROW_INDEX was referenced but its declaration was not supplied.
    public static final int ROW_INDEX = 3;

    private ExcelUtils() { }

    public enum ExportLevel {
        ACTION(4, "action"), PRICE_COMPONENT(11, "PC"), BLOCK(12, "Block"),
        DYNAMIC_FILTER(5, "Rating filter"), DYNAMIC_RATE(6, "Rate table"), DYNAMIC_NORMALIZER(7, "Normalize"),
        PRIORITY_FILTER(8, "Rating filter"), PRIORITY_RATE(9, "Rate table"), PRIORITY_NORMALIZER(10, "Normalize"),
        BLOCK_FILTER(13, "Rating filter"), FILTER_RATE(14, "Rate table"), FILTER_NORMALIZER(15, "Normalize"),
        NORMAL_RATE(16, "Rate table"), NORMALIZER(17, "Normalize");

        private final int column;
        private final String type;

        ExportLevel(int column, String type) {
            this.column = column;
            this.type = type;
        }

        public int getColumn() {
            return column;
        }

        public String getType() {
            return type;
        }
    }

    public static class ExcelUtilsForTask {
        private static final String[] FILTER_HEADERS = {"Rating Filter", "Rate Table", "Normalizer"};
        private static final String[] NORMAL_HEADERS = {"Rate Table", "Normalizer"};

        public static ByteArrayInputStream exportGeoNetZoneDataTest(CharacteristicOfVersionDTO characteristic,
                                                                    List<Tree> trees, String sheetName, String title,
                                                                    Map<Tree, Integer> columnsByNode) throws IOException {
            try (HSSFWorkbook workbook = new HSSFWorkbook()) {
                Sheet sheet = workbook.createSheet(sheetName);
                CellStyle headerStyle = createHeaderStyle(workbook);
                writeTitle(sheet, title, 17, headerStyle);
                Row firstHeader = createHeaderRow(sheet, 1, 25);
                Row secondHeader = createHeaderRow(sheet, 2, 22);
                createCharacteristicHeaders(sheet, firstHeader, secondHeader, headerStyle);
                createVerticalHeader(sheet, firstHeader, secondHeader, 4, "Action", headerStyle);
                createGroupedHeader(sheet, firstHeader, secondHeader, 5, "Dynamic Reserve", FILTER_HEADERS, headerStyle);
                createGroupedHeader(sheet, firstHeader, secondHeader, 8, "Priority Filter", FILTER_HEADERS, headerStyle);
                createVerticalHeader(sheet, firstHeader, secondHeader, 11, "Price Component", headerStyle);
                createVerticalHeader(sheet, firstHeader, secondHeader, 12, "Block", headerStyle);
                createGroupedHeader(sheet, firstHeader, secondHeader, 13, "Block Filter", FILTER_HEADERS, headerStyle);
                createGroupedHeader(sheet, firstHeader, secondHeader, 16, "Block Normal", NORMAL_HEADERS, headerStyle);
                setColumnWidths(sheet, 15, 20, 25, 25, 30, 20, 20, 20, 20, 20, 20, 22, 20, 20, 20, 20, 20, 20);

                Row characteristicRow = writeCharacteristicRow(sheet, characteristic);
                int[] subHeaderColumns = {5, 6, 7, 8, 9, 10, 13, 14, 15, 16, 17};
                writeTrees(sheet, trees, columnsByNode, 0, subHeaderColumns, characteristicRow, createContentStyle(workbook));
                return toInputStream(workbook);
            }
        }

        public static ByteArrayInputStream exportGeoNetZoneDataWithCharspecValue(
                CharacteristicOfVersionDTO characteristic, List<Tree> trees, String sheetName, String title,
                Map<Tree, Integer> columnsByNode) throws IOException {
            try (HSSFWorkbook workbook = new HSSFWorkbook()) {
                Sheet sheet = workbook.createSheet(sheetName);
                CellStyle headerStyle = createHeaderStyle(workbook);
                writeTitle(sheet, title, 18, headerStyle);
                Row firstHeader = createHeaderRow(sheet, 1, 25);
                Row secondHeader = createHeaderRow(sheet, 2, 22);
                createCharacteristicHeaders(sheet, firstHeader, secondHeader, headerStyle);
                createVerticalHeader(sheet, firstHeader, secondHeader, 4, "Charspec Value", headerStyle);
                createVerticalHeader(sheet, firstHeader, secondHeader, 5, "Action", headerStyle);
                createGroupedHeader(sheet, firstHeader, secondHeader, 6, "Dynamic Reserve", FILTER_HEADERS, headerStyle);
                createGroupedHeader(sheet, firstHeader, secondHeader, 9, "Priority Filter", FILTER_HEADERS, headerStyle);
                createVerticalHeader(sheet, firstHeader, secondHeader, 12, "Price Component", headerStyle);
                createVerticalHeader(sheet, firstHeader, secondHeader, 13, "Block", headerStyle);
                createGroupedHeader(sheet, firstHeader, secondHeader, 14, "Block Filter", FILTER_HEADERS, headerStyle);
                createGroupedHeader(sheet, firstHeader, secondHeader, 17, "Block Normal", NORMAL_HEADERS, headerStyle);
                setColumnWidths(sheet, 15, 20, 25, 25, 25, 30, 20, 20, 20, 20, 20, 20, 22, 20, 20, 20, 20, 20, 20);

                Row characteristicRow = writeCharacteristicRow(sheet, characteristic);
                writeTextCell(characteristicRow, 4, characteristic.getCharspecValue());
                int[] subHeaderColumns = {6, 7, 8, 9, 10, 11, 14, 15, 16, 17, 18};
                writeTrees(sheet, trees, columnsByNode, 1, subHeaderColumns, characteristicRow, createContentStyle(workbook));
                return toInputStream(workbook);
            }
        }

        // POI 3.12 uses short constants for cell styles.
        private static CellStyle createHeaderStyle(HSSFWorkbook workbook) {
            // Font
            Font headerFont = workbook.createFont();
            headerFont.setFontName("Times New Roman");
            headerFont.setFontHeightInPoints((short) 11);
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            // Header style
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            headerStyle.setFillPattern(CellStyle.SOLID_FOREGROUND);
            headerStyle.setAlignment(CellStyle.ALIGN_CENTER);
            headerStyle.setVerticalAlignment(CellStyle.VERTICAL_CENTER);
            headerStyle.setWrapText(true);
            headerStyle.setFont(headerFont);
            headerStyle.setBorderTop(CellStyle.BORDER_THIN);
            headerStyle.setBorderBottom(CellStyle.BORDER_THIN);
            headerStyle.setBorderLeft(CellStyle.BORDER_THIN);
            headerStyle.setBorderRight(CellStyle.BORDER_THIN);
            return headerStyle;
        }

        private static CellStyle createContentStyle(HSSFWorkbook workbook) {
            CellStyle contentStyle = workbook.createCellStyle();
            Font contentFont = workbook.createFont();
            contentFont.setFontName("Times New Roman");
            contentFont.setFontHeightInPoints((short) 13);
            contentStyle.setFont(contentFont);
            contentStyle.setAlignment(CellStyle.ALIGN_LEFT);
            contentStyle.setVerticalAlignment(CellStyle.VERTICAL_CENTER);
            contentStyle.setWrapText(true);
            contentStyle.setBorderTop(CellStyle.BORDER_THIN);
            contentStyle.setBorderBottom(CellStyle.BORDER_THIN);
            contentStyle.setBorderLeft(CellStyle.BORDER_THIN);
            contentStyle.setBorderRight(CellStyle.BORDER_THIN);
            return contentStyle;
        }

        private static void writeTitle(Sheet sheet, String title, int lastColumn, CellStyle headerStyle) {
            Workbook workbook = sheet.getWorkbook();
            CellStyle titleStyle = workbook.createCellStyle();
            Font headerFont = workbook.getFontAt(headerStyle.getFontIndex());
            Font titleFont = workbook.createFont();
            titleFont.setFontName(headerFont.getFontName());
            titleFont.setFontHeight(headerFont.getFontHeight());
            titleFont.setBold(headerFont.getBold());
            titleFont.setColor(IndexedColors.BLACK.getIndex());
            titleStyle.setFont(titleFont);
            titleStyle.setBorderTop(CellStyle.BORDER_THIN);
            titleStyle.setBorderBottom(CellStyle.BORDER_THIN);

            CellStyle middleStyle = workbook.createCellStyle();
            middleStyle.cloneStyleFrom(titleStyle);
            CellStyle rightStyle = workbook.createCellStyle();
            rightStyle.cloneStyleFrom(middleStyle);
            titleStyle.setBorderLeft(CellStyle.BORDER_THIN);
            rightStyle.setBorderRight(CellStyle.BORDER_THIN);

            Row titleRow = sheet.createRow(0);
            createHeaderCell(titleRow, 0, title, titleStyle);
            for (int column = 1; column < lastColumn; column++) {
                titleRow.createCell(column).setCellStyle(middleStyle);
            }
            titleRow.createCell(lastColumn).setCellStyle(rightStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, lastColumn));
        }

        private static Row createHeaderRow(Sheet sheet, int index, int height) {
            Row row = sheet.createRow(index);
            row.setHeightInPoints(height);
            return row;
        }

        private static void createCharacteristicHeaders(Sheet sheet, Row firstHeader, Row secondHeader, CellStyle style) {
            createVerticalHeader(sheet, firstHeader, secondHeader, 0, "Name", style);
            createVerticalHeader(sheet, firstHeader, secondHeader, 1, "Default value", style);
            createVerticalHeader(sheet, firstHeader, secondHeader, 2, "Api param name", style);
            createVerticalHeader(sheet, firstHeader, secondHeader, 3, "Description", style);
        }

        private static void createGroupedHeader(Sheet sheet, Row firstHeader, Row secondHeader, int firstColumn,
                                                String label, String[] subHeaders, CellStyle style) {
            createHeaderCell(firstHeader, firstColumn, label, style);
            int row = firstHeader.getRowNum();
            sheet.addMergedRegion(new CellRangeAddress(row, row, firstColumn, firstColumn + subHeaders.length - 1));
            for (int i = 0; i < subHeaders.length; i++) {
                createHeaderCell(secondHeader, firstColumn + i, subHeaders[i], style);
            }
        }

        private static void setColumnWidths(Sheet sheet, int... widths) {
            for (int column = 0; column < widths.length; column++) {
                sheet.setColumnWidth(column, widths[column] * 256);
            }
        }

        private static Row writeCharacteristicRow(Sheet sheet, CharacteristicOfVersionDTO characteristic) {
            Row row = sheet.createRow(ROW_INDEX);
            writeTextCell(row, 0, characteristic.getName());
            writeTextCell(row, 1, characteristic.getDescriptionCharspec());
            writeTextCell(row, 2, characteristic.getApiParameterName());
            writeTextCell(row, 3, characteristic.getDescription());
            return row;
        }

        private static void writeTextCell(Row row, int column, String value) {
            row.createCell(column).setCellValue(value == null ? "" : value);
        }

        /** Columns are keyed by node instance because equal DTOs can appear in different branches. */
        private static void writeTrees(Sheet sheet, List<Tree> trees, Map<Tree, Integer> columnsByNode,
                                       int columnOffset, int[] subHeaderColumns, Row characteristicRow,
                                       CellStyle contentStyle) {
            sheet.createFreezePane(0, ROW_INDEX);
            int rowIndex = ROW_INDEX;
            int characteristicColumnCount = characteristicRow.getLastCellNum();
            CellStyle parallelStyle = sheet.getWorkbook().createCellStyle();
            parallelStyle.cloneStyleFrom(contentStyle);
            parallelStyle.setVerticalAlignment(CellStyle.VERTICAL_TOP);
            boolean hasParallelTree = false;
            for (Tree tree : trees) {
                if (columnsByNode.containsKey(tree)) {
                    rowIndex = writeParallelTree(sheet, tree, rowIndex, parallelStyle, columnsByNode, columnOffset);
                    hasParallelTree = true;
                    continue;
                }
                int columnIndex;
                switch (tree.getPosIndex()) {
                    case 8:
                        columnIndex = 5;
                        break;
                    case 6:
                        columnIndex = 7;
                        break;
                    case 4:
                        columnIndex = 8;
                        break;
                    case 2:
                        columnIndex = 9;
                        break;
                    default:
                        columnIndex = 4;
                        break;
                }
                rowIndex = createTreeExcel(sheet, tree, rowIndex, columnIndex + columnOffset, contentStyle);
                for (int column : subHeaderColumns) {
                    mergeEmptyCells(sheet, ROW_INDEX, rowIndex - 1, column);
                }
            }
            for (int column = 0; hasParallelTree && column < characteristicColumnCount; column++) {
                characteristicRow.getCell(column).setCellStyle(parallelStyle);
                mergeNodeRows(sheet, ROW_INDEX, rowIndex, column, parallelStyle);
            }
        }

        private static ByteArrayInputStream toInputStream(HSSFWorkbook workbook) throws IOException {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return new ByteArrayInputStream(out.toByteArray());
        }

        // Siblings in the same column stack. Siblings in different columns start alongside each other.
        private static int writeParallelTree(Sheet sheet, Tree node, int startRow, CellStyle style,
                                             Map<Tree, Integer> columnsByNode, int columnOffset) {
            int column = columnsByNode.get(node) + columnOffset;
            Row row = sheet.getRow(startRow);
            if (row == null) {
                row = sheet.createRow(startRow);
            }
            Cell cell = row.createCell(column);
            cell.setCellValue(node.getId() + "_" + node.getName());
            cell.setCellStyle(style);

            int nextRow = startRow + 1;
            Map<Integer, Integer> nextRowByColumn = new HashMap<>();
            for (Tree child : node.getTemplates()) {
                int childColumn = columnsByNode.get(child);
                int childStart = nextRowByColumn.getOrDefault(childColumn, startRow);
                int childEnd = writeParallelTree(sheet, child, childStart, style, columnsByNode, columnOffset);
                nextRowByColumn.put(childColumn, childEnd);
                nextRow = Math.max(nextRow, childEnd);
            }
            mergeNodeRows(sheet, startRow, nextRow, column, style);
            return nextRow;
        }

        private static void mergeNodeRows(Sheet sheet, int startRow, int nextRow, int column, CellStyle style) {
            if (nextRow - startRow > 1) {
                CellRangeAddress region = new CellRangeAddress(startRow, nextRow - 1, column, column);
                setBorderForMergedRegion(sheet, region, style);
                sheet.addMergedRegion(region);
            }
        }

        // Supporting implementation: createHeaderCell's body was not supplied.
        private static void createHeaderCell(Row row, int column, String value, CellStyle style) {
            Cell cell = row.createCell(column);
            cell.setCellValue(value);
            cell.setCellStyle(style);
        }

        private static void createVerticalHeader(Sheet sheet, Row firstRow, Row secondRow, int column,
                                                 String label, CellStyle style) {
            createHeaderCell(firstRow, column, label, style);
            secondRow.createCell(column).setCellStyle(style);
            sheet.addMergedRegion(new CellRangeAddress(firstRow.getRowNum(), secondRow.getRowNum(), column, column));
        }

        private static int createTreeExcel(
                Sheet sheet,
                Tree node,
                int rowIndex,
                int columnIndex,
                CellStyle headerCellStyle
        ) {
            // =========================
            // 1. Tạo row cho node hiện tại
            // =========================
            int nextRowIndex = rowIndex;
            if (!"categories".equals(node.getTreeType())) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) {
                    row = sheet.createRow(rowIndex);
                }
                Cell cell = row.createCell(columnIndex);
                cell.setCellValue(
                        node.getId() + "_" + node.getName()
                );
                cell.setCellStyle(headerCellStyle);

                // Lưu dòng bắt đầu của node
                // Dòng tiếp theo để tạo children
                nextRowIndex = rowIndex + 1;
                // =========================
                // 2. Nếu có node con
                // =========================
                if (Objects.nonNull(node.getTemplates())
                        && !node.getTemplates().isEmpty()) {
                    // columnIndex = columnIndex + 1;
                    for (Tree child : node.getTemplates()) {
                        nextRowIndex = createTreeExcel(
                                sheet,
                                child,
                                nextRowIndex,
                                columnIndex + 1,
                                headerCellStyle
                        );
                    }
                    // columnIndex = columnIndex - 1;
                    // =========================
                    // 3. Merge node hiện tại
                    // =========================
                    int endRow = nextRowIndex - 1;
                    if (rowIndex < endRow) {
                        CellRangeAddress region = new CellRangeAddress(
                                rowIndex,
                                endRow,
                                columnIndex,
                                columnIndex
                        );
                        // Thiết lập border cho các cell trước khi merge
                        setBorderForMergedRegion(sheet, region, headerCellStyle);
                        // Thực hiện merge
                        sheet.addMergedRegion(region);
                        // The screenshot repeats this exact region. Keep one merge: POI rejects duplicates.
                    }
                }
            } else {
                // 2. Nếu có node con
                // =========================
                if (Objects.nonNull(node.getTemplates())
                        && !node.getTemplates().isEmpty()) {
                    // columnIndex = columnIndex + 1;
                    for (Tree child : node.getTemplates()) {
                        nextRowIndex = createTreeExcel(
                                sheet,
                                child,
                                nextRowIndex,
                                columnIndex,
                                headerCellStyle
                        );
                    }
                    // columnIndex = columnIndex - 1;
                    // =========================
                    // 3. Merge node hiện tại
                    // =========================
                    // int endRow = nextRowIndex - 1;
                    // if (rowIndex < endRow) {
                    //     sheet.addMergedRegion(
                    //             new CellRangeAddress(rowIndex, endRow, columnIndex, columnIndex)
                    //     );
                    // }
                }
            }
            // Trả về dòng tiếp theo cho node bên ngoài
            return nextRowIndex;
        }

        private static void mergeEmptyCells(
                Sheet sheet,
                int startRow,
                int endRow,
                int columnIndex
        ) {
            int emptyStart = -1;
            for (int i = startRow; i <= endRow; i++) {
                Row row = sheet.getRow(i);
                Cell cell = row != null ? row.getCell(columnIndex) : null;
                boolean isEmpty = cell == null
                        || cell.getCellType() == Cell.CELL_TYPE_BLANK
                        || cell.getCellType() == Cell.CELL_TYPE_STRING
                        && cell.getStringCellValue().trim().isEmpty();
                if (isEmpty) {
                    if (emptyStart == -1) {
                        emptyStart = i;
                    }
                } else {
                    if (emptyStart != -1 && i - emptyStart > 1) {
                        mergeEmptyRegion(
                                sheet,
                                emptyStart,
                                i - 1,
                                columnIndex
                        );
                    }
                    emptyStart = -1;
                }
            }
            if (emptyStart != -1 && endRow - emptyStart + 1 > 1) {
                mergeEmptyRegion(
                        sheet,
                        emptyStart,
                        endRow,
                        columnIndex
                );
            }
        }

        // Supporting implementations: these helper bodies were not supplied in the screenshots.
        private static void setBorderForMergedRegion(Sheet sheet, CellRangeAddress region, CellStyle style) {
            for (int index = region.getFirstRow(); index <= region.getLastRow(); index++) {
                Row row = sheet.getRow(index);
                if (row == null) row = sheet.createRow(index);
                for (int column = region.getFirstColumn(); column <= region.getLastColumn(); column++) {
                    Cell cell = row.getCell(column);
                    if (cell == null) cell = row.createCell(column);
                    cell.setCellStyle(style);
                }
            }
        }

        // Do not merge into a parent span or a blank region merged by an earlier pass.
        private static void mergeEmptyRegion(Sheet sheet, int startRow, int endRow, int columnIndex) {
            int runStart = -1;
            for (int index = startRow; index <= endRow + 1; index++) {
                boolean available = index <= endRow && !isMerged(sheet, index, columnIndex);
                if (available && runStart < 0) runStart = index;
                if (!available && runStart >= 0) {
                    if (index - runStart > 1) {
                        sheet.addMergedRegion(new CellRangeAddress(runStart, index - 1, columnIndex, columnIndex));
                    }
                    runStart = -1;
                }
            }
        }

        private static boolean isMerged(Sheet sheet, int row, int column) {
            for (int i = 0; i < sheet.getNumMergedRegions(); i++) {
                CellRangeAddress region = sheet.getMergedRegion(i);
                if (region.isInRange(row, column)) return true;
            }
            return false;
        }
    }
}
