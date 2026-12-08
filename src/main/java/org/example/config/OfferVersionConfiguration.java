package org.example.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
            @Value("${execution.offer-versions.path:config/offer-versions.csv}") String path,
            @Value("${execution.offer-versions.state-header:STATE}") String stateHeader,
            @Value("${execution.offer-versions.offer-version-id-header:OFFER_VERSION_ID}") String idHeader,
            @Value("${execution.offer-versions.active-state:1}") long activeState,
            @Value("${execution.offer-versions.test-state:4}") long testState) {
        Set<Long> activeIds = new LinkedHashSet<>();
        Set<Long> testIds = new LinkedHashSet<>();

        try (BufferedReader reader = Files.newBufferedReader(Paths.get(path), StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (header == null) {
                throw new IllegalArgumentException("Missing CSV header");
            }
            if (header.startsWith("\uFEFF")) {
                header = header.substring(1);
            }

            String delimiter = header.contains(",") ? "," : ";";
            String[] columns = splitRow(header, delimiter, 1);
            int stateColumn = findColumn(columns, stateHeader);
            int idColumn = findColumn(columns, idHeader);
            if (stateColumn == idColumn) {
                throw new IllegalArgumentException("STATE and OFFER_VERSION_ID must use different columns");
            }

            String line;
            int rowNumber = 1;
            while ((line = reader.readLine()) != null) {
                rowNumber++;
                if (line.trim().isEmpty()) {
                    continue;
                }

                String[] values = splitRow(line, delimiter, rowNumber);
                String stateValue = values[stateColumn];
                if (stateValue.isEmpty()) {
                    continue;
                }
                long state = readLong(stateValue, stateHeader, rowNumber);
                if (state != activeState && state != testState) {
                    continue;
                }
                long id = readLong(values[idColumn], idHeader, rowNumber);
                if (state == activeState) {
                    activeIds.add(id);
                }
                if (state == testState) {
                    testIds.add(id);
                }
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Cannot load offer versions from " + path + ": " + e.getMessage(), e);
        }

        this.activeOfferVersionIds = Collections.unmodifiableList(new ArrayList<>(activeIds));
        this.testOfferVersionIds = Collections.unmodifiableList(new ArrayList<>(testIds));
        log.info("Loaded offer version IDs from {}: active={}, test={}", path, activeIds.size(), testIds.size());
    }

    private static String[] splitRow(String line, String delimiter, int rowNumber) {
        String[] values = line.split(delimiter, -1);
        if (values.length != 2) {
            throw new IllegalArgumentException("Expected two columns at CSV row " + rowNumber);
        }
        for (int index = 0; index < values.length; index++) {
            String value = values[index].trim();
            if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1).trim();
            }
            values[index] = value;
        }
        return values;
    }

    private static int findColumn(String[] columns, String name) {
        for (int index = 0; index < columns.length; index++) {
            if (name.equalsIgnoreCase(columns[index])) {
                return index;
            }
        }
        throw new IllegalArgumentException("Missing column " + name + " in CSV header");
    }

    private static long readLong(String value, String column, int rowNumber) {
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Missing " + column + " at CSV row " + rowNumber);
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer in " + column + " at CSV row " + rowNumber, e);
        }
    }
}
