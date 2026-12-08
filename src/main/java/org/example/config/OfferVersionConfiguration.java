package org.example.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Getter
@Slf4j
@Configuration(proxyBeanMethods = false)
public class OfferVersionConfiguration {
    private final List<Long> activeOfferVersionIds;
    private final List<Long> testOfferVersionIds;

    public OfferVersionConfiguration(
            @Value("${execution.offer-versions.path:${app.offer-versions.path:./config/offer-versions.xlsx}}") String path,
            @Value("${execution.offer-versions.sheet-name:${app.offer-versions.sheet-name:Sheet1}}") String sheetName,
            @Value("${execution.offer-versions.state-header:${app.offer-versions.state-header:STATE}}") String stateHeader,
            @Value("${execution.offer-versions.offer-version-id-header:${app.offer-versions.offer-version-id-header:OFFER_VERSION_ID}}") String idHeader,
            @Value("${execution.offer-versions.active-state:${app.offer-versions.active-state:1}}") int activeState,
            @Value("${execution.offer-versions.test-state:${app.offer-versions.test-state:4}}") int testState) {
        try (InputStream input = Files.newInputStream(Paths.get(path));
             XSSFWorkbook workbook = new XSSFWorkbook(input)) {
            Sheet sheet = workbook.getSheet(sheetName);
            if (sheet == null) {
                throw new IllegalArgumentException("Sheet not found: " + sheetName);
            }

            Row header = sheet.getRow(0);
            int stateColumn = findColumn(header, stateHeader);
            int idColumn = findColumn(header, idHeader);
            Set<Long> activeIds = new LinkedHashSet<>();
            Set<Long> testIds = new LinkedHashSet<>();

            for (Row row : sheet) {
                if (row.getRowNum() == 0) {
                    continue;
                }
                Long state = readInteger(row.getCell(stateColumn), stateHeader, row.getRowNum());
                if (state == null || (state != activeState && state != testState)) {
                    continue;
                }
                Long id = readInteger(row.getCell(idColumn), idHeader, row.getRowNum());
                if (id == null) {
                    throw new IllegalArgumentException("Missing " + idHeader + " at Excel row " + (row.getRowNum() + 1));
                }
                if (state == activeState) {
                    activeIds.add(id);
                }
                if (state == testState) {
                    testIds.add(id);
                }
            }

            this.activeOfferVersionIds = Collections.unmodifiableList(new ArrayList<>(activeIds));
            this.testOfferVersionIds = Collections.unmodifiableList(new ArrayList<>(testIds));
            log.info("Loaded offer version IDs from {} sheet {}: active={}, test={}",
                    path, sheetName, activeIds.size(), testIds.size());
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Cannot load offer versions from " + path + ": " + e.getMessage(), e);
        }
    }

    private int findColumn(Row header, String name) {
        if (header != null) {
            for (Cell cell : header) {
                if (cell.getCellType() == CellType.STRING && name.equalsIgnoreCase(cell.getStringCellValue().trim())) {
                    return cell.getColumnIndex();
                }
            }
        }
        throw new IllegalArgumentException("Missing column " + name + " in Excel row 1");
    }

    private Long readInteger(Cell cell, String header, int rowIndex) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType();
        if (type == CellType.FORMULA) {
            type = cell.getCachedFormulaResultType();
        }
        try {
            switch (type) {
                case BLANK:
                    return null;
                case NUMERIC:
                    return BigDecimal.valueOf(cell.getNumericCellValue()).longValueExact();
                case STRING:
                    String value = cell.getStringCellValue().trim();
                    return value.isEmpty() ? null : Long.valueOf(value);
                default:
                    throw new IllegalArgumentException("Expected an integer cell");
            }
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new IllegalArgumentException("Invalid integer in " + header + " at Excel row " + (rowIndex + 1), e);
        }
    }
}
