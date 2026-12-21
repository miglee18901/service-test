package org.example.utils;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;

import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;

public final class ExcelTestAssertions {
    private ExcelTestAssertions() {
    }

    public static Stream<CellRangeAddress> mergedRanges(Sheet sheet) {
        return IntStream.range(0, sheet.getNumMergedRegions()).mapToObj(sheet::getMergedRegion);
    }

    public static void assertNoOverlappingMerges(Sheet sheet) {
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
}
