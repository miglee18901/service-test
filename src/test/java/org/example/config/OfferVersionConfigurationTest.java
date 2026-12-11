package org.example.config;

import org.example.controller.OfferVersionController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
    void offerVersionConfiguration_bundledCsv_loadsIdsAtStartup() {
        contextRunner.run(context -> {
            assertThat(context.getEnvironment().getProperty("execution.offer-versions.path"))
                    .isEqualTo("config/offer-versions.csv");
            OfferVersionConfiguration configuration = context.getBean(OfferVersionConfiguration.class);
            assertThat(configuration.getActiveOfferVersionIds()).containsExactly(
                    7L, 8L, 9L, 10L, 11L, 12L, 13L, 15L, 17L, 19L, 21L, 23L,
                    27L, 45L, 47L, 53L, 57L, 59L, 61L, 63L, 67L, 79L, 85L, 87L);
            assertThat(configuration.getTestOfferVersionIds()).isEmpty();
        });
    }

    @Test
    void offerVersionConfiguration_invalidOfferId_reportsCsvRowNumber() throws IOException {
        Path file = writeCsv("STATE,OFFER_VERSION_ID\n5,ignored\n1,7.5\n");
        contextRunner.withPropertyValues("execution.offer-versions.path=" + file.toAbsolutePath())
                .run(context -> assertThat(context.getStartupFailure())
                        .hasRootCauseMessage("For input string: \"7.5\"")
                        .hasStackTraceContaining("Invalid integer in OFFER_VERSION_ID at CSV row 3"));
    }

    @Test
    void offerVersionConfiguration_configuredCsvHeadersAndStates_groupsMatchingIds() throws IOException {
        Path file = writeCsv("\uFEFF\" version \";\"status\"\r\n"
                + "\"100\";2\r\n200;3\r\nignored;5\r\n100;2\r\n\r\n201;3\r\n");
        contextRunner.withPropertyValues(
                "execution.offer-versions.path=" + file.toAbsolutePath(),
                "execution.offer-versions.state-header=STATUS",
                "execution.offer-versions.offer-version-id-header=VERSION",
                "execution.offer-versions.active-state=2",
                "execution.offer-versions.test-state=3"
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

    private Path writeCsv(String content) throws IOException {
        return Files.write(tempDir.resolve("offer versions.csv"), content.getBytes(StandardCharsets.UTF_8));
    }
}
