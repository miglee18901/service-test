package org.example.service;

import org.example.constants.TerminateMessage;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Arrays;

import static org.mockito.Mockito.*;

class CellInfoServiceAsyncTest {
    private final CellInfoService service = mock(CellInfoService.class);

    @Test
    void processesFilesCompletesEachAndMarksFailures() throws Exception {
        CellInfoServiceAsync async = new CellInfoServiceAsync(service);
        doThrow(new RuntimeException()).when(service).executeLoadCellData("s", "bad", new byte[]{2}, 1, 7, "u");
        async.executeLoadCellData("s", Arrays.asList("ok", "bad"), Arrays.asList(new byte[]{1}, new byte[]{2}),
                1, "u", 7);
        verify(service).executeLoadCellData("s", "ok", new byte[]{1}, 1, 7, "u");
        verify(service).terminateSessionInfoStatus("s", TerminateMessage.INTERNAL_SERVER_ERROR);
        verify(service).completeFile("s", "ok");
        verify(service).completeFile("s", "bad");
    }

    @Test
    void executeLoadCellData_filesInOneWorker_callsServiceSequentiallyWithSameSession() {
        CellInfoServiceAsync wrapper = new CellInfoServiceAsync(service);
        byte[] first = {1};
        byte[] second = {2};
        wrapper.executeLoadCellData("shared", Arrays.asList("a.txt", "b.txt"), Arrays.asList(first, second), 2, "operator", 7);
        InOrder order = inOrder(service);
        order.verify(service).executeLoadCellData("shared", "a.txt", first, 2, 7, "operator");
        order.verify(service).completeFile("shared", "a.txt");
        order.verify(service).executeLoadCellData("shared", "b.txt", second, 2, 7, "operator");
        order.verify(service).completeFile("shared", "b.txt");
        order.verifyNoMoreInteractions();
    }

    @Test
    void executeLoadCellData_serviceException_countsFailedFileAndContinues() {
        doThrow(new IllegalStateException("failure")).when(service)
                .executeLoadCellData(eq("shared"), eq("a.txt"), any(), eq(1), eq(7), eq("operator"));
        new CellInfoServiceAsync(service).executeLoadCellData(
                "shared", Arrays.asList("a.txt", "b.txt"), Arrays.asList(new byte[]{1}, new byte[]{2}), 1, "operator", 7);
        InOrder order = inOrder(service);
        order.verify(service).executeLoadCellData(eq("shared"), eq("a.txt"), any(), eq(1), eq(7), eq("operator"));
        order.verify(service).terminateSessionInfoStatus("shared", TerminateMessage.INTERNAL_SERVER_ERROR);
        order.verify(service).completeFile("shared", "a.txt");
        order.verify(service).executeLoadCellData(eq("shared"), eq("b.txt"), any(), eq(1), eq(7), eq("operator"));
        order.verify(service).completeFile("shared", "b.txt");
        order.verifyNoMoreInteractions();
    }
}
