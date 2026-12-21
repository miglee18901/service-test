package org.example.config;

import com.mchange.v2.c3p0.ComboPooledDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.task.TaskExecutionProperties;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class InfrastructureConfigurationTest {
    @Test
    void configuration_defaultSettings_createsDedicatedExecutors() {
        TaskExecutionProperties properties = new TaskExecutionProperties();
        ThreadPoolTaskExecutor executor = (ThreadPoolTaskExecutor) new AsyncConfiguration(properties).getAsyncExecutor();
        assertEquals(properties.getPool().getCoreSize(), executor.getCorePoolSize());
        assertEquals(properties.getThreadNamePrefix(), executor.getThreadNamePrefix());

        ThreadPoolTaskScheduler scheduler = new TaskExecutorConfig().cronjobTaskScheduler(3);
        assertEquals(3, scheduler.getPoolSize());
        assertEquals("cronjob-", scheduler.getThreadNamePrefix());

        ComboPooledDataSource dataSource = (ComboPooledDataSource) new DataSourceConfig().dataSource();
        assertNotNull(dataSource);
        dataSource.close();
    }
}
