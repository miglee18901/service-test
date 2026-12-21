package org.example.client;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MockExecutionApiClientTest {
    @Test
    void start_validId_returnsRequestedId() {
        assertEquals("{\"id\":7,\"status\":\"ACCEPTED\"}", new MockExecutionApiClient().start(7L).getBody());
        assertEquals(HttpStatus.OK, new MockExecutionApiClient().start(7L).getStatusCode());
    }
}
