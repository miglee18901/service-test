package org.example.service;

import org.example.constants.TerminateMessage;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.mockito.Mockito.*;

class CellInfoServiceAsyncTest {
    @Test void processesFilesCompletesEachAndMarksFailures() throws Exception {
        CellInfoService service = mock(CellInfoService.class);
        CellInfoServiceAsync async = new CellInfoServiceAsync(service);
        doThrow(new RuntimeException()).when(service).executeLoadCellData("s", "bad", new byte[]{2}, 1, 7, "u");
        async.executeLoadCellData("s", List.of("ok", "bad"), List.of(new byte[]{1}, new byte[]{2}), 1, "u", 7);
        verify(service).executeLoadCellData("s", "ok", new byte[]{1}, 1, 7, "u");
        verify(service).terminateSessionInfoStatus("s", TerminateMessage.INTERNAL_SERVER_ERROR);
        verify(service).completeFile("s", "ok");
        verify(service).completeFile("s", "bad");
    }
}
