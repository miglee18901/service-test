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
import java.util.Collections;

public final class ExcelUtils {
    // MOCK value: ROW_INDEX was referenced but its declaration was not supplied.
    public static final int ROW_INDEX = 3;

    private ExcelUtils() { }

    public static class ExcelUtilsForNewTask {
        // export
        // POI 3.12 uses short constants for cell styles.
        public static ByteArrayInputStream exportGeoNetZoneDataTest(CharacteristicOfVersionDTO characteristicOfVersionDTO,
                                                                    List<Tree> treeList, String SHEET, String TITLE) throws IOException {
            return exportGeoNetZoneDataTest(characteristicOfVersionDTO, treeList, SHEET, TITLE,
                    Collections.emptyMap());
        }

        /** Columns are keyed by node instance because equal DTOs can appear in different branches. */
        public static ByteArrayInputStream exportGeoNetZoneDataTest(CharacteristicOfVersionDTO characteristicOfVersionDTO,
                                                                    List<Tree> treeList, String SHEET, String TITLE,
                                                                    Map<Tree, Integer> columnsByNode) throws IOException {
            HSSFWorkbook workbook = new HSSFWorkbook();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Sheet sheet = workbook.createSheet(SHEET);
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

            // Title
            int titleRowIndex = 0;
            Row titleRow = sheet.createRow(titleRowIndex);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(TITLE);

            CellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(headerFont);
            headerStyle.setVerticalAlignment(CellStyle.VERTICAL_CENTER);
            titleCell.setCellStyle(titleStyle);

            sheet.addMergedRegion(
                    new CellRangeAddress(0, 0, 0, 17)
            );
            Row characteristicRow = sheet.createRow(ROW_INDEX);
            String[] characteristicValues = {
                    characteristicOfVersionDTO.getName(),
                    characteristicOfVersionDTO.getDescriptionCharspec(),
                    characteristicOfVersionDTO.getApiParameterName(),
                    characteristicOfVersionDTO.getDescription()
            };
            for (int column = 0; column < characteristicValues.length; column++) {
                String value = characteristicValues[column];
                characteristicRow.createCell(column).setCellValue(value == null ? "" : value);
            }

            // Header 2 tầng
            int headerRow1 = 1;
            int headerRow2 = 2;

            Row row1 = sheet.createRow(headerRow1);
            Row row2 = sheet.createRow(headerRow2);

            row1.setHeightInPoints(25);
            row2.setHeightInPoints(22);

            // Hàm tạo cell header
            createHeaderCell(row1, 0, "Name", headerStyle);
            createHeaderCell(row1, 1, "Default value", headerStyle);
            createHeaderCell(row1, 2, "Api param name", headerStyle);
            createHeaderCell(row1, 3, "Description", headerStyle);
            createHeaderCell(row1, 4, "Action", headerStyle);

            createHeaderCell(row1, 5, "Dynamic Reserve", headerStyle);
            createHeaderCell(row1, 8, "Priority Filter", headerStyle);

            createHeaderCell(row1, 11, "Price Component", headerStyle);
            createHeaderCell(row1, 12, "Block", headerStyle);

            createHeaderCell(row1, 13, "Block Filter", headerStyle);
            createHeaderCell(row1, 16, "Block Normal", headerStyle);

            // Merge header ngang
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 5, 7));
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 8, 10));
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 13, 15));
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 16, 17));

            // Merge header dọc - các cột độc lập
            int[] mergeColumns = {0, 1, 2, 3, 4, 11, 12};
            for (int col : mergeColumns) {
                sheet.addMergedRegion(
                        new CellRangeAddress(1, 2, col, col)
                );
            }

            // Header cấp 2
            String[] subHeaders = {
                    "Rating Filter",
                    "Rate Table",
                    "Normalizer",
                    "Rating Filter",
                    "Rate Table",
                    "Normalizer",
                    "Rating Filter",
                    "Rate Table",
                    "Normalizer",
                    "Rate Table",
                    "Normalizer"
            };
            int[] subHeaderColumns = {
                    5, 6, 7,       // Dynamic Reserve
                    8, 9, 10,      // Priority Filter
                    13, 14, 15,    // Block Filter
                    16, 17         // Block Normal
            };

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
            for (int i = 0; i < subHeaders.length; i++) {
                createHeaderCell(
                        row2,
                        subHeaderColumns[i],
                        subHeaders[i],
                        headerStyle
                );
            }

            // Style cho các ô sau merge dọc
            for (int col : mergeColumns) {
                row2.createCell(col).setCellStyle(headerStyle);
            }

            // Freeze header
            sheet.createFreezePane(0, 3);

            // Chiều rộng cột
            int[] widths = {
                    15, 20, 25, 25, 30,
                    20, 20, 20,
                    20, 20, 20,
                    22, 20,
                    20, 20, 20,
                    20, 20
            };
            for (int i = 0; i < widths.length; i++) {
                sheet.setColumnWidth(i, widths[i] * 256);
            }

            int rowIndex = ROW_INDEX;
            CellStyle parallelStyle = workbook.createCellStyle();
            parallelStyle.cloneStyleFrom(contentStyle);
            parallelStyle.setVerticalAlignment(CellStyle.VERTICAL_TOP);
            boolean hasParallelTree = false;
            int columnIndex;
            for (Tree tree : treeList) {
                if (columnsByNode.containsKey(tree)) {
                    rowIndex = writeParallelTree(sheet, tree, rowIndex, parallelStyle, columnsByNode);
                    hasParallelTree = true;
                    continue;
                }
                switch (tree.getPosIndex()) {
                    case 8: //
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
                    default: //action
                        columnIndex = 4;
                        break;
                }
                rowIndex = createTreeExcel(
                        sheet,
                        tree,
                        rowIndex,
                        columnIndex,
                        contentStyle
                );
                for (int column : subHeaderColumns) {
                    mergeEmptyCells(
                            sheet,
                            3,
                            rowIndex - 1,
                            column
                    );
                }
                // rowIndex++;
            }
            for (int column = 0; hasParallelTree && column < characteristicValues.length; column++) {
                characteristicRow.getCell(column).setCellStyle(parallelStyle);
                mergeNodeRows(sheet, ROW_INDEX, rowIndex, column, parallelStyle);
            }
            workbook.write(out);
            return new ByteArrayInputStream(out.toByteArray());
        }

        // Siblings in the same column stack. Siblings in different columns start alongside each other.
        private static int writeParallelTree(Sheet sheet, Tree node, int startRow, CellStyle style,
                                             Map<Tree, Integer> columnsByNode) {
            int column = columnsByNode.get(node);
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
                int childEnd = writeParallelTree(sheet, child, childStart, style, columnsByNode);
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
