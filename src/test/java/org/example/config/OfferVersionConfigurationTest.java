package org.example.config;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.example.controller.OfferVersionController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OfferVersionConfigurationTest {
    @TempDir
    Path tempDir;

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(OfferVersionConfiguration.class, OfferVersionController.class);

    @Test
    void loadsBundledWorkbookWhenTheContextStarts() {
        contextRunner.run(context -> {
            assertThat(context.getEnvironment().getProperty("app.offer-versions.path"))
                    .isEqualTo("./config/offer-versions.xlsx");
            OfferVersionConfiguration configuration = context.getBean(OfferVersionConfiguration.class);
            assertThat(configuration.getActiveOfferVersionIds()).containsExactly(
                    7L, 8L, 9L, 10L, 11L, 12L, 13L, 15L, 17L, 19L, 21L, 23L,
                    27L, 45L, 47L, 53L, 57L, 59L, 61L, 63L, 67L, 79L, 85L, 87L);
            assertThat(configuration.getTestOfferVersionIds()).isEmpty();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"app.offer-versions.", "execution.offer-versions."})
    void usesConfiguredSheetHeadersAndStates(String prefix) throws IOException {
        Path file = tempDir.resolve("offer versions.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook(); OutputStream output = Files.newOutputStream(file)) {
            Sheet sheet = workbook.createSheet("Offers");
            Row header = sheet.createRow(0);
            header.createCell(2).setCellValue("status");
            header.createCell(8).setCellValue("version");
            addOffer(sheet, 1, 2, "100");
            addOffer(sheet, 2, 3, "200");
            addOffer(sheet, 3, 5, "ignored");
            addOffer(sheet, 4, 2, "100");
            addOffer(sheet, 6, 3, "201");
            workbook.write(output);
        }

        contextRunner.withPropertyValues(
                prefix + "path=" + file.toAbsolutePath(),
                prefix + "sheet-name=Offers",
                prefix + "state-header=STATUS",
                prefix + "offer-version-id-header=VERSION",
                prefix + "active-state=2",
                prefix + "test-state=3"
        ).run(context -> {
            OfferVersionConfiguration configuration = context.getBean(OfferVersionConfiguration.class);
            assertThat(configuration.getActiveOfferVersionIds()).containsExactly(100L);
            assertThat(configuration.getTestOfferVersionIds()).containsExactly(200L, 201L);
            MockMvcBuilders.standaloneSetup(context.getBean(OfferVersionController.class)).build()
                    .perform(get("/offer-versions"))
                    .andExpect(status().isOk())
                    .andExpect(content().json("{\"activeOfferVersionIds\":[100],\"testOfferVersionIds\":[200,201]}", true));
        });
    }

    private void addOffer(Sheet sheet, int rowIndex, int state, String id) {
        Row row = sheet.createRow(rowIndex);
        row.createCell(2).setCellValue(state);
        row.createCell(8).setCellValue(id);
    }
}
